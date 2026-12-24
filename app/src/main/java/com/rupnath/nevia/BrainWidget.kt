package com.rupnath.nevia

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sin

private val Glow = Color(0xFF5EE7FF)

// घूमता brain और चलता bar graph (सिर्फ़ सजावट)
@Composable
fun BrainWidget(modifier: Modifier = Modifier) {
    val move = rememberInfiniteTransition(label = "brain")
    val angle by move.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "angle"
    )
    val phase by move.animateFloat(
        0f, 6.283f,
        infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "phase"
    )
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier
            .width(76.dp)
            .clip(shape)
            .background(Color(0x8C0B1446))
            .border(1.dp, Glow.copy(alpha = 0.7f), shape)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                rotate(angle) {
                    drawArc(
                        Glow, 0f, 110f, false,
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        DeepPink, 180f, 110f, false,
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            Canvas(
                Modifier.size(42.dp).graphicsLayer {
                    rotationY = angle
                    cameraDistance = 12f * density
                }
            ) {
                val half = Path().apply {
                    moveTo(48f, 22f)
                    cubicTo(40f, 10f, 22f, 14f, 24f, 28f)
                    cubicTo(10f, 30f, 8f, 46f, 18f, 52f)
                    cubicTo(8f, 62f, 16f, 78f, 30f, 74f)
                    cubicTo(30f, 88f, 48f, 90f, 48f, 76f)
                    close()
                    moveTo(24f, 28f)
                    quadraticBezierTo(36f, 30f, 34f, 42f)
                    moveTo(18f, 52f)
                    quadraticBezierTo(30f, 46f, 40f, 56f)
                    moveTo(30f, 74f)
                    quadraticBezierTo(28f, 64f, 40f, 66f)
                }
                scale(size.width / 100f, pivot = Offset.Zero) {
                    val pen = Stroke(3.5f, cap = StrokeCap.Round)
                    drawPath(half, Glow, style = pen)
                    scale(-1f, 1f, pivot = Offset(50f, 50f)) {
                        drawPath(half, Glow, style = pen)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val bars = 8
            val step = size.width / bars
            for (i in 0 until bars) {
                val tall = size.height * (0.2f + 0.8f * abs(sin(phase + i * 0.8f)))
                drawRoundRect(
                    Glow,
                    topLeft = Offset(i * step + step * 0.2f, size.height - tall),
                    size = Size(step * 0.6f, tall),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
    }
}
