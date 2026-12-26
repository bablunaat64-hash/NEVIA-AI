package com.rupnath.nevia

import android.graphics.Bitmap
import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.sqrt

// हँसने का इशारा (NeviaLive से आएगा)
object FaceMood {
    @Volatile var laughUntil = 0L
    fun laugh() {
        laughUntil = android.os.SystemClock.uptimeMillis() + 2500L
    }
}

// इस पल का भाव: मुँह, मुस्कान, पलक (0 से 1) और बालों की लहर
class FacePose(
    val open: Float, val smile: Float, val blink: Float,
    val wave1: Float, val wave2: Float
)

// होंठ, मुस्कान और बाल: image और कण दोनों इसी से हिलते हैं
internal const val FACE_MOVE = """
uniform float uOpen;
uniform float uSmile;
uniform vec2 uWave;
vec2 faceMove(vec2 uv) {
    vec2 d = vec2(0.0);
    float side = 1.0 - smoothstep(0.025, 0.065, abs(uv.x - 0.51));
    float below = uv.y - 0.497;
    float jaw = step(0.0, below) * (1.0 - smoothstep(0.03, 0.11, below));
    d.y += uOpen * 0.022 * side * jaw;
    // होंठों के कोने ऊपर और बाहर
    float cx = (abs(uv.x - 0.51) - 0.048) / 0.022;
    float cy = (uv.y - 0.496) / 0.022;
    float corner = exp(-cx * cx - cy * cy);
    d.y -= uSmile * 0.010 * corner;
    d.x += sign(uv.x - 0.51) * uSmile * 0.006 * corner;
    // सिर्फ़ बाल लहराते हैं, चेहरा स्थिर रहता है
    float hair = smoothstep(0.17, 0.30, distance(uv, vec2(0.51, 0.40)))
        * (1.0 - smoothstep(0.62, 0.76, uv.y));
    d.x += sin(uWave.x + uv.y * 22.0) * 0.008 * hair;
    d.y += sin(uWave.y + uv.x * 18.0) * 0.003 * hair;
    return d;
}
"""

// पलक: आँख का कितना हिस्सा ढका है (x = ढका, y = पलक की रेखा)
internal const val FACE_LID = """
uniform float uBlink;
vec2 faceLid(vec2 uv) {
    float ex = uv.x < 0.51 ? 0.435 : 0.586;
    vec2 e = vec2((uv.x - ex) / 0.046, (uv.y - 0.359) / 0.023);
    float inside = step(length(e), 1.0) * step(0.05, uBlink);
    float lidY = 0.336 + uBlink * 0.038;
    float covered = inside * step(uv.y, lidY);
    float lash = inside * (1.0 - step(0.003, abs(uv.y - lidY)));
    return vec2(covered, lash);
}
"""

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
                // पलक बंद होने पर यहाँ गाल जैसी त्वचा का रंग आएगा
                val s = px[minOf(h - 1, y + (h * 0.048f).toInt()) * w + x]
                data.add(floatArrayOf(
                    u, v, depth(u, v), r, g, b, step * 1.5f,
                    ((s shr 16) and 255) / 255f, ((s shr 8) and 255) / 255f, (s and 255) / 255f
                ))
            }
        }
        sample(3, false)
        sample(2, true)

        count = data.size
        val buf = ByteBuffer.allocateDirect(count * 40)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        data.forEach { buf.put(it) }
        buf.position(0)

        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vbo = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, count * 40, buf, GLES20.GL_STATIC_DRAW)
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

    fun draw(mvp: FloatArray, time: Float, pose: FacePose) {
        if (prog == 0 || count == 0) return
        val view = IntArray(4)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, view, 0)
        GLES20.glUseProgram(prog)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uMVP"), 1, false, mvp, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTime"), time)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uOpen"), pose.open)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uSmile"), pose.smile)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uBlink"), pose.blink)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uWave"), pose.wave1, pose.wave2)
        // image का एक pixel screen पर कितना बड़ा है
        val scale = view[3] / 3.64f * 2.9f / 1024f
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uScale"), scale)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val names = arrayOf("aUv", "aZ", "aCol", "aSize", "aSkin")
        val sizes = intArrayOf(2, 1, 3, 1, 3)
        val locs = IntArray(5) { GLES20.glGetAttribLocation(prog, names[it]) }
        var offset = 0
        for (i in 0..4) {
            GLES20.glEnableVertexAttribArray(locs[i])
            GLES20.glVertexAttribPointer(locs[i], sizes[i], GLES20.GL_FLOAT, false, 40, offset)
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
attribute vec3 aSkin;
uniform mat4 uMVP;
uniform float uTime;
uniform float uScale;
varying vec3 vCol;
""" + FACE_MOVE + FACE_LID + """
void main() {
    vec2 uv = aUv + faceMove(aUv);
    float outer = smoothstep(0.18, 0.30, distance(aUv, vec2(0.51, 0.40)));
    vec3 p = vec3(uv.x * 2.0 - 1.0, 1.0 - uv.y * 2.0, aZ + 0.02);
    vec2 lid = faceLid(aUv);
    vec3 col = mix(aCol, aSkin, lid.x);
    col = mix(col, vec3(0.75, 0.65, 1.0), lid.y);
    float scan = 0.88 + 0.12 * step(0.35, fract(aUv.y * 80.0 - uTime * 1.2));
    float twinkle = 1.0 + 0.2 * outer * sin(uTime * 3.0 + aUv.x * 300.0 + aUv.y * 170.0);
    vCol = col * scan * twinkle * (1.0 + uOpen * 0.12) * (1.0 - smoothstep(0.82, 1.0, aUv.y));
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
