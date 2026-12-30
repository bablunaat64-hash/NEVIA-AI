package com.rupnath.nevia

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    var muted by rememberSaveable { mutableStateOf(false) }

    // Welcome की आवाज़ (onboard_welcome.wav)
    val voice = rememberOnboardVoice(R.raw.onboard_welcome, muted, 0)

    // आवाज़ पूरी होते ही अपने आप Home
    LaunchedEffect(voice.done) {
        if (voice.done) {
            delay(800L)
            onDone()
        }
    }

    val glow = TextStyle(shadow = Shadow(SpacePink.copy(alpha = 0.7f), Offset.Zero, 28f))

    KeyMusic(muted, if (voice.done) 0.3f else 0.18f)

    KeySpaceBackground(true) {
        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                KeyMuteButton(muted, SpaceText) { muted = !muted }
            }
            Spacer(Modifier.weight(0.5f))
            Text("NEVIA AI", color = SpaceText, fontSize = 48.sp, fontWeight = FontWeight.Bold, style = glow)
            Spacer(Modifier.height(12.dp))
            Text(
                "Your AI companion &\npersonal assistant.",
                color = SpaceSoft,
                fontSize = 20.sp,
                lineHeight = 28.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text("∞", color = SpacePink, fontSize = 110.sp, style = glow)
            KeyCaption(
                "Welcome to Future, Boss!",
                voice.progress,
                highlights = listOf("Future"),
                size = 26
            )
            Spacer(Modifier.weight(1f))
        }
    }
}
