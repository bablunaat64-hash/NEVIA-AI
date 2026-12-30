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

private val SunBlue = Color(0xFF1E9BFF)
private val ThreadBlue = Color(0xFF4FA8FF)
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
        drawRect(Brush.verticalGradient(listOf(Color(0xFF050814), Color(0xFF0A1330), Color(0xFF0B1A3D))))
        stars.forEach { (x, y, z, phase) ->
            val py = (y - t * (0.003f + z * 0.008f)).mod(1f)
            val blink = 0.55f + 0.45f * sin(t * 2f + phase * 40f)
            drawCircle(
                Color(0xFFCFE4FF), (0.4f + z * z * 1.6f).dp.toPx(),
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
        List(110) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    Canvas(modifier) {
        val t = time.value
        val half = size.minDimension / 2f
        val pulse = 1f + 0.06f * sin(t * 2.4f)

        fun point(angle: Float, dist: Float) =
            Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist * 0.9f)

        if (bloom > 0.01f) {
            threads.forEachIndexed { i, (len, curl, phase) ->
                val a = i * 6.2832f / threads.size + t * 0.05f
                val d = half * (0.45f + len * 0.5f) * bloom
                val bend = (curl - 0.5f) * 1.3f + 0.12f * sin(t + phase * 6f)
                val mid = point(a + bend, d * 0.62f)
                val end = point(a + bend * 0.3f, d)
                val path = Path().apply {
                    moveTo(center.x, center.y)
                    quadraticBezierTo(mid.x, mid.y, end.x, end.y)
                }
                drawPath(path, ThreadBlue, alpha = 0.22f * bloom, style = Stroke(0.8.dp.toPx()))
                val blink = 0.5f + 0.5f * sin(t * 3f + phase * 30f)
                drawCircle(Color(0xFFBFE0FF), 1.4.dp.toPx(), end, alpha = blink * bloom)
                if (i % 7 == 0) drawCircle(Spark, 1.8.dp.toPx(), mid, alpha = blink * bloom)
            }
        }

        val glow = half * 0.45f * pulse * (0.6f + 0.4f * power)
        drawCircle(
            Brush.radialGradient(
                listOf(SunBlue.copy(0.9f), SunBlue.copy(0.25f), Color.Transparent), center, glow
            ),
            glow, center
        )
        val core = half * 0.14f * pulse * (0.7f + 0.3f * power)
        drawCircle(
            Brush.radialGradient(listOf(Color.White, Color(0xFF8FD0FF), SunBlue), center, core),
            core, center
        )
    }
}
