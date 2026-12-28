package com.rupnath.nevia

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private const val SAMPLES = 3

private fun sample(context: Context, i: Int) = File(context.filesDir, "myvoice_$i.pcm")

private fun savedCount(context: Context) = (1..SAMPLES).count { sample(context, it).exists() }

// कोड में से सिर्फ़ अक्षर और मात्रा
private fun letters(text: String) = text.lowercase().filter {
    it.isLetter() || it.category == CharCategory.NON_SPACING_MARK ||
        it.category == CharCategory.COMBINING_SPACING_MARK
}

// 4 सेकंड की आवाज़ रिकॉर्ड करके फ़ोन के अंदर सेव करना
@SuppressLint("MissingPermission")
private fun record(context: Context, file: File, onDone: (Boolean) -> Unit) {
    val app = context.applicationContext
    Thread {
        var recorder: AudioRecord? = null
        val ok = runCatching {
            val rate = 16000
            val min = AudioRecord.getMinBufferSize(
                rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            // Live वाला ही mic तरीका, ताकि मिलान सही हो
            val mic = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(min, 4096)
            )
            recorder = mic
            val data = ByteArray(rate * 2 * 4)
            var got = 0
            mic.startRecording()
            while (got < data.size) {
                val n = mic.read(data, got, minOf(2048, data.size - got))
                if (n <= 0) break
                got += n
            }
            // पूरी तरह खामोशी हो तो सेव नहीं करते
            val heard = got == data.size && data.any { it > 8 || it < -8 }
            if (heard) File(app.filesDir, file.name).writeBytes(data)
            heard
        }.getOrDefault(false)
        recorder?.release()
        Handler(Looper.getMainLooper()).post { onDone(ok) }
    }.start()
}

@Composable
fun MyVoiceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var hasCode by remember {
        mutableStateOf(!NeviaKey.load(context, "secret_code").isNullOrBlank())
    }
    var oldCode by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf("") }
    var count by remember { mutableStateOf(savedCount(context)) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        status = if (granted) "अब दोबारा बटन दबाइए" else "Mic की इजाज़त चाहिए"
    }

    fun saveCode() {
        val saved = NeviaKey.load(context, "secret_code").orEmpty()
        when {
            hasCode && letters(oldCode) != letters(saved) -> status = "पुराना कोड गलत है"
            letters(newCode).length < 8 -> status = "कोड में कम से कम 8 अक्षर रखें"
            else -> {
                NeviaKey.save(context, newCode.trim(), "secret_code")
                hasCode = true
                oldCode = ""
                newCode = ""
                status = "नया कोड सेव हो गया ✅"
            }
        }
    }

    fun ready(): Boolean {
        if (busy) return false
        if (!hasMicPermission(context)) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return false
        }
        NeviaOverlayService.finishLive()
        NeviaVoice.stop()
        busy = true
        status = "बोलिए… (4 सेकंड)"
        return true
    }

    fun recordNext() {
        if (!ready()) return
        val next = if (count >= SAMPLES) 1 else count + 1
        record(context, sample(context, next)) { ok ->
            busy = false
            count = savedCount(context)
            status = if (ok) "नमूना $next सेव हो गया ✅" else "आवाज़ नहीं आई, फिर कोशिश करें"
        }
    }

    fun test() {
        if (count < SAMPLES) {
            status = "पहले 3 नमूने रिकॉर्ड करें"
            return
        }
        if (!ready()) return
        val file = File(context.filesDir, "myvoice_test.pcm")
        record(context, file) { ok ->
            if (!ok) {
                busy = false
                status = "आवाज़ नहीं आई, फिर कोशिश करें"
                return@record
            }
            status = "जाँच रही हूँ…"
            val app = context.applicationContext
            Thread {
                val score = NeviaSpeaker.score(app, file)
                file.delete()
                Handler(Looper.getMainLooper()).post {
                    busy = false
                    status = if (score == null) "जाँच नहीं हो पाई, साफ़ और थोड़ा लंबा बोलें"
                    else "आवाज़ का मिलान: ${(score * 100).toInt()}"
                }
            }.start()
        }
    }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("← वापस", color = Plum, fontWeight = FontWeight.Bold,
            modifier = Modifier.glass(24).clickable(onClick = onBack).padding(14.dp))
        Text("मेरी आवाज़", color = Plum, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)

        Text("आवाज़ के नमूने: $count / $SAMPLES", color = Plum, fontWeight = FontWeight.Bold)
        Text("बटन दबाकर साफ़ आवाज़ में बोलें: नेविया, मेरा फ़ोन अनलॉक करो", color = SoftText)
        PinkButton(if (busy) "रुकिए…" else "आवाज़ रिकॉर्ड करें") { recordNext() }
        PinkButton("आवाज़ जाँचें") { test() }

        if (status.isNotEmpty()) {
            Text(status, color = DeepPurple, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        Text("सीक्रेट कोड (जैसे बोलते हैं, वैसे हिंदी में लिखें)", color = SoftText)
        if (hasCode) CodeField("पुराना कोड", oldCode) { oldCode = it }
        CodeField("नया कोड", newCode) { newCode = it }
        PinkButton("कोड सेव करें") { saveCode() }
    }
}

@Composable
private fun CodeField(label: String, value: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().glass(20).padding(14.dp)) {
        Text(label, color = SoftText, fontSize = 12.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = Plum, fontSize = 18.sp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PinkButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(DeepPink)
            .clickable(onClick = onClick).padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
