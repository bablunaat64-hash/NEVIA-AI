package com.rupnath.nevia

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.net.HttpURLConnection
import java.net.URL

private const val KEY_PAGE = "https://aistudio.google.com/apikey"
private const val CHECK_URL = "https://generativelanguage.googleapis.com/v1beta/models"
private const val MIN_KEY_LENGTH = 20
private const val CHECK_DELAY_MS = 1000L

// intro_1 में "अब मैं सोच सकती हूँ" इसी समय (ms) से शुरू होता है (अनुमान, फ़ोन में जाँचना होगा)
private const val ACTIVATE_FROM_MS = 26400
private const val ACTIVATION_TEXT = "अब मैं सोच सकती हूँ!"

// API से बोले जाने वाले दो पेज
private const val STEP2_VOICE = "अब आपका फ़ोन आपकी आवाज़ से कंट्रोल होगा।"
private const val STEP3_VOICE = "Welcome to Future, Boss"
private const val STEP3_CAPTION = "WELCOME TO FUTURE, BOSS"

private val KeyBlack = Color(0xFF000000)
private val KeyPurple = Color(0xFF9B3DFF)
private val KeyBlue = Color(0xFF3DA5FF)
private val KeyPink = Color(0xFFFF5FD2)
private val KeyInput = Color(0xFF120D1A)

@Composable
fun KeyScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var apiKey by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }
    // 0 = key डालना / activation, 1 = "आपका फ़ोन" पेज, 2 = "Welcome" पेज
    var step by remember { mutableStateOf(0) }
    var voiceStarted by remember { mutableStateOf(false) }
    var voiceDone by remember { mutableStateOf(false) }

    val activate by animateFloatAsState(
        targetValue = if (success) 1f else 0f,
        animationSpec = tween(1400),
        label = "activate"
    )
    val glowTarget = when (step) {
        1 -> 1.12f
        2 -> 1.25f
        else -> 1f
    }
    val glow by animateFloatAsState(
        targetValue = glowTarget,
        animationSpec = tween(900),
        label = "glow"
    )
    val infinite = rememberInfiniteTransition(label = "key")
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "spin"
    )

    // Key की असली जाँच (पहले जैसी)
    LaunchedEffect(apiKey) {
        val key = apiKey.trim()
        success = false
        checking = false
        message = ""
        if (key.length < MIN_KEY_LENGTH) return@LaunchedEffect

        delay(CHECK_DELAY_MS)
        if (key != apiKey.trim()) return@LaunchedEffect

        checking = true
        message = "जाँच हो रही है..."
        checkKey(key) { code ->
            if (key != apiKey.trim()) return@checkKey
            checking = false
            if (code == 200) {
                NeviaKey.save(context, key)
                message = ""
                success = true
            } else {
                message = if (code == -1) {
                    "Internet check कीजिए"
                } else {
                    "ये key काम नहीं कर रही, एक बार दोबारा copy कीजिए।"
                }
            }
        }
    }

    // Step 0: key सफल होने पर audio file से "अब मैं सोच सकती हूँ!" और activation
    LaunchedEffect(success) {
        if (!success) return@LaunchedEffect
        val mp = MediaPlayer.create(context, R.raw.intro_1)
        try {
            if (mp != null) {
                mp.seekTo(ACTIVATE_FROM_MS)
                mp.start()
            }
            caption = ""
            for (i in 1..ACTIVATION_TEXT.length) {
                caption = ACTIVATION_TEXT.take(i)
                delay(70L)
            }
            delay(300L)
            step = 1
        } finally {
            mp?.release()
        }
    }

    // Step 1 और 2: API की आवाज़ के साथ caption, फिर अगला पेज या Home
    LaunchedEffect(step) {
        if (step == 0) return@LaunchedEffect
        val key = NeviaKey.load(context)
        if (key == null) {
            onDone()
            return@LaunchedEffect
        }
        val voiceLine = if (step == 1) STEP2_VOICE else STEP3_VOICE
        val captionText = if (step == 1) STEP2_VOICE else STEP3_CAPTION

        voiceStarted = false
        voiceDone = false
        caption = ""
        NeviaVoice.speak(
            context,
            key,
            voiceLine,
            onStart = { voiceStarted = true },
            onDone = { voiceDone = true },
            onError = { voiceDone = true }
        )

        // आवाज़ शुरू होने तक इंतज़ार (ज़्यादा से ज़्यादा 8 सेकंड)
        var waited = 0
        while (!voiceStarted && !voiceDone && waited < 8000) {
            delay(50L)
            waited += 50
        }

        // Caption धीरे-धीरे आएगा
        for (i in 1..captionText.length) {
            caption = captionText.take(i)
            delay(60L)
        }

        // आवाज़ खत्म होने का इंतज़ार (ज़्यादा से ज़्यादा 15 सेकंड)
        var finishedWait = 0
        while (!voiceDone && finishedWait < 15000) {
            delay(100L)
            finishedWait += 100
        }
        delay(700L)

        if (step == 1) step = 2 else onDone()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KeyBlack)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        // AI Core
        Box(modifier = Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val r = size.minDimension / 2f
                val level = activate
                val core = r * 0.32f * pulse * (0.35f + 0.65f * level) * glow

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.9f * (0.4f + 0.6f * level)),
                            KeyPurple.copy(alpha = 0.8f),
                            Color.Transparent
                        ),
                        center = c,
                        radius = core * 1.8f
                    ),
                    radius = core * 1.8f,
                    center = c
                )
                drawCircle(
                    color = KeyBlue.copy(alpha = 0.5f),
                    radius = r * 0.5f,
                    center = c,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Activation के बाद घूमती तीन arcs
                if (level > 0f) {
                    val orbit = r * 0.7f
                    for (k in 0..2) {
                        drawArc(
                            color = KeyPink.copy(alpha = 0.75f * level),
                            startAngle = spin + k * 120f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = Offset(c.x - orbit, c.y - orbit),
                            size = Size(orbit * 2, orbit * 2),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
            }
        }

        if (!success) {
            Text("एक कदम बाकी है!", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            KeyGradientButton("GET API KEY") {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KEY_PAGE)))
                } catch (e: Exception) {
                    Toast.makeText(context, "Browser नहीं खुला", Toast.LENGTH_SHORT).show()
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Create API key दबाएँ → project चुनें या बनाएँ → Copy करें",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))

            BasicTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(KeyInput)
                    .border(1.dp, KeyPurple, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                decorationBox = { field ->
                    if (apiKey.isEmpty()) {
                        Text("Gemini key यहाँ डालें", color = Color.White.copy(alpha = 0.4f))
                    }
                    field()
                }
            )
            Spacer(Modifier.height(10.dp))

            KeyGradientButton("PASTE") {
                apiKey = clipboard.getText()?.text?.trim() ?: apiKey
            }

            Spacer(Modifier.height(14.dp))
            Text(
                message,
                color = KeyPink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        } else {
            // Caption: हर पेज का वाक्य बोलने के साथ धीरे-धीरे आएगा
            Spacer(Modifier.height(24.dp))
            Box(modifier = Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) {
                Text(
                    caption,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun KeyGradientButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.horizontalGradient(listOf(KeyPurple, KeyBlue)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
