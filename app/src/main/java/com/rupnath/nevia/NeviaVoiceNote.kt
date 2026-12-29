package com.rupnath.nevia

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.*
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.sqrt

/** आपकी आवाज़ record करके WhatsApp में भेजने के लिए खोलता है */
object NeviaVoiceNote {
    private const val RATE = 16000
    private const val SECOND = RATE * 2

    /** ask भरा हो तो पहले user से पूछना है */
    class Person(val jid: String? = null, val ask: String = "", val same: Boolean = false)

    private val main = Handler(Looper.getMainLooper())
    private val pcm = ByteArrayOutputStream()
    private var app: Context? = null
    private var done: ((String) -> Unit)? = null
    private var heard = false
    private var quiet = 0
    private var receiver = ""
    private var person = Person()

    @Volatile
    var recording = false
        private set

    fun find(context: Context, name: String): Person {
        if (name.isBlank()) return Person(ask = "User से पूछिए कि किसे भेजना है")
        val found = mutableListOf<Pair<String, String>>()
        try {
            context.contentResolver.query(
                Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
                "${Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$name%"), null
            )?.use {
                while (it.moveToNext()) {
                    found.add((it.getString(0) ?: "") to number(it.getString(1) ?: ""))
                }
            }
        } catch (e: SecurityException) {
            return Person()
        }
        val words = name.lowercase().split(" ")
        var list = found.filter { it.first.equals(name, true) }
        if (list.isEmpty()) {
            list = found.filter { it.first.lowercase().split(" ").containsAll(words) }
        }
        val people = list.distinctBy { it.second.takeLast(10) }
        val names = people.map { it.first }.distinctBy { it.lowercase() }
        return when {
            people.size == 1 -> Person(jid = people[0].second + "@s.whatsapp.net")
            names.size > 1 -> Person(
                ask = "कई contact मिले: ${names.take(5).joinToString()}। " +
                    "User से पूछिए किसे भेजना है"
            )
            else -> Person(same = people.size > 1)
        }
    }

    private fun number(raw: String): String {
        val digits = raw.filter { it.isDigit() }.trimStart('0')
        return if (digits.length == 10) "91$digits" else digits
    }

    @Synchronized
    fun start(context: Context, name: String, who: Person, onDone: (String) -> Unit) {
        pcm.reset()
        heard = false
        quiet = 0
        receiver = name
        person = who
        app = context.applicationContext
        done = onDone
        recording = true
    }

    @Synchronized
    fun cancel() {
        recording = false
        done = null
        pcm.reset()
    }

    /** NeviaLive से mic के टुकड़े यहाँ आते हैं */
    @Synchronized
    fun feed(chunk: ByteArray) {
        if (!recording) return
        pcm.write(chunk)
        var sum = 0.0
        var i = 0
        while (i + 1 < chunk.size) {
            val s = ((chunk[i + 1].toInt() shl 8) or (chunk[i].toInt() and 0xff)).toDouble()
            sum += s * s
            i += 2
        }
        if (sqrt(sum / maxOf(1, chunk.size / 2)) > 700) {
            heard = true
            quiet = 0
        } else {
            quiet += chunk.size
        }
        when {
            heard && (quiet > SECOND * 5 / 2 || pcm.size() > SECOND * 60) -> finish()
            !heard && pcm.size() > SECOND * 8 -> {
                val callback = done
                cancel()
                main.post { callback?.invoke("आवाज़ नहीं सुनी, voice note नहीं बना") }
            }
        }
    }

    private fun finish() {
        val context = app ?: return
        val callback = done
        val sound = pcm.toByteArray()
        val who = person
        val name = receiver
        cancel()
        Thread {
            val result = try {
                share(context, sound, who.jid)
                val next = when {
                    who.jid != null -> "$name की chat या preview खुलनी चाहिए। " +
                        "नाम देखकर सिर्फ़ send button एक बार दबाओ। " +
                        "अगर list खुले तो $name चुनकर send दबाओ"
                    who.same -> "इस नाम के कई नंबर हैं। कुछ मत चुनो, " +
                        "user से list में खुद चुनने को कहो"
                    else -> "Send to list में $name चुनो, फिर send एक बार दबाओ"
                }
                "Recording तैयार है, अभी भेजी नहीं गई। WhatsApp दोबारा मत खोलो, " +
                    "mic button मत दबाओ। $next"
            } catch (e: Exception) {
                "Voice note नहीं बन पाया या WhatsApp नहीं खुला"
            }
            main.post { callback?.invoke(result) }
        }.start()
    }

    private fun share(context: Context, sound: ByteArray, jid: String?) {
        val file = File(context.cacheDir, "voice_note.m4a")
        encode(sound, file)
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "NEVIA_${System.currentTimeMillis()}.m4a")
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/NEVIA")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)!!
        resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
        file.delete()
        val send = Intent(Intent.ACTION_SEND)
            .setType("audio/mp4")
            .setPackage("com.whatsapp")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (jid != null) send.putExtra("jid", jid)
        context.startActivity(send)
    }

    // कच्ची आवाज़ को m4a फ़ाइल बनाना
    private fun encode(sound: ByteArray, file: File) {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, RATE, 1)
        format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        format.setInteger(MediaFormat.KEY_BIT_RATE, 32000)
        format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        codec.start()
        val info = MediaCodec.BufferInfo()
        var position = 0
        var inputDone = false
        var track = -1
        while (true) {
            if (!inputDone) {
                val input = codec.dequeueInputBuffer(10000)
                if (input >= 0) {
                    val buffer = codec.getInputBuffer(input)!!
                    buffer.clear()
                    val size = minOf(buffer.remaining(), sound.size - position)
                    buffer.put(sound, position, size)
                    val time = position / 2 * 1_000_000L / RATE
                    inputDone = size == 0
                    val flag = if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                    codec.queueInputBuffer(input, 0, size, time, flag)
                    position += size
                }
            }
            val output = codec.dequeueOutputBuffer(info, 10000)
            if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = muxer.addTrack(codec.outputFormat)
                muxer.start()
            } else if (output >= 0) {
                val config = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (info.size > 0 && !config) {
                    muxer.writeSampleData(track, codec.getOutputBuffer(output)!!, info)
                }
                codec.releaseOutputBuffer(output, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
        codec.stop()
        codec.release()
        muxer.stop()
        muxer.release()
    }
}
