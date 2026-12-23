package com.rupnath.nevia

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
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
    var replay by remember { mutableIntStateOf(0) }

    // आवाज़ की file न हो तो भी screen चलेगी
    val res = context.resources.getIdentifier("onboard_welcome", "raw", context.packageName)
    if (res != 0) rememberOnboardVoice(res, muted, replay)

    val glow = TextStyle(shadow = Shadow(OnboardPurple, Offset.Zero, 28f))

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // नीचे चमकता planet
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.width * 1.3f
            val center = Offset(size.width / 2f, size.height * 0.74f + radius)
            drawCircle(OnboardPurple, radius, center, alpha = 0.12f, style = Stroke(70.dp.toPx()))
            drawCircle(OnboardBlue, radius, center, alpha = 0.25f, style = Stroke(32.dp.toPx()))
            drawCircle(OnboardBlue, radius, center, alpha = 0.6f, style = Stroke(12.dp.toPx()))
            drawCircle(Color.White, radius, center, style = Stroke(2.dp.toPx()))
        }

        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth()) {
                WelcomeMute(muted) { muted = !muted }
            }
            Spacer(Modifier.weight(0.5f))
            Text("NEVIA AI", color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold, style = glow)
            Spacer(Modifier.height(12.dp))
            Text(
                "Your AI companion &\npersonal assistant.",
                color = OnboardLavender,
                fontSize = 20.sp,
                lineHeight = 28.sp,
                textAlign = TextAlign.Center
            )
            Text("∞", color = OnboardPink, fontSize = 110.sp, style = glow)
            Text(
                "Welcome to Future, Boss!",
                color = OnboardLavender,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                style = glow
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(30.dp))
                    .background(Brush.horizontalGradient(listOf(OnboardPurple, Color(0xFF4B00E0))))
                    .clickable(onClick = onDone)
                    .padding(horizontal = 56.dp, vertical = 16.dp)
            ) {
                Text("Let's go  ›", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.size(48.dp).clickable { replay++ },
                    contentAlignment = Alignment.Center
                ) {
                    Text("↺", color = Color.White, fontSize = 32.sp)
                }
            }
        }
    }
}

@Composable
private fun WelcomeMute(muted: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).clickable(onClick = onClick),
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
            drawPath(speaker, Color.White)
            val line = 2.5.dp.toPx()
            if (muted) {
                drawLine(Color.White, Offset(w * 0.65f, h * 0.35f), Offset(w * 0.95f, h * 0.65f), line, StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.95f, h * 0.35f), Offset(w * 0.65f, h * 0.65f), line, StrokeCap.Round)
            } else {
                drawArc(
                    Color.White, -45f, 90f, false,
                    topLeft = Offset(w * 0.3f, h * 0.2f),
                    size = Size(w * 0.6f, h * 0.6f),
                    style = Stroke(line, cap = StrokeCap.Round)
                )
            }
        }
    }
}
