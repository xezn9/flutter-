package com.dptshell.protector.ui

import android.annotation.SuppressLint
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** رسم متحرك من assets/hero.html داخل الواجهة الأصلية، يتحرك حسب التمرير. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlHero(scroll: ScrollState, modifier: Modifier = Modifier) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var loaded by remember { mutableStateOf(false) }
    val distance = with(LocalDensity.current) { 160.dp.toPx() } // مسافة التمرير حتى يكتمل التركيب

    LaunchedEffect(web, loaded) {
        if (!loaded) return@LaunchedEffect
        snapshotFlow { (scroll.value / distance).coerceIn(0f, 1f) }.collect {
            web?.evaluateJavascript("setProgress($it)", null)
        }
    }

    Box(modifier.fillMaxWidth().height(220.dp)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    // رسم برمجي حتى يتوافق مع طبقة الضبابية العلوية
                    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                    settings.javaScriptEnabled = true
                    settings.blockNetworkLoads = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            loaded = true
                        }
                    }
                    loadUrl("file:///android_asset/hero.html")
                    web = this
                }
            },
            onRelease = { it.destroy() }
        )
        // غطاء شفاف: يمنع الـ WebView من أخذ اللمس فيبقى التمرير طبيعياً
        Box(Modifier.matchParentSize().pointerInput(Unit) {})
    }
}
