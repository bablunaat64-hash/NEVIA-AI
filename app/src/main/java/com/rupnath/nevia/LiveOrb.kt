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

// AI का चुना हुआ आकार (खाली हो तो शब्दों से पहचान होगी)
object HologramState {
    @Volatile var emoji: String = ""
}

private const val PI_F = 3.1415927f
private const val TWO_PI = 6.2831855f

// हर हालत का रंग, गति और pulse
private val OrbCyan = floatArrayOf(0.10f, 0.86f, 1.0f)
private val OrbBlue = floatArrayOf(0.12f, 0.35f, 1.0f)
private val OrbPink = floatArrayOf(0.96f, 0.24f, 0.95f)
private val OrbViolet = floatArrayOf(0.55f, 0.22f, 1.0f)
private val OrbAmber = floatArrayOf(1.0f, 0.72f, 0.30f)

// सारे होलोग्राम इसी theme के रंग में
private val HoloBlue = floatArrayOf(0.30f, 0.65f, 1.0f)
private val HoloPink = floatArrayOf(0.85f, 0.35f, 1.0f)

private class Look(
    val energy: Float,
    val pulse: Float,
    val speed: Float,
    val a: FloatArray,
    val b: FloatArray
)

private fun lookOf(s: NeviaState): Look = when (s) {
    NeviaState.Idle -> Look(0.15f, 0.025f, 1f, OrbCyan, OrbPink)
    NeviaState.Listening -> Look(0.55f, 0.04f, 1.5f, OrbCyan, OrbBlue)
    NeviaState.Thinking -> Look(0.6f, 0.02f, 2.8f, OrbViolet, OrbPink)
    NeviaState.Speaking -> Look(0.9f, 0.06f, 1.8f, OrbPink, OrbCyan)
    NeviaState.Error -> Look(0.25f, 0.01f, 0.4f, OrbAmber, OrbPink)
}

// जवाब के पूरे शब्द ("sunday" को "sun" न समझे)
private fun wordsOf(): Set<String> =
    NeviaOverlayService.message.lowercase()
        .split(Regex("[\\s.,!?।:;\"'()\\-]+"))
        .toSet()

// Live में बात किस विषय की है: 0 = NEVIA orb, 1 = पृथ्वी, 2 = सूरज
private fun topicOf(words: Set<String>): Float {
    fun has(vararg w: String) = w.any { it in words }
    return when {
        has("पृथ्वी", "earth") -> 1f
        has("सूरज", "सूर्य", "sun") -> 2f
        else -> 0f
    }
}

// कणों वाला आकार: खाली = कोई आकार नहीं
private fun emojiOf(words: Set<String>): String {
    if (HologramState.emoji.isNotBlank()) return HologramState.emoji
    fun has(vararg w: String) = w.any { it in words }
    return when {
        has("दिल", "heart") -> "❤️"
        has("कुत्ता", "कुत्ते", "dog") -> "🐶"
        has("कार", "गाड़ी", "car") -> "🚗"
        has("घर", "house", "home") -> "🏠"
        has("फूल", "flower") -> "🌸"
        has("फ़ोन", "फोन", "phone") -> "📱"
        has("संगीत", "गाना", "गाने", "music", "song") -> "🎵"
        else -> ""
    }
}

// Live के समय नया 3D orb, बाकी समय पुराना visual
@Composable
fun LiveAwareVisual(live: Boolean, modifier: Modifier, state: NeviaState) {
    if (live && LiveOrbConfig.USE_GL_ORB) {
        AndroidView(
            factory = { ctx -> LiveOrbView(ctx) },
            update = { it.setLiveState(state) },
            modifier = modifier
        )
    } else {
        NeviaVisual(modifier, state)
    }
}

