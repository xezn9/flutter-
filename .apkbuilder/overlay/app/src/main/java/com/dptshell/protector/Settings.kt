package com.dptshell.protector

import android.content.Context
import android.content.SharedPreferences

/**
 * Stores the GitHub connection details the app needs:
 * - a Personal Access Token with `repo` + `workflow` scopes
 * - the owner/repo that hosts the dpt-shell project (with protect.yml added)
 * - the branch to push jobs to (default: main)
 * - the workflow file name that runs the protection job
 */
class Settings(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("dpt_shell_settings", Context.MODE_PRIVATE)

    var token: String
        get() = prefs.getString(KEY_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TOKEN, value).apply()

    var owner: String
        get() = prefs.getString(KEY_OWNER, "") ?: ""
        set(value) = prefs.edit().putString(KEY_OWNER, value).apply()

    var repo: String
        get() = prefs.getString(KEY_REPO, "") ?: ""
        set(value) = prefs.edit().putString(KEY_REPO, value).apply()

    var branch: String
        get() = prefs.getString(KEY_BRANCH, "main") ?: "main"
        set(value) = prefs.edit().putString(KEY_BRANCH, value).apply()

    var workflowFile: String
        get() = prefs.getString(KEY_WORKFLOW, "protect.yml") ?: "protect.yml"
        set(value) = prefs.edit().putString(KEY_WORKFLOW, value).apply()

    val isConfigured: Boolean
        get() = token.isNotBlank() && owner.isNotBlank() && repo.isNotBlank()

    companion object {
        private const val KEY_TOKEN = "token"
        private const val KEY_OWNER = "owner"
        private const val KEY_REPO = "repo"
        private const val KEY_BRANCH = "branch"
        private const val KEY_WORKFLOW = "workflow_file"
    }
}
