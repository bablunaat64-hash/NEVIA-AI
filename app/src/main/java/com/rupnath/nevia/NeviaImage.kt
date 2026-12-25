package com.rupnath.nevia

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.roundToInt

// इमेज बनाना और बदलना। सारे function background thread से ही बुलाएँ।
object NeviaImage {
    private const val SERVER = "https://nevia-server.kkrr04681.workers.dev/image"
    private const val SIDE = 504 // server को 512 से छोटी फ़ोटो चाहिए

    // data = भेजने वाली फ़ोटो, ratio = असली फ़ोटो की चौड़ाई / ऊँचाई
    class Photo(val data: String, val ratio: Float, val preview: Bitmap)

    // गैलरी की फ़ोटो को छोटा करके, चौकोर सफ़ेद पन्ने के बीच में रखते हैं
    fun load(context: Context, uri: Uri): Photo {
        val source = decode(context, uri)
        val scale = SIDE.toFloat() / max(source.width, source.height)
        val width = (source.width * scale).roundToInt().coerceAtLeast(1)
        val height = (source.height * scale).roundToInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(source, width, height, true)

        val square = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        Canvas(square).apply {
            drawColor(Color.WHITE)
            drawBitmap(small, (SIDE - width) / 2f, (SIDE - height) / 2f, null)
        }
        val bytes = ByteArrayOutputStream()
        square.compress(Bitmap.CompressFormat.JPEG, 88, bytes)
        val data = Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        return Photo(data, width.toFloat() / height, small)
    }

    private fun decode(context: Context, uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            // ImageDecoder फ़ोटो को अपने आप सीधा कर देता है
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                decoder.setTargetSampleSize(max(1, longest / 1024))
            }
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                inSampleSize = 4
            })
        }
        return bitmap ?: throw IllegalStateException("फ़ोटो खुल नहीं पाई")
    }

    // photo न हो तो नई इमेज, हो तो उसी को बदलते हैं
    fun make(prompt: String, photo: Photo?): Bitmap {
        val body = JSONObject().put("prompt", prompt)
        if (photo != null) body.put("image", photo.data)

        val connection = URL(SERVER).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 90000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray()) }

            val code = connection.responseCode
            if (code != 200) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw IllegalStateException(problem(code, detail.orEmpty()))
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val bytes = Base64.decode(JSONObject(text).getString("image"), Base64.DEFAULT)
            val result = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalStateException("इमेज खुल नहीं पाई")
            return if (photo == null) result else crop(result, photo.ratio)
        } catch (e: IOException) {
            throw IllegalStateException("Internet check कीजिए, फिर कोशिश करें")
        } finally {
            connection.disconnect()
        }
    }

    // चौकोर नतीजे से सफ़ेद किनारे काटकर असली आकार
    private fun crop(image: Bitmap, ratio: Float): Bitmap {
        val width = if (ratio >= 1f) image.width else (image.width * ratio).roundToInt()
        val height = if (ratio >= 1f) (image.height / ratio).roundToInt() else image.height
        return Bitmap.createBitmap(
            image, (image.width - width) / 2, (image.height - height) / 2,
            width.coerceAtLeast(1), height.coerceAtLeast(1)
        )
    }

    private fun problem(code: Int, detail: String): String {
        val message = try {
            JSONObject(detail).getJSONObject("error").getString("message")
        } catch (e: JSONException) {
            ""
        }
        if (message.startsWith("PerDay: ")) return message.removePrefix("PerDay: ")
        return "इमेज नहीं बन पाई ($code)"
    }

    // गैलरी के Pictures/NEVIA में save (Android 10 और ऊपर)
    fun save(context: Context, image: Bitmap): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "nevia_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NEVIA")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        return try {
            resolver.openOutputStream(uri)?.use {
                image.compress(Bitmap.CompressFormat.JPEG, 95, it)
            } ?: false
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            false
        }
    }
}