class LiveOrbView(context: Context) : GLSurfaceView(context) {
    private val renderer = LiveOrbRenderer(context.resources)

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setZOrderOnTop(true)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setLiveState(s: NeviaState) {
        renderer.target = s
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

private class LiveOrbRenderer(res: android.content.res.Resources) : GLSurfaceView.Renderer {
    private val density = res.displayMetrics.density
    private val face = FaceHologram(res)
    // HomeScreen से आई हालत (UI thread से लिखी जाती है)
    @Volatile var target: NeviaState = NeviaState.Idle

    private val hologram = HologramLayer(density)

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
    private var sColA = 0; private var sColB = 0; private var sEnergy = 0; private var sMode = 0
    private var rPos = 0; private var rUv = 0; private var rMvp = 0
    private var rTime = 0; private var rColor = 0; private var rSeed = 0
    private var rFade = 0
    private var pParam = 0; private var pMvp = 0; private var pTime = 0; private var pScale = 0
    private var pColA = 0; private var pColB = 0

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)

    // दिखने वाली हालत: target की तरफ़ धीरे-धीरे बदलती है
    private var energy = 0.15f
    private var pulseAmp = 0.025f
    private var speed = 1f
    private var level = 0f
    private val colA = floatArrayOf(0.10f, 0.86f, 1.0f)
    private val colB = floatArrayOf(0.96f, 0.24f, 0.95f)
    private var phase = 0f
    private var lastNs = 0L
    private var ready = false

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        // गहराई की जाँच: पीछे की सतह सामने वाली को न ढके
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)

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
        sColA = GLES20.glGetUniformLocation(sphereProg, "uColA")
        sColB = GLES20.glGetUniformLocation(sphereProg, "uColB")
        sEnergy = GLES20.glGetUniformLocation(sphereProg, "uEnergy")
        sMode = GLES20.glGetUniformLocation(sphereProg, "uMode")

        rPos = GLES20.glGetAttribLocation(ringProg, "aPos")
        rUv = GLES20.glGetAttribLocation(ringProg, "aUV")
        rMvp = GLES20.glGetUniformLocation(ringProg, "uMVP")
        rTime = GLES20.glGetUniformLocation(ringProg, "uTime")
        rColor = GLES20.glGetUniformLocation(ringProg, "uColor")
        rSeed = GLES20.glGetUniformLocation(ringProg, "uSeed")
        rFade = GLES20.glGetUniformLocation(ringProg, "uFade")

        pParam = GLES20.glGetAttribLocation(particleProg, "aParam")
        pMvp = GLES20.glGetUniformLocation(particleProg, "uMVP")
        pTime = GLES20.glGetUniformLocation(particleProg, "uTime")
        pScale = GLES20.glGetUniformLocation(particleProg, "uPointScale")
        pColA = GLES20.glGetUniformLocation(particleProg, "uColA")
        pColB = GLES20.glGetUniformLocation(particleProg, "uColB")

        val sphere = sphereData(48, 64)
        sphereCount = sphere.size / 3
        sphereBuf = floatBuffer(sphere)

        val ring = ringData(1.22f, 1.42f, 96)
        ringVerts = ring.size / 5
        ringBuf = floatBuffer(ring)

        val particles = particleData(60)
        particleCount = particles.size / 4
        particleBuf = floatBuffer(particles)

        hologram.create()
        face.create()

        lastNs = 0L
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
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (!ready) return

        val now = System.nanoTime()
        val dt = if (lastNs == 0L) 0f else ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
        lastNs = now

        // हालत बदलने पर रंग, ऊर्जा और गति धीरे-धीरे बदलते हैं
        val state = target
        val exec = NeviaLevels.isExecuting()
        val goal = if (exec) Look(0.95f, 0.05f, 3.2f, OrbViolet, OrbCyan) else lookOf(state)
        val k = (dt * 3.5f).coerceAtMost(1f)
        energy += (goal.energy - energy) * k
        pulseAmp += (goal.pulse - pulseAmp) * k
        speed += (goal.speed - speed) * k
        for (i in 0..2) {
            colA[i] += (HoloBlue[i] - colA[i]) * k
            colB[i] += (HoloPink[i] - colB[i]) * k
        }

