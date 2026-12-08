package com.dptshell.protector

import android.content.Context
import android.net.Uri
import com.dptshell.protector.github.GithubApiException
import com.dptshell.protector.github.GithubClient
import com.dptshell.protector.util.FileUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.util.UUID

/**
 * Runs one protect job end to end:
 *  1. push the picked apk/aab to protect-jobs/<jobId>/<name> on the configured branch
 *  2. dispatch protect.yml with that path + the chosen flags
 *  3. poll the run until it finishes
 *  4. download the "protected-<jobId>" artifact and pull the packaged apk/aab out of it
 *  5. save it under this app's external files dir
 *
 * Each GitHub Actions run rebuilds dpt.jar and the native shell from source (no caching
 * yet), so a single job typically takes several minutes - most of it is the "Building" step.
 */
class ProtectEngine(private val context: Context, private val settings: Settings) {

    private val _state = MutableStateFlow<ProtectState>(ProtectState.Idle)
    val state: StateFlow<ProtectState> = _state

    suspend fun run(fileUri: Uri, options: ProtectOptions) {
        try {
            withContext(Dispatchers.IO) {
                val client = GithubClient(settings.token, settings.owner, settings.repo)
                val branch = settings.branch
                val workflowFile = settings.workflowFile

                // Keep the bundled protect.yml in sync with the dpt-shell fork before every job,
                // so the user never has to push it there by hand. Silently skipped if the
                // configured workflow filename has no matching bundled asset (e.g. renamed).
                val bundledWorkflow = runCatching {
                    context.assets.open(workflowFile).use { it.readBytes() }
                }.getOrNull()
                if (bundledWorkflow != null) {
                    _state.value = ProtectState.Uploading("مزامنة ملف $workflowFile مع المستودع...")
                    client.uploadFileIfChanged(
                        branch,
                        ".github/workflows/$workflowFile",
                        bundledWorkflow,
                        "sync $workflowFile from app"
                    )
                }

                _state.value = ProtectState.Uploading("قراءة الملف من الجهاز...")
                val bytes = FileUtils.readBytes(context, fileUri)
                val originalName = FileUtils.displayName(context, fileUri)
                val jobId = UUID.randomUUID().toString().take(8)
                val inputPath = "protect-jobs/$jobId/$originalName"

                _state.value = ProtectState.Uploading("رفع الملف إلى GitHub (${bytes.size / 1024} كيلوبايت)...")
                client.uploadFile(branch, inputPath, bytes, "protect job $jobId: $originalName")

                val dispatchTime = System.currentTimeMillis()
                _state.value = ProtectState.Building("تشغيل workflow الحماية...")
                client.dispatchWorkflow(
                    workflowFile,
                    branch,
                    mapOf(
                        "job_id" to jobId,
                        "input_path" to inputPath,
                        "exclude_abi" to options.excludeAbi,
                        "keep_classes" to options.keepClasses.toString(),
                        "smaller" to options.smaller.toString(),
                        "no_sign" to options.noSign.toString(),
                        "debug" to options.debug.toString()
                    )
                )

                var runId: Long? = null
                var findAttempts = 0
                while (runId == null) {
                    delay(4_000)
                    runId = client.findRunId(workflowFile, branch, dispatchTime)
                    findAttempts++
                    if (findAttempts > 30) {
                        throw GithubApiException("لم يظهر الـ run بعد دقيقتين، تأكد أن protect.yml موجود على الفرع $branch")
                    }
                }
                val runUrl = client.getRunHtmlUrl(runId)

                var status = client.getRunStatus(runId)
                var pollCount = 0
                while (status.status != "completed") {
                    _state.value = ProtectState.Building(
                        "البناء جارٍ على GitHub Actions (${statusLabel(status.status)})...\nقد يستغرق عدة دقائق."
                    )
                    delay(10_000)
                    status = client.getRunStatus(runId)
                    pollCount++
                    if (pollCount > 180) { // ~30 minutes safety cap
                        throw GithubApiException("تجاوزت عملية البناء الوقت المتوقع. راجع الـ run على GitHub: $runUrl")
                    }
                }

                if (status.conclusion != "success") {
                    throw GithubApiException("فشلت عملية الحماية على GitHub (${status.conclusion}). راجع السجل: $runUrl")
                }

                _state.value = ProtectState.Downloading("جلب الملف المحمي...")
                val artifacts = client.listArtifacts(runId)
                val artifact = artifacts.firstOrNull { it.name == "protected-$jobId" }
                    ?: artifacts.firstOrNull()
                    ?: throw GithubApiException("لم أجد أي ناتج (artifact) لهذا الـ run: $runUrl")

                val zipBytes = client.downloadArtifactZip(artifact.archiveDownloadUrl)
                val (fileName, pkgBytes) = FileUtils.extractFirstPackage(zipBytes)
                    ?: throw GithubApiException("لم أجد ملف apk/aab داخل الناتج")

                val savedFile = FileUtils.saveToProtectedDir(context, fileName, pkgBytes)
                _state.value = ProtectState.Done(savedFile)
            }
        } catch (e: Exception) {
            _state.value = ProtectState.Failed(e.message ?: "خطأ غير معروف")
        }
    }

    fun reset() {
        _state.value = ProtectState.Idle
    }

    private fun statusLabel(status: String): String = when (status) {
        "queued" -> "بالطابور"
        "in_progress" -> "قيد التنفيذ"
        else -> status
    }
}
