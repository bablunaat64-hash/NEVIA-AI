package com.rupnath.nevia

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var muted by rememberSaveable { mutableStateOf(false) }

    // आवाज़ की file न हो तो भी screen चलेगी
    val res = context.resources.getIdentifier("onboard_welcome", "raw", context.packageName)
    if (res != 0) rememberOnboardVoice(res, muted, 0)

    val glow = TextStyle(shadow = Shadow(SpacePink.copy(alpha = 0.7f), Offset.Zero, 28f))

    KeyMusic(muted, 0.3f)

    KeySpaceBackground(true) {
        // नीचे चमकता planet
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.width * 1.3f
            val center = Offset(size.width / 2f, size.height * 0.74f + radius)
            drawCircle(SpacePink, radius, center, alpha = 0.10f, style = Stroke(70.dp.toPx()))
            drawCircle(SpacePurple, radius, center, alpha = 0.25f, style = Stroke(32.dp.toPx()))
            drawCircle(SpaceBlue, radius, center, alpha = 0.45f, style = Stroke(12.dp.toPx()))
            drawCircle(SpacePink, radius, center, style = Stroke(2.dp.toPx()))
        }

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
                textAlign = TextAlign.Center
            )
            Text("∞", color = SpacePink, fontSize = 110.sp, style = glow)
            Text(
                "Welcome to Future, Boss!",
                color = SpaceText,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(1f))
            KeyPill(
                "Let's go  ›",
                Brush.horizontalGradient(listOf(Color(0xFFC800F0), Color(0xFF5A10E0), Color(0xFF0090FF))),
                onClick = onDone
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
