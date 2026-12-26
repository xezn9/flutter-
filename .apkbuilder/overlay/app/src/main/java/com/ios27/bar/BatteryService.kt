package com.ios27.bar

import android.accessibilityservice.AccessibilityService
import android.content.*
import android.graphics.*
import android.os.BatteryManager
import android.os.PowerManager
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo

class BatteryView(c: Context) : View(c) {
    var level = 50
    var charging = false
    var saver = false
    var cover = false // يغطي بطارية النظام بمركز التحكم
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    override fun onDraw(c: Canvas) {
        if (cover) c.drawColor(Color.BLACK)
        // الرسم على شبكة 28×14
        c.scale(width / 28f, height / 14f)
        val body = RectF(0f, 0f, 25.5f, 14f)
        val fill = when {
            charging -> 0xFF34C759.toInt()
            saver -> 0xFFFFCC00.toInt()
            level <= 20 -> 0xFFFF3B30.toInt()
            else -> Color.WHITE
        }
        p.color = 0x66FFFFFF
        c.drawRoundRect(body, 4.5f, 4.5f, p)
        c.drawArc(24f, 4.5f, 28f, 9.5f, -75f, 150f, false, p)
        c.save()
        c.clipRect(0f, 0f, 25.5f * level / 100f, 14f)
        p.color = fill
        c.drawRoundRect(body, 4.5f, 4.5f, p)
        c.restore()
        t.color = if (charging || (level <= 20 && !saver)) Color.WHITE else Color.BLACK
        t.textSize = 11f
        c.drawText("$level", if (charging) 10.5f else 12.75f, 11f, t)
        if (charging) {
            val bolt = Path().apply {
                moveTo(21.5f, 2f); lineTo(17.5f, 8f); lineTo(20f, 8f)
                lineTo(19f, 12f); lineTo(23.5f, 6f); lineTo(21f, 6f); close()
            }
            p.color = Color.WHITE
            c.drawPath(bolt, p)
        }
    }
}

class BatteryService : AccessibilityService() {
    companion object { @Volatile var running = false }

    // تختفي بالوضع الأفقي (الفيديو والألعاب)
    override fun onConfigurationChanged(c: android.content.res.Configuration) {
        super.onConfigurationChanged(c)
        view?.visibility = if (c.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) View.GONE else View.VISIBLE
    }
    private var view: BatteryView? = null
    private var shade = false
    private val prefs by lazy { getSharedPreferences("s", 0) }
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> place() }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val v = view ?: return
            if (i.action == Intent.ACTION_BATTERY_CHANGED) {
                v.level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 /
                    i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                v.charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            }
            v.saver = getSystemService(PowerManager::class.java).isPowerSaveMode
            v.invalidate()
        }
    }

    private fun params() = WindowManager.LayoutParams(
        prefs.getInt("w", 70), prefs.getInt("w", 70) / 2,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).also {
        it.gravity = Gravity.TOP or Gravity.LEFT
        it.x = if (shade) prefs.getInt("qx", 122) else prefs.getInt("x", 270)
        it.y = if (shade) prefs.getInt("qy", 139) else prefs.getInt("y", 37)
        it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        it.fitInsetsTypes = 0
    }

    private fun place() { view?.let { wm.updateViewLayout(it, params()) } }

    override fun onServiceConnected() {
        val v = BatteryView(this)
        view = v
        wm.addView(v, params())
        running = true
        registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        })
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    override fun onDestroy() {
        view?.let {
            unregisterReceiver(receiver)
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            wm.removeView(it)
        }
        view = null
        running = false
        super.onDestroy()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        val v = view ?: return
        val open = shadeOpen()
        if (open == shade) return
        shade = open
        v.cover = open
        v.invalidate()
        place()
    }

    // مركز التحكم = نافذة SystemUI تغطي أغلب الشاشة (مو على قفل الشاشة)
    private fun shadeOpen(): Boolean {
        if (getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked) return false
        val min = resources.displayMetrics.heightPixels * 0.6f
        val r = Rect()
        return windows.any { w ->
            w.getBoundsInScreen(r)
            w.type == AccessibilityWindowInfo.TYPE_SYSTEM && r.height() > min &&
                w.root?.packageName?.contains("systemui") == true
        }
    }
    override fun onInterrupt() {}
}
