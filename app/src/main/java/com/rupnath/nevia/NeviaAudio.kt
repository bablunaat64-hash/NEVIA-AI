package com.rupnath.nevia

import android.annotation.SuppressLint
import android.content.Context
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.sqrt

// Live के mute buttons की हालत
object NeviaMute {
    var mic by mutableStateOf(false)
    var speaker by mutableStateOf(false)

    fun reset() {
        mic = false
        speaker = false
    }
}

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

class NeviaAudio(context: Context) {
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

    // listen = false: सिर्फ़ आवाज़ सुनाई देगी, mic बिल्कुल नहीं खुलेगा
    @SuppressLint("MissingPermission")
    fun start(
        onMic: (ByteArray) -> Unit,
        onSpeaking: (Boolean) -> Unit,
        listen: Boolean = true
    ): Boolean {
        stop()
        var mic: AudioRecord? = null
        if (listen) {
            val minIn = AudioRecord.getMinBufferSize(
                16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            if (minIn <= 0) return false
            val opened = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minIn, 6400)
            )
            if (opened.state != AudioRecord.STATE_INITIALIZED) {
                opened.release()
                return false
            }
            mic = opened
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
        mic?.let {
            if (AcousticEchoCanceler.isAvailable()) {
                echo = AcousticEchoCanceler.create(it.audioSessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                noise = NoiseSuppressor.create(it.audioSessionId)?.apply { enabled = true }
            }
        }
        useSpeaker()
        running = true
        mic?.startRecording()
        out.play()

        micThread = mic?.let { input ->
            thread {
                val buffer = ByteArray(1280)
                while (running) {
                    val count = input.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        if (NeviaMute.mic) {
                            // mute पर आपकी आवाज़ की जगह खामोशी जाती है
                            NeviaLevels.mic = 0f
                            onMic(ByteArray(count))
                        } else {
                            NeviaLevels.mic = NeviaLevels.rms(buffer, count)
                            onMic(buffer.copyOf(count))
                        }
                    } else if (count < 0) break
                }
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
                    // speaker mute पर आवाज़ शून्य, बाकी सब चलता रहता है
                    out.setVolume(if (NeviaMute.speaker) 0f else 1f)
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
        // Live रुकते ही mute अपने आप हट जाता है
        NeviaMute.reset()
        if (track == null) return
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
        micThread = null
        recorder = null
        track = null
        if (Build.VERSION.SDK_INT >= 31) manager.clearCommunicationDevice()
        else manager.isSpeakerphoneOn = false
        manager.mode = AudioManager.MODE_NORMAL
    }
}
