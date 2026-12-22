package com.rupnath.nevia

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class NeviaState { Idle, Listening, Thinking, Speaking, Error }

private val VPink = Color(0xFFFF2BD6)
private val VMagenta = Color(0xFFF000B8)
private val VPurple = Color(0xFF8B35FF)
private val VBlue = Color(0xFF38BDF8)
private val VPlum = Color(0xFF160820)
private val VWarn = Color(0xFFFFB347)

private class Spark(val angle: Float, val distance: Float, val speed: Float, val size: Float)

@Composable
fun NeviaVisual(modifier: Modifier, state: NeviaState = NeviaState.Idle) {
    val speed = when (state) {
        NeviaState.Idle -> 0.6f
        NeviaState.Listening -> 1.2f
        NeviaState.Thinking -> 2.4f
        NeviaState.Speaking -> 1.6f
        NeviaState.Error -> 0.35f
    }
    val power = when (state) {
        NeviaState.Idle -> 0.45f
        NeviaState.Listening -> 1f
        NeviaState.Thinking -> 0.7f
        NeviaState.Speaking -> 0.9f
        NeviaState.Error -> 0.3f
    }
    val main = if (state == NeviaState.Error) VWarn else VPink

    val currentSpeed by rememberUpdatedState(speed)
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) time += (now - last) / 1_000_000_000f * currentSpeed
                last = now
            }
        }
    }

    val sparks = remember {
        val random = Random(7)
        List(60) {
            Spark(
                angle = random.nextFloat() * 2f * PI.toFloat(),
                distance = 0.75f + random.nextFloat() * 0.65f,
                speed = 0.15f + random.nextFloat() * 0.5f,
                size = 0.6f + random.nextFloat() * 1.6f
            )
        }
    }

    Canvas(modifier) {
        if (size.minDimension <= 0f) return@Canvas
        val r = min(size.height * 0.36f, size.width * 0.26f)
        val c = center
        val pulse = 1f + 0.05f * power * sin(time * 3f)

        // Bahar ki chamak
        drawCircle(
            Brush.radialGradient(
                listOf(main.copy(alpha = 0.35f + 0.25f * power), Color.Transparent),
                center = c,
                radius = r * 1.6f * pulse
            ),
            radius = r * 1.6f * pulse,
            center = c
        )

        // Dono taraf sound waves
        val start = r * 1.45f
        val gap = (size.width / 2f - start) / 8f
        if (gap > 0f) {
            for (i in 0 until 8) {
                val half = 3.dp.toPx() +
                    r * 0.32f * power * (1f - i / 10f) * abs(sin(time * 4f + i * 0.9f))
                for (side in listOf(-1f, 1f)) {
                    val x = c.x + side * (start + gap * i)
                    drawLine(
                        color = main.copy(alpha = 0.9f - i * 0.08f),
                        start = Offset(x, c.y - half),
                        end = Offset(x, c.y + half),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Beech ka roshni wala gola
        drawCircle(
            Brush.radialGradient(
                listOf(VMagenta.copy(alpha = 0.85f), VPurple.copy(alpha = 0.55f), VPlum),
                center = c,
                radius = r * pulse
            ),
            radius = r * pulse,
            center = c
        )
        val flash = r * 0.45f * (1f + 0.25f * power * sin(time * 5f))
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.9f), main.copy(alpha = 0.4f), Color.Transparent),
                center = c,
                radius = flash
            ),
            radius = flash,
            center = c
        )

        // Andar ki voice waves
        listOf(Color.White, VBlue, main).forEachIndexed { index, color ->
            val wave = Path()
            for (step in 0..60) {
                val t = step / 60f
                val x = c.x - r * 0.9f + r * 1.8f * t
                val height = r * (0.08f + 0.28f * power) * sin(PI.toFloat() * t)
                val y = c.y + height * sin(t * 10f + time * 4f + index * 2.1f)
                if (step == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
            }
            drawPath(wave, color.copy(alpha = 0.8f), style = Stroke(width = 2.dp.toPx()))
        }

        // Ghoomti orbital rings aur roshni ki lakeeren
        val colors = listOf(main, VPurple, VBlue, VMagenta)
        colors.forEachIndexed { index, color ->
            val width = r * (2.7f - index * 0.14f)
            val height = r * (0.65f + index * 0.22f)
            val direction = if (index % 2 == 0) 1f else -1f
            val topLeft = Offset(c.x - width / 2f, c.y - height / 2f)
            val ring = Size(width, height)

            rotate(index * 45f - 20f + time * 8f * direction, c) {
                drawOval(
                    color = color.copy(alpha = 0.3f),
                    topLeft = topLeft,
                    size = ring,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                val head = (time * 90f * direction + index * 90f) % 360f
                for (part in 0 until 6) {
                    drawArc(
                        color = color.copy(alpha = 1f - part * 0.16f),
                        startAngle = head - direction * part * 14f,
                        sweepAngle = -direction * 14f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = ring,
                        style = Stroke(width = (4f - part * 0.5f).dp.toPx())
                    )
                }
                val radians = head * PI.toFloat() / 180f
                drawCircle(
                    color = Color.White,
                    radius = 3.dp.toPx(),
                    center = Offset(
                        c.x + width / 2f * cos(radians),
                        c.y + height / 2f * sin(radians)
                    )
                )
            }
        }

        // Udte particles
        sparks.forEach { spark ->
            val angle = spark.angle + time * spark.speed
            val distance = r * spark.distance
            drawCircle(
                color = Color.White.copy(alpha = 0.3f + 0.6f * abs(sin(angle * 3f))),
                radius = spark.size.dp.toPx(),
                center = Offset(c.x + distance * cos(angle), c.y + distance * sin(angle))
            )
        }
    }
}
