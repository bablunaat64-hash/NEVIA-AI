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

// नाम पुराना है, पर अब यह गहरे नीले text का रंग है
val OnboardLavender = Color(0xFF1A1064)
val OnboardPurple = Color(0xFF5B1FE0)
val OnboardBlue = Color(0xFF2F6BFF)
val OnboardPink = Color(0xFFE040FB)
private val OnboardCyan = Color(0xFF22D3FF)
private val OnboardCore = Color(0xFF12064A)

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
fun OnboardOrb(
    modifier: Modifier,
    power: Float,
    nameSize: Int = 38,
    showName: Boolean = true,
    check: Boolean = false
) {
    val t = rememberInfiniteTransition(label = "orb")
    val spin by t.animateFloat(
        0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin"
    )
    val pulse by t.animateFloat(
        0.97f, 1.03f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "pulse"
    )
    val rise by t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "rise"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val cx = center.x
            val cy = center.y
            val ringR = r * 0.58f * pulse
            val py = cy + r * 0.82f

            // पीछे की चमक
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(OnboardPink.copy(0.28f * power), OnboardPurple.copy(0.14f * power), Color.Transparent),
                    center, r * 1.15f
                ),
                radius = r * 1.15f, center = center
            )

            // ऊपर से नीचे रोशनी की लकीरें
            for (k in -3..3) {
                val x = cx + k * r * 0.07f
                drawLine(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, if (k % 2 == 0) OnboardBlue else OnboardPurple, Color.Transparent)
                    ),
                    start = Offset(x, 0f), end = Offset(x, size.height),
                    strokeWidth = if (k == 0) 3.dp.toPx() else 1.dp.toPx(),
                    alpha = power * if (k == 0) 0.7f else 0.3f
                )
            }

            // नीचे चमकता platform
            drawOval(
                brush = Brush.radialGradient(
                    listOf(OnboardCyan.copy(0.6f * power), OnboardPurple.copy(0.2f * power), Color.Transparent),
                    Offset(cx, py), r * 0.6f
                ),
                topLeft = Offset(cx - r * 0.6f, py - r * 0.14f),
                size = Size(r * 1.2f, r * 0.28f)
            )
            for (k in 1..5) {
                val w = r * 0.21f * k * pulse
                val color = if (k % 2 == 0) OnboardPurple else OnboardBlue
                val topLeft = Offset(cx - w, py - w * 0.16f)
                val oval = Size(w * 2, w * 0.32f)
                drawOval(color, topLeft, oval, alpha = power * 0.15f, style = Stroke(7.dp.toPx()))
                drawOval(color, topLeft, oval, alpha = power * (1f - k * 0.12f), style = Stroke(1.5.dp.toPx()))
            }

            // घूमती elliptical rings
            listOf(-18f to OnboardPink, 16f to OnboardBlue, 4f to OnboardPurple).forEachIndexed { i, (tilt, c) ->
                rotate(tilt) {
                    val w = r * (0.98f - i * 0.05f)
                    val h = r * (0.28f - i * 0.03f)
                    val topLeft = Offset(cx - w, cy - h)
                    val oval = Size(w * 2, h * 2)
                    drawOval(c, topLeft, oval, alpha = 0.18f * power, style = Stroke(8.dp.toPx()))
                    drawOval(c, topLeft, oval, alpha = 0.85f * power, style = Stroke(1.8.dp.toPx()))
                    val a = Math.toRadians((spin * 2 + i * 120f).toDouble())
                    val dot = Offset(cx + w * cos(a).toFloat(), cy + h * sin(a).toFloat())
                    drawCircle(c, 8.dp.toPx(), dot, alpha = 0.4f * power)
                    drawCircle(Color.White, 3.dp.toPx(), dot, alpha = power)
                }
            }

            // बीच का core
            drawCircle(OnboardCore, ringR, center)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.Transparent, Color.Transparent, OnboardPurple.copy(0.8f * power)),
                    center, ringR
                ),
                radius = ringR, center = center
            )
            rotate(spin) {
                val sweep = Brush.sweepGradient(
                    listOf(OnboardPink, OnboardPurple, OnboardBlue, OnboardCyan, OnboardPink),
                    center
                )
                for ((width, a) in listOf(28f to 0.12f, 15f to 0.3f, 7f to 0.95f)) {
                    drawCircle(sweep, ringR, center, alpha = a * power, style = Stroke(width.dp.toPx()))
                }
            }
            drawCircle(Color.White, ringR, center, alpha = 0.85f * power, style = Stroke(1.5.dp.toPx()))
            drawCircle(OnboardBlue, ringR * 0.86f, center, alpha = 0.45f * power, style = Stroke(1.dp.toPx()))
            drawCircle(OnboardPurple, ringR * 1.17f, center, alpha = 0.4f * power, style = Stroke(1.dp.toPx()))

            // particles (टिमटिमाते)
            for (k in 0 until 40) {
                val a = Math.toRadians((k * 67f + spin).toDouble())
                val d = r * (0.66f + (k % 7) * 0.065f)
                val twinkle = 0.55f + 0.45f * sin(Math.toRadians((spin * 4 + k * 37f).toDouble())).toFloat()
                drawCircle(
                    if (k % 2 == 0) OnboardPink else OnboardBlue,
                    (0.8f + k % 3 * 0.8f).dp.toPx(),
                    Offset(cx + d * cos(a).toFloat(), cy + d * sin(a).toFloat()),
                    alpha = twinkle * power
                )
            }
            // platform से ऊपर उठते कण
            for (k in 0 until 14) {
                val p = (rise + k / 14f) % 1f
                val x = cx + ((k * 37) % 100 - 50) / 100f * r * 0.8f
                drawCircle(
                    OnboardCyan, 1.5.dp.toPx(),
                    Offset(x, py - p * r * 0.55f),
                    alpha = (1f - p) * power
                )
            }

            // S5 का check mark
            if (check) {
                val cr = ringR * 0.6f
                drawCircle(OnboardCyan, cr, center, alpha = 0.25f * power, style = Stroke(10.dp.toPx()))
                drawCircle(OnboardCyan, cr, center, alpha = power, style = Stroke(3.dp.toPx()))
                val tick = Path().apply {
                    moveTo(cx - cr * 0.45f, cy)
                    lineTo(cx - cr * 0.1f, cy + cr * 0.35f)
                    lineTo(cx + cr * 0.5f, cy - cr * 0.3f)
                }
                drawPath(
                    tick, OnboardCyan, alpha = 0.35f * power,
                    style = Stroke(20.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    tick, Color.White, alpha = power,
                    style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
        if (showName && !check) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val style = TextStyle(shadow = Shadow(OnboardPink, Offset.Zero, 24f))
                val white = Color.White.copy(alpha = power)
                Text("NEVIA", color = white, fontSize = nameSize.sp, fontWeight = FontWeight.Bold, style = style)
                Text("AI", color = white, fontSize = (nameSize * 0.6f).sp, fontWeight = FontWeight.Bold, style = style)
                Text("∞", color = OnboardPink.copy(alpha = power), fontSize = (nameSize * 0.9f).sp, style = style)
            }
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
        fontWeight = FontWeight.SemiBold
    )
}
