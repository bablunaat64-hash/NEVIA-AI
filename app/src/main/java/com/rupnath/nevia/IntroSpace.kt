package com.rupnath.nevia

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val SunColor = Color(0xFF9B4DFF)
private val ThreadColor = Color(0xFFD27BFF)
private val ThreadTeal = Color(0xFF45E0D0)
private val Spark = Color(0xFFFFD27A)

// स्क्रीन खुलने से अब तक के second (animation के लिए)
@Composable
fun rememberIntroTime(): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time.floatValue = (it - start) / 1_000_000_000f }
    }
    return time
}

// गहरा नीला अंतरिक्ष और तैरते कण
@Composable
fun IntroSky(modifier: Modifier, time: State<Float>) {
    val stars = remember {
        val r = Random(7)
        List(220) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    Canvas(modifier) {
        val t = time.value
        drawRect(Brush.verticalGradient(listOf(Color(0xFF08040F), Color(0xFF160A2C), Color(0xFF1F0E3A))))
        stars.forEach { (x, y, z, phase) ->
            val py = (y - t * (0.003f + z * 0.008f)).mod(1f)
            val blink = 0.55f + 0.45f * sin(t * 2f + phase * 40f)
            drawCircle(
                Color(0xFFEBDDFF), (0.4f + z * z * 1.6f).dp.toPx(),
                Offset(x * size.width, py * size.height), alpha = blink * (0.25f + z * 0.6f)
            )
        }
    }
}

// बीच का सूरज; bloom = धागों वाला जाल (0 से 1)
@Composable
fun IntroSun(modifier: Modifier, power: Float, bloom: Float, time: State<Float>) {
    val threads = remember {
        val r = Random(21)
        List(150) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    Canvas(modifier) {
        val t = time.value
        val half = size.minDimension / 2f
        val pulse = 1f + 0.1f * sin(t * 2.4f)

        fun point(angle: Float, dist: Float) =
            Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist * 0.9f)

        // सूरज से बाहर जाती लहरें (हर screen पर)
        for (k in 0 until 3) {
            val w = (t * 0.28f + k / 3f) % 1f
            drawCircle(
                ThreadColor, half * (0.14f + w * 0.8f), center,
                alpha = (1f - w) * 0.45f * power, style = Stroke(1.2.dp.toPx())
            )
        }

        if (bloom > 0.01f) {
            threads.forEachIndexed { i, (len, curl, phase) ->
                val a = i * 6.2832f / threads.size + t * if (i % 2 == 0) 0.16f else -0.1f
                val d = half * (0.45f + len * 0.55f) * bloom * (1f + 0.07f * sin(t * 1.7f + phase * 6f))
                val bend = (curl - 0.5f) * 1.4f + 0.35f * sin(t * 1.3f + phase * 6f)
                val mid = point(a + bend, d * 0.62f)
                val end = point(a + bend * 0.3f, d)
                val color = if (i % 3 == 0) ThreadTeal else ThreadColor
                val path = Path().apply {
                    moveTo(center.x, center.y)
                    quadraticBezierTo(mid.x, mid.y, end.x, end.y)
                }
                drawPath(path, color, alpha = 0.38f * bloom, style = Stroke(1.dp.toPx()))
                val blink = 0.5f + 0.5f * sin(t * 4f + phase * 30f)
                drawCircle(color, 2.dp.toPx(), end, alpha = blink * bloom)
                // धागे पर बहती रोशनी
                if (i % 3 == 1) {
                    val q = (t * 0.55f + phase) % 1f
                    val u = 1f - q
                    val flow = Offset(
                        u * u * center.x + 2f * u * q * mid.x + q * q * end.x,
                        u * u * center.y + 2f * u * q * mid.y + q * q * end.y
                    )
                    drawCircle(Spark, 2.dp.toPx(), flow, alpha = bloom * u)
                }
            }
        }

        // घूमते हुए कण
        for (k in 0 until 24) {
            val a = k * 6.2832f / 24f + t * 0.7f
            drawCircle(
                if (k % 2 == 0) ThreadTeal else ThreadColor, (1.2f + k % 3).dp.toPx(),
                point(a, half * 0.27f * pulse), alpha = 0.8f * power
            )
        }

        val glow = half * 0.5f * pulse * (0.6f + 0.4f * power)
        drawCircle(
            Brush.radialGradient(
                listOf(SunColor.copy(0.9f), SunColor.copy(0.25f), Color.Transparent), center, glow
            ),
            glow, center
        )
        val core = half * 0.15f * pulse * (0.7f + 0.3f * power)
        drawCircle(
            Brush.radialGradient(listOf(Color.White, Color(0xFFF0B0FF), SunColor), center, core),
            core, center
        )
    }
}
