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

private val VPink = Color(0xFFF23CF5)
private val VViolet = Color(0xFF5A1FE0)
private val VBlue = Color(0xFF1B2BD6)
private val VCyan = Color(0xFF12D6FF)
private val VNight = Color(0xFF0B0552)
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
        val r = min(size.height * 0.36f, size.width * 0.25f)
        val c = center
        val body = r * (1f + 0.04f * power * sin(time * 3f))

        // चमक और सफ़ेद घेरे
        drawCircle(
            Brush.radialGradient(
                listOf(accent.copy(alpha = 0.3f + 0.25f * power), Color.Transparent),
                center = c, radius = r * 1.65f
            ),
            radius = r * 1.65f, center = c
        )
        drawCircle(Color.White.copy(alpha = 0.7f), r * 1.22f, c, style = Stroke(5.dp.toPx()))
        drawCircle(Color.White, r * 1.1f, c, style = Stroke(2.dp.toPx()))

        // बिंदुओं वाला घूमता घेरा
        val outer = r * 1.38f
        rotate(time * 8f, c) {
            drawCircle(
                VViolet, outer, c,
                style = Stroke(
                    width = 2.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
                )
            )
            listOf(Offset(outer, 0f), Offset(-outer, 0f), Offset(0f, -outer), Offset(0f, outer))
                .forEach { drawCircle(VViolet, 3.5.dp.toPx(), c + it) }
        }

        // दोनों तरफ waveform
        val start = r * 1.55f
        val gap = (size.width / 2f - start) / 7f
        val shape = floatArrayOf(0.25f, 0.55f, 0.45f, 1f, 0.65f, 0.4f, 0.15f)
        if (gap > 0f) shape.forEachIndexed { i, level ->
            val move = 0.5f + 0.5f * abs(sin(time * 4f + i * 0.9f))
            val half = 3.dp.toPx() + r * 0.32f * level * (0.4f + power * move)
            for (side in listOf(-1f, 1f)) {
                val x = c.x + side * (start + gap * i)
                drawLine(
                    VViolet, Offset(x, c.y - half), Offset(x, c.y + half),
                    strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round
                )
            }
        }

        // मुख्य गोला और उसकी चमकती किनारी
        drawCircle(
            Brush.radialGradient(
                0f to VNight, 0.55f to VNight, 0.75f to VBlue, 0.9f to VViolet, 1f to accent,
                center = c - Offset(body * 0.18f, body * 0.15f), radius = body * 1.22f
            ),
            radius = body, center = c
        )
        val rim = Brush.sweepGradient(listOf(accent, VViolet, VCyan, Color.White, accent), center = c)
        drawCircle(rim, body, c, alpha = 0.35f, style = Stroke(9.dp.toPx()))
        drawCircle(rim, body, c, style = Stroke(2.5.dp.toPx()))
        drawArc(
            Color.White.copy(alpha = 0.35f), startAngle = 200f, sweepAngle = 70f, useCenter = false,
            topLeft = c - Offset(body * 0.82f, body * 0.82f), size = Size(body * 1.64f, body * 1.64f),
            style = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
        )

        // बीच की ∞ जैसी लहर
        val line = Brush.horizontalGradient(
            listOf(VCyan, Color.White, accent), startX = c.x - body, endX = c.x + body
        )
        listOf(1f, -1f, 0.2f).forEach { side ->
            val wave = Path()
            for (step in 0..60) {
                val t = step / 60f
                val x = c.x - body * 0.95f + body * 1.9f * t
                val height = r * (0.16f + 0.2f * power) * sin(PI.toFloat() * t)
                val y = c.y + side * height * sin(2f * PI.toFloat() * t + 0.35f * sin(time * 3f))
                if (step == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
            }
            drawPath(wave, line, alpha = 0.35f, style = Stroke(8.dp.toPx()))
            drawPath(wave, line, style = Stroke(2.dp.toPx()))
        }
        val flash = r * 0.28f * (1f + 0.25f * power * sin(time * 5f))
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White, accent.copy(alpha = 0.5f), Color.Transparent),
                center = c, radius = flash
            ),
            radius = flash, center = c
        )

        // एक ही तरफ झुके दो छल्ले
        listOf(-17f to 0.72f, -10f to 0.5f).forEachIndexed { index, (tilt, high) ->
            val ring = Size(r * 2.75f, r * high)
            val corner = Offset(c.x - ring.width / 2f, c.y - ring.height / 2f)
            val glow = Brush.horizontalGradient(
                listOf(VCyan, VViolet, accent, Color.White),
                startX = corner.x, endX = corner.x + ring.width
            )
            rotate(tilt + 2f * sin(time + index * 2f), c) {
                drawOval(glow, corner, ring, alpha = 0.3f, style = Stroke(9.dp.toPx()))
                drawOval(glow, corner, ring, style = Stroke((3 - index).dp.toPx()))
                val angle = time * (1.5f - index * 0.4f) + index * 3f
                val dot = Offset(
                    c.x + ring.width / 2f * cos(angle), c.y + ring.height / 2f * sin(angle)
                )
                drawCircle(accent.copy(alpha = 0.45f), 7.dp.toPx(), dot)
                drawCircle(Color.White, 3.dp.toPx(), dot)
            }
        }
    }
}
