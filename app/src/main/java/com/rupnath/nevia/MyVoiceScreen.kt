package com.rupnath.nevia

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

private enum class Stage { Idle, Speaking, Listening, Retry, AllDone, Review, Saving, Saved }

private val Green = Color(0xFF12833B)
private val Night = Color(0xFF15064A)

// कोड में से सिर्फ़ अक्षर और मात्रा
private fun letters(text: String) = text.lowercase().filter {
    it.isLetter() || it.category == CharCategory.NON_SPACING_MARK ||
        it.category == CharCategory.COMBINING_SPACING_MARK
}

// जाँच के लिए 4 सेकंड की रिकॉर्डिंग
@SuppressLint("MissingPermission")
private fun record(context: Context, file: File, onDone: (Boolean) -> Unit) {
    Thread {
        var recorder: AudioRecord? = null
        val ok = runCatching {
            val mic = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, 8192
            )
            recorder = mic
            val data = ByteArray(16000 * 2 * 4)
            var got = 0
            mic.startRecording()
            while (got < data.size) {
                val n = mic.read(data, got, minOf(2048, data.size - got))
                if (n <= 0) break
                got += n
            }
            if (got == data.size) file.writeBytes(data)
            got == data.size
        }.getOrDefault(false)
        recorder?.release()
        Handler(Looper.getMainLooper()).post { onDone(ok) }
    }.start()
}

