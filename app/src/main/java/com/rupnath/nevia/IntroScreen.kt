package com.rupnath.nevia

import android.media.MediaPlayer
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val BgBlack = Color(0xFF000000)
private val NeonPurple = Color(0xFF9B3DFF)
private val NeonBlue = Color(0xFF3DA5FF)
private val IntroPink = Color(0xFFE040FB)
private val IconPurple = Color(0xFF5A1FE0)

// Audio इसी समय (सेकंड) पर रुकेगी। आगे का हिस्सा Key screen में चलता है।
private const val STOP_SEC = 26.3f
// हर icon कितने सेकंड में AI Core से निकलकर orbit पर पहुँचेगा
private const val ICON_FLY_SEC = 0.6f
// Icon orbit की दूरी (dp)
private const val ORBIT_DP = 110f

private data class IntroCaption(val start: Float, val end: Float, val text: String)
private data class IntroFeature(val start: Float, val icon: ImageVector, val label: String)

// समय audio की असली position पर आधारित (अनुमान)। फ़ोन में चलाकर जाँचना होगा।
private val voiceCaptions = listOf(
    IntroCaption(0.2f, 1.8f, "मैं सुन रही हूँ।"),
    IntroCaption(2.5f, 6.5f, "नमस्ते! मैं NEVIA हूँ। आपकी नई AI फोन साथी।"),
    IntroCaption(19.0f, 21.2f, "अब मैं सब संभाल लूँगी।"),
    IntroCaption(21.5f, 26.2f, "अब चलो, मेरा दिमाग जोड़ते हैं Google Gemini की फ्री API की से।")
)

private val features = listOf(
    IntroFeature(7.0f, Icons.Filled.Call, "Call"),
    IntroFeature(8.4f, Icons.Filled.Email, "Message"),
    IntroFeature(10.0f, Icons.Filled.MusicNote, "Music"),
    IntroFeature(11.5f, Icons.Filled.Build, "Coding"),
    IntroFeature(13.2f, Icons.Filled.Phone, "Phone Control"),
    IntroFeature(15.2f, Icons.Filled.Apps, "Apps"),
    IntroFeature(16.5f, Icons.Filled.Send, "WhatsApp"),
    IntroFeature(17.7f, Icons.Filled.Alarm, "Alarm")
)

// Feature का नाम भी उसी समय caption में आता है जब वह बोला जाता है
private val allCaptions: List<IntroCaption> =
    voiceCaptions + features.map { IntroCaption(it.start, it.start + 1.0f, it.label) }

