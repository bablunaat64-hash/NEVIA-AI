package com.rupnath.nevia

import android.annotation.SuppressLint
import android.content.Context
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import java.io.ByteArrayOutputStream
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.sqrt

// Mic और आवाज़ की तेज़ी (0 से 1), orb इसी से धड़कता है
object NeviaLevels {
    @Volatile var mic = 0f
    @Volatile var speak = 0f

    // 16-bit PCM का RMS level
    fun rms(buf: ByteArray, len: Int): Float {
        var sum = 0.0
        var n = 0
        var i = 0
        while (i + 1 < len) {
            val s = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF)).toShort().toInt()
            sum += s.toDouble() * s
            n++
            i += 2
        }
        if (n == 0) return 0f
        val r = sqrt(sum / n) / 6000.0
        return r.coerceIn(0.0, 1.0).toFloat()
    }

    fun reset() {
        mic = 0f
        speak = 0f
    }

    // फ़ोन का काम चलने पर orb कुछ देर Executing दिखाता है
    @Volatile var executingUntil = 0L

    fun markExecuting() {
        executingUntil = System.currentTimeMillis() + 1500L
    }

    fun isExecuting(): Boolean = System.currentTimeMillis() < executingUntil
}

// "सिर्फ़ मेरी आवाज़": आवाज़ मिले तभी Live तक जाती है, वरना खामोशी
private class VoiceGate(private val context: Context) {
    private val prefs = context.getSharedPreferences("nevia_voiceid", Context.MODE_PRIVATE)
    private val before = ArrayDeque<ByteArray>()
    private val held = ByteArrayOutputStream()
    private var talking = false
    private var open = false
    private var voiced = 0
    private var quiet = 0

    fun feed(chunk: ByteArray, send: (ByteArray) -> Unit) {
        if (!prefs.getBoolean("only_me", false) || !NeviaSpeaker.hasProfile(context)) {
            reset()
            send(chunk)
            return
        }
        val loud = NeviaLevels.rms(chunk, chunk.size) > 0.05f
        if (!talking) {
            if (!loud) {
                // बोलने से ठीक पहले का थोड़ा हिस्सा संभाल कर रखो
                before.addLast(chunk)
                if (before.size > 8) before.removeFirst()
                send(ByteArray(chunk.size))
                return
            }
            talking = true
            before.forEach { held.write(it) }
            before.clear()
        }
        if (loud) {
            voiced++
            quiet = 0
        } else {
            quiet++
        }
        held.write(chunk)
        val ended = quiet >= 20

        if (open) {
            send(chunk)
            // लगातार आवाज़ में हर 3 सेकंड पर दोबारा जाँच
            if (held.size() >= 96000) {
                open = matches()
                held.reset()
                voiced = 0
            }
        } else {
            val check = (loud && (voiced == 30 || voiced == 55)) ||
                (ended && voiced >= 13)
            if (check && matches()) {
                open = true
                send(held.toByteArray())
                held.reset()
            } else {
                send(ByteArray(chunk.size))
                // लंबी अनजान आवाज़ (जैसे TV) छोड़कर नए सिरे से सुनो
                if (held.size() >= 128000) reset()
            }
        }
        if (ended) reset()
    }

    private fun matches(): Boolean {
        val score = NeviaSpeaker.scorePcm(context, held.toByteArray()) ?: return false
        return score >= 0.45f
    }

    private fun reset() {
        before.clear()
        held.reset()
        talking = false
        open = false
        voiced = 0
        quiet = 0
    }
}

class NeviaAudio(context: Context) {
    private val app = context.applicationContext
    private val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val queue = LinkedBlockingQueue<ByteArray>()

    @Volatile
    private var running = false
    private var recorder: AudioRecord? = null
    private var track: AudioTrack? = null
    private var echo: AcousticEchoCanceler? = null
    private var noise: NoiseSuppressor? = null
    private var micThread: Thread? = null
    private var speakerThread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start(onMic: (ByteArray) -> Unit, onSpeaking: (Boolean) -> Unit): Boolean {
        stop()
        val minIn = AudioRecord.getMinBufferSize(
            16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minIn <= 0) return false
        val mic = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            // जाँच के समय आवाज़ न कटे, इसलिए बड़ा buffer
            maxOf(minIn, 64000)
        )
        if (mic.state != AudioRecord.STATE_INITIALIZED) {
            mic.release()
            return false
        }
        val minOut = AudioTrack.getMinBufferSize(
            24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val out = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(24000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minOut, 9600))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        recorder = mic
        track = out
        if (AcousticEchoCanceler.isAvailable()) {
            echo = AcousticEchoCanceler.create(mic.audioSessionId)?.apply { enabled = true }
        }
        if (NoiseSuppressor.isAvailable()) {
            noise = NoiseSuppressor.create(mic.audioSessionId)?.apply { enabled = true }
        }
        useSpeaker()
        running = true
        mic.startRecording()
        out.play()

        micThread = thread {
            val buffer = ByteArray(1280)
            val gate = VoiceGate(app)
            while (running) {
                val count = mic.read(buffer, 0, buffer.size)
                if (count > 0) {
                    NeviaLevels.mic = NeviaLevels.rms(buffer, count)
                    gate.feed(buffer.copyOf(count), onMic)
                } else if (count < 0) break
            }
        }
        speakerThread = thread {
            var speaking = false
            while (running) {
                val chunk = queue.poll(300, TimeUnit.MILLISECONDS)
                if (chunk != null) {
                    if (!speaking) {
                        speaking = true
                        onSpeaking(true)
                    }
                    NeviaLevels.speak = NeviaLevels.rms(chunk, chunk.size)
                    out.write(chunk, 0, chunk.size)
                } else if (speaking) {
                    speaking = false
                    NeviaLevels.speak = 0f
                    if (running) onSpeaking(false)
                }
            }
        }
        return true
    }

    fun play(chunk: ByteArray) {
        if (running) queue.offer(chunk)
    }

    // Barge-in: बची हुई आवाज़ तुरंत हटाओ
    fun flush() {
        queue.clear()
        NeviaLevels.speak = 0f
        track?.let {
            it.pause()
            it.flush()
            it.play()
        }
    }

    private fun useSpeaker() {
        manager.mode = AudioManager.MODE_IN_COMMUNICATION
        val headsets = listOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
        )
        if (manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in headsets }) return
        if (Build.VERSION.SDK_INT >= 31) {
            manager.availableCommunicationDevices
                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                ?.let { manager.setCommunicationDevice(it) }
        } else {
            manager.isSpeakerphoneOn = true
        }
    }

    fun stop() {
        NeviaLevels.reset()
        if (recorder == null) return
        running = false
        queue.clear()
        recorder?.stop()
        track?.pause()
        track?.flush()
        micThread?.join(500)
        speakerThread?.join(500)
        echo?.release()
        noise?.release()
        recorder?.release()
        track?.release()
        echo = null
        noise = null
        recorder = null
        track = null
        if (Build.VERSION.SDK_INT >= 31) manager.clearCommunicationDevice()
        else manager.isSpeakerphoneOn = false
        manager.mode = AudioManager.MODE_NORMAL
    }
}
