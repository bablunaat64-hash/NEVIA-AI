package com.rupnath.nevia

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Star(val x: Float, val y: Float, val size: Float, val shift: Float)

@Composable
fun OnboardBackground(content: @Composable BoxScope.() -> Unit) {
    val full = (2 * PI).toFloat()
    val phase by rememberInfiniteTransition(label = "bg").animateFloat(
        initialValue = 0f,
        targetValue = full,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label = "phase"
    )
    val stars = remember {
        val r = Random(7)
        List(28) {
            Star(r.nextFloat(), r.nextFloat(), 2f + r.nextFloat() * 4f, r.nextFloat() * full)
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFF1EDFF))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            fun wave(base: Float, height: Float, shift: Float, color: Color) {
                val path = Path()
                path.moveTo(0f, h)
                for (i in 0..40) {
                    val f = i / 40f
                    val y = h * base + h * height * sin(f * full + phase + shift)
                    path.lineTo(w * f, y)
                }
                path.lineTo(w, h)
                path.close()
                drawPath(path, color)
            }

            wave(0.28f, 0.035f, 0f, Color(0x268B5CF6))
            wave(0.55f, 0.045f, 2f, Color(0x22E040FB))
            wave(0.78f, 0.030f, 4f, Color(0x2A5B8CFF))

            stars.forEachIndexed { i, s ->
                val light = (sin(phase * 4 + s.shift) + 1f) / 2f
                val r = s.size.dp.toPx() * (0.6f + 0.4f * light)
                val c = Offset(s.x * w, s.y * h)
                val star = Path().apply {
                    moveTo(c.x, c.y - r)
                    quadraticBezierTo(c.x, c.y, c.x + r, c.y)
                    quadraticBezierTo(c.x, c.y, c.x, c.y + r)
                    quadraticBezierTo(c.x, c.y, c.x - r, c.y)
                    quadraticBezierTo(c.x, c.y, c.x, c.y - r)
                    close()
                }
                val color = if (i % 2 == 0) Color(0xFF5B1FE0) else Color(0xFFE040FB)
                drawPath(star, color.copy(alpha = 0.2f + 0.6f * light))
            }
        }
        content()
    }
}
