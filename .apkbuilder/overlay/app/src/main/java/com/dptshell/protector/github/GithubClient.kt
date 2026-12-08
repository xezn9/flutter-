package com.dptshell.protector.github

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

class GithubApiException(message: String) : IOException(message)

/**
 * Thin wrapper over the GitHub REST API for exactly the calls this app needs:
 * push one file to a branch via the Git Data API (blob -> tree -> commit -> ref),
 * dispatch a workflow_dispatch run, poll it, then fetch its artifact.
 *
 * The token needs `repo` scope (to push commits) and `workflow` scope
 * (to dispatch and read Actions runs).
 */
class GithubClient(
    private val token: String,
    private val owner: String,
    private val repo: String
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val apiBase = "https://api.github.com"
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun authedRequest(url: String): Request.Builder =
        Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")

    private fun execJson(request: Request): JSONObject {
        client.newCall(request).execute().use { resp ->
            val bodyStr = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                throw GithubApiException("GitHub API ${resp.code} on ${request.url}: $bodyStr")
            }
            return if (bodyStr.isBlank()) JSONObject() else JSONObject(bodyStr)
        }
    }

    private fun getBranchHeadSha(branch: String): String {
        val req = authedRequest("$apiBase/repos/$owner/$repo/git/ref/heads/$branch").get().build()
        return execJson(req).getJSONObject("object").getString("sha")
    }

    private fun getCommitTreeSha(commitSha: String): String {
        val req = authedRequest("$apiBase/repos/$owner/$repo/git/commits/$commitSha").get().build()
        return execJson(req).getJSONObject("tree").getString("sha")
    }

    private fun createBlob(contentBase64: String): String {
        val payload = JSONObject().put("content", contentBase64).put("encoding", "base64")
        val req = authedRequest("$apiBase/repos/$owner/$repo/git/blobs")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        return execJson(req).getString("sha")
    }

    private fun createTree(baseTreeSha: String, path: String, blobSha: String): String {
        val entry = JSONObject()
            .put("path", path)
            .put("mode", "100644")
            .put("type", "blob")
            .put("sha", blobSha)
        val payload = JSONObject()
            .put("base_tree", baseTreeSha)
            .put("tree", JSONArray().put(entry))
        val req = authedRequest("$apiBase/repos/$owner/$repo/git/trees")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        return execJson(req).getString("sha")
    }

    private fun createCommit(message: String, treeSha: String, parentSha: String): String {
        val payload = JSONObject()
            .put("message", message)
            .put("tree", treeSha)
            .put("parents", JSONArray().put(parentSha))
        val req = authedRequest("$apiBase/repos/$owner/$repo/git/commits")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        return execJson(req).getString("sha")
    }

    private fun updateRef(branch: String, commitSha: String) {
        val payload = JSONObject().put("sha", commitSha).put("force", false)
        val req = authedRequest("$apiBase/repos/$owner/$repo/git/refs/heads/$branch")
            .patch(payload.toString().toRequestBody(jsonMedia))
            .build()
        execJson(req)
    }

    /** Pushes [fileBytes] to [path] on [branch] as a new commit. Works for files up to ~100MB. */
    fun uploadFile(branch: String, path: String, fileBytes: ByteArray, commitMessage: String) {
        val headSha = getBranchHeadSha(branch)
        val baseTree = getCommitTreeSha(headSha)
        val base64Content = Base64.encodeToString(fileBytes, Base64.NO_WRAP)
        val blobSha = createBlob(base64Content)
        val newTree = createTree(baseTree, path, blobSha)
        val newCommit = createCommit(commitMessage, newTree, headSha)
        updateRef(branch, newCommit)
    }

    /** Git's own blob-sha algorithm, so we can tell if [path] already matches [bytes] without downloading it. */
    private fun computeBlobSha(bytes: ByteArray): String {
        val header = "blob ${bytes.size}\u0000".toByteArray(Charsets.UTF_8)
        val digest = java.security.MessageDigest.getInstance("SHA-1")
        digest.update(header)
        digest.update(bytes)
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Returns the blob sha currently at [path] on [branch], or null if the path doesn't exist yet. */
    private fun getFileSha(branch: String, path: String): String? {
        val req = authedRequest("$apiBase/repos/$owner/$repo/contents/$path?ref=$branch").get().build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null
            val bodyStr = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                throw GithubApiException("GitHub API ${resp.code} on ${req.url}: $bodyStr")
            }
            return JSONObject(bodyStr).getString("sha")
        }
    }

    /**
     * Pushes [fileBytes] to [path] on [branch] only if it differs from what's already committed
     * there (compared by git blob sha - no content download needed). Used to keep a workflow
     * file bundled in the app in sync with the repo without creating a no-op commit on every run.
     * Returns true if a commit was made, false if [path] already matched.
     */
    fun uploadFileIfChanged(branch: String, path: String, fileBytes: ByteArray, commitMessage: String): Boolean {
        if (getFileSha(branch, path) == computeBlobSha(fileBytes)) return false
        uploadFile(branch, path, fileBytes, commitMessage)
        return true
    }

    /** Triggers workflow_dispatch for [workflowFile] on [branch] with the given string [inputs]. */
    fun dispatchWorkflow(workflowFile: String, branch: String, inputs: Map<String, String>) {
        val inputsJson = JSONObject()
        inputs.forEach { (k, v) -> inputsJson.put(k, v) }
        val payload = JSONObject().put("ref", branch).put("inputs", inputsJson)
        val req = authedRequest("$apiBase/repos/$owner/$repo/actions/workflows/$workflowFile/dispatches")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw GithubApiException("Dispatch failed ${resp.code}: ${resp.body?.string()}")
            }
        }
    }

    /**
     * Looks for a workflow_dispatch run created at/after [afterEpochMillis] (minus a small
     * grace window, since GitHub's run-listing can lag the dispatch call by a second or two).
     * Returns null if no matching run has shown up yet - caller should retry.
     */
    fun findRunId(workflowFile: String, branch: String, afterEpochMillis: Long): Long? {
        val url = "$apiBase/repos/$owner/$repo/actions/workflows/$workflowFile/runs" +
            "?branch=$branch&event=workflow_dispatch&per_page=5"
        val req = authedRequest(url).get().build()
        val runs = execJson(req).getJSONArray("workflow_runs")
        for (i in 0 until runs.length()) {
            val run = runs.getJSONObject(i)
            val createdMillis = Instant.parse(run.getString("created_at")).toEpochMilli()
            if (createdMillis >= afterEpochMillis - 10_000) {
                return run.getLong("id")
            }
        }
        return null
    }

    data class RunStatus(val status: String, val conclusion: String?)

    fun getRunStatus(runId: Long): RunStatus {
        val req = authedRequest("$apiBase/repos/$owner/$repo/actions/runs/$runId").get().build()
        val json = execJson(req)
        return RunStatus(json.getString("status"), if (json.isNull("conclusion")) null else json.getString("conclusion"))
    }

    fun getRunHtmlUrl(runId: Long): String {
        val req = authedRequest("$apiBase/repos/$owner/$repo/actions/runs/$runId").get().build()
        return execJson(req).getString("html_url")
    }

    data class ArtifactInfo(val id: Long, val name: String, val archiveDownloadUrl: String)

    fun listArtifacts(runId: Long): List<ArtifactInfo> {
        val req = authedRequest("$apiBase/repos/$owner/$repo/actions/runs/$runId/artifacts").get().build()
        val arr = execJson(req).getJSONArray("artifacts")
        val list = mutableListOf<ArtifactInfo>()
        for (i in 0 until arr.length()) {
            val a = arr.getJSONObject(i)
            list.add(ArtifactInfo(a.getLong("id"), a.getString("name"), a.getString("archive_download_url")))
        }
        return list
    }

    /** Artifact downloads are zip files containing whatever was uploaded (our `output/` folder). */
    fun downloadArtifactZip(downloadUrl: String): ByteArray {
        val req = authedRequest(downloadUrl).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw GithubApiException("Artifact download failed: ${resp.code}")
            return resp.body?.bytes() ?: throw GithubApiException("Empty artifact response")
        }
    }

    private fun execJsonArray(request: Request): JSONArray {
        client.newCall(request).execute().use { resp ->
            val bodyStr = resp.body?.string() ?: "[]"
            if (!resp.isSuccessful) {
                throw GithubApiException("GitHub API ${resp.code} on ${request.url}: $bodyStr")
            }
            return if (bodyStr.isBlank()) JSONArray() else JSONArray(bodyStr)
        }
    }

    data class RepoInfo(
        val owner: String,
        val name: String,
        val fullName: String,
        val defaultBranch: String,
        val isPrivate: Boolean
    )

    /**
     * Lists repos this token's account owns or collaborates on (newest-updated first),
     * so Settings can offer a "pick from my account" list instead of typing owner/repo by hand.
     * Only needs the token - the owner/repo this client was built with are irrelevant here.
     */
    fun listMyRepos(): List<RepoInfo> {
        val result = mutableListOf<RepoInfo>()
        var page = 1
        while (true) {
            val url = "$apiBase/user/repos?per_page=100&page=$page&sort=updated&affiliation=owner,collaborator"
            val arr = execJsonArray(authedRequest(url).get().build())
            if (arr.length() == 0) break
            for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                result.add(
                    RepoInfo(
                        owner = r.getJSONObject("owner").getString("login"),
                        name = r.getString("name"),
                        fullName = r.getString("full_name"),
                        defaultBranch = r.optString("default_branch", "main"),
                        isPrivate = r.optBoolean("private", false)
                    )
                )
            }
            if (arr.length() < 100) break
            page++
        }
        return result
    }
}
