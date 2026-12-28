package com.rupnath.nevia

import android.content.Context
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.sqrt

// आवाज़ पहचान: 5 नमूनों से profile बनाना और नई आवाज़ मिलाना
object NeviaSpeaker {

    private var extractor: SpeakerEmbeddingExtractor? = null

    private fun profile(context: Context) = File(context.filesDir, "myvoice.profile")

    fun hasProfile(context: Context): Boolean = profile(context).length() > 0

    // पाँचों नमूने ठीक हों तभी profile सेव होती है
    @Synchronized
    fun save(context: Context): Boolean = runCatching {
        val prints = (1..5).map {
            val file = File(context.filesDir, "myvoice_$it.pcm")
            voicePrint(context, file.readBytes()) ?: return false
        }
        val sum = FloatArray(prints[0].size)
        prints.forEach { p -> for (i in sum.indices) sum[i] += p[i] }
        val mine = unit(sum)
        val bytes = ByteBuffer.allocate(mine.size * 4)
        mine.forEach { bytes.putFloat(it) }
        val temp = File(context.filesDir, "myvoice.tmp")
        temp.writeBytes(bytes.array())
        temp.renameTo(profile(context))
    }.getOrDefault(false)

    // -1 से 1 तक मिलान; null = जाँच नहीं हो पाई
    fun score(context: Context, test: File): Float? =
        runCatching { scorePcm(context, test.readBytes()) }.getOrNull()

    // सीधे mic की आवाज़ का मिलान (16000 Hz, 16-bit)
    @Synchronized
    fun scorePcm(context: Context, pcm: ByteArray): Float? = runCatching {
        val bytes = ByteBuffer.wrap(profile(context).readBytes())
        val mine = FloatArray(bytes.remaining() / 4) { bytes.float }
        val now = voicePrint(context, pcm) ?: return null
        var dot = 0f
        for (i in mine.indices) dot += mine[i] * now[i]
        dot
    }.getOrNull()

    private fun voicePrint(context: Context, pcm: ByteArray): FloatArray? {
        val samples = speech(pcm)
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
