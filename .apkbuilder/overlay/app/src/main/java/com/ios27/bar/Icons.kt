package com.ios27.bar

import android.graphics.*

private const val S = 45 // نفس حجم صورة التجربة

private fun draw(block: Canvas.(Paint) -> Unit): Bitmap {
    val b = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND }
    Canvas(b).block(p)
    return b
}

private fun Paint.line(w: Float) = apply { style = Paint.Style.STROKE; strokeWidth = w }
private fun Paint.fill() = apply { style = Paint.Style.FILL }

fun wifi(level: Int) = draw { p ->
    val bars = when { level >= 4 -> 3; level >= 2 -> 2; else -> 1 }
    // قوسين سميكين وقطاع بالأسفل
    for ((i, r) in listOf(27f, 18f).withIndex()) {
        p.alpha = if (bars >= 3 - i) 255 else 80
        drawArc(22.5f - r, 37f - r, 22.5f + r, 37f + r, 225f, 90f, false, p.line(6f))
    }
    p.alpha = 255
    drawArc(12.5f, 27f, 32.5f, 47f, 225f, 90f, true, p.fill())
}

fun alarm(dim: Boolean) = draw { p ->
    if (dim) p.alpha = 100
    drawCircle(22.5f, 24f, 14f, p.line(5f))
    drawLine(22.5f, 24f, 22.5f, 16f, p.line(4f))
    drawLine(22.5f, 24f, 28f, 27f, p)
    drawLine(6f, 13f, 13f, 6f, p.line(5f))
    drawLine(32f, 6f, 39f, 13f, p)
}

fun headset(mic: Boolean) = draw { p ->
    drawArc(8f, 7f, 37f, 39f, 180f, 180f, false, p.line(5f))
    drawRoundRect(5f, 22f, 15f, 38f, 5f, 5f, p.fill())
    drawRoundRect(30f, 22f, 40f, 38f, 5f, 5f, p)
    if (mic) drawLine(34f, 39f, 24f, 42f, p.line(4f))
}

fun location() = draw { p ->
    val path = Path().apply { moveTo(39f, 6f); lineTo(24f, 40f); lineTo(21f, 24f); lineTo(5f, 21f); close() }
    drawPath(path, p.fill())
}

fun bluetooth(connected: Boolean) = draw { p ->
    val path = Path().apply {
        moveTo(14f, 14f); lineTo(31f, 31f); lineTo(22.5f, 40f)
        lineTo(22.5f, 5f); lineTo(31f, 14f); lineTo(14f, 31f)
    }
    drawPath(path, p.line(4f).apply { strokeJoin = Paint.Join.ROUND })
    if (connected) { drawCircle(8f, 22.5f, 3f, p.fill()); drawCircle(37f, 22.5f, 3f, p) }
}

fun bell(vibrate: Boolean) = draw { p ->
    val body = Path().apply {
        moveTo(8f, 34f); quadTo(13f, 30f, 13f, 20f)
        cubicTo(13f, 3f, 32f, 3f, 32f, 20f)
        quadTo(32f, 30f, 37f, 34f); close()
    }
    drawPath(body, p.fill())
    drawArc(17f, 32f, 28f, 42f, 0f, 180f, true, p)
    if (vibrate) {
        drawLine(5f, 12f, 5f, 24f, p.line(3f))
        drawLine(40f, 12f, 40f, 24f, p)
    } else {
        // خط مائل مع فراغ حوله مثل iOS
        p.line(9f).xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        drawLine(7f, 6f, 38f, 39f, p)
        p.xfermode = null
        drawLine(7f, 6f, 38f, 39f, p.line(4f))
    }
}

class Group(val id: String, val title: String, val icons: Map<String, () -> Bitmap>)

val groups = listOf(
    Group("wifi", "Wi-Fi", buildMap {
        for (i in 0..4) for (s in listOf("", "_dual", "_fully", "_fully_dual", "_fully_encryption"))
            put("ts_stat_sys_wifi_signal_$i$s") { wifi(i) }
    }),
    Group("ringer", "الجرس (صامت / اهتزاز)", mapOf(
        "stat_sys_ringer_vibrate" to { bell(true) }, "stat_sys_ringer_silent" to { bell(false) })),
    Group("alarm", "المنبه", mapOf("stat_sys_alarm" to { alarm(false) }, "stat_sys_alarm_dim" to { alarm(true) })),
    Group("headset", "السماعة", mapOf(
        "stat_sys_headset" to { headset(false) }, "ts_stat_sys_headset" to { headset(false) },
        "stat_sys_headset_mic" to { headset(true) }, "ts_stat_sys_headset_mic" to { headset(true) })),
    Group("location", "الموقع", mapOf("ts_stat_sys_location" to { location() })),
    Group("bt", "البلوتوث", mapOf(
        "ts_stat_sys_data_bluetooth" to { bluetooth(false) },
        "stat_sys_data_bluetooth_connected" to { bluetooth(true) })),
)
