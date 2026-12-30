package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private class MenuEntry(val id: String, val title: String, val about: String, val icon: ImageVector)

// Voice Unlock का अपना SVG icon: ताला और उसके अंदर mic
private val voiceUnlockIcon: ImageVector =
    ImageVector.Builder("VoiceUnlock", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes("M8 10V7a4 4 0 0 1 8 0v3h-2V7a2 2 0 0 0-4 0v3z"),
            fill = SolidColor(Color.Black)
        )
        .addPath(
            pathData = addPathNodes(
                "M6 9h12a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2z" +
                    "M12 11.5a1.7 1.7 0 0 1 1.7 1.7v2.3a1.7 1.7 0 0 1-3.4 0v-2.3a1.7 1.7 0 0 1 1.7-1.7z" +
                    "M11.3 18.2h1.4v2h-1.4z"
            ),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black)
        )
        .build()

// Theme का SVG icon: रंगों की तख़्ती
private val themeIcon: ImageVector =
    ImageVector.Builder("Theme", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes(
                "M12 3a9 9 0 0 0 0 18c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99" +
                    "0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8z" +
                    "M6.5 10a1.5 1.5 0 1 1 0 3a1.5 1.5 0 1 1 0-3z" +
                    "M9.5 6a1.5 1.5 0 1 1 0 3a1.5 1.5 0 1 1 0-3z" +
                    "M14.5 6a1.5 1.5 0 1 1 0 3a1.5 1.5 0 1 1 0-3z" +
                    "M17.5 10a1.5 1.5 0 1 1 0 3a1.5 1.5 0 1 1 0-3z"
            ),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black)
        )
        .build()

// menu में नई चीज़ जोड़नी हो तो इस list में जोड़ें
private val menuEntries = listOf(
    MenuEntry("key", "API Key", "Gemini key डालें या बदलें", Icons.Rounded.VpnKey),
    MenuEntry("voice", "आवाज़", "NEVIA की आवाज़ चुनें", Icons.Rounded.RecordVoiceOver),
    MenuEntry("permissions", "Permissions", "Phone की इजाज़तें", Icons.Rounded.Security),
    MenuEntry("advanced", "एडवांस परमिशन", "Accessibility, battery और बाकी खास इजाज़तें", Icons.Rounded.Accessibility),
    MenuEntry("unlock", "Voice Unlock", "आवाज़ से फ़ोन लॉक और अनलॉक", voiceUnlockIcon),
    MenuEntry("myvoice", "जगाने वाले शब्द", "\"सुनो\" और \"मेरा काम करो\"", Icons.Rounded.Mic),
    MenuEntry("theme", "Theme", "रंग और design बदलें", themeIcon)
)

@Composable
fun SoftCard(selected: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val theme = NeviaTheme.current
    val fill = if (selected) listOf(DeepPink, DeepPurple) else listOf(theme.cardTop, theme.cardBottom)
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
    var query by remember { mutableStateOf("") }
    var showUnlock by remember { mutableStateOf(false) }
    var showMyVoice by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }

    // अंदर वाली screen और menu दोनों साथ बंद होते हैं
    val closeAll: () -> Unit = {
        showUnlock = false
        showMyVoice = false
        showTheme = false
        onClose()
    }

    BackHandler(enabled = open, onBack = closeAll)

    // रंग भरता हुआ दिखे, फिर screen खुले
    LaunchedEffect(picked) {
        val id = picked ?: return@LaunchedEffect
        delay(180L)
        picked = null
        // इन तीन screen के पीछे menu खुला रहता है, ताकि लड़की छिपी रहे
        if (id == "unlock") {
            showUnlock = true
        } else if (id == "myvoice") {
            showMyVoice = true
        } else if (id == "theme") {
            showTheme = true
        } else {
            onPick(id)
        }
    }

    val shown = menuEntries.filter {
        query.isBlank() || it.title.contains(query, ignoreCase = true) ||
            it.about.contains(query, ignoreCase = true)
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
            Spacer(Modifier.height(20.dp))

            // Search box
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(NeviaTheme.current.cardTop)
                    .border(2.dp, CardBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, "खोजें", tint = DeepPink, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Plum, fontSize = 15.sp),
                    modifier = Modifier.weight(1f),
                    decorationBox = { field ->
                        if (query.isEmpty()) {
                            Text("Settings me dhundo", color = SoftText.copy(alpha = 0.6f), fontSize = 14.sp)
                        }
                        field()
                    }
                )
            }
            Spacer(Modifier.height(20.dp))

            Text("SETTINGS", color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            shown.forEach { item ->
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

    // Voice Unlock screen; पीछे वाली screen पर touch न जाए
    if (showUnlock) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
            VoiceUnlockScreen(onBack = closeAll)
        }
    }
    if (showMyVoice) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
            MyVoiceScreen(onBack = closeAll)
        }
    }
    if (showTheme) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
            ThemeScreen(onBack = closeAll)
        }
    }
}
