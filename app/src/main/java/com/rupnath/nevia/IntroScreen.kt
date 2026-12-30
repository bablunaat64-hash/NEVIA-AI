package com.rupnath.nevia

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private data class IntroFeature(val label: String, val icon: ImageVector, val angle: Double)

private val introAudio = listOf(R.raw.onboard_wakeup, R.raw.onboard_intro, R.raw.onboard_features)
private val introCaptions = listOf(
    "I... am listening, Boss!",
    "Hello, Boss! I am NEVIA.\nYour AI Phone Companion.",
    "I can handle it all, Boss!"
)

// क्रम आवाज़ वाला है
private val introFeatures = listOf(
    IntroFeature("Call", Icons.Filled.Call, -90.0),
    IntroFeature("Message", Icons.Filled.Chat, -45.0),
    IntroFeature("Music", Icons.Filled.MusicNote, 0.0),
    IntroFeature("Coding", Icons.Filled.Code, 45.0),
    IntroFeature("Phone Control", Icons.Filled.Settings, 90.0),
    IntroFeature("Apps", Icons.Filled.Apps, 135.0),
    IntroFeature("WhatsApp", Icons.Filled.Send, 225.0),
    IntroFeature("Alarm", Icons.Filled.Notifications, 180.0)
)

private val IntroText = Color(0xFFEBDDFF)

// stage: 0 = touch, 1-3 = आवाज़, 4 = आखिरी screen
@Composable
fun IntroScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var muted by rememberSaveable { mutableStateOf(false) }
    val time = rememberIntroTime()
    val voice = if (stage in 1..3) rememberOnboardVoice(introAudio[stage - 1], muted, 0) else null
    val progress = voice?.progress ?: 0f

    // आवाज़ चलते समय music धीमा
    IntroMusic(muted, if (voice != null && !voice.done) 0.22f else 0.6f)

    LaunchedEffect(stage, voice?.done) {
        if (voice?.done == true) {
            delay(700)
            stage++
        }
    }

    // हर icon के निकलने का हिसाब, और उसी पल एक beep
    val shownCount = when (stage) {
        4 -> introFeatures.size
        3 -> introFeatures.indices.count { progress >= 0.02f + it * 0.085f }
        else -> 0
    }
    var beeped by remember { mutableIntStateOf(0) }
    LaunchedEffect(shownCount) {
        while (beeped < shownCount) {
            if (!muted) introBeep(context)
            beeped++
        }
    }

    val power by animateFloatAsState(if (stage > 0) 1f else 0.2f, tween(1500), label = "power")
    val bloom by animateFloatAsState(if (stage == 2 || stage == 3) 1f else 0f, tween(2000), label = "bloom")
    val ending by animateFloatAsState(if (stage == 4) 1f else 0f, tween(1400), label = "end")

    // आखिर में icons घूमते हुए बीच की बिंदी में समा जाते हैं
    val collapse by animateFloatAsState(if (stage == 4) 1f else 0f, tween(2600), label = "collapse")

    Box(Modifier.fillMaxSize()) {
        IntroSky(Modifier.fillMaxSize(), time)
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = { muted = !muted }) {
                    Icon(
                        if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        "Sound", tint = IntroText
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(340.dp).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = stage == 0
                ) { stage = 1 },
                contentAlignment = Alignment.Center
            ) {
                IntroSun(Modifier.fillMaxSize(), power, bloom, time)
                introFeatures.forEachIndexed { i, f ->
                    val shown = stage == 4 || (stage == 3 && progress >= 0.02f + i * 0.085f)
                    val p by animateFloatAsState(if (shown) 1f else 0f, tween(600), label = f.label)
                    Column(
                        Modifier
                            .width(88.dp)
                            .graphicsLayer {
                                val turn = f.angle + time.value * 22f + 720f * collapse * collapse
                                val a = Math.toRadians(turn)
                                val radius = 128.dp.toPx() * p * (1f - collapse)
                                translationX = (radius * cos(a)).toFloat()
                                translationY = (radius * sin(a)).toFloat()
                                scaleX = 1f - 0.85f * collapse
                                scaleY = scaleX
                                alpha = p * (1f - collapse * collapse * collapse)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(46.dp)
                                .background(Color(0xE6160A2C), CircleShape)
                                .border(1.dp, Color(0xFFD27BFF), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(f.icon, null, tint = IntroText, modifier = Modifier.size(22.dp))
                        }
                        Text(f.label, color = IntroText, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                when (stage) {
                    0 -> IntroLine("Touch the light")
                    4 -> Column(
                        Modifier.alpha(ending),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("N E V I A", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(12.dp))
                        IntroLine("Your AI. Your voice.")
                    }
                    else -> {
                        val typed = if (stage == 3) (progress - 0.72f) / 0.22f else progress * 1.2f
                        val text = introCaptions[stage - 1]
                        IntroLine(text.take((typed * text.length).toInt().coerceIn(0, text.length)))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.height(56.dp), contentAlignment = Alignment.Center) {
                if (stage == 4) {
                    OutlinedButton(onClick = onFinish, modifier = Modifier.alpha(ending)) {
                        Text("Let's get started  →", color = IntroText, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroLine(text: String) {
    Text(text, color = IntroText, fontSize = 20.sp, lineHeight = 28.sp, textAlign = TextAlign.Center)
}

/**
 * हर icon पर Android का अपना beep, पूरे volume पर।
 * Media volume बहुत कम हो तो आवाज़ धीमी सुनाई देगी।
 */
private fun introBeep(context: Context) {
    try {
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 400)
    } catch (e: Exception) {
        // आवाज़ न बजे तो app न रुके
    }
}

@Composable
private fun IntroMusic(muted: Boolean, level: Float) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val player = remember { MediaPlayer.create(context, R.raw.intro_music) }
    DisposableEffect(player) {
        player?.isLooping = true
        player?.start()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player?.pause()
            if (event == Lifecycle.Event.ON_RESUME) player?.start()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player?.release()
        }
    }
    val volume by animateFloatAsState(if (muted) 0f else level, tween(600), label = "music")
    SideEffect { player?.setVolume(volume, volume) }
}