@Composable
fun MyVoiceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nevia_voiceid", Context.MODE_PRIVATE) }
    val saved = remember { NeviaSpeaker.hasProfile(context) }

    var stage by remember { mutableStateOf(if (saved) Stage.Saved else Stage.Idle) }
    var hasProfile by remember { mutableStateOf(saved) }
    var onlyMe by remember { mutableStateOf(prefs.getBoolean("only_me", false)) }
    var step by remember { mutableStateOf(0) }
    var found by remember { mutableStateOf(listOf<Boolean>()) }
    var level by remember { mutableStateOf(0f) }
    var seconds by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<EnrollRecorder?>(null) }

    var hasCode by remember {
        mutableStateOf(!NeviaKey.load(context, "secret_code").isNullOrBlank())
    }
    var oldCode by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf("") }
    var codeStatus by remember { mutableStateOf("") }

    val busy = stage == Stage.Speaking || stage == Stage.Listening

    fun stopAll() {
        recorder?.cancel()
        recorder = null
        NeviaVoice.stop()
        level = 0f
        if (stage == Stage.Speaking || stage == Stage.Listening) stage = Stage.Idle
    }

    BackHandler {
        stopAll()
        onBack()
    }

    DisposableEffect(Unit) {
        val owner = context as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stopAll()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            stopAll()
        }
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        status = if (granted) "अब दोबारा बटन दबाइए" else "Mic की इजाज़त चाहिए"
    }

    // NEVIA वाक्य सुनाती है, फिर रिकॉर्ड करती है
    fun ask(index: Int, intro: String) {
        val key = NeviaKey.load(context)
        if (key == null) {
            status = "पहले Settings में API Key डालें"
            return
        }
        if (!hasMicPermission(context)) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        NeviaOverlayService.finishLive()
        stopAll()
        step = index
        found = emptyList()
        seconds = 0
        status = "NEVIA बोल रही है…"
        stage = Stage.Speaking

        fun listen() {
            status = "अब आप बोलिए…"
            stage = Stage.Listening
            recorder = EnrollRecorder(
                context, key, index,
                onLevel = { l, s -> level = l; seconds = s },
                onWords = { found = it },
                onDone = { ok, message ->
                    recorder = null
                    level = 0f
                    status = message
                    when {
                        !ok -> stage = Stage.Retry
                        index < 4 -> ask(index + 1, "बहुत अच्छा! अब अगला वाक्य बोलिए। ")
                        else -> {
                            step = 5
                            stage = Stage.AllDone
                            status = "पाँचों वाक्य पूरे हो गए ✅"
                        }
                    }
                }
            ).also { it.start() }
        }

        NeviaVoice.speak(
            context, key, intro + NeviaEnroll.sentences[index],
            onDone = { listen() },
            onError = { listen() }
        )
    }

    fun saveVoice() {
        stage = Stage.Saving
        status = "आवाज़ सेव हो रही है…"
        val app = context.applicationContext
        Thread {
            val ok = NeviaSpeaker.save(app)
            Handler(Looper.getMainLooper()).post {
                if (ok) {
                    hasProfile = true
                    stage = Stage.Saved
                    status = ""
                } else {
                    stage = Stage.Review
                    status = "आवाज़ सेव नहीं हो पाई, दोबारा कोशिश करें"
                }
            }
        }.start()
    }

    fun test() {
        if (testing) return
        if (!hasMicPermission(context)) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        NeviaOverlayService.finishLive()
        NeviaVoice.stop()
        testing = true
        status = "बोलिए… (4 सेकंड)"
        val app = context.applicationContext
        val file = File(app.filesDir, "myvoice_test.pcm")
        record(app, file) { ok ->
            status = "जाँच रही हूँ…"
            Thread {
                val score = if (ok) NeviaSpeaker.score(app, file) else null
                file.delete()
                Handler(Looper.getMainLooper()).post {
                    testing = false
                    status = if (score == null) "जाँच नहीं हो पाई, साफ़ बोलें"
                    else "आवाज़ का मिलान: ${(score * 100).toInt()}"
                }
            }.start()
        }
    }

    fun saveCode() {
        val old = NeviaKey.load(context, "secret_code").orEmpty()
        when {
            hasCode && letters(oldCode) != letters(old) -> codeStatus = "पुराना कोड गलत है"
            letters(newCode).length < 8 -> codeStatus = "कोड में कम से कम 8 अक्षर रखें"
            else -> {
                NeviaKey.save(context, newCode.trim(), "secret_code")
                hasCode = true
                oldCode = ""
                newCode = ""
                codeStatus = "नया कोड सेव हो गया ✅"
            }
        }
    }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("← वापस", color = Plum, fontWeight = FontWeight.Bold,
                modifier = Modifier.glass(24).clickable { stopAll(); onBack() }
                    .padding(horizontal = 16.dp, vertical = 12.dp))
            Spacer(Modifier.width(14.dp))
            Text("मेरी आवाज़", color = Plum, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text("अपनी आवाज़ के 5 नमूने रिकॉर्ड करें", color = Plum, fontSize = 13.sp)

        Row(
            Modifier.fillMaxWidth().glass(22).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("सिर्फ़ मेरी आवाज़", color = Plum, fontWeight = FontWeight.Bold)
                Text(
                    if (onlyMe) "चालू: Live में \"सुनो\" या \"मेरा काम करो\" कहने पर ही जवाब"
                    else "बंद: Live में हर बात का जवाब",
                    color = SoftText, fontSize = 11.sp
                )
            }
            Switch(
                checked = onlyMe,
                onCheckedChange = {
                    onlyMe = it
                    prefs.edit().putBoolean("only_me", it).apply()
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = DeepPink, checkedThumbColor = Color.White
                )
            )
        }

        Banner(level, hasProfile)

        if (stage == Stage.Saved) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFFE2F6EC))
                    .border(2.dp, Green, RoundedCornerShape(22.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(Green),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("आपकी आवाज़ सफलतापूर्वक सेव हो गई है!",
                        color = Green, fontWeight = FontWeight.ExtraBold)
                    Text("अभी Live में आवाज़ की पहचान बंद है।",
                        color = Green, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("फिर से रिकॉर्ड करें", Modifier.weight(1f), false) {
                    step = 0
                    found = emptyList()
                    status = ""
                    stage = Stage.Idle
                }
                BigButton("सेव्ड वॉइस के साथ जारी रखें", Modifier.weight(1f), true) { onBack() }
            }
            BigButton(if (testing) "रुकिए…" else "आवाज़ जाँचें", Modifier.fillMaxWidth(), false) {
                test()
            }
        } else {
            val current = step.coerceAtMost(4)
            Row(
                Modifier.fillMaxWidth().glass(22).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.VolumeUp, "वाक्य सुनें", tint = DeepPurple,
                    modifier = Modifier.size(34.dp).clickable(enabled = !busy) {
                        val key = NeviaKey.load(context)
                        if (key == null) status = "पहले API Key डालें"
                        else NeviaVoice.speak(
                            context, key, NeviaEnroll.sentences[current],
                            onError = { status = it }
                        )
                    }
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("वाक्य ${current + 1} बोलें:", color = Plum,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Sentence(NeviaEnroll.sentences[current], found)
                }
            }

            NeviaEnroll.sentences.forEachIndexed { i, text ->
                val done = i < step
                val active = i == step && busy
                val shape = RoundedCornerShape(20.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape)
                        .background(if (done || active) Color(0xFFDFF7E7) else Color.White)
                        .border(1.5.dp, if (done || active) Green else CardBorder, shape)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(if (done || active) Green else Color(0xFFE6E0FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) Icon(Icons.Rounded.Check, "पूरा", tint = Color.White)
                        else Text("${i + 1}", fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else Plum)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(text, color = Plum, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            done -> "हो गया"
                            active && stage == Stage.Listening -> "● %02d सेकंड".format(seconds)
                            active -> "सुनिए"
                            else -> "बोलना है"
                        },
                        color = if (done || active) Green else DeepPurple,
                        fontSize = 11.sp, fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(Modifier.fillMaxWidth().glass(22).padding(14.dp)) {
                Icon(Icons.Rounded.Info, null, tint = DeepPurple)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("रिकॉर्डिंग के लिए जरूरी बातें", color = Plum,
                        fontWeight = FontWeight.Bold)
                    Text(
                        "• सामान्य और साफ आवाज़ में बोलें।\n" +
                            "• माइक्रोफोन से उचित दूरी रखें।\n" +
                            "• टीवी और गाने बंद रखें।\n" +
                            "• हर वाक्य पूरा बोलें।",
                        color = Plum, fontSize = 12.sp
                    )
                }
            }

            val label = when (stage) {
                Stage.Speaking, Stage.Listening -> "रोकें"
                Stage.Retry -> "फिर से बोलें"
                Stage.AllDone -> "अगला"
                Stage.Review -> "आवाज़ सेव करें"
                Stage.Saving -> "रुकिए…"
                else -> "रिकॉर्डिंग शुरू करें"
            }
            BigButton(label, Modifier.fillMaxWidth(), true) {
                when (stage) {
                    Stage.Speaking, Stage.Listening -> {
                        stopAll()
                        status = "रोक दिया"
                    }
                    Stage.AllDone -> {
                        stage = Stage.Review
                        status = "पाँचों नमूने तैयार हैं, अब सेव करें"
                    }
                    Stage.Review -> saveVoice()
                    Stage.Saving -> Unit
                    else -> ask(current, "")
                }
            }
        }

        if (status.isNotEmpty()) {
            Text(status, color = DeepPurple, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        Text("सीक्रेट कोड (जैसे बोलते हैं, वैसे हिंदी में लिखें)", color = SoftText)
        if (hasCode) CodeField("पुराना कोड", oldCode) { oldCode = it }
        CodeField("नया कोड", newCode) { newCode = it }
        BigButton("कोड सेव करें", Modifier.fillMaxWidth(), true) { saveCode() }
        if (codeStatus.isNotEmpty()) {
            Text(codeStatus, color = DeepPurple, fontWeight = FontWeight.Bold)
        }
    }
}

// सुने गए शब्द हरे, आख़िरी हरे शब्द पर चमक
@Composable
private fun Sentence(sentence: String, found: List<Boolean>) {
    val last = found.lastIndexOf(true)
    val text = buildAnnotatedString {
        NeviaEnroll.words(sentence).forEachIndexed { i, word ->
            val ok = found.getOrElse(i) { false }
            withStyle(
                SpanStyle(
                    color = if (ok) Green else Plum,
                    background = if (i == last) Color(0x5540D870) else Color.Transparent
                )
            ) { append(word) }
            append(" ")
        }
    }
    Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
}

// ऊपर वाला गहरा panel: mic, तरंगें और बिंदुओं वाला चेहरा
@Composable
private fun Banner(level: Float, ready: Boolean) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().height(130.dp).clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF3B0A78), Night, Color(0xFF07206B))))
            .border(2.dp, DeepPink, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 0..11) {
                val tall = h * (0.06f + (0.08f + level * 0.3f) * abs(sin(i * 1.7f)))
                val left = w * (0.22f + i * 0.015f)
                val right = w * (0.61f + i * 0.015f)
                drawLine(Color(0xFFE24BFF), Offset(left, center.y - tall),
                    Offset(left, center.y + tall), 3.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0xFF28D7FF), Offset(right, center.y - tall),
                    Offset(right, center.y + tall), 3.dp.toPx(), StrokeCap.Round)
            }
            val face = Path().apply {
                moveTo(w, h * 0.05f)
                quadraticBezierTo(w * 0.86f, h * 0.05f, w * 0.86f, h * 0.35f)
                lineTo(w * 0.81f, h * 0.57f)
                lineTo(w * 0.85f, h * 0.6f)
                lineTo(w * 0.84f, h * 0.7f)
                lineTo(w * 0.87f, h * 0.73f)
                quadraticBezierTo(w * 0.85f, h * 0.92f, w * 0.93f, h * 0.88f)
                lineTo(w * 0.94f, h)
                lineTo(w, h)
                close()
            }
            clipPath(face) {
                var x = w * 0.8f
                while (x < w) {
                    var y = 0f
                    while (y < h) {
                        drawCircle(Color(0xFF39B8FF), 1.4.dp.toPx(), Offset(x, y))
                        y += 5.dp.toPx()
                    }
                    x += 5.dp.toPx()
                }
            }
            drawCircle(Color(0x33B44BFF), h * 0.42f, center)
        }
        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val tint = if (ready) Color(0xFF35F0A8) else Color.White
            Icon(Icons.Rounded.Shield, null, tint = tint, modifier = Modifier.size(30.dp))
            Text(if (ready) "आवाज़ सेव है" else "आवाज़ बाकी", color = tint, fontSize = 10.sp)
        }
        Box(
            Modifier.size(78.dp).clip(CircleShape).background(Night)
                .border(4.dp, Brush.linearGradient(listOf(DeepPink, Color(0xFF28D7FF))), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(38.dp))
        }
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
private fun BigButton(text: String, modifier: Modifier, filled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val fill = if (filled) listOf(DeepPink, DeepPurple) else listOf(Color.White, Color.White)
    Box(
        modifier.heightIn(min = 56.dp).clip(shape).background(Brush.verticalGradient(fill))
            .border(2.dp, DeepPurple, shape).clickable(onClick = onClick).padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (filled) Color.White else Plum,
            fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
