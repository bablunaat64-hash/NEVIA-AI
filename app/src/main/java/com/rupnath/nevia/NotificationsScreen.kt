package com.rupnath.nevia

import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@Composable
fun NotificationsScreen(onBack: () -> Unit, onKey: () -> Unit) {
    val context = LocalContext.current
    var notes by remember { mutableStateOf(NeviaNotificationService.read(context)) }
    var speaking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun stop() {
        NeviaVoice.stop()
        speaking = false
    }

    fun listen() {
        if (speaking) {
            stop()
            return
        }
        val list = notes.orEmpty().take(5)
        if (list.isEmpty()) return
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        // OTP और password वाली notification बोलकर या बाहर नहीं भेजते
        val secret = Regex("(?i)otp|password|पासवर्ड|ओटीपी|verification|code")
        val words = list.joinToString(". ") {
            if (secret.containsMatchIn(it.title + " " + it.text)) {
                "${it.app} से एक private notification"
            } else {
                "${it.app} से, ${it.title}: ${it.text.take(150)}"
            }
        }
        error = ""
        speaking = true
        NeviaVoice.speak(
            context,
            key,
            words,
            onStart = { speaking = true },
            onDone = { speaking = false },
            onError = {
                speaking = false
                error = it
            }
        )
    }

    BackHandler(onBack = onBack)

    DisposableEffect(Unit) {
        val owner = context as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notes = NeviaNotificationService.read(context)
            }
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            stop()
        }
    }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding().padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconBox("वापस") { BackArrowIcon() }.let { it }
            Box(Modifier.clickable(onClick = onBack)) { }
            NoteIcon("back", onBack) { BackArrowIcon() }
            NoteIcon("Refresh") { notes = NeviaNotificationService.read(context) }
            NoteIcon("delete") {
                stop()
                notes = emptyList()
                error = ""
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Notifications", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        if (error.isNotEmpty()) Text(error, color = Plum, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))

        val list = notes
        when {
            list == null -> {
                Text(
                    "Notification Access चालू नहीं है या जुड़ा नहीं है। चालू हो तो एक बार बंद करके फिर चालू करें।",
                    color = Plum,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(12.dp))
                NoteButton("Settings खोलें") {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
            list.isEmpty() -> Text("अभी कोई notification नहीं है, Boss।", color = Plum, fontSize = 15.sp)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list) { note ->
                    Column(Modifier.fillMaxWidth().glass(20).padding(14.dp)) {
                        Text(note.app, color = Plum, fontSize = 12.sp)
                        Text(note.title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(note.text, color = Plum, fontSize = 14.sp, maxLines = 4)
                    }
                }
            }
        }
    }
}

// बटन: आइकन वाला, छिपे हुए नाम (contentDescription) के साथ
@Composable
private fun NoteIcon(label: String, onClick: () -> Unit, icon: @Composable () -> Unit = {
    RefreshIcon()
}) {
    Box(
        Modifier.glass(20).clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        icon()
    }
}

@Composable
private fun NoteButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.glass(20).clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Text(label, color = Plum, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

// ← तीर
@Composable
private fun BackArrowIcon() {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val w2 = 3.dp.toPx()
        drawLine(Plum, Offset(w * 0.85f, h * 0.5f), Offset(w * 0.15f, h * 0.5f), w2, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.15f, h * 0.5f), Offset(w * 0.45f, h * 0.2f), w2, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.15f, h * 0.5f), Offset(w * 0.45f, h * 0.8f), w2, StrokeCap.Round)
    }
}

// डिलीट (कूड़ेदान)
@Composable
private fun DeleteIcon() {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val s = 2.dp.toPx()
        drawLine(Plum, Offset(w * 0.2f, h * 0.25f), Offset(w * 0.8f, h * 0.25f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.4f, h * 0.25f), Offset(w * 0.4f, h * 0.12f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.6f, h * 0.25f), Offset(w * 0.6f, h * 0.12f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.4f, h * 0.12f), Offset(w * 0.6f, h * 0.12f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.28f, h * 0.25f), Offset(w * 0.32f, h * 0.88f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.32f, h * 0.88f), Offset(w * 0.68f, h * 0.88f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.68f, h * 0.88f), Offset(w * 0.72f, h * 0.25f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.44f, h * 0.4f), Offset(w * 0.44f, h * 0.78f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.56f, h * 0.4f), Offset(w * 0.56f, h * 0.78f), s, StrokeCap.Round)
    }
}

// रिफ्रेश (गोल तीर)
@Composable
private fun RefreshIcon() {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val s = 2.5.dp.toPx()
        drawArc(
            color = Plum,
            startAngle = -60f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.15f, h * 0.15f),
            size = Size(w * 0.7f, h * 0.7f),
            style = Stroke(width = s, cap = StrokeCap.Round)
        )
        drawLine(Plum, Offset(w * 0.85f, h * 0.15f), Offset(w * 0.85f, h * 0.4f), s, StrokeCap.Round)
        drawLine(Plum, Offset(w * 0.85f, h * 0.15f), Offset(w * 0.6f, h * 0.15f), s, StrokeCap.Round)
    }
}
