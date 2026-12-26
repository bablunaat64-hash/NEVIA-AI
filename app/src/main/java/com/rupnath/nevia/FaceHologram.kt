package com.rupnath.nevia

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

// काला background, projector की रोशनी और NEVIA का होलोग्राम चेहरा
class FaceHologram(private val res: Resources) {
    private val quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder())
        .asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)) }
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var back = 0
    private var face = 0
    private var texture = 0

    fun create() {
        back = program(BACK_VS, BACK_FS)
        face = program(FACE_VS, FACE_FS)
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        texture = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        val t = GLES20.GL_TEXTURE_2D
        GLES20.glTexParameteri(t, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(t, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(t, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(t, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val options = BitmapFactory.Options().apply { inScaled = false }
        val bmp = BitmapFactory.decodeResource(res, R.raw.nevia_face, options) ?: return
        GLUtils.texImage2D(t, 0, bmp, 0)
        bmp.recycle()
    }

    fun drawBackdrop(time: Float) {
        if (back == 0) return
        GLES20.glUseProgram(back)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(back, "uPulse"), 0.9f + 0.1f * sin(time * 2f))
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        drawQuad(back)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    // open: 0 = मुँह बंद, 1 = पूरा खुला
    fun drawFace(vp: FloatArray, time: Float, open: Float) {
        if (face == 0) return
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, sin(time * 0.4f) * 0.03f, 0.2f + sin(time * 1.3f) * 0.02f, 0f)
        Matrix.rotateM(model, 0, sin(time * 0.5f) * 7f, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, 1.45f, 1.45f, 1f)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        GLES20.glUseProgram(face)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(face, "uMVP"), 1, false, mvp, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(face, "uOpen"), open)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(face, "uScroll"), (time * 1.5f) % 1f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(face, "uTex"), 0)
        drawQuad(face)
    }

    private fun drawQuad(p: Int) {
        val pos = GLES20.glGetAttribLocation(p, "aPos")
        quad.position(0)
        GLES20.glEnableVertexAttribArray(pos)
        GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(pos)
    }

    private fun program(vs: String, fs: String): Int {
        val p = GLES20.glCreateProgram()
        for ((type, src) in listOf(GLES20.GL_VERTEX_SHADER to vs, GLES20.GL_FRAGMENT_SHADER to fs)) {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, src)
            GLES20.glCompileShader(s)
            GLES20.glAttachShader(p, s)
        }
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        return if (ok[0] == 0) 0 else p
    }

    fun release() {
        if (back != 0) GLES20.glDeleteProgram(back)
        if (face != 0) GLES20.glDeleteProgram(face)
        if (texture != 0) GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
        back = 0
        face = 0
        texture = 0
    }

    private companion object {
        const val BACK_VS = """
attribute vec2 aPos;
varying vec2 vP;
void main() {
    vP = aPos;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""
        const val BACK_FS = """
precision mediump float;
varying vec2 vP;
uniform float uPulse;
void main() {
    vec2 q = vP * vP;
    float d = sqrt(sqrt(dot(q, q)));
    float a = 1.0 - smoothstep(0.65, 1.0, d);
    float h = clamp((vP.y + 0.75) / 1.0, 0.0, 1.0);
    float width = 0.04 + h * 0.4;
    float beam = (1.0 - smoothstep(0.0, width, abs(vP.x))) * (1.0 - h) * step(-0.75, vP.y);
    vec3 light = mix(vec3(0.2, 0.8, 1.0), vec3(0.5, 0.2, 1.0), h) * beam * 0.8 * uPulse;
    gl_FragColor = vec4((vec3(0.01, 0.0, 0.05) + light) * a, a);
}
"""
        const val FACE_VS = """
attribute vec2 aPos;
uniform mat4 uMVP;
varying vec2 vUv;
void main() {
    vUv = vec2(aPos.x * 0.5 + 0.5, 0.5 - aPos.y * 0.5);
    gl_Position = uMVP * vec4(aPos, 0.0, 1.0);
}
"""
        const val FACE_FS = """
precision mediump float;
varying vec2 vUv;
uniform sampler2D uTex;
uniform float uOpen;
uniform float uScroll;
void main() {
    // होंठ: इस image में मुँह x = 0.51, y = 0.497 पर है
    float side = 1.0 - smoothstep(0.025, 0.065, abs(vUv.x - 0.51));
    float below = vUv.y - 0.497;
    float jaw = step(0.0, below) * (1.0 - smoothstep(0.03, 0.11, below));
    float shift = uOpen * 0.022 * side * jaw;
    vec3 c = texture2D(uTex, vec2(vUv.x, vUv.y - shift)).rgb;
    if (below > 0.0 && below < shift) c *= 0.2;
    float line = fract(gl_FragCoord.y / 9.0 + uScroll);
    c *= 0.85 + 0.15 * step(0.4, line);
    c *= 1.0 - smoothstep(0.82, 1.0, vUv.y);
    float a = max(c.r, max(c.g, c.b));
    if (a < 0.06) discard;
    gl_FragColor = vec4(c, a);
}
"""
    }
}
