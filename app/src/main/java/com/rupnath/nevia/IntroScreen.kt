package com.rupnath.nevia

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private data class IntroPage(val audio: Int, val caption: String)
private data class IntroFeature(val label: String, val icon: ImageVector, val angle: Double)

private val introPages = listOf(
    IntroPage(R.raw.onboard_wakeup, "I... am listening, Boss!"),
    IntroPage(R.raw.onboard_intro, "Hello, Boss! I am NEVIA.\nYour AI Phone Companion."),
    IntroPage(R.raw.onboard_features, "I can handle it all, Boss!")
)

// क्रम आवाज़ वाला है, angle इमेज वाली जगह के हिसाब से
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

@Composable
fun IntroScreen(onFinish: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var replay by remember { mutableIntStateOf(0) }
    val voice = rememberOnboardVoice(introPages[page].audio, muted, replay)
    val isFeatures = page == 2

    fun next() {
        if (page < introPages.lastIndex) page++ else onFinish()
    }
    LaunchedEffect(voice, voice.done) {
        if (voice.done) {
            delay(500)
            next()
        }
    }

    val wake by animateFloatAsState(
        if (page > 0 || voice.progress > 0.05f) 1f else 0.25f, tween(900), label = "wake"
    )
    val captionAlpha by animateFloatAsState(if (voice.done) 0f else 1f, tween(400), label = "fade")

    OnboardBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = { muted = !muted }) {
                    Icon(
                        if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        "Sound", tint = OnboardLavender
                    )
                }
                TextButton(onClick = onFinish) {
                    Text("Skip", color = OnboardPurple, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(340.dp), contentAlignment = Alignment.Center) {
                OnboardOrb(
                    modifier = Modifier.size(if (isFeatures) 200.dp else 340.dp),
                    power = wake,
                    nameSize = if (isFeatures) 24 else 40
                )
                if (isFeatures) {
                    introFeatures.forEachIndexed { i, f ->
                        // समय अनुमानित है: नाम आवाज़ के पहले 70% हिस्से में
                        val shown = voice.progress >= 0.02f + i * 0.085f
                        val p by animateFloatAsState(if (shown) 1f else 0f, tween(450), label = f.label)
                        val a = Math.toRadians(f.angle)
                        Column(
                            modifier = Modifier
                                .offset(
                                    x = (128 * p * cos(a)).toFloat().dp,
                                    y = (128 * p * sin(a)).toFloat().dp
                                )
                                .width(88.dp)
                                .alpha(p),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color(0xFF6D2BF0), OnboardPurple)))
                                    .border(2.dp, Brush.linearGradient(listOf(OnboardPink, OnboardBlue)), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(f.icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                            Text(f.label, color = OnboardLavender, fontSize = 12.sp, maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().height(100.dp).alpha(captionAlpha),
                contentAlignment = Alignment.Center
            ) {
                val progress = if (isFeatures) (voice.progress - 0.72f) / 0.22f else voice.progress * 1.2f
                OnboardCaption(introPages[page].caption, progress)
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { replay++ }) {
                    Icon(Icons.Filled.Refresh, "Replay", tint = OnboardLavender)
                }
                Button(
                    onClick = { next() },
                    colors = ButtonDefaults.buttonColors(containerColor = OnboardPurple)
                ) {
                    Text("Next", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