@Composable
fun IntroScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    var muted by remember { mutableStateOf(false) }
    var replayTick by remember { mutableIntStateOf(0) }
    var posSec by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    // Audio शुरू करना (पहली बार और Replay पर)
    DisposableEffect(replayTick) {
        finished = false
        posSec = 0f
        val mp: MediaPlayer? = MediaPlayer.create(context, R.raw.intro_1)
        player = mp
        if (mp == null) {
            finished = true
        } else {
            val v = if (muted) 0f else 1f
            mp.setVolume(v, v)
            mp.setOnCompletionListener { finished = true }
            mp.start()
        }
        onDispose {
            mp?.release()
            if (player === mp) player = null
        }
    }

    // हर frame पर समय: audio की position से जुड़ा, इसलिए animation चिकनी चलती है
    LaunchedEffect(replayTick) {
        var lastRaw = -1
        var basePos = 0f
        var baseNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val mp = player
                if (mp != null && !finished) {
                    val raw = mp.currentPosition
                    if (raw != lastRaw) {
                        lastRaw = raw
                        basePos = raw / 1000f
                        baseNanos = now
                    }
                    val est = basePos + (now - baseNanos) / 1_000_000_000f
                    posSec = est
                    if (est >= STOP_SEC) {
                        mp.pause()
                        finished = true
                    }
                }
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "intro")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)),
        label = "spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse"
    )

    // AI Core कितना जागा है (0 से 1)
    val wake = (posSec / 1.8f).coerceIn(0f, 1f)
    // "सब संभाल लूँगी" के समय हल्की चमक
    val flash = (1f - abs(posSec - 20.1f) / 1.5f).coerceIn(0f, 1f)
    // सभी features आने के बाद ring दिखे
    val ringAlpha = ((posSec - 18.5f) / 0.6f).coerceIn(0f, 1f)

    val active = allCaptions.lastOrNull { posSec >= it.start && posSec <= it.end + 0.3f }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBlack)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // ऊपर: sound और Skip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = {
                muted = !muted
                val v = if (muted) 0f else 1f
                player?.setVolume(v, v)
            }) {
                Icon(
                    imageVector = if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = if (muted) "Sound on" else "Sound off",
                    tint = Color.White
                )
            }
            TextButton(onClick = onFinish) {
                Text("Skip", color = NeonBlue, fontWeight = FontWeight.Bold)
            }
        }

        // बीच में AI Core, ring और features
        Box(modifier = Modifier.size(300.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val r = size.minDimension / 2f
                val orbitPx = ORBIT_DP.dp.toPx()

                // बाहरी neon glow
                val glowR = r * (0.42f + 0.08f * pulse) * (0.3f + 0.7f * wake) * (1f + 0.2f * flash)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NeonPurple.copy(alpha = 0.8f * wake),
                            NeonBlue.copy(alpha = 0.3f * wake),
                            Color.Transparent
                        ),
                        center = c,
                        radius = glowR * 1.6f
                    ),
                    radius = glowR * 1.6f,
                    center = c
                )

                // AI Core का गोला
                val coreR = r * 0.3f * pulse * (0.3f + 0.7f * wake) * (1f + 0.15f * flash)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f * wake),
                            NeonPurple.copy(alpha = 0.9f * wake),
                            Color.Transparent
                        ),
                        center = c,
                        radius = coreR
                    ),
                    radius = coreR,
                    center = c
                )

                // अंदर की energy ring
                drawCircle(
                    color = NeonBlue.copy(alpha = 0.6f * wake),
                    radius = r * 0.5f,
                    center = c,
                    style = Stroke(width = 2.dp.toPx())
                )

                // घूमते particles
                for (k in 0 until 12) {
                    val a = Math.toRadians(spin.toDouble() + k * 30.0)
                    val d = r * 0.7f + r * 0.05f * sin(Math.toRadians(spin.toDouble() * 2 + k * 40.0)).toFloat()
                    drawCircle(
                        color = IntroPink.copy(alpha = 0.7f * wake),
                        radius = 2.dp.toPx(),
                        center = Offset(c.x + (d * cos(a)).toFloat(), c.y + (d * sin(a)).toFloat())
                    )
                }

                // सभी features आने के बाद मोटी, घूमती ring
                if (ringAlpha > 0f) {
                    val ringR = orbitPx + 26.dp.toPx()
                    for (k in 0..2) {
                        drawArc(
                            color = IntroPink.copy(alpha = ringAlpha),
                            startAngle = spin + k * 120f,
                            sweepAngle = 80f,
                            useCenter = false,
                            topLeft = Offset(c.x - ringR, c.y - ringR),
                            size = Size(ringR * 2, ringR * 2),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // Features: AI Core से निकलकर orbit पर पहुँचते हैं, label उनके नीचे
            features.forEachIndexed { i, f ->
                val p = ((posSec - f.start) / ICON_FLY_SEC).coerceIn(0f, 1f)
                if (p > 0f) {
                    val eased = 1f - (1f - p) * (1f - p)
                    val a = Math.toRadians(i * 45.0 - 90.0)
                    val d = ORBIT_DP * eased
                    val dx = (d * cos(a)).toFloat()
                    val dy = (d * sin(a)).toFloat()

                    Column(
                        modifier = Modifier
                            .offset(x = (dx - 48f).dp, y = (dy - 22f).dp)
                            .width(96.dp)
                            .alpha(p),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(IconPurple),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(f.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = f.label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // नीचे caption: बोलने के साथ धीरे-धीरे आना, बोलना खत्म होने पर साफ़ गायब होना
        Box(modifier = Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) {
            if (active != null) {
                val prog = ((posSec - active.start) / (active.end - active.start)).coerceIn(0f, 1f)
                val count = (prog * active.text.length).toInt().coerceIn(0, active.text.length)
                val fade = if (posSec > active.end) {
                    (1f - (posSec - active.end) / 0.3f).coerceIn(0f, 1f)
                } else {
                    1f
                }
                Text(
                    text = active.text.take(count),
                    modifier = Modifier.alpha(fade),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }

        // नीचे: Replay और NEXT
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { replayTick++ }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Replay", tint = Color.White)
            }
            if (finished) {
                Button(
                    onClick = onFinish,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple)
                ) {
                    Text("NEXT", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                }
            }
        }
    }
}
