package com.rupnath.nevia

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

// सिर्फ़ app के अपने folder की files। फ़ोन की storage scan नहीं होती।
object NeviaFiles {
    private fun folder(context: Context) =
        File(context.filesDir, "nevia_files").apply { mkdirs() }

    // नई files सबसे ऊपर
    fun list(context: Context): List<File> =
        folder(context).listFiles()?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    // File Picker से चुनी हुई file की copy रखते हैं
    fun importFile(context: Context, uri: Uri): File? {
        val target = freeFile(context, nameOf(context, uri))
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { source -> target.outputStream().use { source.copyTo(it) } }
            target
        } catch (e: Exception) {
            target.delete()
            null
        }
    }

    // Create में बना code save करने के लिए
    fun save(context: Context, name: String, text: String): File? {
        val target = freeFile(context, name)
        return try {
            target.writeText(text)
            target
        } catch (e: Exception) {
            target.delete()
            null
        }
    }

    fun delete(file: File): Boolean = file.delete()

    private fun nameOf(context: Context, uri: Uri): String {
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME)
        val name = try {
            context.contentResolver.query(uri, columns, null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
        return name ?: "file"
    }

    // पुरानी file के ऊपर नहीं लिखते, नाम के आगे number लगाते हैं
    private fun freeFile(context: Context, name: String): File {
        val clean = name.replace('/', '_').replace('\\', '_')
            .trim().trimStart('.').ifEmpty { "file" }
        val dot = clean.lastIndexOf('.')
        val base = if (dot > 0) clean.substring(0, dot) else clean
        val ext = if (dot > 0) clean.substring(dot) else ""
        var file = File(folder(context), clean)
        var number = 1
        while (file.exists()) {
            file = File(folder(context), "$base ($number)$ext")
            number++
        }
        return file
    }
}
