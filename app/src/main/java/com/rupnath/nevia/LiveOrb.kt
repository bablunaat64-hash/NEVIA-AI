package com.rupnath.nevia

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

object LiveOrbConfig {
    // गड़बड़ी हो तो यह false करने से पुराना orb वापस आ जाएगा
    const val USE_GL_ORB = true
}

private const val PI_F = 3.1415927f
private const val TWO_PI = 6.2831855f

// Live के समय नया 3D orb, बाकी समय पुराना visual
@Composable
fun LiveAwareVisual(live: Boolean, modifier: Modifier, state: NeviaState) {
    if (live && LiveOrbConfig.USE_GL_ORB) {
        AndroidView(factory = { ctx -> LiveOrbView(ctx) }, modifier = modifier)
    } else {
        NeviaVisual(modifier, state)
    }
}

class LiveOrbView(context: Context) : GLSurfaceView(context) {
    private val renderer = LiveOrbRenderer(context.resources.displayMetrics.density)

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setZOrderOnTop(true)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    // स्क्रीन पर आते ही चालू, हटते ही बंद और संसाधन छोड़ दिए जाते हैं
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        onResume()
    }

    override fun onDetachedFromWindow() {
        queueEvent { renderer.release() }
        onPause()
        super.onDetachedFromWindow()
    }
}

private class LiveOrbRenderer(private val density: Float) : GLSurfaceView.Renderer {
    private var sphereProg = 0
    private var ringProg = 0
    private var particleProg = 0
    private var sphereBuf: FloatBuffer? = null
    private var ringBuf: FloatBuffer? = null
    private var particleBuf: FloatBuffer? = null
    private var sphereCount = 0
    private var ringVerts = 0
    private var particleCount = 0

    private var sPos = 0; private var sMvp = 0; private var sTime = 0
    private var rPos = 0; private var rUv = 0; private var rMvp = 0
    private var rTime = 0; private var rColor = 0; private var rSeed = 0
    private var pParam = 0; private var pMvp = 0; private var pTime = 0; private var pScale = 0

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var startNs = 0L
    private var ready = false

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        sphereProg = buildProgram(SPHERE_VS, SPHERE_FS)
        ringProg = buildProgram(RING_VS, RING_FS)
        particleProg = buildProgram(PARTICLE_VS, PARTICLE_FS)
        if (sphereProg == 0 || ringProg == 0 || particleProg == 0) {
            ready = false
            return
        }

        sPos = GLES20.glGetAttribLocation(sphereProg, "aPos")
        sMvp = GLES20.glGetUniformLocation(sphereProg, "uMVP")
        sTime = GLES20.glGetUniformLocation(sphereProg, "uTime")

        rPos = GLES20.glGetAttribLocation(ringProg, "aPos")
        rUv = GLES20.glGetAttribLocation(ringProg, "aUV")
        rMvp = GLES20.glGetUniformLocation(ringProg, "uMVP")
        rTime = GLES20.glGetUniformLocation(ringProg, "uTime")
        rColor = GLES20.glGetUniformLocation(ringProg, "uColor")
        rSeed = GLES20.glGetUniformLocation(ringProg, "uSeed")

        pParam = GLES20.glGetAttribLocation(particleProg, "aParam")
        pMvp = GLES20.glGetUniformLocation(particleProg, "uMVP")
        pTime = GLES20.glGetUniformLocation(particleProg, "uTime")
        pScale = GLES20.glGetUniformLocation(particleProg, "uPointScale")

        val sphere = sphereData(32, 48)
        sphereCount = sphere.size / 3
        sphereBuf = floatBuffer(sphere)

        val ring = ringData(1.22f, 1.42f, 96)
        ringVerts = ring.size / 5
        ringBuf = floatBuffer(ring)

        val particles = particleData(60)
        particleCount = particles.size / 4
        particleBuf = floatBuffer(particles)

        startNs = System.nanoTime()
        ready = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(proj, 0, 40f, aspect, 0.1f, 20f)
        Matrix.setLookAtM(view, 0, 0f, 0f, 5.0f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        if (!ready) return
        val t = (System.nanoTime() - startNs) / 1_000_000_000f
        val pulse = 1f + 0.025f * sin(t * 1.6f)

        // 1. घूमते rings (सबसे पीछे)
        drawRing(t, 72f, -18f, t * 22f, 0.10f, 0.86f, 1.0f, 0f)
        drawRing(t, 84f, 35f, -t * 16f, 0.96f, 0.24f, 0.95f, 2.1f)
        // 2. मुख्य glass orb
        drawSphere(t, pulse)
        // 3. चक्कर काटते कण
        drawParticles(t)
    }

    private fun drawRing(
        t: Float, tiltX: Float, tiltZ: Float, spin: Float,
        r: Float, g: Float, b: Float, seed: Float
    ) {
        val buf = ringBuf ?: return
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, tiltZ, 0f, 0f, 1f)
        Matrix.rotateM(model, 0, tiltX, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, spin, 0f, 1f, 0f)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        GLES20.glUseProgram(ringProg)
        GLES20.glUniformMatrix4fv(rMvp, 1, false, mvp, 0)
        GLES20.glUniform1f(rTime, t)
        GLES20.glUniform3f(rColor, r, g, b)
        GLES20.glUniform1f(rSeed, seed)

