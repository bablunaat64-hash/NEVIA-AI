package com.rupnath.nevia

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// चुनी हुई आवाज़ phone में save रहती है
object NeviaVoiceChoice {
    private const val PREFS = "nevia_settings"
    private const val KEY = "voice"

    fun get(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: "Kore"

    fun set(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, name).apply()
    }
}

private const val DEMO_TEXT = "नमस्ते Boss, मैं NEVIA हूँ। आपकी क्या मदद करूँ?"

private val femaleVoices = listOf(
    "Kore", "Aoede", "Leda", "Zephyr", "Achernar", "Autonoe", "Callirrhoe", "Despina",
    "Erinome", "Gacrux", "Laomedeia", "Pulcherrima", "Sulafat", "Vindemiatrix"
)

private val maleVoices = listOf(
    "Puck", "Charon", "Fenrir", "Orus", "Achird", "Algenib", "Algieba", "Alnilam",
    "Enceladus", "Iapetus", "Rasalgethi", "Sadachbia", "Sadaltager", "Schedar",
    "Umbriel", "Zubenelgenubi"
)

@Composable
fun VoiceScreen(onBack: () -> Unit, onKey: () -> Unit) {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf(NeviaVoiceChoice.get(context)) }
    var playing by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)
    DisposableEffect(Unit) { onDispose { NeviaVoice.stop() } }

    fun pick(name: String) {
        chosen = name
        NeviaVoiceChoice.set(context, name)
        error = ""
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        playing = name
        NeviaVoice.demo(
            context,
            key,
            DEMO_TEXT,
            name,
            onDone = { playing = "" },
            onError = {
                playing = ""
                error = it
            }
        )
    }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onBack)
            Spacer(Modifier.width(14.dp))
            Text("आवाज़", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (error.isNotEmpty()) error else "नाम पर tap करें: आवाज़ सुनाई देगी और चुन ली जाएगी",
            color = if (error.isNotEmpty()) Color(0xFFC62828) else SoftText,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            listOf("Female" to femaleVoices, "Male" to maleVoices).forEach { (group, names) ->
                item(key = group) {
                    Text(group, color = SoftText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                items(names, key = { it }) { name ->
                    val on = name == chosen
                    val tint = if (on) Color.White else DeepPink
                    SoftCard(on, { pick(name) }) {
                        Icon(
                            if (playing == name) Icons.Rounded.GraphicEq else Icons.Rounded.PlayCircle,
                            null,
                            tint = tint
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            name,
                            color = if (on) Color.White else Plum,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (on) Icon(Icons.Rounded.CheckCircle, "चुनी हुई", tint = Color.White)
                    }
                }
            }
        }
    }
}
