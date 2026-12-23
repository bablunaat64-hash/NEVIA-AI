package com.rupnath.nevia

import android.media.MediaPlayer
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.cos
import kotlin.math.sin

val OnboardLavender = Color(0xFFC4B5FD)
val OnboardPurple = Color(0xFF9B3DFF)
val OnboardBlue = Color(0xFF3DA5FF)
val OnboardPink = Color(0xFFE040FB)

class OnboardVoice {
    var progress by mutableFloatStateOf(0f)
    var done by mutableStateOf(false)
    var player: MediaPlayer? = null
}

@Composable
fun rememberOnboardVoice(res: Int, muted: Boolean, replay: Int): OnboardVoice {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val voice = remember(res, replay) { OnboardVoice() }

    DisposableEffect(voice) {
        val mp: MediaPlayer? = MediaPlayer.create(context, res)
        voice.player = mp
        if (mp == null) {
            voice.done = true
        } else {
            mp.setOnCompletionListener {
                voice.progress = 1f
                voice.done = true
            }
            mp.start()
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && mp?.isPlaying == true) mp.pause()
            if (event == Lifecycle.Event.ON_RESUME && !voice.done) mp?.start()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            voice.player = null
            mp?.release()
        }
    }
    LaunchedEffect(voice, muted) {
        val v = if (muted) 0f else 1f
        voice.player?.setVolume(v, v)
    }
    LaunchedEffect(voice) {
        while (!voice.done) {
            withFrameNanos { }
            val mp = voice.player ?: continue
            val total = mp.duration
            if (total > 0) voice.progress = mp.currentPosition.toFloat() / total
        }
    }
    return voice
}

@Composable
fun OnboardOrb(modifier: Modifier, power: Float, nameSize: Int = 38) {
    val t = rememberInfiniteTransition(label = "orb")
    val spin by t.animateFloat(
        0f, 360f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "spin"
    )
    val pulse by t.animateFloat(
        0.96f, 1.04f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "pulse"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val ringR = r * 0.58f * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(OnboardPurple.copy(0.6f * power), OnboardBlue.copy(0.2f * power), Color.Transparent),
                    center, r
                ),
                radius = r, center = center
            )
            drawLine(
                brush = Brush.verticalGradient(listOf(Color.Transparent, OnboardBlue, Color.Transparent)),
                start = Offset(center.x, 0f), end = Offset(center.x, size.height),
                strokeWidth = 3.dp.toPx(), alpha = power
            )
            // नीचे चमकता platform
            val py = center.y + r * 0.82f
            for (k in 1..3) {
                val w = r * 0.3f * k * pulse
                drawOval(
                    color = if (k == 2) OnboardPurple else OnboardBlue,
                    topLeft = Offset(center.x - w, py - w * 0.16f),
                    size = Size(w * 2, w * 0.32f),
                    alpha = power * (1f - k * 0.2f),
                    style = Stroke(2.dp.toPx())
                )
            }
            // घूमती elliptical rings
            listOf(-18f to OnboardPink, 16f to OnboardBlue, 0f to OnboardPurple).forEach { (tilt, c) ->
                rotate(tilt) {
                    val w = r * 0.92f
                    val h = r * 0.27f
                    drawOval(
                        c, Offset(center.x - w, center.y - h), Size(w * 2, h * 2),
                        alpha = 0.7f * power, style = Stroke(2.dp.toPx())
                    )
                    val a = Math.toRadians((spin + tilt * 5).toDouble())
                    drawCircle(
                        Color.White, 3.dp.toPx(),
                        Offset(center.x + w * cos(a).toFloat(), center.y + h * sin(a).toFloat()),
                        alpha = power
                    )
                }
            }
            drawCircle(Color.Black, ringR, center)
            rotate(spin) {
                val sweep = Brush.sweepGradient(
                    listOf(OnboardPink, OnboardPurple, OnboardBlue, Color(0xFF42D9FF), OnboardPink),
                    center
                )
                for ((width, a) in listOf(24f to 0.12f, 13f to 0.3f, 6f to 0.95f)) {
                    drawCircle(sweep, ringR, center, alpha = a * power, style = Stroke(width.dp.toPx()))
                }
            }
            drawCircle(Color.White, ringR, center, alpha = 0.8f * power, style = Stroke(1.5.dp.toPx()))
            // particles
            for (k in 0 until 24) {
                val a = Math.toRadians((k * 15f + spin * 0.5f).toDouble())
                val d = r * (0.68f + (k % 5) * 0.07f)
                drawCircle(
                    if (k % 2 == 0) OnboardPink else OnboardBlue,
                    (1f + k % 3).dp.toPx(),
                    Offset(center.x + d * cos(a).toFloat(), center.y + d * sin(a).toFloat()),
                    alpha = 0.7f * power
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val white = Color.White.copy(alpha = power)
            Text("NEVIA", color = white, fontSize = nameSize.sp, fontWeight = FontWeight.Bold)
            Text("AI", color = white, fontSize = (nameSize * 0.6f).sp, fontWeight = FontWeight.Bold)
            Text("∞", color = OnboardPink.copy(alpha = power), fontSize = (nameSize * 0.9f).sp)
        }
    }
}

@Composable
fun OnboardCaption(text: String, progress: Float) {
    val count = (progress * text.length).toInt().coerceIn(0, text.length)
    Text(
        text = text.take(count),
        color = OnboardLavender,
        textAlign = TextAlign.Center,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        style = TextStyle(shadow = Shadow(OnboardPurple, Offset.Zero, 14f))
    )
}
