package com.rupnath.nevia

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// दृश्य दिखाना: "🐕:right|🏠:still" (GL thread पर)
class HologramLayer(private val density: Float) {
    private val n = HologramShapes.COUNT

    // दृश्य की एक चीज़ के कण
    private inner class Slot {
        val data = FloatArray(n * 12) // पुराना (6) + नया (6)
        val buf = ByteBuffer.allocateDirect(n * 48)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        var emoji = ""
        var mix = 1f

        fun reset() {
            emoji = ""
            mix = 1f
            val rnd = java.util.Random(5)
            for (i in 0 until n) for (j in 0..5) {
                data[i * 12 + 6 + j] = if (j < 3) rnd.nextFloat() * 4f - 2f else 0.5f
            }
        }

        fun change(next: String) {
            emoji = next
            val shape = HologramShapes.build(next) ?: return
            val e = mix * mix * (3f - 2f * mix)
            for (i in 0 until n) {
                val k = i * 12
                for (j in 0..5) data[k + j] += (data[k + 6 + j] - data[k + j]) * e
                System.arraycopy(shape, i * 6, data, k + 6, 6)
            }
            buf.position(0)
            buf.put(data)
            mix = 0f
        }
    }

    private val slots = Array(3) { Slot() }
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var prog = 0
    private var now = 0f

    fun create() {
        slots.forEach { it.reset() }
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, VS))
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, FS))
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        prog = if (ok[0] == 0) 0 else p
    }

    private fun shader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    fun draw(vp: FloatArray, scene: String, dt: Float, t: Float, level: Float, tint: FloatArray) {
        if (prog == 0) return
        now = t
        val items = scene.split("|").filter { it.isNotBlank() }.take(3).map {
            val emoji = it.substringBefore(":").trim()
            val motion = it.substringAfter(":", if (emoji == "❤️") "beat" else "still")
            emoji to motion.trim().lowercase()
        }
        val orbiting = items.any { it.second == "orbit" }
        items.forEachIndexed { i, (emoji, motion) ->
            val slot = slots[i]
            if (slot.emoji != emoji) slot.change(emoji)
            slot.mix = (slot.mix + dt / 1.2f).coerceAtMost(1f)

            var size = floatArrayOf(1f, 0.6f, 0.45f)[items.size - 1]
            var x = (i - (items.size - 1) / 2f) * floatArrayOf(0f, 1.15f, 0.8f)[items.size - 1]
            var y = 0f
            var z = 0f
            var turn = sin(t * 0.6f) * 12f
            var roll = 0f
            var flip = 1f
            val step = (t * 0.35f) % 1f // 0 से 1 तक बार-बार

            // orbit वाले दृश्य में बाकी चीज़ बीच में रहती है
            if (orbiting) {
                x = 0f
                size = 0.6f
            }
            when (motion) {
                // सपाट आकार पूरा घुमाने पर चपटा दिखता है, इसलिए सिर्फ़ झूलता है
                "spin" -> turn = if (HologramShapes.isRound(emoji)) t * 40f else sin(t) * 30f
                "beat" -> size *= 1f + 0.12f * abs(sin(t * 3f))
                "bounce" -> y = abs(sin(t * 3f)) * 0.5f - 0.2f
                // बगल वाले emoji ज़्यादातर बाईं तरफ़ देखते हैं
                "right" -> { x += step * 0.9f - 0.45f; y = abs(sin(t * 6f)) * 0.1f; flip = -1f; turn = 0f }
                "left" -> { x += 0.45f - step * 0.9f; y = abs(sin(t * 6f)) * 0.1f; turn = 0f }
                "come" -> { z = step * 1.6f - 1.2f; size *= 0.5f + step * 0.6f }
                "go" -> { z = 0.4f - step * 1.6f; size *= 1.1f - step * 0.7f }
                "fly" -> { x += sin(t * 0.9f) * 0.3f; y = sin(t * 1.8f) * 0.35f; roll = sin(t * 0.9f) * 12f }
                "fall" -> { y = 1.2f - ((t * 0.5f + i * 0.33f) % 1f) * 2.4f; size *= 0.7f }
                "orbit" -> { x = cos(t) * 1.1f; z = sin(t) * 0.8f; y = sin(t) * 0.2f; size = 0.35f }
                "shake" -> roll = sin(t * 18f) * 8f
            }
            if (HologramShapes.isRound(emoji)) turn = t * 40f
            size *= 1f + level * 0.1f

            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, y, z)
            Matrix.rotateM(model, 0, turn, 0f, 1f, 0f)
            Matrix.rotateM(model, 0, roll, 0f, 0f, 1f)
            Matrix.scaleM(model, 0, size * flip, size, size)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            paint(slot, size, tint)
        }
    }

    private fun paint(slot: Slot, size: Float, tint: FloatArray) {
        GLES20.glUseProgram(prog)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uMVP"), 1, false, mvp, 0)
        val e = slot.mix * slot.mix * (3f - 2f * slot.mix)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uMix"), e)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uBurst"), sin(e * PI.toFloat()))
        val dot = 1.9f * density * size.coerceIn(0.5f, 1f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uSize"), dot)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(prog, "uTint"), tint[0], tint[1], tint[2])

        // scan lines की चाल और हल्की झिलमिलाहट
        val flicker = 0.92f + 0.08f * sin(now * 11f) * sin(now * 3.7f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uScroll"), (now * 1.5f) % 1f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uGap"), 4f * density)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uFlicker"), flicker)

        val names = arrayOf("aFrom", "aFromCol", "aTo", "aToCol")
        val locs = IntArray(4) { GLES20.glGetAttribLocation(prog, names[it]) }
        for (i in 0..3) {
            slot.buf.position(i * 3)
            GLES20.glEnableVertexAttribArray(locs[i])
            GLES20.glVertexAttribPointer(locs[i], 3, GLES20.GL_FLOAT, false, 48, slot.buf)
        }
        GLES20.glDepthMask(false)
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, n)
        GLES20.glDepthMask(true)
        for (l in locs) GLES20.glDisableVertexAttribArray(l)
        slot.buf.position(0)
    }

    fun release() {
        if (prog != 0) GLES20.glDeleteProgram(prog)
        prog = 0
    }

    private companion object {
        const val VS = """
attribute vec3 aFrom;
attribute vec3 aFromCol;
attribute vec3 aTo;
attribute vec3 aToCol;
uniform mat4 uMVP;
uniform float uMix;
uniform float uBurst;
uniform float uSize;
uniform vec3 uTint;
varying vec3 vCol;
void main() {
    vec3 p = mix(aFrom, aTo, uMix);
    vec3 s = vec3(sin(aFrom.x * 37.0), sin(aTo.y * 53.0), sin(aTo.x * 29.0));
    p += s * uBurst * 0.5;
    vCol = mix(mix(aFromCol, aToCol, uMix), uTint, 0.08);
    gl_Position = uMVP * vec4(p, 1.0);
    gl_PointSize = uSize;
}
"""
        const val FS = """
precision mediump float;
varying vec3 vCol;
uniform float uScroll;
uniform float uGap;
uniform float uFlicker;
void main() {
    float d = length(gl_PointCoord - vec2(0.5)) * 2.0;
    float a = (1.0 - smoothstep(0.6, 1.0, d)) * 0.95;
    float line = fract(gl_FragCoord.y / uGap + uScroll);
    a *= (0.80 + 0.20 * step(0.4, line)) * uFlicker;
    gl_FragColor = vec4(vCol * a, a);
}
"""
    }
}