        buf.position(0)
        GLES20.glEnableVertexAttribArray(rPos)
        GLES20.glVertexAttribPointer(rPos, 3, GLES20.GL_FLOAT, false, 20, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(rUv)
        GLES20.glVertexAttribPointer(rUv, 2, GLES20.GL_FLOAT, false, 20, buf)
        buf.position(0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, ringVerts)
    }

    private fun drawSphere(t: Float, pulse: Float) {
        val buf = sphereBuf ?: return
        Matrix.setIdentityM(model, 0)
        Matrix.scaleM(model, 0, pulse, pulse, pulse)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        GLES20.glUseProgram(sphereProg)
        GLES20.glUniformMatrix4fv(sMvp, 1, false, mvp, 0)
        GLES20.glUniform1f(sTime, t)

        buf.position(0)
        GLES20.glEnableVertexAttribArray(sPos)
        GLES20.glVertexAttribPointer(sPos, 3, GLES20.GL_FLOAT, false, 0, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sphereCount)
    }

    private fun drawParticles(t: Float) {
        val buf = particleBuf ?: return
        GLES20.glUseProgram(particleProg)
        GLES20.glUniformMatrix4fv(pMvp, 1, false, vp, 0)
        GLES20.glUniform1f(pTime, t)
        GLES20.glUniform1f(pScale, density)

        buf.position(0)
        GLES20.glEnableVertexAttribArray(pParam)
        GLES20.glVertexAttribPointer(pParam, 4, GLES20.GL_FLOAT, false, 0, buf)
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleCount)
    }

    // Live बंद होने पर GL संसाधन छोड़ना
    fun release() {
        if (sphereProg != 0) GLES20.glDeleteProgram(sphereProg)
        if (ringProg != 0) GLES20.glDeleteProgram(ringProg)
        if (particleProg != 0) GLES20.glDeleteProgram(particleProg)
        sphereProg = 0
        ringProg = 0
        particleProg = 0
        sphereBuf = null
        ringBuf = null
        particleBuf = null
        ready = false
    }
}

private fun buildProgram(vs: String, fs: String): Int {
    val v = compileShader(GLES20.GL_VERTEX_SHADER, vs)
    val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
    if (v == 0 || f == 0) return 0
    val p = GLES20.glCreateProgram()
    GLES20.glAttachShader(p, v)
    GLES20.glAttachShader(p, f)
    GLES20.glLinkProgram(p)
    val ok = IntArray(1)
    GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
    if (ok[0] == 0) {
        Log.e("LiveOrb", "link: " + GLES20.glGetProgramInfoLog(p))
        GLES20.glDeleteProgram(p)
        return 0
    }
    return p
}

private fun compileShader(type: Int, src: String): Int {
    val s = GLES20.glCreateShader(type)
    GLES20.glShaderSource(s, src)
    GLES20.glCompileShader(s)
    val ok = IntArray(1)
    GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
    if (ok[0] == 0) {
        Log.e("LiveOrb", "shader: " + GLES20.glGetShaderInfoLog(s))
        GLES20.glDeleteShader(s)
        return 0
    }
    return s
}

private fun floatBuffer(data: FloatArray): FloatBuffer =
    ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        .asFloatBuffer().apply { put(data); position(0) }

// गोला: हर त्रिभुज के 3 शीर्ष, शीर्ष = सतह की दिशा (normal)
private fun sphereData(stacks: Int, slices: Int): FloatArray {
    val data = FloatArray(stacks * slices * 6 * 3)
    fun pt(i: Int, j: Int): FloatArray {
        val th = PI_F * i / stacks
        val ph = TWO_PI * j / slices
        return floatArrayOf(sin(th) * cos(ph), cos(th), sin(th) * sin(ph))
    }
    var k = 0
    for (i in 0 until stacks) for (j in 0 until slices) {
        val a = pt(i, j); val b = pt(i + 1, j); val c = pt(i + 1, j + 1); val d = pt(i, j + 1)
        for (v in arrayOf(a, b, c, a, c, d)) for (x in v) data[k++] = x
    }
    return data
}

// रिंग: x,y,z,u,v (u = चक्कर, v = चौड़ाई)
private fun ringData(inner: Float, outer: Float, seg: Int): FloatArray {
    val d = FloatArray((seg + 1) * 2 * 5)
    var k = 0
    for (i in 0..seg) {
        val t = i.toFloat() / seg
        val a = TWO_PI * t
        val cx = cos(a)
        val cz = sin(a)
        d[k++] = cx * inner; d[k++] = 0f; d[k++] = cz * inner; d[k++] = t; d[k++] = 0f
        d[k++] = cx * outer; d[k++] = 0f; d[k++] = cz * outer; d[k++] = t; d[k++] = 1f
    }
    return d
}

