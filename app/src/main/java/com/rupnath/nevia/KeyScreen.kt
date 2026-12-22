package com.rupnath.nevia

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

// इस file के अपने रंग, ताकि दूसरी files के रंगों से टकराव न हो
private val KeyLightPink = Color(0xFFFFF0F6)
private val KeySoftPink = Color(0xFFFFB3D1)
private val KeyPlum = Color(0xFF2E0A24)

@Composable
fun KeyScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var apiKey by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf(false) }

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
                success = true
                message = "✓ बिल्कुल सही!"
                NeviaVoice.speak(
                    context,
                    key,
                    "बिल्कुल सही! अब मैं पूरी तरह तैयार हूँ।",
                    onStart = { onDone() },
                    onError = { onDone() }
                )
            } else {
                message = if (code == -1) {
                    "Internet check कीजिए"
                } else {
                    "ये key काम नहीं कर रही, एक बार दोबारा copy कीजिए।"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(KeyLightPink, KeySoftPink, Color(0xFFFF8CC6))))
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        NeviaVisual(
            Modifier.fillMaxWidth().height(220.dp),
            if (checking) NeviaState.Thinking else NeviaState.Idle
        )
        Text("एक कदम बाकी है!", color = KeyPlum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(16.dp))

        KeyPinkButton("Get API Key") {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KEY_PAGE)))
            } catch (e: Exception) {
                Toast.makeText(context, "Browser नहीं खुला", Toast.LENGTH_SHORT).show()
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Create API key दबाएँ → project चुनें या बनाएँ → Copy करें",
            color = KeyPlum,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))

        BasicTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            textStyle = TextStyle(color = KeyPlum, fontSize = 16.sp),
            modifier = Modifier.fillMaxWidth().glass(20).padding(16.dp),
            decorationBox = { field ->
                if (apiKey.isEmpty()) {
                    Text("Gemini key यहाँ डालें", color = KeyPlum.copy(alpha = 0.5f))
                }
                field()
            }
        )
        Spacer(Modifier.height(10.dp))

        KeyPinkButton("Paste") {
            apiKey = clipboard.getText()?.text?.trim() ?: apiKey
        }

        Spacer(Modifier.height(14.dp))
        Text(
            message,
            color = if (success) Color(0xFF0B7A34) else KeyPlum,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun KeyPinkButton(
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.horizontalGradient(listOf(NeonPink, DeepPink)))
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
