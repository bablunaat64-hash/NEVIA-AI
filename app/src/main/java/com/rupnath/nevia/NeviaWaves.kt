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
import kotlin.math.sin

// हर theme के पीछे का design; style = theme का नंबर
fun DrawScope.drawNeviaWaves(theme: NeviaPalette) {
    val w = size.width
    val h = size.height
    val main = theme.primary
    val second = theme.accent
    val third = theme.highlight

    fun glow(x: Float, y: Float, color: Color) {
        val c = Offset(w * x, h * y)
        drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), c, w * 0.55f), w * 0.55f, c)
    }

    fun curve(y: Float, lift: Float) = Path().apply {
        moveTo(0f, h * y)
        cubicTo(w * 0.3f, h * (y + lift), w * 0.65f, h * (y - lift), w, h * (y - lift / 2))
    }

    fun band(y: Float, lift: Float, thick: Float, colors: List<Color>) {
        val path = curve(y, lift).apply {
            lineTo(w, h * (y - lift / 2 + thick))
            cubicTo(w * 0.65f, h * (y - lift + thick), w * 0.3f, h * (y + lift + thick), 0f, h * (y + thick))
            close()
        }
        drawPath(path, Brush.horizontalGradient(colors))
        drawPath(path, Color.White.copy(alpha = if (theme.dark) 0.15f else 0.55f), style = Stroke(1.dp.toPx()))
    }

    glow(0f, 0f, main.copy(alpha = 0.35f))
    glow(1f, 0.4f, second.copy(alpha = 0.25f))
    glow(0f, 0.6f, third.copy(alpha = 0.2f))
    glow(1f, 1f, main.copy(alpha = 0.3f))

    when (theme.id) {
        // नीला: पानी की लहरें
        1 -> for (n in 0..6) {
            val path = Path()
            val base = h * (0.22f + n * 0.11f)
            for (i in 0..60) {
                val x = w * i / 60f
                val y = base + sin(i / 60f * 12f + n) * h * 0.012f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, main.copy(alpha = 0.22f), style = Stroke(2.dp.toPx()))
        }
        // गुलाबी: रेशमी पट्टे
        2 -> for (n in 0..2) {
            band(0.25f + n * 0.25f, 0.14f, 0.13f, listOf(second.copy(alpha = 0.28f), Color.Transparent))
        }
        // Mint: पत्तियाँ
        3 -> for (n in 0..11) {
            val x = w * ((n * 37 % 100) / 100f)
            val y = h * (0.1f + n * 0.075f)
            rotate(n * 47f, Offset(x, y)) {
                drawOval(main.copy(alpha = 0.16f), Offset(x, y), Size(w * 0.14f, w * 0.055f))
            }
        }
        // सुनहरा: रेत के टीले
        4 -> for (n in 0..3) {
            val path = curve(0.55f + n * 0.11f, if (n % 2 == 0) 0.07f else -0.07f)
            path.lineTo(w, h)
            path.lineTo(0f, h)
            path.close()
            drawPath(path, second.copy(alpha = 0.17f))
        }
        // बैंगनी रात: aurora
        5 -> for ((n, color) in listOf(second, main, third).withIndex()) {
            val path = curve(0.28f + n * 0.22f, 0.13f)
            drawPath(path, color.copy(alpha = 0.1f), style = Stroke(70.dp.toPx()))
            drawPath(path, color.copy(alpha = 0.2f), style = Stroke(24.dp.toPx()))
            drawPath(path, color.copy(alpha = 0.7f), style = Stroke(1.5.dp.toPx()))
        }
        // Teal: गहरी धाराएँ
        6 -> for (n in 0..13) {
            drawPath(curve(0.3f + n * 0.018f, 0.16f - n * 0.006f), main.copy(alpha = 0.3f), style = Stroke(1.dp.toPx()))
            drawPath(curve(0.72f + n * 0.014f, -0.1f), third.copy(alpha = 0.2f), style = Stroke(1.dp.toPx()))
        }
        // नारंगी: तिरछी धारियाँ
        7 -> for (n in 0..9) {
            val y = h * n * 0.13f
            drawLine(
                (if (n % 2 == 0) main else second).copy(alpha = 0.13f),
                Offset(0f, y + h * 0.18f), Offset(w, y - h * 0.05f),
                (8 + n % 3 * 10).dp.toPx(), StrokeCap.Round
            )
        }
        // लाल: नोकदार लहर
        8 -> for (n in 0..3) {
            val path = Path()
            for (i in 0..10) {
                val x = w * i / 10f
                val y = h * (0.25f + n * 0.2f) + if (i % 2 == 0) 0f else h * 0.045f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, main.copy(alpha = 0.3f), style = Stroke(2.dp.toPx()))
        }
        // नीली रात: तारे
        9 -> {
            for (n in 0..89) {
                val star = Offset(w * (n * 61 % 101) / 101f, h * (n * 43 % 97) / 97f)
                drawCircle(Color.White.copy(alpha = 0.25f + (n % 4) * 0.18f), (1 + n % 3 * 0.5f).dp.toPx(), star)
            }
            drawPath(curve(0.62f, 0.1f), third.copy(alpha = 0.35f), style = Stroke(2.dp.toPx()))
        }
        // Lavender: पहले जैसा
        else -> {
            band(0.29f, 0.11f, 0.09f, listOf(Color.White.copy(alpha = 0.3f), Color(0x4D906CEB)))
            band(0.47f, 0.11f, 0.09f, listOf(Color(0x4D695DE4), Color(0x66C575F0)))
            band(0.78f, 0.11f, 0.09f, listOf(Color(0x40906CEB), Color.White.copy(alpha = 0.4f)))
        }
    }
}