// कण: seed, त्रिज्या, गति, आकार
private fun particleData(n: Int): FloatArray {
    val rnd = java.util.Random(7)
    val d = FloatArray(n * 4)
    for (i in 0 until n) {
        d[i * 4] = rnd.nextFloat() * TWO_PI
        d[i * 4 + 1] = 1.25f + rnd.nextFloat() * 0.35f
        d[i * 4 + 2] = 0.25f + rnd.nextFloat() * 0.5f
        d[i * 4 + 3] = 5f + rnd.nextFloat() * 7f
    }
    return d
}

private const val SPHERE_VS = """
attribute vec3 aPos;
uniform mat4 uMVP;
varying vec3 vN;
void main() {
    vN = aPos;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

private const val SPHERE_FS = """
precision mediump float;
varying vec3 vN;
uniform float uTime;
void main() {
    vec3 n = normalize(vN);
    float facing = n.z;
    float fres = pow(1.0 - clamp(facing, 0.0, 1.0), 2.2);
    vec3 violet = vec3(0.36, 0.12, 0.92);
    vec3 deep = vec3(0.07, 0.02, 0.28);
    vec3 pink = vec3(0.96, 0.24, 0.95);
    vec3 cyan = vec3(0.10, 0.86, 1.0);
    vec3 L = normalize(vec3(-0.45, 0.6, 0.75));
    float diff = max(dot(n, L), 0.0);
    float bandMix = 0.5 + 0.5 * n.y;
    vec3 col = mix(deep, violet, bandMix) * (0.45 + 0.75 * diff);
    col += mix(pink, cyan, bandMix) * fres * 1.1;
    vec3 H = normalize(L + vec3(0.0, 0.0, 1.0));
    col += vec3(1.0) * pow(max(dot(n, H), 0.0), 48.0) * 0.7;

    // घूमता हुआ ∞ (लेम्निस्केट)
    float ang = uTime * 0.35;
    vec2 p = vec2(cos(ang) * n.x - sin(ang) * n.y, sin(ang) * n.x + cos(ang) * n.y);
    float a2 = 0.1764;
    float r2 = dot(p, p);
    float f = r2 * r2 - 2.0 * a2 * (p.x * p.x - p.y * p.y);
    vec2 g = vec2(4.0 * r2 * p.x - 4.0 * a2 * p.x, 4.0 * r2 * p.y + 4.0 * a2 * p.y);
    float d = abs(f) / max(length(g), 0.0001);
    float line = smoothstep(0.05, 0.0, d);
    float glow = exp(-d * 7.0) * 0.55;
    float front = smoothstep(0.1, 0.5, facing);
    vec3 infCol = mix(cyan, pink, 0.5 + 0.5 * sin(uTime * 0.8 + p.x * 3.0));
    col += infCol * glow * front;
    col = mix(col, infCol * 1.5 + vec3(0.25), line * front);
    gl_FragColor = vec4(col, 1.0);
}
"""

private const val RING_VS = """
attribute vec3 aPos;
attribute vec2 aUV;
uniform mat4 uMVP;
varying vec2 vUV;
void main() {
    vUV = aUV;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

private const val RING_FS = """
precision mediump float;
varying vec2 vUV;
uniform float uTime;
uniform vec3 uColor;
uniform float uSeed;
void main() {
    float edge = 1.0 - abs(vUV.y * 2.0 - 1.0);
    edge = edge * edge;
    float ang = vUV.x * 6.2831853;
    float sweep = 0.5 + 0.5 * sin(ang * 3.0 - uTime * 1.3 + uSeed);
    float a = edge * (0.25 + 0.75 * sweep) * 0.9;
    gl_FragColor = vec4(uColor * a, a);
}
"""

private const val PARTICLE_VS = """
attribute vec4 aParam;
uniform mat4 uMVP;
uniform float uTime;
uniform float uPointScale;
varying vec4 vCol;
void main() {
    float a = aParam.x + uTime * aParam.z;
    vec3 p = vec3(cos(a) * aParam.y, sin(a * 0.7 + aParam.x) * 0.18, sin(a) * aParam.y);
    gl_Position = uMVP * vec4(p, 1.0);
    gl_PointSize = aParam.w * uPointScale;
    float tint = step(0.5, fract(aParam.x * 0.159));
    float tw = 0.5 + 0.5 * sin(uTime * 2.0 + aParam.x * 4.0);
    vCol = vec4(mix(vec3(0.10, 0.86, 1.0), vec3(0.96, 0.24, 0.95), tint), tw);
}
"""

private const val PARTICLE_FS = """
precision mediump float;
varying vec4 vCol;
void main() {
    vec2 c = gl_PointCoord - vec2(0.5);
    float d = length(c) * 2.0;
    float a = (1.0 - smoothstep(0.0, 1.0, d)) * vCol.a * 0.9;
    gl_FragColor = vec4(vCol.rgb * a, a);
}
"""
