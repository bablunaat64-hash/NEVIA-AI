package com.rupnath.nevia

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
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
import java.net.HttpURLConnection
import java.net.URL

private const val KEY_PAGE = "https://aistudio.google.com/apikey"
private const val CHECK_URL = "https://generativelanguage.googleapis.com/v1beta/models"

@Composable
fun KeyScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var apiKey by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LightPink, SoftPink, Color(0xFFFF8CC6))))
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NeviaVisual(
            Modifier.fillMaxWidth().height(220.dp),
            if (checking) NeviaState.Thinking else NeviaState.Idle
        )
        Text("एक कदम बाकी है!", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(16.dp))

        PinkButton("Get API Key") {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KEY_PAGE)))
            } catch (e: Exception) {
                Toast.makeText(context, "Browser नहीं खुला", Toast.LENGTH_SHORT).show()
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Create API key दबाएँ → project चुनें या बनाएँ → Copy करें",
            color = Plum,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))

        BasicTextField(
            value = apiKey,
            onValueChange = {
                apiKey = it
                success = false
                message = ""
            },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            textStyle = TextStyle(color = Plum, fontSize = 16.sp),
            modifier = Modifier.fillMaxWidth().glass(20).padding(16.dp),
            decorationBox = { field ->
                if (apiKey.isEmpty()) {
                    Text("Gemini key यहाँ डालें", color = Plum.copy(alpha = 0.5f))
                }
                field()
            }
        )
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PinkButton("Paste", Modifier.weight(1f)) {
                apiKey = clipboard.getText()?.text?.trim() ?: apiKey
                success = false
                message = ""
            }
            PinkButton(if (checking) "रुकिए..." else "Check करें", Modifier.weight(1f)) {
                val key = apiKey.trim()
                if (key.isEmpty()) {
                    message = "पहले key डालिए"
                } else if (!checking) {
                    checking = true
                    message = ""
                    checkKey(key) { code ->
                        checking = false
                        if (code == 200) {
                            NeviaKey.save(context, key)
                            success = true
                            message = "✓ बिल्कुल सही!"
                            NeviaVoice.speak(
                                context,
                                key,
                                "बिल्कुल सही! अब मैं पूरी तरह तैयार हूँ।",
                                onError = { message = "✓ Key सही है, पर $it" }
                            )
                        } else {
                            message = if (code == -1) {
                                "Internet check कीजिए"
                            } else {
                                "ये key काम नहीं कर रही, एक बार दोबारा copy कीजिए। ($code)"
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            message,
            color = if (success) Color(0xFF0B7A34) else Plum,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        PinkButton(if (success) "आगे बढ़ें" else "बाद में") {
            NeviaVoice.stop()
            onDone()
        }
    }
}

@Composable
private fun PinkButton(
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
