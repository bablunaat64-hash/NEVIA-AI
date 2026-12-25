package com.rupnath.nevia

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class NeviaOrbView(context: Context) : View(context) {
    companion object {
        // 0 = खाली, 1 = सुनना, 2 = बोलना
        @Volatile var liveState = 0
    }

    private val colors = intArrayOf(0xFF22D3FF.toInt(), 0xFF8B3DFF.toInt(), 0xFFFF3DD4.toInt())
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private var phase = 0f
    private var energy = 0f
    private var last = SystemClock.uptimeMillis()

    private fun blob(c: Float, r: Float, amp: Float, p: Float) {
        path.reset()
        for (i in 0..72) {
            val q = i / 72f * 2f * PI.toFloat()
            val w = 1f + amp * (sin(3 * q + p) * .6f + sin(5 * q - p * 1.7f) * .4f)
            val x = c + cos(q) * r * w
            val y = c + sin(q) * r * w
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun glow(canvas: Canvas, x: Float, y: Float, r: Float, inner: Int, outer: Int) {
        paint.style = Paint.Style.FILL
        paint.alpha = 255
        paint.shader = RadialGradient(x, y, r, inner, outer, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, r, paint)
        paint.shader = null
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val step = (now - last).coerceAtMost(50) / 1000f
        last = now
        val goal = when (liveState) {
            2 -> 1f
            1 -> .55f
            else -> .15f
        }
        energy += (goal - energy) * .1f
        phase += step * (1.4f + energy * 4f)

        val c = width / 2f
        val r = width * .22f * (1f + energy * .1f * abs(sin(phase * 2.5f)))
        val amp = .05f + energy * .14f

        // पीछे की हल्की चमक
        paint.xfermode = null
        glow(canvas, c, c, width * .48f, 0xAA5A1EFF.toInt(), 0x005A1EFF)
        // गहरा आधार, ताकि हर screen पर साफ़ दिखे
        glow(canvas, c, c, r * 1.05f, 0xFF180E66.toInt(), 0xEE07051A.toInt())

        paint.xfermode = add
        // बाहर निकलती तरंगें
        for (i in 0..2) {
            val f = (phase * .22f + i / 3f) % 1f
            blob(c, r * (1f + f * .75f), amp, phase + i * 2)
            paint.style = Paint.Style.STROKE
            paint.color = colors[i]
            paint.alpha = ((1 - f) * (90 + energy * 140)).toInt()
            paint.strokeWidth = width * .025f * (1 - f) + 1f
            canvas.drawPath(path, paint)
        }
        // तीन लहराती परतें
        for (i in 0..2) {
            blob(c, r, amp, phase * (if (i == 1) -1.4f else 1.2f) + i * 2.1f)
            paint.style = Paint.Style.FILL
            paint.alpha = 255
            paint.shader = RadialGradient(
                c, c, r * 1.25f,
                intArrayOf(0, colors[i] and 0x00FFFFFF or 0x99000000.toInt()),
                floatArrayOf(.35f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.color = colors[i]
            paint.strokeWidth = width * .02f
            canvas.drawPath(path, paint)
        }
        // घूमता हुआ रोशनी का केंद्र
        glow(
            canvas,
            c + cos(phase * 1.3f) * r * .3f, c + sin(phase * 1.7f) * r * .3f,
            r * .7f, 0xEEFFFFFF.toInt(), 0x008C78FF
        )
        // चक्कर काटते कण
        for (i in 0..5) {
            val a = phase * (.6f + i * .07f) + i * 1.05f
            val d = r * (1.3f + .15f * sin(phase + i))
            glow(canvas, c + cos(a) * d, c + sin(a) * d, width * .03f, colors[i % 3], 0)
        }
        // काँच की चमक
        paint.xfermode = null
        glow(canvas, c - r * .35f, c - r * .45f, r * .35f, 0x99FFFFFF.toInt(), 0x00FFFFFF)
        postInvalidateOnAnimation()
    }
}
