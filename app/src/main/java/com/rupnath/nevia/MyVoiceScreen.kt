package com.rupnath.nevia

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF12043F)
private val Neon = Color(0xFFE24BFF)
private val Sky = Color(0xFF28D7FF)

@Composable
fun MyVoiceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nevia_voiceid", Context.MODE_PRIVATE) }
    var onlyMe by remember { mutableStateOf(prefs.getBoolean("only_me", false)) }

    BackHandler(onBack = onBack)

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding()
            .verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(50.dp).glass(25).clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", tint = Plum) }
            Spacer(Modifier.width(14.dp))
            Text("जगाने वाले शब्द", color = Plum, fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold)
        }

        Banner()

        Row(
            Modifier.fillMaxWidth().glass(24).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("जगाने वाले शब्द", color = Plum, fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold)
                Text("Live में \"सुनो\" या \"मेरा काम करो\" कहने पर ही जवाब",
                    color = Plum, fontSize = 12.sp)
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = onlyMe,
                onCheckedChange = {
                    onlyMe = it
                    prefs.edit().putBoolean("only_me", it).apply()
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = DeepPink, checkedThumbColor = Color.White
                )
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WordBox("सुनो", Icons.Rounded.Headphones, Modifier.weight(1f))
            WordBox("मेरा काम करो", Icons.Rounded.Bolt, Modifier.weight(1f))
        }
    }
}

// गहरा डिब्बा: दोनों तरफ़ तरंगें, नीचे घेरे और बीच में चमकता mic
@Composable
private fun Banner() {
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().height(180.dp).clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF2E0666), Night, Color(0xFF06185C))))
            .border(2.dp, DeepPink, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val tall = listOf(
                0.05f, 0.09f, 0.14f, 0.23f, 0.15f, 0.20f,
                0.28f, 0.19f, 0.11f, 0.15f, 0.07f
            )
            tall.forEachIndexed { i, t ->
                val left = w * (0.09f + i * 0.023f)
                val right = w * (0.68f + i * 0.023f)
                val half = h * t
                val y = h * 0.47f
                drawLine(Neon, Offset(left, y - half), Offset(left, y + half),
                    4.dp.toPx(), StrokeCap.Round)
                drawLine(Sky, Offset(right, y - half), Offset(right, y + half),
                    4.dp.toPx(), StrokeCap.Round)
            }
            listOf(0.86f, 0.62f, 0.38f).forEachIndexed { i, part ->
                val ring = Size(w * part, h * 0.2f * part)
                drawOval(
                    Brush.horizontalGradient(listOf(Neon, Sky)),
                    Offset((w - ring.width) / 2f, h * 0.87f - ring.height / 2f),
                    ring,
                    alpha = 0.45f + i * 0.2f,
                    style = Stroke(2.dp.toPx())
                )
            }
            // गोले के पीछे की चमक
            val middle = Offset(w / 2f, h * 0.47f)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0x99B44BFF), Color.Transparent), middle, h * 0.55f
                ),
                h * 0.55f, middle
            )
        }
        Box(
            Modifier.padding(bottom = 10.dp).size(108.dp).clip(CircleShape).background(Night)
                .border(5.dp, Brush.linearGradient(listOf(Neon, Sky)), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(52.dp))
        }
    }
}

@Composable
private fun WordBox(word: String, icon: ImageVector, modifier: Modifier) {
    Row(
        modifier.height(64.dp).glass(32).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = DeepPurple, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text(word, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}
