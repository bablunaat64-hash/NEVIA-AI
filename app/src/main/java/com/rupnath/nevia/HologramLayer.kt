package com.rupnath.nevia

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// कणों को एक आकार से दूसरे आकार में बदलकर दिखाना (GL thread पर)
class HologramLayer(private val density: Float) {
    private val n = HologramShapes.COUNT
    private val data = FloatArray(n * 12) // पुराना (6) + नया (6)
    private val buf = ByteBuffer.allocateDirect(n * 48)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var prog = 0
    private var current = ""
    private var mix = 1f

    fun create() {
        current = ""
        mix = 1f
        // शुरुआत में कण बिखरे रहेंगे
        val rnd = java.util.Random(5)
        for (i in 0 until n) for (j in 0..5) {
            data[i * 12 + 6 + j] = if (j < 3) rnd.nextFloat() * 4f - 2f else 0.5f
        }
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

    // नया आकार: अभी की जगह से नई जगह की तरफ़
    private fun change(emoji: String) {
        val shape = HologramShapes.build(emoji) ?: return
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

    fun draw(vp: FloatArray, emoji: String, dt: Float, t: Float, level: Float, tint: FloatArray) {
        if (prog == 0) return
        if (emoji != current) {
            current = emoji
            change(emoji)
        }
        mix = (mix + dt / 1.2f).coerceAtMost(1f)

        // दिल धड़कता है, बाकी आकार आवाज़ से फूलते हैं
        var scale = 1f + level * 0.12f
        if (emoji == "❤️") scale += 0.1f * abs(sin(t * 3f)) * abs(sin(t * 1.5f))
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, sin(t * 0.6f) * 35f, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, scale, scale, scale)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        GLES20.glUseProgram(prog)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uMVP"), 1, false, mvp, 0)
        val e = mix * mix * (3f - 2f * mix)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uMix"), e)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uBurst"), sin(e * PI.toFloat()))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uSize"), 3.5f * density)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(prog, "uTint"), tint[0], tint[1], tint[2])

        val names = arrayOf("aFrom", "aFromCol", "aTo", "aToCol")
        val locs = IntArray(4) { GLES20.glGetAttribLocation(prog, names[it]) }
        for (i in 0..3) {
            buf.position(i * 3)
            GLES20.glEnableVertexAttribArray(locs[i])
            GLES20.glVertexAttribPointer(locs[i], 3, GLES20.GL_FLOAT, false, 48, buf)
        }
        GLES20.glDepthMask(false)
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, n)
        GLES20.glDepthMask(true)
        for (l in locs) GLES20.glDisableVertexAttribArray(l)
        buf.position(0)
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
    vCol = mix(mix(aFromCol, aToCol, uMix), uTint, 0.35) * 0.85 + 0.15;
    gl_Position = uMVP * vec4(p, 1.0);
    gl_PointSize = uSize;
}
"""
        const val FS = """
precision mediump float;
varying vec3 vCol;
void main() {
    float d = length(gl_PointCoord - vec2(0.5)) * 2.0;
    float a = (1.0 - smoothstep(0.3, 1.0, d)) * 0.85;
    gl_FragColor = vec4(vCol * a, a);
}
"""
    }
}
// HologramLayer खत्म
