package com.rupnath.nevia

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val KEY_PAGE = "https://aistudio.google.com/apikey"
private const val CHECK_URL = "https://generativelanguage.googleapis.com/v1beta/models"
private const val MIN_KEY_LENGTH = 20
private const val CHECK_DELAY_MS = 1000L

private const val API_CAPTION =
    "Now let's connect my mind: Google Gemini. It needs one free key."
private const val ACTIVE_CAPTION =
    "Connected, Boss! My AI mind is now awake. I'm ready to understand you."

/**
 * fromSettings = false : onboarding (caption, orb, आवाज़ सब दिखेगा)
 * fromSettings = true  : Settings से खुला (सिर्फ़ नया card, steps और status)
 */
@Composable
fun KeyScreen(fromSettings: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var apiKey by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var success by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var muted by rememberSaveable { mutableStateOf(false) }

    // Settings मोड में voice नहीं चलेगी, इसलिए resource भी नहीं माँगते
    val voice = if (fromSettings) null else rememberOnboardVoice(
        if (success) R.raw.onboard_activation else R.raw.onboard_api,
        muted,
        0
    )
    // Key की असली जाँच (दोनों मोड में एक जैसी)
    LaunchedEffect(apiKey, attempt) {
        val key = apiKey.trim()
        success = false
        message = ""
        if (key.length < MIN_KEY_LENGTH) return@LaunchedEffect

        delay(CHECK_DELAY_MS)
        if (key != apiKey.trim()) return@LaunchedEffect

        message = "जाँच हो रही है..."
        checkKey(key) { code ->
            if (key != apiKey.trim()) return@checkKey
            if (code == 200) {
                NeviaKey.save(context, key)
                message = ""
                success = true
            } else {
                message = if (code == -1) {
                    "Internet check कीजिए, फिर Paste दोबारा दबाइए"
                } else {
                    "ये key काम नहीं कर रही, एक बार दोबारा copy कीजिए।"
                }
            }
        }
    }

    // Onboarding
    if (!fromSettings && voice != null) {
        // आवाज़ पूरी होने पर अपने आप आगे
        LaunchedEffect(success, voice, voice.done) {
            if (success && voice.done) {
                delay(800L)
                onDone()
            }
        }
    }

    // Settings मोड: key सही होते ही पिछली screen पर लौट जाएँ
    if (fromSettings) {
        LaunchedEffect(success) {
            if (success) {
                delay(800L)
                onDone()
            }
        }
    }

    if (fromSettings) {
        SettingsKeyContent(
            apiKey = apiKey,
            onKeyChange = { apiKey = it },
            message = message,
            success = success,
            onGetKey = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KEY_PAGE)))
                } catch (e: Exception) {
                    Toast.makeText(context, "Browser नहीं खुला", Toast.LENGTH_SHORT).show()
                }
            },
            onPaste = {
                val text = clipboard.getText()?.text?.trim()
                if (!text.isNullOrEmpty()) apiKey = text
                attempt++
            },
            onBack = onDone
        )
        return
    }

    // आवाज़ चलते समय music धीमा
    KeyMusic(muted, if (voice != null && !voice.done) 0.18f else 0.55f)

    KeySpaceBackground(success) {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            val screenHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = screenHeight)
                    .padding(horizontal = 22.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        KeyMuteButton(muted, SpaceText) { muted = !muted }
                    }
                    Spacer(Modifier.height(10.dp))
                    KeyCaption(
                        if (success) ACTIVE_CAPTION else API_CAPTION,
                        voice?.progress ?: 0f
                    )
                    Spacer(Modifier.height(22.dp))
                    KeySteps()
                    Spacer(Modifier.height(6.dp))
                    KeyInputBlock(
                        apiKey = apiKey,
                        onKeyChange = { apiKey = it },
                        message = message,
                        success = success,
                        onGetKey = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KEY_PAGE)))
                            } catch (e: Exception) {
                                Toast.makeText(context, "Browser नहीं खुला", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onPaste = {
                            val text = clipboard.getText()?.text?.trim()
                            if (!text.isNullOrEmpty()) apiKey = text
                            attempt++
                        }
                    )
                }
                Column(
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // key सही होने पर ही button चालू
                    KeyPill(
                        "→   Save and continue",
                        Brush.horizontalGradient(listOf(Color(0x66401090), Color(0x66102890))),
                        enabled = success,
                        onClick = onDone
                    )
                    Spacer(Modifier.height(18.dp))
                    KeyDots(current = 1)
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
internal fun KeyMusic(muted: Boolean, level: Float, track: Int = R.raw.key_music) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val player = remember { MediaPlayer.create(context, track) }
    DisposableEffect(player) {
        player?.isLooping = true
        player?.start()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player?.pause()
            if (event == Lifecycle.Event.ON_RESUME) player?.start()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player?.release()
        }
    }
    val volume by animateFloatAsState(if (muted) 0f else level, tween(600), label = "music")
    SideEffect { player?.setVolume(volume, volume) }
}

