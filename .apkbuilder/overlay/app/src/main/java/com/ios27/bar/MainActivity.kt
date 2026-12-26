package com.ios27.bar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize()) { Screen() }
                }
            }
        }
    }
}

@Composable
fun Screen() {
    val c = LocalContext.current.applicationContext
    val prefs = remember { c.getSharedPreferences("s", 0) }
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(prefs.getStringSet("on", setOf("wifi"))!!.toSet()) }
    var left by remember { mutableIntStateOf(0) }
    var token by remember { mutableLongStateOf(0L) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }

    fun run(work: () -> String, after: (Boolean) -> Unit) = scope.launch {
        busy = true
        val out = withContext(Dispatchers.IO) { work() }
        val bad = out.contains("Error") || out.contains("Exception")
        msg = if (bad) out.take(600) else ""
        after(!bad)
        busy = false
    }
    LaunchedEffect(left) { if (left > 0) { delay(1000); left-- } }

    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("أيقونات iOS 27", style = MaterialTheme.typography.headlineMedium)
        var bat by remember { mutableStateOf(prefs.getBoolean("bat", false)) }
        var hide by remember { mutableStateOf(prefs.getBoolean("hide", true)) }
        fun setBattery(b: Boolean, h: Boolean) = run({ battery(b, h) }) {
            if (it) {
                bat = b; hide = h; prefs.edit().putBoolean("bat", b).putBoolean("hide", h).apply()
                run({ space(b && h, prefs.getInt("gap", 110)) }) {}
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("بطارية iOS 27", Modifier.weight(1f))
            Switch(bat, { setBattery(it, hide) }, enabled = !busy)
        }
        if (bat) {
            var alive by remember { mutableStateOf(BatteryService.running) }
            LaunchedEffect(Unit) { while (true) { alive = BatteryService.running; delay(1000) } }
            Text(if (alive) "الخدمة شغالة ✅" else "الخدمة مو شغالة ❌",
                color = if (alive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("إخفاء بطارية النظام", Modifier.weight(1f))
                Switch(hide, { setBattery(true, it) }, enabled = !busy)
            }
            Adjust(prefs, "x", "المكان أفقياً", 270, 0f..1000f)
            Adjust(prefs, "y", "المكان عمودياً", 37, 0f..100f)
            Adjust(prefs, "w", "الحجم", 70, 40f..120f)
            if (hide) Adjust(prefs, "gap", "المساحة المحجوزة للبطارية", 110, 0f..250f) {
                run({ space(true, prefs.getInt("gap", 110)) }) {}
            }
            Adjust(prefs, "qx", "أفقياً بمركز التحكم", 122, 0f..1000f)
            Adjust(prefs, "qy", "عمودياً بمركز التحكم", 139, 0f..400f)
        }
        for (g in groups) Row(verticalAlignment = Alignment.CenterVertically) {
            val preview = remember { g.icons.values.last()().asImageBitmap() }
            Image(preview, null, Modifier.size(28.dp))
            Text(g.title, Modifier.weight(1f).padding(horizontal = 12.dp))
            Switch(g.id in on, { on = if (it) on + g.id else on - g.id; prefs.edit().putStringSet("on", on).apply() })
        }
        Button({
            token = System.currentTimeMillis()
            run({ apply(c, on, token) }) { if (it) left = 30 }
        }, Modifier.fillMaxWidth(), enabled = !busy && left == 0) { Text("تطبيق") }
        if (left > 0) Button({ run({ confirm(token) }) { if (it) left = 0 } },
            Modifier.fillMaxWidth(), enabled = !busy) { Text("تمام، خليها ($left)") }
        OutlinedButton({
            run({ restore(token) + battery(false, false) + space(false, 0) }) {
                if (it) { left = 0; bat = false; prefs.edit().putBoolean("bat", false).apply() }
            }
        },
            Modifier.fillMaxWidth(), enabled = !busy) { Text("رجوع للأصلي") }
        if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun Adjust(prefs: android.content.SharedPreferences, key: String, title: String, def: Int, range: ClosedFloatingPointRange<Float>, done: () -> Unit = {}) {
    var v by remember { mutableFloatStateOf(prefs.getInt(key, def).toFloat()) }
    Text("$title: ${v.toInt()}")
    Slider(v, { v = it; prefs.edit().putInt(key, it.toInt()).apply() }, valueRange = range, onValueChangeFinished = done)
}
