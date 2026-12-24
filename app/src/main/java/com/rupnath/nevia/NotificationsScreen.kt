package com.rupnath.nevia

import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
            NoteButton("वापस", onBack)
            NoteButton("Refresh") { notes = NeviaNotificationService.read(context) }
            NoteButton(if (speaking) "रोकें" else "सुनाओ") { listen() }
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

@Composable
private fun NoteButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.glass(20).clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Text(label, color = Plum, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
