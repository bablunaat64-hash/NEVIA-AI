package com.rupnath.nevia

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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

    // Key सफल होने पर AI Core का activation animation
    val activate by animateFloatAsState(
        targetValue = if (success) 1f else 0f,
        animationSpec = tween(1400),
        label = "activate"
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

    // सिर्फ़ API connect होने के बाद: आवाज़ का आख़िरी वाक्य + धीरे-धीरे caption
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
            delay(1200L)
            onDone()
        } finally {
            mp?.release()
        }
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
                val core = r * 0.32f * pulse * (0.35f + 0.65f * level)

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
                            topLeft = androidx.compose.ui.geometry.Offset(c.x - orbit, c.y - orbit),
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
            // Caption: धीरे-धीरे आएगा, बोले गए वाक्य के साथ
            Spacer(Modifier.height(24.dp))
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
