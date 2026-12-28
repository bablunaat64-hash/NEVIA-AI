package com.rupnath.nevia

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.Normalizer

// 5 वाक्य और बोले गए शब्दों का मिलान
object NeviaEnroll {

    val sentences = listOf(
        "नमस्ते नेविया, मैं तुम्हारा इस्तेमाल करने के लिए तैयार हूँ।",
        "आज मुझे कुछ जरूरी काम करने हैं, तुम मेरी मदद करना।",
        "नेविया, मेरे फोन में कई एप्लिकेशन और जरूरी जानकारी मौजूद है।",
        "वाह नेविया! तुम बहुत अच्छा काम कर रही हो, मुझे यह पसंद आया।",
        "मुझे अपने रोजमर्रा के काम जल्दी और आसानी से पूरे करने हैं।"
    )

    fun words(sentence: String): List<String> = sentence.trim().split(Regex("\\s+"))

    // बिंदी, नुक्ता और चिह्न का फ़र्क नहीं गिनते
    private fun clean(word: String): String =
        Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)
            .replace("\u093C", "")
            .replace('\u0901', '\u0902')
            .filter {
                it.isLetter() || it.category == CharCategory.NON_SPACING_MARK ||
                    it.category == CharCategory.COMBINING_SPACING_MARK
            }

    private fun same(a: String, b: String): Boolean {
        val allowed = when {
            a.length >= 6 -> 2
            a.length >= 4 -> 1
            else -> 0
        }
        var last = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val now = IntArray(b.length + 1)
            now[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                now[j] = minOf(now[j - 1] + 1, last[j] + 1, last[j - 1] + cost)
            }
            last = now
        }
        return last[b.length] <= allowed
    }

    // क्रम में जो शब्द सच में सुने गए, वही true
    fun match(sentence: String, heard: String): List<Boolean> {
        val want = words(sentence).map { clean(it) }
        val got = words(heard).map { clean(it) }.filter { it.isNotEmpty() }
        val table = Array(want.size + 1) { IntArray(got.size + 1) }
        for (i in want.indices.reversed()) {
            for (j in got.indices.reversed()) {
                table[i][j] = if (same(want[i], got[j])) table[i + 1][j + 1] + 1
                else maxOf(table[i + 1][j], table[i][j + 1])
            }
        }
        val found = MutableList(want.size) { false }
        var i = 0
        var j = 0
        while (i < want.size && j < got.size) {
            when {
                same(want[i], got[j]) -> {
                    found[i] = true
                    i++
                    j++
                }
                table[i + 1][j] >= table[i][j + 1] -> i++
                else -> j++
            }
        }
        return found
    }
}