internal val SpaceText = Color(0xFFF4ECFF)
internal val SpaceSoft = Color(0xFFBBA8E0)
internal val SpacePink = Color(0xFFFF5CE1)
internal val SpacePurple = Color(0xFF8B2CFF)
internal val SpaceBlue = Color(0xFF2FB4FF)
internal val SpaceCard = Color(0x991B0B45)

/** गहरा अंतरिक्ष: टिमटिमाते कण और पीछे जुड़े बिंदुओं का धीरे घूमता गोल जाल */
@Composable
internal fun KeySpaceBackground(success: Boolean, tint: Color = SpacePurple, content: @Composable BoxScope.() -> Unit) {
    val time = rememberIntroTime()
    val stars = remember {
        val r = Random(11)
        List(130) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    // गोले पर बिंदु, और पास-पास वाले बिंदुओं के बीच धागे
    val nodes = remember {
        List(150) { i ->
            val y = 1f - 2f * (i + 0.5f) / 150
            val ring = sqrt(1f - y * y)
            val angle = i * 2.39996f
            floatArrayOf(cos(angle) * ring, y, sin(angle) * ring)
        }
    }
    val links = remember {
        buildList {
            for (i in nodes.indices) for (j in i + 1 until nodes.size) {
                val dx = nodes[i][0] - nodes[j][0]
                val dy = nodes[i][1] - nodes[j][1]
                val dz = nodes[i][2] - nodes[j][2]
                if (dx * dx + dy * dy + dz * dz < 0.12f) add(i to j)
            }
        }
    }
    val glow by animateFloatAsState(if (success) 1f else 0.4f, tween(1200), label = "glow")

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val t = time.value
            drawRect(Brush.verticalGradient(listOf(Color(0xFF08011F), Color(0xFF16044A), Color(0xFF0D0233))))

            fun light(center: Offset, radius: Float, color: Color) {
                drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center, radius), radius, center)
            }
            val middle = Offset(size.width * 0.58f, size.height * 0.44f)
            light(middle, size.width * 0.7f, tint.copy(alpha = 0.5f * glow))
            light(Offset(0f, size.height * 0.8f), size.width * 0.5f, Color(0x55C000FF))
            light(Offset(size.width, size.height * 0.78f), size.width * 0.5f, Color(0x55005BFF))

            val radius = size.width * 0.52f
            val turn = t * 0.12f
            val points = nodes.map { (x, y, z) ->
                val rx = x * cos(turn) + z * sin(turn)
                val rz = z * cos(turn) - x * sin(turn)
                Offset(middle.x + rx * radius, middle.y + y * radius) to (rz + 1f) / 2f
            }
            links.forEach { (i, j) ->
                val depth = (points[i].second + points[j].second) / 2f
                drawLine(
                    SpaceBlue, points[i].first, points[j].first,
                    0.7.dp.toPx(), alpha = 0.05f + 0.22f * depth
                )
            }
            points.forEachIndexed { i, (place, depth) ->
                drawCircle(
                    if (i % 3 == 0) SpacePink else Color(0xFF8FA8FF),
                    (0.8f + 1.6f * depth).dp.toPx(), place, alpha = 0.15f + 0.6f * depth
                )
            }

            stars.forEach { (x, y, z, phase) ->
                val blink = 0.55f + 0.45f * sin(t * 2f + phase * 40f)
                drawCircle(
                    if (phase > 0.5f) SpacePink else Color(0xFF8FA8FF),
                    (0.5f + z * z * 1.8f).dp.toPx(),
                    Offset(x * size.width, (y - t * (0.002f + z * 0.006f)).mod(1f) * size.height),
                    alpha = blink * (0.25f + z * 0.6f)
                )
            }
        }
        content()
    }
}

