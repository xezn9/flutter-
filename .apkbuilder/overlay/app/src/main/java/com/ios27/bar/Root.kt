package com.ios27.bar

import android.content.Context
import android.graphics.Bitmap
import java.io.File

private const val DIR = "/data/resource-cache"
private const val PENDING = "/data/adb/ios27_pending"
private const val RESCUE = "/data/adb/service.d/ios27_rescue.sh"
private fun name(g: Group) = "com.android.shell:ios27_${g.id}"
private val disableAll get() = groups.joinToString("; ") { "cmd overlay disable --user 0 ${name(it)} 2>&1 | cat" }

fun su(script: String): String = try {
    val p = ProcessBuilder("su").redirectErrorStream(true).start()
    p.outputStream.bufferedWriter().use { it.write(script + "\nexit 0\n") }
    val out = p.inputStream.bufferedReader().readText()
    if (p.waitFor() != 0 && out.isBlank()) "Error: ماكو صلاحية روت" else out
} catch (e: Exception) { "Error: ماكو صلاحية روت (${e.message})" }

fun apply(c: Context, on: Set<String>, token: Long): String {
    val sh = StringBuilder()
    // الإنقاذ: إذا انطفى الجهاز قبل التأكيد ينلغي كلشي بعد الإقلاع
    sh.appendLine("mkdir -p /data/adb/service.d")
    sh.appendLine("cat > $RESCUE <<'EOF'\n#!/system/bin/sh\n[ -f $PENDING ] || exit 0\nuntil [ \"\$(getprop sys.boot_completed)\" = 1 ]; do sleep 5; done\n$disableAll\nrm -f $PENDING\nEOF")
    sh.appendLine("chmod 755 $RESCUE; touch $PENDING; rm -f $DIR/ios27_ok_*")
    // المؤقت يشتغل قبل التفعيل
    sh.appendLine("setsid sh -c 'sleep 30; [ -f $DIR/ios27_ok_$token ] || { $disableAll; rm -f $PENDING; }' >/dev/null 2>&1 &")
    for (g in groups) {
        if (g.id !in on) { sh.appendLine("cmd overlay disable --user 0 ${name(g)} >/dev/null 2>&1"); continue }
        val xml = StringBuilder("<overlay>\n")
        for ((res, make) in g.icons) {
            val f = File(c.cacheDir, "$res.png")
            f.outputStream().use { make().compress(Bitmap.CompressFormat.PNG, 100, it) }
            sh.appendLine("cp '${f.absolutePath}' $DIR/ios27_$res.png")
            xml.appendLine("<item target=\"drawable/$res\" value=\"$DIR/ios27_$res.png\"/>")
        }
        val x = File(c.cacheDir, "${g.id}.xml").apply { writeText(xml.append("</overlay>").toString()) }
        sh.appendLine("cp '${x.absolutePath}' $DIR/ios27_${g.id}.xml")
        sh.appendLine("chmod 644 $DIR/ios27_*; chcon u:object_r:resourcecache_data_file:s0 $DIR/ios27_*")
        sh.appendLine("cmd overlay fabricate --target com.android.systemui --name ios27_${g.id} --file $DIR/ios27_${g.id}.xml 2>&1 | cat")
        sh.appendLine("cmd overlay enable --user 0 ${name(g)} 2>&1 | cat")
    }
    return su(sh.toString())
}

fun confirm(token: Long) = su("touch $DIR/ios27_ok_$token; rm -f $PENDING")
fun restore(token: Long) = su("$disableAll\ntouch $DIR/ios27_ok_$token; rm -f $PENDING")

private const val SVC = "com.ios27.bar/com.ios27.bar.BatteryService"

// يضيف أو يشيل عنصر من قائمة بالإعدادات بدون ما يمسح الباقي
private fun edit(key: String, sep: String, item: String, add: Boolean): String {
    val extra = if (add) "; echo '$item'" else ""
    return "L=\$( { settings get secure $key | tr '$sep' '\\n' | grep -vxF -e '$item' -e null -e ''$extra; } | tr '\\n' '$sep'); " +
        "L=\${L%$sep}; if [ -n \"\$L\" ]; then settings put secure $key \"\$L\"; else settings delete secure $key >/dev/null; fi"
}

fun battery(on: Boolean, hide: Boolean) = su(
    edit("enabled_accessibility_services", ":", SVC, on) + "\n" +
        (if (on) "settings put secure accessibility_enabled 1\n" else "") +
        edit("icon_blacklist", ",", "battery", on && hide)
)

// يحجز مساحة بطرف شريط الحالة حتى الأيقونات ما تزحف لمكان البطارية
fun space(on: Boolean, px: Int): String {
    val o = "com.android.shell:ios27_space"
    val res = "com.android.systemui:dimen/status_bar_padding_end"
    val off = "cmd overlay disable --user 0 $o >/dev/null 2>&1"
    if (!on) return su(off)
    // 0x05 = dimension، والقيمة بالبكسل مزاحة 8 بت
    return su(
        "cmd overlay lookup com.android.systemui $res >/dev/null 2>&1 || echo 'Error: نظامك ما بي status_bar_padding_end'\n" +
            "$off\n" +
            "cmd overlay fabricate --target com.android.systemui --name ios27_space $res 0x05 0x${Integer.toHexString(px shl 8)} 2>&1 | cat\n" +
            "cmd overlay enable --user 0 $o 2>&1 | cat"
    )
}
