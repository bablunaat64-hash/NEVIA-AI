package com.rupnath.nevia

import android.graphics.Bitmap
import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.sqrt

// चेहरे की image से बारीक 3D कण: u, v, गहराई, r, g, b, आकार
class FacePoints {
    private var prog = 0
    private var vbo = 0
    private var count = 0

    fun create(bmp: Bitmap) {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val data = ArrayList<FloatArray>(70000)

        // बाल और कंधे हल्के घने, आँख-नाक-होंठ वाला हिस्सा सबसे घना
        fun sample(step: Int, inFace: Boolean) {
            for (y in 0 until h step step) for (x in 0 until w step step) {
                val u = x.toFloat() / w
                val v = y.toFloat() / h
                val fx = (u - 0.51f) / 0.17f
                val fy = (v - 0.41f) / 0.20f
                if ((fx * fx + fy * fy < 1f) != inFace) continue
                val c = px[y * w + x]
                val r = ((c shr 16) and 255) / 255f
                val g = ((c shr 8) and 255) / 255f
                val b = (c and 255) / 255f
                if (maxOf(r, g, b) < 0.09f) continue
                data.add(floatArrayOf(u, v, depth(u, v), r, g, b, step * 1.5f))
            }
        }
        sample(3, false)
        sample(2, true)

        count = data.size
        val buf = ByteBuffer.allocateDirect(count * 28)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        data.forEach { buf.put(it) }
        buf.position(0)

        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vbo = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, count * 28, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        prog = program()
    }

    // सिर गोल उभार, नाक थोड़ी आगे, कंधे हल्के उभरे
    private fun depth(u: Float, v: Float): Float {
        val hx = (u - 0.51f) / 0.24f
        val hy = (v - 0.40f) / 0.30f
        val head = sqrt(maxOf(0f, 1f - hx * hx - hy * hy)) * 0.14f
        val nx = (u - 0.51f) / 0.035f
        val ny = (v - 0.43f) / 0.07f
        val nose = exp(-(nx * nx + ny * ny)) * 0.05f
        val sx = (u - 0.51f) / 0.45f
        val sy = (v - 0.90f) / 0.20f
        val body = sqrt(maxOf(0f, 1f - sx * sx - sy * sy)) * 0.08f
        return maxOf(head + nose, body)
    }

    fun draw(mvp: FloatArray, time: Float, open: Float) {
        if (prog == 0 || count == 0) return
        val view = IntArray(4)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, view, 0)
        GLES20.glUseProgram(prog)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uMVP"), 1, false, mvp, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTime"), time)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uOpen"), open)
        // image का एक pixel screen पर कितना बड़ा है
        val scale = view[3] / 3.64f * 2.9f / 1024f
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uScale"), scale)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val names = arrayOf("aUv", "aZ", "aCol", "aSize")
        val sizes = intArrayOf(2, 1, 3, 1)
        val locs = IntArray(4) { GLES20.glGetAttribLocation(prog, names[it]) }
        var offset = 0
        for (i in 0..3) {
            GLES20.glEnableVertexAttribArray(locs[i])
            GLES20.glVertexAttribPointer(locs[i], sizes[i], GLES20.GL_FLOAT, false, 28, offset)
            offset += sizes[i] * 4
        }
        GLES20.glDepthMask(false)
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)
        GLES20.glDepthMask(true)
        for (l in locs) GLES20.glDisableVertexAttribArray(l)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun program(): Int {
        val p = GLES20.glCreateProgram()
        for ((type, src) in listOf(GLES20.GL_VERTEX_SHADER to VS, GLES20.GL_FRAGMENT_SHADER to FS)) {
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
        if (prog != 0) GLES20.glDeleteProgram(prog)
        if (vbo != 0) GLES20.glDeleteBuffers(1, intArrayOf(vbo), 0)
        prog = 0
        vbo = 0
        count = 0
    }

    private companion object {
        const val VS = """
attribute vec2 aUv;
attribute float aZ;
attribute vec3 aCol;
attribute float aSize;
uniform mat4 uMVP;
uniform float uTime;
uniform float uOpen;
uniform float uScale;
varying vec3 vCol;
void main() {
    vec2 uv = aUv;
    float side = 1.0 - smoothstep(0.025, 0.065, abs(uv.x - 0.51));
    float below = uv.y - 0.497;
    float jaw = step(0.0, below) * (1.0 - smoothstep(0.03, 0.11, below));
    uv.y += uOpen * 0.022 * side * jaw;
    // सिर्फ़ बाल और कंधे के कण हिलते हैं, चेहरा स्थिर रहता है
    float outer = smoothstep(0.18, 0.30, distance(aUv, vec2(0.51, 0.40)));
    vec3 p = vec3(uv.x * 2.0 - 1.0, 1.0 - uv.y * 2.0, aZ + 0.02);
    p.x += sin(uTime * 1.3 + aUv.y * 40.0) * 0.005 * outer;
    float scan = 0.88 + 0.12 * step(0.35, fract(aUv.y * 80.0 - uTime * 1.2));
    float twinkle = 1.0 + 0.2 * outer * sin(uTime * 3.0 + aUv.x * 300.0 + aUv.y * 170.0);
    vCol = aCol * scan * twinkle * (1.0 + uOpen * 0.12) * (1.0 - smoothstep(0.82, 1.0, aUv.y));
    gl_Position = uMVP * vec4(p, 1.0);
    gl_PointSize = max(1.0, aSize * uScale);
}
"""
        const val FS = """
precision mediump float;
varying vec3 vCol;
void main() {
    float d = length(gl_PointCoord - vec2(0.5)) * 2.0;
    float a = 1.0 - smoothstep(0.5, 1.0, d);
    vec3 c = min(vCol * 1.1, vec3(1.0)) * a * 0.85;
    gl_FragColor = vec4(c, max(c.r, max(c.g, c.b)));
}
"""
    }
}