        // असली आवाज़ का level: Listening में mic, Speaking में speaker
        val raw = when (state) {
            NeviaState.Listening -> NeviaLevels.mic
            NeviaState.Speaking -> NeviaLevels.speak
            else -> 0f
        }
        // तेज़ चढ़ाव, धीमी उतार (झटका नहीं लगेगा)
        val lk = (dt * (if (raw > level) 18f else 6f)).coerceAtMost(1f)
        level += (raw - level) * lk

        phase += dt * speed

        val t = phase
        // अनियमित धड़कन + आवाज़ का असर
        val pulse = 1f + pulseAmp * (0.5f + 0.5f * sin(t * 2.2f) * sin(t * 5.3f)) + level * 0.09f
        val glowEnergy = (energy + level * 0.35f).coerceAtMost(1.2f)

        // बात का विषय (Listening में NEVIA orb ही रहेगा)
        val listening = state == NeviaState.Listening
        val words = if (listening) emptySet() else wordsOf()
        // AI ने दृश्य चुना हो तो पृथ्वी/सूरज वाला गोला उसे न ढके
        val topic = if (HologramState.emoji.isBlank()) topicOf(words) else 0f
        // "face" = NEVIA का चेहरा; चुना हुआ दृश्य सुनते समय भी टिका रहता है
        val chosen = emojiOf(words)
        val emoji = if (topic > 0f || chosen == "face") "" else chosen

