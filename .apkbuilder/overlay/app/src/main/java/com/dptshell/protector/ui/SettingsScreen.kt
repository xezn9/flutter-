package com.dptshell.protector.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.dptshell.protector.Settings
import com.dptshell.protector.github.GithubClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** واجهة الإعدادات من assets/settings.html، والجسر يربطها بإعدادات التطبيق. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SettingsScreen(settings: Settings, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val goBack by rememberUpdatedState(onBack)

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        factory = { context ->
            WebView(context).apply {
                val web = this
                setBackgroundColor(android.graphics.Color.BLACK)
                this.settings.javaScriptEnabled = true
                // الصفحة محلية فقط: لا شبكة ولا ملفات ولا انتقال لروابط (لأنها ترى التوكن)
                this.settings.blockNetworkLoads = true
                this.settings.allowFileAccess = false
                this.settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                }

                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun load(): String = JSONObject()
                        .put("token", settings.token)
                        .put("owner", settings.owner)
                        .put("repo", settings.repo)
                        .put("branch", settings.branch)
                        .put("workflowFile", settings.workflowFile)
                        .toString()

                    @JavascriptInterface
                    fun save(json: String) {
                        val o = JSONObject(json)
                        settings.token = o.getString("token")
                        settings.owner = o.getString("owner")
                        settings.repo = o.getString("repo")
                        settings.branch = o.getString("branch")
                        settings.workflowFile = o.getString("workflowFile")
                        web.post { goBack() }
                    }

                    @JavascriptInterface
                    fun back() {
                        web.post { goBack() }
                    }

                    @JavascriptInterface
                    fun openTokenPage() {
                        val url = "https://github.com/settings/tokens/new" +
                            "?scopes=repo,workflow&description=dpt-shell-app"
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }

                    @JavascriptInterface
                    fun loadRepos(token: String) {
                        scope.launch {
                            val result = JSONObject()
                            try {
                                val repos = withContext(Dispatchers.IO) {
                                    GithubClient(token, "", "").listMyRepos()
                                }
                                val list = JSONArray()
                                repos.forEach { r ->
                                    list.put(
                                        JSONObject()
                                            .put("owner", r.owner)
                                            .put("name", r.name)
                                            .put("branch", r.defaultBranch)
                                            .put("fullName", r.fullName)
                                            .put("isPrivate", r.isPrivate)
                                    )
                                }
                                result.put("repos", list)
                            } catch (e: Exception) {
                                result.put("error", e.message ?: "خطأ غير معروف")
                            }
                            web.evaluateJavascript("onRepos($result)", null)
                        }
                    }
                }, "Android")

                loadUrl("file:///android_asset/settings.html")
            }
        },
        onRelease = { it.destroy() }
    )
}
