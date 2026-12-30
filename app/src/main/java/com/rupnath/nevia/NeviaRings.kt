package com.rupnath.nevia

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// mic के चारों तरफ़ की परतें; style = theme का नंबर
fun DrawScope.drawMicRings(style: Int, angle: Float, live: Boolean, r: Float) {
    val spin = if (live && style != 0) angle * 2f else angle

    fun ring(extra: Float, color: Color, width: Float = 1.5f) =
        drawCircle(color, r + extra.dp.toPx(), style = Stroke(width.dp.toPx()))

    fun arcs(extra: Float, start: Float, count: Int, sweep: Float, color: Color, width: Float = 2f) {
        val a = r + extra.dp.toPx()
        for (k in 0 until count) {
            drawArc(
                color, start + k * 360f / count, sweep, false,
                topLeft = Offset(center.x - a, center.y - a),
                size = Size(a * 2, a * 2),
                style = Stroke(width.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }

    fun point(degree: Float, extra: Float): Offset {
        val rad = degree * PI.toFloat() / 180f
        val a = r + extra.dp.toPx()
        return Offset(center.x + a * cos(rad), center.y + a * sin(rad))
    }

    when (style) {
        // नीला: घूमते arc
        1 -> {
            arcs(7f, spin, 2, 120f, DeepPink, 2.5f)
            arcs(14f, -spin, 3, 50f, CyanAccent)
        }
        // गुलाबी: धड़कते गोले
        2 -> for (k in 0..2) {
            val f = (spin / 360f + k / 3f) % 1f
            ring(f * 20f, NeonPink.copy(alpha = 1f - f), 2.5f)
        }
        // Mint: बिंदुओं का घेरा
        3 -> for (i in 0 until 16) {
            drawCircle(DeepPink, 2.dp.toPx(), point(spin + i * 22.5f, 8f))
            if (i % 2 == 0) drawCircle(NeonPink, 1.5.dp.toPx(), point(-spin + i * 22.5f, 15f))
        }
        // सुनहरा: घूमती किरणें
        4 -> for (i in 0 until 18) {
            val d = spin + i * 20f
            val end = if (i % 2 == 0) 17f else 11f
            drawLine(NeonPink, point(d, 5f), point(d, end), 2.dp.toPx(), StrokeCap.Round)
        }
        // बैंगनी रात: दोहरे neon ring
        5 -> {
            ring(7f, NeonPink.copy(alpha = 0.35f), 5f)
            arcs(7f, spin, 2, 140f, NeonPink)
            ring(15f, CyanAccent.copy(alpha = 0.25f), 4f)
            arcs(15f, -spin, 2, 110f, CyanAccent)
        }
        // Teal: radar घुमाव
        6 -> {
            ring(6f, DeepPink.copy(alpha = 0.6f), 1f)
            ring(16f, DeepPink.copy(alpha = 0.4f), 1f)
            rotate(spin) {
                drawCircle(
                    Brush.sweepGradient(listOf(Color.Transparent, Color.Transparent, NeonPink)),
                    r + 11.dp.toPx(), style = Stroke(10.dp.toPx())
                )
            }
        }
        // नारंगी: लपट जैसी परत
        7 -> for (layer in 0..1) {
            val flame = Path()
            for (d in 0..360 step 5) {
                val wave = 9f + layer * 4f + 4f * sin(d * 9f * PI.toFloat() / 180f)
                val p = point(d.toFloat(), wave)
                if (d == 0) flame.moveTo(p.x, p.y) else flame.lineTo(p.x, p.y)
            }
            rotate(if (layer == 0) spin else -spin) {
                drawPath(flame, if (layer == 0) NeonPink else DeepPink, style = Stroke(1.5.dp.toPx()))
            }
        }
        // लाल: टूटे ring
        8 -> {
            arcs(8f, spin, 8, 25f, DeepPink, 3f)
            arcs(16f, -spin, 4, 45f, NeonPink)
        }
        // नीली रात: घूमते तारे
        9 -> {
            ring(10f, DeepPink.copy(alpha = 0.4f), 1f)
            for (i in 0 until 8) {
                val p = point(spin + i * 45f, if (i % 2 == 0) 10f else 18f)
                val s = (if (i % 2 == 0) 4f else 3f).dp.toPx()
                drawLine(CyanAccent, Offset(p.x - s, p.y), Offset(p.x + s, p.y), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(CyanAccent, Offset(p.x, p.y - s), Offset(p.x, p.y + s), 1.5.dp.toPx(), StrokeCap.Round)
            }
        }
        // Lavender: पहले जैसा
        else -> if (live) {
            arcs(12f, spin, 3, 70f, NeonPink.copy(alpha = 0.75f), 1.5f)
        } else {
            ring(5f, DeepPink.copy(alpha = 0.35f), 1f)
            ring(10f, DeepPink.copy(alpha = 0.18f), 1f)
        }
    }
}
