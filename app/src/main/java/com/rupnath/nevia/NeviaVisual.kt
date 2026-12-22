package com.rupnath.nevia

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.*

enum class NeviaState { Idle, Listening, Thinking, Speaking, Error }

private val VPink = Color(0xFFEC4CCB)
private val VPurple = Color(0xFF7138E8)
private val VDeep = Color(0xFF4B2BBE)
private val VCyan = Color(0xFF42D9FF)
private val VNight = Color(0xFF24106B)
private val VWarn = Color(0xFFFFB347)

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
    val accent = if (state == NeviaState.Error) VWarn else VPink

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

    Canvas(modifier) {
        if (size.minDimension <= 0f) return@Canvas
        val r = min(size.height * 0.36f, size.width * 0.26f)
        val c = center
        val pulse = 1f + 0.04f * power * sin(time * 3f)

        // बाहर की हल्की चमक
        drawCircle(
            Brush.radialGradient(
                listOf(accent.copy(alpha = 0.2f + 0.25f * power), Color.Transparent),
                center = c, radius = r * 1.6f * pulse
            ),
            radius = r * 1.6f * pulse, center = c
        )

        // बिंदुओं वाला घूमता गोला
        rotate(time * 8f, c) {
            drawCircle(
                color = VPurple.copy(alpha = 0.5f), radius = r * 1.34f, center = c,
                style = Stroke(
                    width = 2.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 7.dp.toPx()))
                )
            )
            drawCircle(VPurple, 3.dp.toPx(), Offset(c.x + r * 1.34f, c.y))
            drawCircle(VPink, 2.dp.toPx(), Offset(c.x, c.y - r * 1.34f))
        }
        drawCircle(accent.copy(alpha = 0.35f), r * 1.14f * pulse, c, style = Stroke(1.5.dp.toPx()))

        // दोनों तरफ waveform
        val start = r * 1.5f
        val gap = (size.width / 2f - start) / 7f
        val shape = floatArrayOf(0.3f, 0.6f, 0.45f, 1f, 0.7f, 0.4f, 0.2f)
        if (gap > 0f) shape.forEachIndexed { i, level ->
            val move = 0.5f + 0.5f * abs(sin(time * 4f + i * 0.9f))
            val half = 3.dp.toPx() + r * 0.3f * level * (0.4f + power * move)
            for (side in listOf(-1f, 1f)) {
                val x = c.x + side * (start + gap * i)
                drawLine(
                    VPurple.copy(alpha = 0.85f), Offset(x, c.y - half), Offset(x, c.y + half),
                    strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round
                )
            }
        }

        // मुख्य गोला
        val body = r * pulse
        drawCircle(
            Brush.radialGradient(
                0f to VDeep, 0.45f to VNight, 0.8f to VPurple, 1f to accent,
                center = c, radius = body
            ),
            radius = body, center = c
        )
        drawCircle(
            Brush.sweepGradient(listOf(accent, VPurple, VCyan, Color.White, accent), center = c),
            radius = body, center = c, style = Stroke(3.dp.toPx())
        )

        // अंदर की लहरें
        listOf(VCyan, accent, Color.White).forEachIndexed { index, color ->
            val wave = Path()
            for (step in 0..60) {
                val t = step / 60f
                val x = c.x - body * 0.95f + body * 1.9f * t
                val height = r * (0.08f + 0.26f * power) * sin(PI.toFloat() * t)
                val y = c.y + height * sin(t * 9f + time * 4f + index * 2.1f)
                if (step == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
            }
            drawPath(wave, color.copy(alpha = 0.3f), style = Stroke(7.dp.toPx()))
            drawPath(wave, color, style = Stroke(2.dp.toPx()))
        }
        val flash = r * 0.3f * (1f + 0.25f * power * sin(time * 5f))
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White, accent.copy(alpha = 0.4f), Color.Transparent),
                center = c, radius = flash
            ),
            radius = flash, center = c
        )

        // दो तिरछी चमकदार rings
        val ring = Size(r * 2.7f, r * 0.75f)
        val corner = Offset(c.x - ring.width / 2f, c.y - ring.height / 2f)
        val glow = Brush.horizontalGradient(
            listOf(VCyan, VPurple, accent, Color.White),
            startX = corner.x, endX = corner.x + ring.width
        )
        listOf(-18f, 12f).forEachIndexed { index, tilt ->
            rotate(tilt + 4f * sin(time + index * 2f), c) {
                drawOval(glow, corner, ring, alpha = 0.25f, style = Stroke(7.dp.toPx()))
                drawOval(glow, corner, ring, style = Stroke(2.dp.toPx()))
                val angle = time * (if (index == 0) 1.6f else -1.2f)
                val dot = Offset(
                    c.x + ring.width / 2f * cos(angle),
                    c.y + ring.height / 2f * sin(angle)
                )
                drawCircle(accent.copy(alpha = 0.4f), 7.dp.toPx(), dot)
                drawCircle(Color.White, 3.dp.toPx(), dot)
            }
        }
    }
}
