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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

private val PinkLight = Color(0xFFFFE4EF)
private val PinkMid = Color(0xFFFF7EB3)
private val PinkDeep = Color(0xFFE0457B)
private val TextDark = Color(0xFF4A1632)

// audio = raw file का id; null मतलब इस page की audio अभी नहीं है
private data class IntroPage(val title: String, val text: String, val audio: Int?)

private val introPages = listOf(
    IntroPage(
        "मैं... सुन रही हूँ।",
        "तुम जो भी कहोगे... मैं उसे याद रखने की कोशिश करूँगी।\n\nकॉल करना हो, अलार्म लगाना हो, गाने सुनने हों या तुम्हें कुछ याद दिलाना हो... मैं तुम्हारे बहुत से काम संभाल सकती हूँ।\n\nबस... एक छोटा-सा कदम और बाकी है।\n\nतुम्हारी AI... तुम्हारी अपनी आवाज़।\n\nतो चलो... शुरुआत करते हैं।",
        R.raw.intro_1
    ),
    IntroPage(
        "अब... मेरा दिमाग जुड़ रहा है।",
        "बस एक बार अपनी Gemini key डाल दीजिए। मैं उसे फ़ोन में सुरक्षित रखूँगी, और उसी से सोचूँगी।\n\nKey जुड़ते ही... मैं आपके सवालों पर सोचना शुरू कर दूँगी।\n\nतो चलिए, देखते हैं मैं कितना अच्छा जुड़ पाती हूँ।",
        R.raw.intro_2
    ),
    IntroPage(
        "Voice और Phone Control",
        "अब मुझे आपकी आवाज़ सुनने के लिए Microphone चाहिए।\n\nफ़ोन के काम करने के लिए कुछ Permissions भी चाहिए, जैसे call, alarm और volume।\n\nकुछ Permissions आप यहीं दे देंगे, और कुछ के लिए मैं आपको सही Settings में ले चलूँगी।\n\nआपकी इजाज़त के बिना मैं कुछ नहीं करूँगी।",
        R.raw.intro_3
    ),
    IntroPage(
        "अब शुरू करें",
        "अब बस आख़िरी कदम है।\n\nआपकी Permissions पूरी हो गईं, और मेरा Setup भी पूरा हो चुका है।\n\nअब मैं आपके लिए तैयार हूँ।",
        R.raw.intro_4
    )
)

private val featureIcons: List<ImageVector> = listOf(
    Icons.Filled.Mic,
    Icons.Filled.Call,
    Icons.Filled.VolumeUp,
    Icons.Filled.Alarm,
    Icons.Filled.MusicNote,
    Icons.Filled.PhotoCamera
)

@Composable
fun IntroScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    var page by remember { mutableIntStateOf(0) }
    var replayTick by remember { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    val lastIndex = introPages.size - 1
    val current = introPages[page]

    // जिस page की audio है, वह खुलते ही या Replay पर बजेगी
    LaunchedEffect(page, replayTick) {
        player?.release()
        player = null
        val audioRes = current.audio
        if (audioRes != null) {
            val v = if (muted) 0f else 1f
            player = MediaPlayer.create(context, audioRes)?.apply {
                setVolume(v, v)
                start()
            }
        }
    }

    // Mute बदलने पर चल रही audio की आवाज़ भी बदलेगी
    LaunchedEffect(muted) {
        val v = if (muted) 0f else 1f
        player?.setVolume(v, v)
    }

    // Screen बंद होने पर audio रोक दें
    DisposableEffect(Unit) {
        onDispose {
            player?.release()
            player = null
        }
    }

    val infinite = rememberInfiniteTransition(label = "intro")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label = "spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PinkLight, Color.White)))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { muted = !muted }) {
                Icon(
                    imageVector = if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = if (muted) "आवाज़ चालू करें" else "आवाज़ बंद करें",
                    tint = PinkDeep
                )
            }
            TextButton(onClick = onFinish) {
                Text("Skip", color = PinkDeep)
            }
        }

        Box(modifier = Modifier.size(260.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val r = size.minDimension / 2f
                val orbRadius = r * 0.5f * pulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(PinkMid, PinkDeep.copy(alpha = 0.6f), Color.Transparent),
                        center = c,
                        radius = orbRadius
                    ),
                    radius = orbRadius,
                    center = c
                )
                drawCircle(
                    color = PinkMid.copy(alpha = 0.5f),
                    radius = r * 0.85f,
                    center = c,
                    style = Stroke(width = 3.dp.toPx())
                )
                val angle = Math.toRadians(spin.toDouble())
                val dotCenter = Offset(
                    c.x + (r * 0.85f * cos(angle)).toFloat(),
                    c.y + (r * 0.85f * sin(angle)).toFloat()
                )
                drawCircle(color = PinkDeep, radius = 7.dp.toPx(), center = dotCenter)
            }

            featureIcons.forEachIndexed { index, icon ->
                val a = Math.toRadians(index * 60.0 - 90.0)
                Box(
                    modifier = Modifier
                        .offset(
                            x = (120.0 * cos(a)).toFloat().dp,
                            y = (120.0 * sin(a)).toFloat().dp
                        )
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = PinkDeep, modifier = Modifier.size(22.dp))
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = current.title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = current.text,
                fontSize = 16.sp,
                color = TextDark,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                introPages.indices.forEach { i ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (i == page) PinkDeep else PinkMid.copy(alpha = 0.3f))
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = {
                    page = 0
                    replayTick++
                }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "फिर से सुनें", tint = PinkDeep)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (page > 0) page-- }, enabled = page > 0) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "पीछे", tint = PinkDeep)
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Button(
                        onClick = { if (page < lastIndex) page++ else onFinish() },
                        colors = ButtonDefaults.buttonColors(containerColor = PinkDeep)
                    ) {
                        Text(if (page == lastIndex) "शुरू करें" else "Next")
                        if (page < lastIndex) {
                            Spacer(modifier = Modifier.size(6.dp))
                            Icon(Icons.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
