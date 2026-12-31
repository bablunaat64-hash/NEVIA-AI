package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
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
    MenuEntry("about", "About NEVIA AI", "ऐप, developer और मदद"),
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
    val glow = NeonPink
    val fill = if (on) listOf(main, second) else listOf(theme.cardTop, theme.cardBottom)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .shadow(12.dp, shape, clip = false, ambientColor = main, spotColor = main)
            .clip(shape)
            .background(Brush.verticalGradient(fill))
            // दाईं तरफ़ तिरछी चमक
            .drawBehind {
                val shine = Path().apply {
                    moveTo(size.width * 0.55f, size.height)
                    quadraticBezierTo(size.width * 0.75f, size.height * 0.75f, size.width * 0.9f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(shine, main.copy(alpha = 0.16f))
            }
            .border(1.5.dp, Brush.horizontalGradient(listOf(glow, main, second, main)), shape)
            .clickable(onClick = onClick)
            .padding(start = 2.dp, top = 2.dp, end = 18.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // एक चमकता गोला, किनारे से सटा
        Box(
            Modifier
                .size(64.dp)
                .shadow(10.dp, CircleShape, ambientColor = glow, spotColor = glow)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(lerp(main, Color.White, 0.3f), lerp(second, Color.Black, 0.2f))
                    )
                )
                .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            MenuIcon(item.id, Modifier.size(34.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = if (on) Color.White else Plum, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Text(item.about, color = if (on) Color.White else SoftText, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

// बहती हुई चमकती लहरें; place = ऊँचाई (0 से 1), shift = 0 से 1
private fun Modifier.menuWaves(places: List<Float>, one: Color, two: Color, shift: () -> Float): Modifier =
    drawBehind {
        val w = size.width
        places.forEach { place ->
            repeat(3) { i ->
                val y = size.height * place + i * 9.dp.toPx()
                val move = kotlin.math.sin(shift() * 6.283f + i) * 14.dp.toPx()
                val wave = Path().apply {
                    moveTo(0f, y)
                    cubicTo(
                        w * 0.3f, y - 36.dp.toPx() + move,
                        w * 0.65f, y + 36.dp.toPx() - move,
                        w, y - 12.dp.toPx()
                    )
                }
                drawPath(wave, if (i % 2 == 0) one else two, style = Stroke(2.dp.toPx()))
            }
        }
    }

// ऊपर NEVIA, घंटी, Settings वाली पट्टी और "SETTINGS" लाइन
@Composable
private fun MenuHeader(
    shift: () -> Float,
    query: String,
    onQuery: (String) -> Unit,
    onBell: () -> Unit
) {
    val theme = NeviaTheme.current
    val main = DeepPink
    val second = DeepPurple
    val glow = NeonPink

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("NEVIA", color = main, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
            Text("Your Intelligent Phone Companion", color = Plum, fontSize = 12.sp)
        }
        Box(
            Modifier
                .size(50.dp)
                .shadow(10.dp, CircleShape, ambientColor = main, spotColor = main)
                .clip(CircleShape)
                .background(theme.cardTop)
                .border(1.5.dp, main, CircleShape)
                .clickable(onClick = onBell),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Notifications, "Notifications", tint = main, modifier = Modifier.size(28.dp))
        }
    }
    Spacer(Modifier.height(14.dp))

    // Search वाली चमकती पट्टी
    val banner = RoundedCornerShape(50)
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .shadow(14.dp, banner, clip = false, ambientColor = main, spotColor = main)
            .clip(banner)
            .background(Brush.horizontalGradient(listOf(theme.cardTop, theme.cardBottom)))
            .menuWaves(listOf(0.8f), main.copy(alpha = 0.3f), glow.copy(alpha = 0.3f), shift)
            .border(1.5.dp, Brush.horizontalGradient(listOf(glow, second, main)), banner)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, "खोजें", tint = main, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(14.dp))
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = TextStyle(color = Plum, fontSize = 16.sp),
            modifier = Modifier.weight(1f),
            decorationBox = { field ->
                if (query.isEmpty()) {
                    Text("Settings me dhundo", color = SoftText, fontSize = 15.sp)
                }
                field()
            }
        )
    }
    Spacer(Modifier.height(16.dp))

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 20.dp).clip(CircleShape).background(main))
        Spacer(Modifier.width(10.dp))
        Text("SETTINGS", color = Plum, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.weight(1f).height(2.dp)
                .background(Brush.horizontalGradient(listOf(main, Color.Transparent)))
        )
    }
    Spacer(Modifier.height(12.dp))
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
            "about" -> {
                ring(12f, 12f, 9f)
                seg(12f, 11f, 12f, 17f)
                dot(12f, 7.5f, 1.3f)
            }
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
    var showAbout by remember { mutableStateOf(false) }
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
        if (id == "about") {
            showAbout = true
        } else if (id == "unlock") {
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

    // पूरी screen वाला menu: back या बाईं तरफ़ swipe से बंद
    AnimatedVisibility(
        visible = open,
        enter = slideInHorizontally { -it },
        exit = slideOutHorizontally { -it }
    ) {
        val theme = NeviaTheme.current
        val motion = rememberInfiniteTransition(label = "menu")
        val shift = motion.animateFloat(
            0f, 1f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "wave"
        )
        var dragged by remember { mutableStateOf(0f) }
        Column(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(theme.background, theme.soft, theme.background)))
                .menuWaves(
                    listOf(0.06f, 0.95f),
                    DeepPink.copy(alpha = 0.35f),
                    NeonPink.copy(alpha = 0.35f)
                ) { shift.value }
                .pointerInput(Unit) { detectTapGestures { } }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = { if (dragged < -80.dp.toPx()) onClose() }
                    ) { _, amount -> dragged += amount }
                }
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            MenuHeader({ shift.value }, query, { query = it }) { onPick("notes") }
            shown.forEach { item ->
                MenuCard(item, picked == item.id) { picked = item.id }
                Spacer(Modifier.height(9.dp))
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
    if (showAbout) {
        AboutScreen(onBack = { showAbout = false })
    }
    if (showTheme) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
            ThemeScreen(onBack = closeAll)
        }
    }
}