// एक वाक्य रिकॉर्ड करना; सही हो तभी नमूना सेव होता है
class EnrollRecorder(
    context: Context,
    private val apiKey: String,
    private val index: Int,
    private val onLevel: (Float, Int) -> Unit,
    private val onWords: (List<Boolean>) -> Unit,
    private val onDone: (Boolean, String) -> Unit
) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val sentence = NeviaEnroll.sentences[index]

    @Volatile private var cancelled = false
    @Volatile private var complete = false
    @Volatile private var offline = false
    @Volatile private var problem: String? = null

    fun cancel() {
        cancelled = true
    }

    private fun post(action: () -> Unit) {
        main.post { if (!cancelled) action() }
    }

    fun start() {
        Thread { run() }.start()
    }

    @SuppressLint("MissingPermission")
    private fun run() {
        val audio = ByteArrayOutputStream()
        var voiced = 0
        var mic: AudioRecord? = null
        var request: Thread? = null
        try {
            val rate = 16000
            val min = AudioRecord.getMinBufferSize(
                rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(min, 6400)
            )
            mic = recorder
            recorder.startRecording()
            val buffer = ByteArray(3200)
            val started = SystemClock.elapsedRealtime()
            var lastVoice = started
            var lastSent = started
            var fresh = false
            while (!cancelled && !complete) {
                val n = recorder.read(buffer, 0, buffer.size)
                if (n <= 0) break
                audio.write(buffer, 0, n)
                val level = NeviaLevels.rms(buffer, n)
                val now = SystemClock.elapsedRealtime()
                if (level > 0.07f) {
                    voiced += n
                    lastVoice = now
                    fresh = true
                }
                val seconds = ((now - started) / 1000).toInt()
                post { onLevel(level, seconds) }
                // बोलते समय बीच-बीच में शब्द पहचानो
                if (!offline && fresh && now - lastSent > 2500 && request?.isAlive != true) {
                    fresh = false
                    lastSent = now
                    val copy = audio.toByteArray()
                    request = Thread { listen(copy) }.also { it.start() }
                }
                if (now - started > 15000) break
                if (voiced > 0 && now - lastVoice > 2500) break
                if (voiced == 0 && now - started > 7000) break
            }
        } catch (e: Exception) {
            problem = "Mic शुरू नहीं हो पाया"
        }
        runCatching { mic?.stop() }
        mic?.release()
        if (cancelled) return

        // 32000 byte = 1 सेकंड; कम से कम ढाई सेकंड साफ़ बोली चाहिए
        if (voiced < 32000) {
            post { onDone(false, problem ?: "आवाज़ साफ़ नहीं आई, फिर बोलिए") }
            return
        }
        request?.join()
        val data = audio.toByteArray()
        if (!complete) listen(data)
        // server न मिले तो लंबाई देखकर नमूना मान लो
        val passed = (complete || offline) && voiced >= 80000
        val saved = passed && runCatching {
            File(app.filesDir, "myvoice_${index + 1}.pcm").writeBytes(data)
        }.isSuccess
        post {
            onDone(
                saved,
                when {
                    saved -> "बहुत अच्छा!"
                    passed -> "नमूना सेव नहीं हो पाया"
                    complete || offline -> "थोड़ा धीरे और पूरा वाक्य बोलिए"
                    else -> problem ?: "वाक्य पूरा नहीं हुआ, फिर बोलिए"
                }
            )
        }
    }

    // आवाज़ को Gemini से लिखवाना (उसे वाक्य नहीं बताते, ताकि अंदाज़ा न लगाए)
    private fun listen(pcm: ByteArray) {
        try {
            val prompt = "Transcribe only the words actually spoken in this audio, in " +
                "Devanagari script. Do not complete or correct sentences. " +
                "If there is no speech, reply with nothing."
            val sound = JSONObject()
                .put("mimeType", "audio/wav")
                .put("data", Base64.encodeToString(wav(pcm), Base64.NO_WRAP))
            val parts = JSONArray()
                .put(JSONObject().put("text", prompt))
                .put(JSONObject().put("inlineData", sound))
            val body = JSONObject().put(
                "contents",
                JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            )
            val link = URL(
                "https://generativelanguage.googleapis.com/v1beta/models/" +
                    "gemini-3.8-flash:generateContent"
            ).openConnection() as HttpURLConnection
            try {
                link.requestMethod = "POST"
                link.connectTimeout = 10000
                link.readTimeout = 20000
                link.doOutput = true
                link.setRequestProperty("Content-Type", "application/json")
                link.setRequestProperty("x-goog-api-key", apiKey)
                link.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = link.responseCode
                if (code != 200) {
                    offline = true
                    problem = if (code == 429) "Free limit पूरी हो गई, थोड़ी देर बाद करें"
                    else "शब्द पहचान नहीं हो पाई ($code)"
                    return
                }
                val answer = JSONObject(link.inputStream.bufferedReader().use { it.readText() })
                val list = answer.optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")
                val heard = StringBuilder()
                if (list != null) {
                    for (i in 0 until list.length()) {
                        heard.append(list.getJSONObject(i).optString("text"))
                    }
                }
                val found = NeviaEnroll.match(sentence, heard.toString())
                // पहचान में एक शब्द की चूक चलेगी
                complete = found.count { !it } <= 1
                offline = false
                problem = null
                post { onWords(found) }
            } finally {
                link.disconnect()
            }
        } catch (e: Exception) {
            offline = true
            problem = "Internet check कीजिए"
        }
    }

    private fun wav(pcm: ByteArray): ByteArray {
        val head = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        head.put("RIFF".toByteArray()).putInt(36 + pcm.size)
        head.put("WAVEfmt ".toByteArray()).putInt(16)
        head.putShort(1).putShort(1).putInt(16000).putInt(32000)
        head.putShort(2).putShort(16)
        head.put("data".toByteArray()).putInt(pcm.size)
        return head.array() + pcm
    }
}
