package com.rupnath.nevia

import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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

private const val API_CAPTION =
    "Boss, let's connect my mind. Get a free Google Gemini API key and paste it here. I'll verify it automatically."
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
    var replay by remember { mutableIntStateOf(0) }
    var hideCaption by remember { mutableStateOf(false) }

    // Settings मोड में voice नहीं चलेगी, इसलिए resource भी नहीं माँगते
    val voice = if (fromSettings) null else rememberOnboardVoice(
        if (success) R.raw.onboard_activation else R.raw.onboard_api,
        muted,
        replay
    )
    val power by animateFloatAsState(
        targetValue = if (success) 1f else 0.8f,
        animationSpec = tween(1200),
        label = "power"
    )
    val captionAlpha by animateFloatAsState(
        targetValue = if (hideCaption) 0f else 1f,
        animationSpec = tween(600),
        label = "caption"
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

    // Onboarding: आवाज़ पूरी होने के बाद caption गायब
    if (!fromSettings && voice != null) {
        LaunchedEffect(voice, voice.done) {
            hideCaption = false
            if (voice.done) {
                delay(2500L)
                hideCaption = true
            }
        }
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

    OnboardBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth()) {
                KeyMuteButton(muted) { muted = !muted }
            }

            OnboardOrb(
                modifier = Modifier.fillMaxWidth().height(320.dp),
                power = power,
                showName = false,
                check = success
            )
            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 108.dp).alpha(captionAlpha),
                contentAlignment = Alignment.Center
            ) {
                OnboardCaption(
                    if (success) ACTIVE_CAPTION else API_CAPTION,
                    voice?.progress ?: 0f
                )
            }
            Spacer(Modifier.height(12.dp))

            if (!success) {
                KeyInputBlock(
                    apiKey = apiKey,
                    onKeyChange = { apiKey = it },
                    message = message,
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

            Box(Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { replay++ },
                    contentAlignment = Alignment.Center
                ) {
                    Text("↺", color = OnboardLavender, fontSize = 32.sp)
                }
            }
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
    onGetKey: () -> Unit,
    onPaste: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(listOf(OnboardPurple, OnboardBlue)))
            .clickable(onClick = onGetKey)
            .padding(horizontal = 40.dp, vertical = 13.dp)
    ) {
        Text("Get API Key  ↗", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(8.dp))
    Text(
        "Create API key दबाएँ → project चुनें या बनाएँ → Copy करें",
        color = OnboardLavender.copy(alpha = 0.8f),
        fontSize = 12.sp,
        textAlign = TextAlign.Center
    )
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
            textStyle = TextStyle(color = OnboardLavender, fontSize = 15.sp),
            cursorBrush = SolidColor(OnboardPurple),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.5.dp, OnboardPurple, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 15.dp),
            decorationBox = { field ->
                Box {
                    if (apiKey.isEmpty()) {
                        Text("Enter Gemini key here", color = OnboardLavender.copy(alpha = 0.5f), fontSize = 14.sp)
                    }
                    field()
                }
            }
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.horizontalGradient(listOf(OnboardPink, OnboardPurple)))
                .clickable(onClick = onPaste)
                .padding(horizontal = 20.dp, vertical = 15.dp)
        ) {
            Text("Paste", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        message,
        color = OnboardPurple,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun KeyMuteButton(muted: Boolean, onClick: () -> Unit) {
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
            drawPath(speaker, OnboardLavender)
            val line = 2.5.dp.toPx()
            if (muted) {
                drawLine(OnboardLavender, Offset(w * 0.65f, h * 0.35f), Offset(w * 0.95f, h * 0.65f), line, StrokeCap.Round)
                drawLine(OnboardLavender, Offset(w * 0.95f, h * 0.35f), Offset(w * 0.65f, h * 0.65f), line, StrokeCap.Round)
            } else {
                for (k in 1..2) {
                    val r = w * 0.17f * k
                    drawArc(
                        OnboardLavender, -45f, 90f, false,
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