        face.drawBackdrop(t)
        if (emoji.isNotEmpty()) {
            drawBase(t)
            hologram.draw(vp, emoji, dt, t, level, colA)
        } else if (topic > 0f) {
            drawSphere(t, pulse, glowEnergy, topic)
        } else {
            val open = if (state == NeviaState.Speaking) (level * 1.8f).coerceIn(0f, 1f) else 0f
            face.drawFace(vp, t, open)
            drawBase(t)
            drawRing(t, 14f, -10f, t * 22f, colB, 0f)
            drawRing(t, 18f, 12f, -t * 16f, colA, 2.1f)
            drawRing(t, 8f, 0f, t * 30f, colB, 4.2f)
            if (exec) drawRing(t, 30f, 20f, -t * 40f, HoloBlue, 4.0f)
        }
        // 3. चक्कर काटते कण
        drawParticles(t)
    }

    private fun drawRing(
        t: Float, tiltX: Float, tiltZ: Float, spin: Float,
        col: FloatArray, seed: Float
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, tiltZ, 0f, 0f, 1f)
        Matrix.rotateM(model, 0, tiltX, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, spin, 0f, 1f, 0f)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        paintRing(t, col, seed, 1f)
    }

    // नीचे का projector: गोल base और ऊपर उठती रोशनी के छल्ले
    private fun drawBase(t: Float) {
        for (i in 0..4) {
            val rise = if (i < 2) 0f else (t * 0.3f + i / 3f) % 1f
            val size = if (i == 1) 0.45f else 0.75f - rise * 0.2f
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, 0f, -1.35f + rise * 0.8f, 0f)
            Matrix.rotateM(model, 0, 12f, 1f, 0f, 0f)
            Matrix.scaleM(model, 0, size, size, size)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            paintRing(t, if (i == 1) colB else colA, i * 1.7f, if (i < 2) 1f else 0.5f * (1f - rise))
        }
    }

    private fun paintRing(t: Float, col: FloatArray, seed: Float, fade: Float) {
        val buf = ringBuf ?: return
        GLES20.glUseProgram(ringProg)
        GLES20.glUniform1f(rFade, fade)
        GLES20.glUniformMatrix4fv(rMvp, 1, false, mvp, 0)
        GLES20.glUniform1f(rTime, t)
        GLES20.glUniform3f(rColor, col[0], col[1], col[2])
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

    private fun drawSphere(t: Float, pulse: Float, glowEnergy: Float, mode: Float) {
        val buf = sphereBuf ?: return
        Matrix.setIdentityM(model, 0)
        Matrix.scaleM(model, 0, pulse, pulse, pulse)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        GLES20.glUseProgram(sphereProg)
        GLES20.glUniformMatrix4fv(sMvp, 1, false, mvp, 0)
        GLES20.glUniform1f(sTime, t)
        GLES20.glUniform3f(sColA, colA[0], colA[1], colA[2])
        GLES20.glUniform3f(sColB, colB[0], colB[1], colB[2])
        GLES20.glUniform1f(sEnergy, glowEnergy)
        GLES20.glUniform1f(sMode, mode)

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
        GLES20.glUniform3f(pColA, colA[0], colA[1], colA[2])
        GLES20.glUniform3f(pColB, colB[0], colB[1], colB[2])

        buf.position(0)
        GLES20.glEnableVertexAttribArray(pParam)
        GLES20.glVertexAttribPointer(pParam, 4, GLES20.GL_FLOAT, false, 0, buf)
        GLES20.glDepthMask(false)
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleCount)
        GLES20.glDepthMask(true)
    }

    // Live बंद होने पर GL संसाधन छोड़ना
    fun release() {
        hologram.release()
        face.release()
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
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec3 vN;
uniform float uMode;
float hash3(vec3 p) {
    return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
}
float vnoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash3(i);
    float b = hash3(i + vec3(1.0, 0.0, 0.0));
    float c = hash3(i + vec3(0.0, 1.0, 0.0));
    float d = hash3(i + vec3(1.0, 1.0, 0.0));
    float e = hash3(i + vec3(0.0, 0.0, 1.0));
    float g = hash3(i + vec3(1.0, 0.0, 1.0));
    float h = hash3(i + vec3(0.0, 1.0, 1.0));
    float k = hash3(i + vec3(1.0, 1.0, 1.0));
    return mix(mix(mix(a, b, f.x), mix(c, d, f.x), f.y),
               mix(mix(e, g, f.x), mix(h, k, f.x), f.y), f.z);
}
uniform float uTime;
uniform float uEnergy;
uniform vec3 uColA;
uniform vec3 uColB;
void main() {
    vec3 n = normalize(vN);
    float facing = clamp(n.z, 0.0, 1.0);

    // पृथ्वी मोड: समुद्र, ज़मीन और बादल
    if (uMode > 0.5 && uMode < 1.5) {
        float land = vnoise(n * 3.0) * 0.6 + vnoise(n * 7.0) * 0.4;
        float isLand = smoothstep(0.52, 0.58, land);
        vec3 ocean = vec3(0.04, 0.22, 0.55);
        vec3 grass = vec3(0.16, 0.46, 0.22);
        vec3 desert = vec3(0.62, 0.50, 0.30);
        vec3 surf = mix(ocean, mix(grass, desert, smoothstep(0.62, 0.8, land)), isLand);
        float cloud = smoothstep(0.55, 0.75, vnoise(n * 5.0 + vec3(uTime * 0.05, 0.0, 0.0)));
        surf = mix(surf, vec3(0.95), cloud * 0.7);
        vec3 Le = normalize(vec3(-0.5, 0.4, 0.8));
        float lit = 0.25 + 0.85 * max(dot(n, Le), 0.0);
        float atmo = pow(1.0 - facing, 3.0);
        float lum = dot(surf, vec3(0.3, 0.6, 0.1)) * lit;
        vec3 holo = mix(vec3(0.14, 0.08, 0.55), vec3(0.50, 0.75, 1.0), clamp(lum * 1.6, 0.0, 1.0));
        holo = mix(holo, vec3(0.90, 0.45, 1.0), isLand * 0.45);
        gl_FragColor = vec4(holo + vec3(0.6, 0.4, 1.0) * atmo, 1.0);
        return;
    }
    // सूरज मोड: चमकती सतह और corona
    if (uMode > 1.5) {
        float g = vnoise(n * 4.0 + vec3(uTime * 0.3)) * 0.6 + vnoise(n * 9.0 - vec3(uTime * 0.5)) * 0.4;
        vec3 sunCol = mix(vec3(0.45, 0.15, 0.85), vec3(0.95, 0.75, 1.0), g);
        float corona = pow(1.0 - facing, 2.0);
        gl_FragColor = vec4(sunCol + vec3(0.5, 0.4, 1.0) * corona * 1.5, 1.0);
        return;
    }
    float rim = pow(1.0 - facing, 2.5);

    // काँच जैसा गहरा अंदरूनी रंग, किनारे पर चमक
    vec3 deep = vec3(0.05, 0.01, 0.20);
    vec3 L = normalize(vec3(-0.4, 0.5, 0.8));
    float diff = max(dot(n, L), 0.0);
    vec3 col = deep + uColB * 0.12 * diff * (0.6 + uEnergy);
    col += uColA * (0.10 + 0.25 * uEnergy) * (1.0 - rim) * facing;
    col += mix(uColB, uColA, 0.5 + 0.5 * n.y) * rim * (1.4 + 0.6 * uEnergy);

    // ऊपर-बाएँ की सफ़ेद चमक
    vec3 H = normalize(L + vec3(0.0, 0.0, 1.0));
    col += vec3(1.0) * pow(max(dot(n, H), 0.0), 60.0) * 0.9;

    // घूमता हुआ ∞ (लेम्निस्केट), मोटा और चमकदार
    float ang = uTime * 0.35;
    vec2 p = vec2(cos(ang) * n.x - sin(ang) * n.y, sin(ang) * n.x + cos(ang) * n.y);
    float a2 = 0.22;
    float r2 = dot(p, p);
    float f = r2 * r2 - 2.0 * a2 * (p.x * p.x - p.y * p.y);
    vec2 g = vec2(4.0 * r2 * p.x - 4.0 * a2 * p.x, 4.0 * r2 * p.y + 4.0 * a2 * p.y);
    float d = abs(f) / max(length(g), 0.0001);
    float core = smoothstep(0.07, 0.0, d);
    float halo = exp(-d * 5.0) * 0.8;
    float front = smoothstep(0.05, 0.4, facing);
    vec3 infCol = mix(uColA, uColB, 0.5 + 0.5 * sin(uTime * 0.8 + p.x * 3.0));
    col += infCol * halo * front;
    col = mix(col, vec3(0.95) + infCol * 0.3, core * front);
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
uniform float uFade;
void main() {
    float edge = 1.0 - abs(vUV.y * 2.0 - 1.0);
    edge = edge * edge;
    float ang = vUV.x * 6.2831853;
    float sweep = 0.5 + 0.5 * sin(ang * 3.0 - uTime * 1.3 + uSeed);
    float a = edge * (0.55 + 0.45 * sweep) * uFade;
    gl_FragColor = vec4(uColor * a, a);
}
"""

private const val PARTICLE_VS = """
attribute vec4 aParam;
uniform mat4 uMVP;
uniform float uTime;
uniform float uPointScale;
uniform vec3 uColA;
uniform vec3 uColB;
varying vec4 vCol;
void main() {
    float a = aParam.x + uTime * aParam.z;
    vec3 p = vec3(cos(a) * aParam.y, sin(a * 0.7 + aParam.x) * 0.18, sin(a) * aParam.y);
    gl_Position = uMVP * vec4(p, 1.0);
    gl_PointSize = aParam.w * uPointScale;
    float tint = step(0.5, fract(aParam.x * 0.159));
    float tw = 0.5 + 0.5 * sin(uTime * 2.0 + aParam.x * 4.0);
    vCol = vec4(mix(uColA, uColB, tint), tw);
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
