package com.rupnath.nevia

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File

// सोते समय फ़ोन पर ही जगाने वाला शब्द सुनती है, internet पर कुछ नहीं जाता
class NeviaHotword(
    context: Context,
    private val onWake: () -> Unit,
    private val onError: (String) -> Unit
) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var running = false
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread { listen() }.also { it.start() }
    }

    // mic छूटने तक रुकती है, ताकि Live उसे तुरंत ले सके
    fun stop() {
        running = false
        thread?.join(1000)
        thread = null
    }

    @SuppressLint("MissingPermission")
    private fun listen() {
        var mic: AudioRecord? = null
        var spotter: KeywordSpotter? = null
        try {
            val dir = copyModel()
            val keywords = File(dir, "keywords.txt")
            // एक ही नाम की कई spelling, ताकि बोलने का अंदाज़ अलग हो तो भी पकड़े
            val phrases = if (word(app).equals(DEFAULT_WORD, ignoreCase = true)) {
                // HELLO WORLD सिर्फ़ जाँच के लिए है, बाद में हटेगा
                listOf("Hey Nevia", "Hey Nevya", "Hey Naviya", "Hey Nivia", "Hay Neveeya", "Hello World")
            } else listOf(word(app))
            keywords.writeText(phrases.joinToString("") { tokens(dir, it) + "\n" })
            val path = dir.absolutePath
            val kws = KeywordSpotter(
                config = KeywordSpotterConfig(
                    featConfig = FeatureConfig(sampleRate = RATE, featureDim = 80),
                    modelConfig = OnlineModelConfig(
                        transducer = OnlineTransducerModelConfig(
                            encoder = "$path/encoder.onnx",
                            decoder = "$path/decoder.onnx",
                            joiner = "$path/joiner.onnx"
                        ),
                        tokens = "$path/tokens.txt",
                        numThreads = 1,
                        modelType = "zipformer2"
                    ),
                    keywordsFile = keywords.absolutePath,
                    keywordsScore = 3.0f,
                    keywordsThreshold = threshold(app)
                )
            )
            spotter = kws
            val stream = kws.createStream()
            val size = maxOf(
                AudioRecord.getMinBufferSize(
                    RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                ),
                RATE
            )
            val record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size
            )
            mic = record
            record.startRecording()
            val buffer = ShortArray(RATE / 10)
            while (running) {
                val count = record.read(buffer, 0, buffer.size)
                if (count < 0) error("Mic पढ़ा नहीं गया")
                if (count == 0) continue
                stream.acceptWaveform(FloatArray(count) { buffer[it] / 32768f }, RATE)
                var found = false
                while (!found && kws.isReady(stream)) {
                    kws.decode(stream)
                    found = kws.getResult(stream).keyword.isNotBlank()
                }
                if (found && running) {
                    running = false
                    main.post { onWake() }
                }
            }
            stream.release()
        } catch (e: Exception) {
            running = false
            main.post { onError("Wake word शुरू नहीं हुआ: ${e.message}") }
        } finally {
            runCatching { mic?.stop() }
            mic?.release()
            spotter?.release()
        }
    }

    // assets की model फ़ाइलें फ़ोन के storage में
    private fun copyModel(): File {
        val dir = File(app.filesDir, "kws").apply { mkdirs() }
        for (name in listOf("encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt")) {
            val out = File(dir, name)
            if (out.length() > 0) continue
            val temp = File(dir, "$name.tmp")
            app.assets.open("kws/$name").use { input ->
                temp.outputStream().use { input.copyTo(it) }
            }
            temp.renameTo(out)
        }
        return dir
    }

    // लिखे हुए शब्द को model के टुकड़ों में बदलना (सबसे लंबा टुकड़ा पहले)
    private fun tokens(dir: File, phrase: String): String {
        val known = File(dir, "tokens.txt").readLines().map { it.substringBefore(' ') }.toSet()
        val result = mutableListOf<String>()
        for (part in phrase.uppercase().split(" ").filter { it.isNotEmpty() }) {
            val text = "▁$part"
            var at = 0
            while (at < text.length) {
                var end = text.length
                while (end > at && text.substring(at, end) !in known) end--
                require(end > at) { "यह शब्द नहीं समझ आया" }
                result.add(text.substring(at, end))
                at = end
            }
        }
        return result.joinToString(" ")
    }

    companion object {
        private const val RATE = 16000
        private const val PREFS = "nevia_hotword"
        private const val DEFAULT_WORD = "Hey Nevia"

        private fun prefs(context: Context) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        fun enabled(context: Context) = prefs(context).getBoolean("on", false)

        fun setEnabled(context: Context, on: Boolean) =
            prefs(context).edit().putBoolean("on", on).apply()

        fun word(context: Context): String =
            prefs(context).getString("word", null) ?: DEFAULT_WORD

        // सिर्फ़ English अक्षर; खाली हो तो "Hey Nevia"
        fun setWord(context: Context, word: String) {
            val clean = word.replace(Regex("[^A-Za-z' ]"), "").trim()
            prefs(context).edit().putString("word", clean.ifEmpty { DEFAULT_WORD }).apply()
        }

        // कम value = आसानी से जागेगी
        fun threshold(context: Context) = prefs(context).getFloat("threshold", 0.1f)

        fun setThreshold(context: Context, value: Float) =
            prefs(context).edit().putFloat("threshold", value).apply()
    }
}
