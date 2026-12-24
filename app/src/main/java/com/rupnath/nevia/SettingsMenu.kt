package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// menu में नई चीज़ जोड़नी हो तो इस list में जोड़ें
private class Setting(val id: String, val title: String, val about: String, val icon: ImageVector)

private val settings = listOf(
    Setting("key", "API Key", "Gemini key डालें या बदलें", Icons.Rounded.VpnKey),
    Setting("voice", "आवाज़", "NEVIA की आवाज़ चुनें", Icons.Rounded.RecordVoiceOver),
    Setting("permissions", "Permissions", "Phone की इजाज़तें", Icons.Rounded.Security)
)

// चुना हुआ button गहरे बैंगनी रंग से भर जाता है
@Composable
fun SoftCard(selected: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val fill = if (selected) listOf(DeepPink, DeepPurple) else listOf(Color.White, Color(0xFFECEAFF))
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, clip = false, ambientColor = DeepPink, spotColor = DeepPink)
            .clip(shape)
            .background(Brush.verticalGradient(fill))
            .border(2.dp, CardBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun SettingsMenu(open: Boolean, onClose: () -> Unit, onPick: (String) -> Unit) {
    var picked by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = open, onBack = onClose)

    // रंग भरता हुआ दिखे, फिर screen खुले
    LaunchedEffect(picked) {
        val id = picked ?: return@LaunchedEffect
        delay(180L)
        picked = null
        onPick(id)
    }

    AnimatedVisibility(visible = open, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color(0x66180E66))
                .pointerInput(Unit) { detectTapGestures { onClose() } }
        )
    }
    AnimatedVisibility(
        visible = open,
        enter = slideInHorizontally { -it },
        exit = slideOutHorizontally { -it }
    ) {
        Column(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.82f)
                .clip(RoundedCornerShape(topEnd = 36.dp, bottomEnd = 36.dp))
                .background(Brush.verticalGradient(listOf(LightPink, SoftPink)))
                .pointerInput(Unit) { detectTapGestures { } }
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text("NEVIA", color = DeepPink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("Your Intelligent Phone Companion", color = SoftText, fontSize = 13.sp)
            Spacer(Modifier.height(26.dp))
            Text("SETTINGS", color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            settings.forEach { item ->
                val on = picked == item.id
                SoftCard(on, { picked = item.id }) {
                    Icon(item.icon, null, tint = if (on) Color.White else DeepPink, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(item.title, color = if (on) Color.White else Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(item.about, color = if (on) Color.White else SoftText, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
