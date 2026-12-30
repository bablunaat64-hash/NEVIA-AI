package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private class MenuEntry(val id: String, val title: String, val about: String)

// menu में नई चीज़ जोड़नी हो तो इस list में जोड़ें
private val menuEntries = listOf(
    MenuEntry("key", "API Key", "Gemini key डालें या बदलें"),
    MenuEntry("voice", "आवाज़", "NEVIA की आवाज़ चुनें"),
    MenuEntry("permissions", "Permissions", "Phone की इजाज़तें"),
    MenuEntry("advanced", "एडवांस परमिशन", "Accessibility, battery और बाकी खास इजाज़तें"),
    MenuEntry("unlock", "Voice Unlock", "आवाज़ से फ़ोन लॉक और अनलॉक"),
    MenuEntry("myvoice", "जगाने वाले शब्द", "\"सुनो\" और \"मेरा काम करो\""),
    MenuEntry("theme", "Theme", "रंग और design बदलें")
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

// मेन्यू का लंबा गोल चमकता डिब्बा
@Composable
private fun MenuCard(item: MenuEntry, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val theme = NeviaTheme.current
    val main = DeepPink
    val second = DeepPurple
    val fill = if (on) listOf(main, second) else listOf(theme.cardTop, theme.cardBottom)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .shadow(10.dp, shape, clip = false, ambientColor = main, spotColor = main)
            .clip(shape)
            .background(Brush.verticalGradient(fill))
            .border(1.5.dp, Brush.horizontalGradient(listOf(second, main)), shape)
            .clickable(onClick = onClick)
            .padding(start = 7.dp, top = 7.dp, end = 16.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(lerp(main, Color.White, 0.25f), lerp(second, Color.Black, 0.15f))
                    )
                )
                .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            MenuIcon(item.id, Modifier.size(28.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = if (on) Color.White else Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(item.about, color = if (on) Color.White else SoftText, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

// कोड से बने निशान (24 x 24 के खाने में)
@Composable
private fun MenuIcon(id: String, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.width / 24f
        val white = Color.White
        val line = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        fun seg(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(white, at(x1, y1), at(x2, y2), 2f * u, StrokeCap.Round)
        fun ring(x: Float, y: Float, r: Float) = drawCircle(white, r * u, at(x, y), style = line)
        fun dot(x: Float, y: Float, r: Float) = drawCircle(white, r * u, at(x, y))
        fun arc(x: Float, y: Float, d: Float, start: Float, sweep: Float) =
            drawArc(white, start, sweep, false, at(x, y), Size(d * u, d * u), style = line)
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float) =
            drawRoundRect(white, at(x, y), Size(w * u, h * u), CornerRadius(r * u), style = line)

        when (id) {
            "key" -> {
                ring(8f, 15f, 4.5f)
                seg(11.5f, 11.5f, 20f, 3f)
                seg(16f, 7f, 19f, 10f)
                seg(18.5f, 4.5f, 21f, 7f)
            }
            "voice" -> {
                val speaker = Path().apply {
                    moveTo(3f * u, 9f * u)
                    lineTo(7f * u, 9f * u)
                    lineTo(12f * u, 5f * u)
                    lineTo(12f * u, 19f * u)
                    lineTo(7f * u, 15f * u)
                    lineTo(3f * u, 15f * u)
                    close()
                }
                drawPath(speaker, white, style = line)
                arc(7.5f, 7.5f, 9f, -50f, 100f)
                arc(3.5f, 3.5f, 17f, -50f, 100f)
            }
            "permissions" -> {
                val shield = Path().apply {
                    moveTo(12f * u, 3f * u)
                    lineTo(20f * u, 6f * u)
                    lineTo(20f * u, 11f * u)
                    quadraticBezierTo(20f * u, 18f * u, 12f * u, 21.5f * u)
                    quadraticBezierTo(4f * u, 18f * u, 4f * u, 11f * u)
                    lineTo(4f * u, 6f * u)
                    close()
                }
                drawPath(shield, white, style = line)
                seg(8.5f, 12f, 11f, 14.5f)
                seg(11f, 14.5f, 15.5f, 9.5f)
            }
            "advanced" -> {
                dot(12f, 4f, 2f)
                seg(4f, 8f, 12f, 10f)
                seg(12f, 10f, 20f, 8f)
                seg(12f, 10f, 12f, 15f)
                seg(12f, 15f, 8f, 21f)
                seg(12f, 15f, 16f, 21f)
            }
            "unlock" -> {
                box(5f, 11f, 14f, 10f, 2.5f)
                arc(8f, 4f, 8f, 180f, 180f)
                seg(8f, 8f, 8f, 11f)
                seg(16f, 8f, 16f, 11f)
                dot(12f, 15.5f, 1.4f)
                seg(12f, 16f, 12f, 17.5f)
            }
            "myvoice" -> {
                box(9f, 3f, 6f, 11f, 3f)
                arc(5f, 4f, 14f, 0f, 180f)
                seg(12f, 18f, 12f, 21f)
                seg(8.5f, 21f, 15.5f, 21f)
            }
            "theme" -> {
                ring(12f, 12f, 9f)
                dot(8f, 10f, 1.4f)
                dot(12f, 7.5f, 1.4f)
                dot(16f, 10f, 1.4f)
                dot(9f, 15f, 1.4f)
                ring(15f, 15.5f, 2f)
            }
        }
    }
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
        val waveOne = DeepPink.copy(alpha = 0.30f)
        val waveTwo = DeepPurple.copy(alpha = 0.30f)
        Column(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.82f)
                .clip(RoundedCornerShape(topEnd = 36.dp, bottomEnd = 36.dp))
                .background(Brush.verticalGradient(listOf(LightPink, SoftPink)))
                .drawBehind {
                    // ऊपर और नीचे चमकती लहरें
                    val w = size.width
                    listOf(0.11f, 0.93f).forEach { place ->
                        repeat(3) { i ->
                            val y = size.height * place + i * 9.dp.toPx()
                            val wave = Path().apply {
                                moveTo(0f, y)
                                cubicTo(w * 0.3f, y - 36.dp.toPx(), w * 0.65f, y + 36.dp.toPx(), w, y - 12.dp.toPx())
                            }
                            drawPath(wave, if (i % 2 == 0) waveOne else waveTwo, style = Stroke(2.dp.toPx()))
                        }
                    }
                }
                .pointerInput(Unit) { detectTapGestures { } }
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("NEVIA", color = DeepPink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("Your Intelligent Phone Companion", color = SoftText, fontSize = 13.sp)
            Spacer(Modifier.height(18.dp))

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
            Spacer(Modifier.height(18.dp))

            Text("SETTINGS", color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            shown.forEach { item ->
                MenuCard(item, picked == item.id) { picked = item.id }
                Spacer(Modifier.height(10.dp))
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
