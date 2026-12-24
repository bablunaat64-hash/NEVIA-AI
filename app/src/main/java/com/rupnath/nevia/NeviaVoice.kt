package com.rupnath.nevia

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object NeviaVoice {
    private const val URL_TTS =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash-tts:generateContent"
    private const val DEFAULT_RATE = 24000

    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null

    @Volatile
    private var current = 0

    fun speak(
        context: Context,
        apiKey: String,
        text: String,
        onStart: () -> Unit = {},
        onDone: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        stop()
        val id = current
        val cache = context.applicationContext.cacheDir
        val voice = NeviaVoiceChoice.get(context)

        Thread {
            try {
                val audio = download(apiKey, text, voice)
                val file = File(cache, "nevia_voice_$id.wav")
                file.writeBytes(audio)
                main.post {
                    if (id == current) play(file, onStart, onDone, onError) else file.delete()
                }
            } catch (e: IOException) {
                main.post { if (id == current) onError("Internet check कीजिए") }
            } catch (e: Exception) {
                main.post { if (id == current) onError(e.message ?: "आवाज़ नहीं बन पाई") }
            }
        }.start()
    }

    // आवाज़ का demo: एक बार बनता है, फिर phone में save रहता है
    fun demo(
        context: Context,
        apiKey: String,
        text: String,
        voice: String,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        val id = current
        val file = File(context.applicationContext.cacheDir, "demo_$voice.wav")

        Thread {
            try {
                if (!file.exists()) {
                    val temp = File(file.path + ".$id")
                    temp.writeBytes(download(apiKey, text, voice))
                    temp.renameTo(file)
                }
                main.post { if (id == current) play(file, {}, onDone, onError, keep = true) }
            } catch (e: IOException) {
                main.post { if (id == current) onError("Internet check कीजिए") }
            } catch (e: Exception) {
                main.post { if (id == current) onError(e.message ?: "आवाज़ नहीं बन पाई") }
            }
        }.start()
    }

    fun stop() {
        current++
        player?.release()
        player = null
    }

    private fun download(apiKey: String, text: String, voice: String): ByteArray {
        val part = JSONObject().put("text", text)
        val content = JSONObject()
            .put("role", "user")
            .put("parts", JSONArray().put(part))
        val config = JSONObject()
            .put("responseModalities", JSONArray().put("AUDIO"))
            .put(
                "speechConfig",
                JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))
            )
        val body = JSONObject()
            .put("contents", JSONArray().put(content))
            .put("generationConfig", config)

        val connection = URL(URL_TTS).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(body.toString().toByteArray()) }

            val code = connection.responseCode
            if (code != 200) {
                throw IllegalStateException(
                    when (code) {
                        400, 401, 403 -> "Key या request में दिक्कत है ($code)"
                        429 -> "Free limit पूरी हो गई, थोड़ी देर बाद कोशिश करें"
                        else -> "Gemini से जवाब नहीं आया ($code)"
                    }
                )
            }

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val inline = JSONObject(response)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts").getJSONObject(0)
                .getJSONObject("inlineData")
            val raw = Base64.decode(inline.getString("data"), Base64.DEFAULT)
            val mime = inline.optString("mimeType", "")

            // अगर जवाब पहले से WAV है तो वैसे ही, वरना कच्चे PCM पर WAV header लगाओ
            return if (mime.contains("wav")) {
                raw
            } else {
                val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: DEFAULT_RATE
                pcmToWav(raw, rate)
            }
        } finally {
            connection.disconnect()
        }
    }

    // 16-bit mono PCM को WAV फ़ाइल में बदलने के लिए 44 byte का header
    private fun pcmToWav(pcm: ByteArray, sampleRate: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dataLen = pcm.size
        val byteRate = sampleRate * 2

        fun writeInt(v: Int) {
            out.write(v and 0xff)
            out.write((v shr 8) and 0xff)
            out.write((v shr 16) and 0xff)
            out.write((v shr 24) and 0xff)
        }
        fun writeShort(v: Int) {
            out.write(v and 0xff)
            out.write((v shr 8) and 0xff)
        }

        out.write("RIFF".toByteArray())
        writeInt(36 + dataLen)
        out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray())
        writeInt(16)
        writeShort(1)
        writeShort(1)
        writeInt(sampleRate)
        writeInt(byteRate)
        writeShort(2)
        writeShort(16)
        out.write("data".toByteArray())
        writeInt(dataLen)
        out.write(pcm)
        return out.toByteArray()
    }

    private fun play(
        file: File,
        onStart: () -> Unit,
        onDone: () -> Unit,
        onError: (String) -> Unit,
        keep: Boolean = false
    ) {
        try {
            val media = MediaPlayer()
            player = media
            media.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            media.setDataSource(file.absolutePath)
            media.setOnCompletionListener {
                if (!keep) file.delete()
                stop()
                onDone()
            }
            media.prepare()
            media.start()
            onStart()
        } catch (e: Exception) {
            file.delete()
            stop()
            onError("आवाज़ नहीं चल पाई")
        }
    }
}
