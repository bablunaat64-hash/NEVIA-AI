package com.rupnath.nevia

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun join(vararg parts: String): String =
    parts.filter { it.isNotBlank() }.joinToString(" ")

// app के अंदर ही सुनने वाला box
@Composable
fun VoiceBar(
    startText: String,
    onStop: (String) -> Unit,
    onCancel: () -> Unit,
    onSend: (String) -> Unit
) {
    val context = LocalContext.current
    val base = remember { startText }
    var committed by remember { mutableStateOf("") }
    var partial by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val levels = remember { mutableStateListOf<Float>().apply { repeat(28) { add(0f) } } }
    var allowed by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        allowed = granted
        if (!granted) error = "Mic की permission नहीं मिली"
    }

    LaunchedEffect(Unit) {
        if (!allowed) permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(allowed) {
        val handler = Handler(Looper.getMainLooper())
        var recognizer: SpeechRecognizer? = null
        var alive = true
        var silent = 0
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)

        fun best(data: Bundle?): String =
            data?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

        fun start() {
            if (!alive) return
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}

                    override fun onRmsChanged(rmsdB: Float) {
                        levels.removeAt(0)
                        levels.add(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val heard = best(partialResults)
                        if (heard.isNotBlank()) partial = heard
                    }

                    override fun onResults(results: Bundle?) {
                        silent = 0
                        committed = join(committed, best(results).ifBlank { partial })
                        partial = ""
                        handler.postDelayed({ start() }, 250)
                    }

                    override fun onError(code: Int) {
                        committed = join(committed, partial)
                        partial = ""
                        val quiet = code == SpeechRecognizer.ERROR_NO_MATCH ||
                            code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                        if (quiet && silent < 4) {
                            silent++
                            handler.postDelayed({ start() }, 400)
                        } else {
                            error = if (quiet) "आवाज़ नहीं आई" else "सुन नहीं पाई (error $code)"
                        }
                    }
                })
                startListening(intent)
            }
        }

        if (allowed) {
            if (SpeechRecognizer.isRecognitionAvailable(context)) start()
            else error = "इस phone में voice input नहीं मिला"
        }

        onDispose {
            alive = false
            handler.removeCallbacksAndMessages(null)
            recognizer?.destroy()
        }
    }

    val heard = join(base, committed, partial)

    Column(Modifier.fillMaxWidth().glass(29).padding(12.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(max = 120.dp).verticalScroll(rememberScrollState())) {
            Text(
                heard.ifBlank { "सुन रही हूँ..." },
                color = if (heard.isBlank()) SoftText else Plum,
                fontSize = 15.sp
            )
        }
        if (error.isNotEmpty()) {
            Text(
                error,
                color = if (NeviaTheme.current.dark) Color(0xFFFF8A80) else Color(0xFFC62828),
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .border(1.5.dp, CardBorder, CircleShape)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Close, "रद्द करें", tint = DeepPink) }
            Row(
                Modifier.weight(1f).height(40.dp).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                levels.forEach { level ->
                    Box(
                        Modifier.width(3.dp).height((4 + level * 32).dp)
                            .clip(CircleShape).background(DeepPink)
                    )
                }
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .border(1.5.dp, CardBorder, CircleShape)
                    .clickable { onStop(heard) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Stop, "रोकें", tint = DeepPink) }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(46.dp).clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(DeepPink, DeepPurple)))
                    .clickable { onSend(heard) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Rounded.Send, "भेजें", tint = Color.White) }
        }
    }
}
