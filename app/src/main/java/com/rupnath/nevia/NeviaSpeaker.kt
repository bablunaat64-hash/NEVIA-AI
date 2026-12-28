package com.rupnath.nevia

import android.content.Context
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import java.io.File
import kotlin.math.sqrt

// आवाज़ पहचान: नई आवाज़ को आपके सेव नमूनों से मिलाना
object NeviaSpeaker {

    private var extractor: SpeakerEmbeddingExtractor? = null

    // -1 से 1 तक मिलान; null = जाँच नहीं हो पाई
    @Synchronized
    fun score(context: Context, test: File): Float? = runCatching {
        val saved = (1..3).map { File(context.filesDir, "myvoice_$it.pcm") }
            .filter { it.exists() }
            .mapNotNull { print(context, it) }
        if (saved.isEmpty()) return null
        val now = print(context, test) ?: return null
        val mine = FloatArray(now.size)
        saved.forEach { p -> for (i in mine.indices) mine[i] += p[i] }
        val a = unit(mine)
        var dot = 0f
        for (i in a.indices) dot += a[i] * now[i]
        dot
    }.getOrNull()

    // एक रिकॉर्डिंग की आवाज़ की पहचान (voice print)
    private fun print(context: Context, file: File): FloatArray? {
        val samples = speech(file.readBytes())
        // कम से कम आधा सेकंड बोली चाहिए
        if (samples.size < 8000) return null
        val ex = extractor ?: SpeakerEmbeddingExtractor(
            assetManager = context.applicationContext.assets,
            config = SpeakerEmbeddingExtractorConfig(
                model = "speaker.onnx", numThreads = 2, debug = false, provider = "cpu"
            )
        ).also { extractor = it }
        val stream = ex.createStream()
        return try {
            stream.acceptWaveform(samples, 16000)
            stream.inputFinished()
            if (ex.isReady(stream)) unit(ex.compute(stream)) else null
        } finally {
            stream.release()
        }
    }

    // खामोशी हटाकर सिर्फ़ बोली वाला हिस्सा
    private fun speech(bytes: ByteArray): FloatArray {
        val all = FloatArray(bytes.size / 2) {
            val s = (bytes[it * 2 + 1].toInt() shl 8) or (bytes[it * 2].toInt() and 0xFF)
            s.toShort() / 32768f
        }
        val out = ArrayList<Float>(all.size)
        var i = 0
        while (i + 320 <= all.size) {
            var sum = 0f
            for (j in i until i + 320) sum += all[j] * all[j]
            if (sqrt(sum / 320) > 0.01f) for (j in i until i + 320) out.add(all[j])
            i += 320
        }
        return out.toFloatArray()
    }

    private fun unit(v: FloatArray): FloatArray {
        var sum = 0f
        v.forEach { sum += it * it }
        val length = sqrt(sum).coerceAtLeast(1e-6f)
        return FloatArray(v.size) { v[it] / length }
    }
}