/** आवाज़ के साथ एक-एक अक्षर; जगह पहले से तय, ताकि नीचे की चीज़ें न खिसकें */
@Composable
internal fun KeyCaption(
    text: String,
    progress: Float,
    highlights: List<String> = listOf("Google Gemini.", "free key.", "awake."),
    size: Int = 27
) {
    val count = (progress * text.length).toInt().coerceIn(0, text.length)
    val styled = buildAnnotatedString {
        append(text)
        highlights.forEach { word ->
            val start = text.indexOf(word)
            if (start >= 0) addStyle(SpanStyle(color = SpacePink), start, start + word.length)
        }
        if (count < text.length) addStyle(SpanStyle(color = Color.Transparent), count, text.length)
    }
    Text(
        styled,
        color = SpaceText,
        fontSize = size.sp,
        lineHeight = (size + 8).sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun KeySteps() {
    val steps = listOf(
        "Tap \"Get free key\" below. Google AI Studio will open.",
        "Sign in with your Google account.",
        "Tap \"Create API key\", pick a project, then \"Copy\".",
        "Come back to NEVIA and tap \"Paste\"."
    )
    Column(Modifier.fillMaxWidth()) {
        steps.forEachIndexed { i, step ->
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                Box(
                    Modifier.size(30.dp).border(1.5.dp, SpacePink, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${i + 1}", color = SpaceText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    step, color = SpaceText, fontSize = 15.sp, lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

/** गोल, पतली border वाला button */
@Composable
internal fun KeyPill(text: String, fill: Brush, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(1.5.dp, Brush.horizontalGradient(listOf(SpacePink, SpaceBlue)), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) Color.White else SpaceSoft.copy(alpha = 0.6f),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** नीचे वाले जुड़े dots: intro, key, permission, welcome */
@Composable
internal fun KeyDots(current: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(4) { i ->
            if (i > 0) Box(Modifier.width(28.dp).height(1.5.dp).background(SpacePurple))
            Box(
                Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(if (i == current) SpacePink else Color.Transparent)
                    .border(1.5.dp, if (i == current) SpacePink else SpacePurple, CircleShape)
            )
        }
    }
}

/** Settings वाली नई screen: card, key box, Paste/Get API Key, तीन steps और status */
@Composable
private fun SettingsKeyContent(
    apiKey: String,
    onKeyChange: (String) -> Unit,
    message: String,
    success: Boolean,
    onGetKey: () -> Unit,
    onPaste: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .neviaBackground()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onBack)
            Spacer(Modifier.width(14.dp))
            Text("API Key", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(16.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .glass(24)
                .padding(18.dp)
        ) {
            Text("तीन आसान steps", color = Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text("① Key बनाएँ", color = SoftText, fontSize = 14.sp)
            Text("② Copy करें", color = SoftText, fontSize = 14.sp)
            Text("③ Paste करें", color = SoftText, fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.horizontalGradient(listOf(DeepPink, DeepPurple)))
                    .clickable(onClick = onGetKey)
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text("Get API Key  ↗", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = apiKey,
                    onValueChange = onKeyChange,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = TextStyle(color = Plum, fontSize = 15.sp),
                    cursorBrush = SolidColor(DeepPink),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.5.dp, DeepPink, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 15.dp),
                    decorationBox = { field ->
                        Box {
                            if (apiKey.isEmpty()) {
                                Text("Enter Gemini key here", color = SoftText.copy(alpha = 0.5f), fontSize = 14.sp)
                            }
                            field()
                        }
                    }
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(NeonPink, DeepPink)))
                        .clickable(onClick = onPaste)
                        .padding(horizontal = 20.dp, vertical = 15.dp)
                ) {
                    Text("Paste", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))

            // Status: जाँच हो रही है → ✓ Connected, या गलत होने पर लाल message
            when {
                success -> Text("✓ Connected", color = Color(0xFF1B8A3E), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                message.isNotEmpty() -> Text(
                    message,
                    color = if (message.startsWith("जाँच")) SoftText else Color(0xFFC62828),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun KeyInputBlock(
    apiKey: String,
    onKeyChange: (String) -> Unit,
    message: String,
    success: Boolean,
    onGetKey: () -> Unit,
    onPaste: () -> Unit
) {
    KeyPill(
        "Get free key",
        Brush.horizontalGradient(listOf(Color(0xFFC800F0), Color(0xFF5A10E0), Color(0xFF0090FF))),
        onClick = onGetKey
    )
    Spacer(Modifier.height(8.dp))
    BasicTextField(
        value = apiKey,
        onValueChange = onKeyChange,
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = TextStyle(color = SpaceText, fontSize = 16.sp),
        cursorBrush = SolidColor(SpacePink),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { field ->
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        if (apiKey.isEmpty()) {
                            Text("Enter your key here", color = SpaceSoft, fontSize = 16.sp)
                        }
                        field()
                    }
                    Icon(Icons.Filled.Lock, null, tint = SpaceSoft, modifier = Modifier.size(22.dp))
                }
                Box(Modifier.fillMaxWidth().height(1.5.dp).background(SpacePurple))
            }
        }
    )
    Spacer(Modifier.height(14.dp))
    KeyPill(
        "Paste",
        Brush.horizontalGradient(listOf(Color(0x77500080), Color(0x77101870))),
        onClick = onPaste
    )
    Spacer(Modifier.height(10.dp))
    // यही line जाँच, गलती या Connected बताती है
    Text(
        when {
            success -> "✓ Connected, Boss!"
            message.isNotEmpty() -> message
            else -> "The key is free. It is used to run NEVIA."
        },
        color = if (success || message.isNotEmpty()) SpaceText else SpaceSoft,
        fontSize = 13.sp
    )
}

@Composable
internal fun KeyMuteButton(muted: Boolean, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(26.dp)) {
            val w = size.width
            val h = size.height
            val speaker = Path().apply {
                moveTo(w * 0.05f, h * 0.35f)
                lineTo(w * 0.25f, h * 0.35f)
                lineTo(w * 0.52f, h * 0.12f)
                lineTo(w * 0.52f, h * 0.88f)
                lineTo(w * 0.25f, h * 0.65f)
                lineTo(w * 0.05f, h * 0.65f)
                close()
            }
            drawPath(speaker, tint)
            val line = 2.5.dp.toPx()
            if (muted) {
                drawLine(tint, Offset(w * 0.65f, h * 0.35f), Offset(w * 0.95f, h * 0.65f), line, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.95f, h * 0.35f), Offset(w * 0.65f, h * 0.65f), line, StrokeCap.Round)
            } else {
                for (k in 1..2) {
                    val r = w * 0.17f * k
                    drawArc(
                        tint, -45f, 90f, false,
                        topLeft = Offset(w * 0.52f - r, h * 0.5f - r),
                        size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = Stroke(line, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

private fun checkKey(apiKey: String, result: (Int) -> Unit) {
    val main = Handler(Looper.getMainLooper())
    Thread {
        val code = try {
            val connection = URL(CHECK_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("x-goog-api-key", apiKey)
            val value = connection.responseCode
            connection.disconnect()
            value
        } catch (e: Exception) {
            -1
        }
        main.post { result(code) }
    }.start()
}
