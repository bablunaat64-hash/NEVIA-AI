package com.rupnath.nevia

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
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
    private val points = FacePoints()
    private val random = java.util.Random()
    private var nextBlink = 0L
    private var talk = 0f
    private var laugh = 0f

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
        points.create(bmp)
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
        val now = SystemClock.uptimeMillis()
        val sec = (now % 1_000_000L) / 1000f
        // बोलना और हँसना धीरे शुरू और धीरे बंद होते हैं
        talk += ((if (open > 0.03f) 1f else 0f) - talk) * 0.05f
        laugh += ((if (now < FaceMood.laughUntil) 1f else 0f) - laugh) * 0.12f

        // पलक: हर 3 से 5 सेकंड में, लगभग 0.2 सेकंड की
        if (now > nextBlink + 200L) nextBlink = now + 3000L + random.nextInt(2000)
        val part = (now - nextBlink) / 200f
        val blink = if (part in 0f..1f) sin(part * 3.14159f) else 0f

        // हर कुछ सेकंड में हल्की मुस्कान
        val wave = maxOf(0f, sin(sec * 0.8f))
        val laughMouth = laugh * (0.45f + 0.35f * abs(sin(sec * 14f)))
        val pose = FacePose(
            open = maxOf(open, laughMouth),
            smile = maxOf(wave * wave * 0.8f, laugh),
            blink = maxOf(blink, laugh * 0.55f),
            wave1 = (sec * 1.4f) % 6.2831855f,
            wave2 = (sec * 1.1f) % 6.2831855f
        )

        // बोलते वक्त सिर हल्का हिलता है, हँसते वक्त उछलता है
        val bob = sin(sec * 1.3f) * 0.02f + sin(sec * 4f) * 0.008f * talk +
            abs(sin(sec * 9f)) * 0.03f * laugh
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, sin(sec * 0.4f) * 0.03f, 0.2f + bob, 0f)
        Matrix.rotateM(model, 0, sin(sec * 0.5f) * 3f, 0f, 1f, 0f)
        Matrix.rotateM(model, 0, sin(sec * 1.9f) * 1.6f * talk, 0f, 0f, 1f)
        Matrix.scaleM(model, 0, 1.45f, 1.45f, 1.45f)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        GLES20.glUseProgram(face)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(face, "uMVP"), 1, false, mvp, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(face, "uOpen"), pose.open)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(face, "uSmile"), pose.smile)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(face, "uBlink"), pose.blink)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(face, "uWave"), pose.wave1, pose.wave2)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(face, "uScroll"), (sec * 1.5f) % 1f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(face, "uTex"), 0)
        drawQuad(face)
        // ऊपर बारीक 3D कण
        points.draw(mvp, sec, pose)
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
        points.release()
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
    // मुलायम बैंगनी चमक, जो किनारों पर app के background में घुल जाती है
    float r = length(vec2(vP.x, vP.y - 0.08));
    float a = (1.0 - smoothstep(0.35, 0.98, r)) * 0.96;
    vec3 col = mix(vec3(0.20, 0.08, 0.62), vec3(0.47, 0.32, 0.90), smoothstep(0.2, 0.9, r));
    // projector से उठती रोशनी
    float h = clamp((vP.y + 0.76) / 1.0, 0.0, 1.0);
    float width = 0.06 + h * 0.45;
    float beam = (1.0 - smoothstep(0.0, width, abs(vP.x))) * (1.0 - h) * step(-0.76, vP.y);
    // गोल projector platform
    float d = length(vec2(vP.x / 0.44, (vP.y + 0.76) / 0.11));
    float disc = 1.0 - smoothstep(0.92, 1.0, d);
    float rim = exp(-abs(d - 1.0) * 18.0) + exp(-abs(d - 0.65) * 22.0) * 0.8;
    float core = exp(-d * d * 8.0);
    col = mix(col, vec3(0.14, 0.10, 0.55), disc);
    col += vec3(0.30, 0.60, 1.0) * beam * 0.9 * uPulse;
    col += (vec3(0.75, 0.35, 1.0) * rim + vec3(0.55, 0.90, 1.0) * core) * uPulse;
    a = max(a, max(disc, min(rim, 1.0)));
    gl_FragColor = vec4(min(col, vec3(1.0)) * a, a);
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
uniform float uScroll;
""" + FACE_MOVE + FACE_LID + """
void main() {
    vec2 src = vUv - faceMove(vUv);
    vec3 c = texture2D(uTex, src).rgb;
    vec2 lid = faceLid(src);
    vec3 skin = texture2D(uTex, src + vec2(0.0, 0.048)).rgb;
    c = mix(c, skin, lid.x);
    c = mix(c, vec3(0.75, 0.65, 1.0), lid.y);
    // खुले मुँह का अंदरूनी हिस्सा
    float below = vUv.y - 0.497;
    float side = 1.0 - smoothstep(0.025, 0.065, abs(vUv.x - 0.51));
    if (below > 0.0 && below < uOpen * 0.022 * side) c *= 0.2;
    float line = fract(gl_FragCoord.y / 9.0 + uScroll);
    c *= 0.85 + 0.15 * step(0.4, line);
    c *= 1.0 - smoothstep(0.82, 1.0, vUv.y);
    c *= 0.55;
    float a = max(c.r, max(c.g, c.b));
    if (a < 0.04) discard;
    gl_FragColor = vec4(c, a);
}
"""
    }
}
