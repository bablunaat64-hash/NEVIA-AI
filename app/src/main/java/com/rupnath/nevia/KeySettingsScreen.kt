package com.rupnath.nevia

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.HttpURLConnection
import java.net.URL

private const val KEY_PAGE = "https://aistudio.google.com/apikey"
private const val CHECK_URL = "https://generativelanguage.googleapis.com/v1beta/models"

private val Green = Color(0xFF1B8A3E)
private val Red = Color(0xFFC62828)
private val Amber = Color(0xFFB26A00)

/** 3 डॉट मेनू से खुलने वाली API Key screen */
@Composable
fun KeySettingsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var apiKey by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(NeviaKey.load(context) != null) }
    var status by remember { mutableStateOf(if (saved) "Saved" else "Not Connected") }
    var color by remember { mutableStateOf(if (saved) Green else Red) }

    BackHandler(onBack = onDone)

    fun show(text: String, newColor: Color) {
        status = text
        color = newColor
    }

    fun saveAndTest() {
        if (checking) return
        val typed = apiKey.trim()
        val key = typed.ifEmpty { NeviaKey.load(context).orEmpty() }
        if (key.isEmpty()) {
            show("पहले key डालिए", Red)
            return
        }
        checking = true
        show("जाँच हो रही है...", Amber)
        testKey(key) { code ->
            checking = false
            when (code) {
                200 -> {
                    if (typed.isNotEmpty()) NeviaKey.save(context, typed)
                    saved = true
                    show("Connected", Green)
                }
                -1 -> show("Internet check कीजिए", Red)
                429 -> show("Free limit पूरी हो गई", Amber)
                else -> show("Key काम नहीं कर रही", Red)
            }
        }
    }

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
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onDone)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("API Key", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(6.dp))
                    Text("Key status: $status", color = color, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        Column(Modifier.fillMaxWidth().glass(24).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Key, null, tint = DeepPink)
                Spacer(Modifier.width(8.dp))
                Text("3 आसान Steps", color = Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StepChip(Icons.Rounded.Link, "1. Key बनाएँ", Modifier.weight(1f))
                StepChip(Icons.Rounded.ContentCopy, "2. Copy करें", Modifier.weight(1f))
                StepChip(Icons.Rounded.ContentPaste, "3. Paste करें", Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))

            GradientButton("Get Gemini API Key", trailing = Icons.AutoMirrored.Rounded.OpenInNew) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KEY_PAGE)))
                } catch (e: Exception) {
                    Toast.makeText(context, "Browser नहीं खुला", Toast.LENGTH_SHORT).show()
                }
            }
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    enabled = !checking,
                    singleLine = true,
                    label = { Text("Enter Gemini API Key") },
                    placeholder = { Text(if (saved) "***********" else "AIzaSy...") },
                    visualTransformation =
                        if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row {
                            Icon(
                                if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                "Key दिखाएँ या छिपाएँ",
                                tint = SoftText,
                                modifier = Modifier.clickable { visible = !visible }.padding(8.dp)
                            )
                            Icon(
                                Icons.Rounded.Close,
                                "मिटाएँ",
                                tint = SoftText,
                                modifier = Modifier.clickable { apiKey = "" }.padding(8.dp)
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Plum,
                        unfocusedTextColor = Plum,
                        focusedBorderColor = DeepPink,
                        unfocusedBorderColor = DeepPink,
                        focusedLabelColor = DeepPink,
                        unfocusedLabelColor = SoftText,
                        cursorColor = DeepPink
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(NeonPink, DeepPink)))
                        .clickable(enabled = !checking) {
                            val text = clipboard.getText()?.text?.trim()
                            if (!text.isNullOrEmpty()) apiKey = text
                        }
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text("Paste", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(14.dp))

            GradientButton(
                "Save & Test Connection",
                modifier = Modifier.fillMaxWidth(),
                leading = Icons.Rounded.CheckCircle
            ) { saveAndTest() }
            Spacer(Modifier.height(12.dp))

            Text(
                "Key आपके फ़ोन में encrypt होकर रहती है और सिर्फ़ Google को भेजी जाती है।",
                color = SoftText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(14.dp))

        Column(Modifier.fillMaxWidth().glass(24).padding(16.dp)) {
            Text("Gemini API Information", color = Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            InfoRow(Icons.Rounded.Percent, "Free Tier उपलब्ध", "Google AI Studio की free limit के अंदर")
            InfoRow(Icons.Rounded.Lock, "Encrypted On-Device Storage", "Key फ़ोन में सुरक्षित रहती है")
            InfoRow(Icons.Rounded.Timer, "Quick Test", "Save & Test से connection तुरंत जाँचें")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StepChip(icon: ImageVector, text: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, DeepPink.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(18.dp))
        Text(text, color = Plum, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    trailing: ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(DeepPink, DeepPurple)))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            Icon(leading, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Icon(trailing, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, detail: String) {
    Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Plum, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = SoftText, fontSize = 12.sp)
        }
    }
}

private fun testKey(apiKey: String, result: (Int) -> Unit) {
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
