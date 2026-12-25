package com.rupnath.nevia

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

// कैमरे के दोनों तरफ़ बहती neon लहर
class NeviaWaveView(context: Context) : View(context) {
    var mode: NeviaState = NeviaState.Idle
        set(value) {
            field = value
            shader = null
            last = 0L
            invalidate()
        }

    // आवाज़ का ज़ोर 0 से 1 (बाद में जोड़ेंगे)
    var level = 0f

    // कैमरे का बीच, view की ऊँचाई के हिसाब से (phone पर यहाँ से set होगा)
    var cameraY = 0.35f

    private val density = resources.displayMetrics.density
    private val path = Path()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shader: Shader? = null
    private var phase = 0f
    private var amp = 0.5f
    private var last = 0L

    // मोटाई (dp) और गहराई: पहले फैली चमक, आखिर में तेज़ धार
    private val glow = listOf(9f to 35, 4f to 85, 1.4f to 240)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        shader = null
    }

    private fun colors(): Pair<Int, Int> {
        val (a, b) = when (mode) {
            NeviaState.Speaking -> "#8B3DFF" to "#FF3DBB"
            NeviaState.Thinking -> "#5B21B6" to "#3B82F6"
            else -> "#1E5BFF" to "#22D3EE"
        }
        return Color.parseColor(a) to Color.parseColor(b)
    }

    private fun makeShader(): Shader {
        val (a, b) = colors()
        return LinearGradient(
            0f, 0f, width.toFloat(), 0f,
            intArrayOf(Color.TRANSPARENT, a, b, Color.WHITE, b, a, Color.TRANSPARENT),
            floatArrayOf(0f, 0.2f, 0.38f, 0.5f, 0.62f, 0.8f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    // बीच में लहर कैमरे के नीचे से घूमकर निकलती है
    private fun strandY(x: Float, i: Int): Float {
        val half = width / 2f
        val d = abs(x - half) / half
        val near = exp(-(d / 0.16f) * (d / 0.16f))
        val dip = near * (18f + i * 2.5f) * density
        val swing = sin(d * (9f + i * 1.7f) - phase + i * 1.6f) *
            (1f - d) * (1f - near) * 7f * density * amp
        return height * cameraY + dip + swing
    }

    override fun onDraw(canvas: Canvas) {
        if (mode == NeviaState.Idle || mode == NeviaState.Error || width == 0) return
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0f else min(now - last, 50L) / 1000f
        last = now
        val speed = when (mode) {
            NeviaState.Speaking -> 7f
            NeviaState.Thinking -> 4f
            else -> 2.2f
        }
        phase += dt * speed
        val target = when (mode) {
            NeviaState.Speaking -> 1.1f + level
            NeviaState.Thinking -> 0.7f
            else -> 0.6f + 0.25f * sin(phase * 0.9f) + level * 0.3f
        }
        amp += (target - amp) * 0.12f
        line.shader = shader ?: makeShader().also { shader = it }

        val step = 4f * density
        for (i in 0 until 4) {
            path.rewind()
            path.moveTo(0f, strandY(0f, i))
            var x = step
            while (x < width) {
                path.lineTo(x, strandY(x, i))
                x += step
            }
            path.lineTo(width.toFloat(), strandY(width.toFloat(), i))
            for ((thick, alpha) in glow) {
                line.strokeWidth = thick * density
                line.alpha = alpha
                canvas.drawPath(path, line)
            }
        }

        // सोचते समय चमकते कण बाहर की तरफ़ बहते हैं
        if (mode == NeviaState.Thinking) {
            val half = width / 2f
            dot.color = colors().second
            for (k in 0 until 6) {
                val d = (phase * 0.12f + k / 6f) % 1f
                dot.alpha = (255 * (1f - d)).toInt()
                for (x in listOf(half - d * half, half + d * half)) {
                    canvas.drawCircle(x, strandY(x, k % 4), 2f * density, dot)
                }
            }
        }
        postInvalidateOnAnimation()
    }
}
