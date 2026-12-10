package com.dptshell.protector.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

object FileUtils {

    /** Reads the full bytes of a content Uri picked via the system file picker. */
    fun readBytes(context: Context, uri: Uri): ByteArray =
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذر فتح الملف المختار")

    /** Best-effort display name for a content/file Uri (falls back to "app.apk"). */
    fun displayName(context: Context, uri: Uri): String {
        // الملفات القادمة من متصفح الملفات المدمج هي file:// مباشرة، لا جدوى من استعلام الـ cursor عليها
        if (uri.scheme == "file") {
            uri.path?.let { path -> return File(path).name }
        }
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(nameIndex)
                if (!name.isNullOrBlank()) return name
            }
        }
        return "app.apk"
    }

    /**
     * actions/upload-artifact zips whatever folder it was given. This pulls the first
     * .apk/.aab entry out of that zip and returns (entryFileName, bytes).
     */
    fun extractFirstPackage(zipBytes: ByteArray): Pair<String, ByteArray>? {
        ZipInputStream(zipBytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (!entry.isDirectory && (name.endsWith(".apk") || name.endsWith(".aab"))) {
                    val bytes = zis.readBytes()
                    return File(name).name to bytes
                }
                entry = zis.nextEntry
            }
        }
        return null
    }

    /** Saves [bytes] under the app's external "protected" folder and returns the file. */
    fun saveToProtectedDir(context: Context, fileName: String, bytes: ByteArray): File {
        val dir = File(context.getExternalFilesDir(null), "protected").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }
}
