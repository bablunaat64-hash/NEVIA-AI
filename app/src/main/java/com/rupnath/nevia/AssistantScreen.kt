package com.rupnath.nevia

import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ActiveGreen = Color(0xFF17A34A)

// हर mode के गोल आइकन के रंग (बीच, किनारा)
private val looks: Map<String, Pair<Color, Color>> = mapOf(
    "girlfriend" to (Color(0xFFFFD1F3) to Color(0xFFE9A8EC)),
    "bestfriend" to (Color(0xFF2A86F5) to Color(0xFF0B2FB0)),
    "boss" to (Color(0xFFB4713C) to Color(0xFF5A2A26)),
    "serious" to (Color(0xFF1F6FF0) to Color(0xFF0A1F8F)),
    "friendly" to (Color(0xFFC2703A) to Color(0xFF6B2D55)),
    "mentor" to (Color(0xFF4B2FD6) to Color(0xFF1B0C6E)),
    "funny" to (Color(0xFF9A2FD0) to Color(0xFF3A0C7A)),
    "expert" to (Color(0xFF1E62D8) to Color(0xFF0B1670))
)

private val optionNames = mapOf(
    "affection" to listOf("अपनापन", "कम", "ज़्यादा"),
    "humor" to listOf("मज़ाक", "कम", "ज़्यादा"),
    "length" to listOf("जवाब", "छोटा", "विस्तार"),
    "formal" to listOf("लहजा", "Casual", "Formal")
)

@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onMenu: () -> Unit,
    onBell: () -> Unit,
    onMic: () -> Unit,
    liveOn: Boolean
) {
    val context = LocalContext.current
    var active by remember { mutableStateOf(NeviaPersona.selected(context)) }
    var customize by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().neviaBackground().statusBarsPadding()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.padding(horizontal = 6.dp)) {
                HomeHeader(onMenu = onMenu, onBell = onBell)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TitleLine(Modifier.weight(1f))
                Text(
                    "Personality Modes",
                    color = Plum,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                TitleLine(Modifier.weight(1f))
            }
            Text(
                "अपनी पसंद का मोड चुनें, और NEVIA को अपने अंदाज़ में बात करने दें।",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(DeepPurple, DeepPink, DeepPurple)))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
            Row(Modifier.fillMaxWidth().height(150.dp), verticalAlignment = Alignment.CenterVertically) {
                VoiceBars(Modifier.weight(1f).height(48.dp).padding(horizontal = 10.dp))
                InfinityOrb(Modifier.width(210.dp).fillMaxHeight())
                VoiceBars(Modifier.weight(1f).height(48.dp).padding(horizontal = 10.dp))
            }

            // अभी वाला mode
            Box(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .padding(top = 11.dp)
                        .fillMaxWidth()
                        .softCard(28)
                        .clickable { customize = true }
                        .padding(start = 18.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActiveIcon(active.id)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(active.title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        Text(active.about, color = Plum, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                    Spacer(Modifier.width(6.dp))
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.5.dp, ActiveGreen, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = ActiveGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Selected", color = ActiveGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    "Currently Active Mode",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(DeepPink, DeepPurple)))
                        .padding(horizontal = 20.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(10.dp))

            NeviaPersona.modes.chunked(2).forEach { pair ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    pair.forEach { mode ->
                        ModeCard(mode, mode.id == active.id, Modifier.weight(1f).fillMaxHeight()) {
                            NeviaPersona.select(context, mode.id)
                            active = mode
                            Toast.makeText(context, mode.confirm, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .softCard(24)
                    .clickable { about = true }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Lightbulb, null, tint = DeepPink, modifier = Modifier.size(38.dp))
                Spacer(Modifier.width(14.dp))
                Box(Modifier.width(1.5.dp).height(36.dp).background(DeepPink.copy(alpha = 0.3f)))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("क्या है Personality Mode?", color = Plum, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(ABOUT_MODES, color = Plum, fontSize = 10.5.sp, lineHeight = 14.sp)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = DeepPink, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(10.dp))
        }
        NeviaNavBar(onMic = onMic, liveOn = liveOn, current = "Assistant", onSoon = onOpen)
    }

    if (about) {
        AlertDialog(
            onDismissRequest = { about = false },
            containerColor = NeviaTheme.current.cardTop,
            title = { Text("क्या है Personality Mode?", color = Plum, fontSize = 18.sp) },
            text = { Text("$ABOUT_MODES\n\nलहजा बदलने के लिए ऊपर वाले कार्ड को दबाएँ।", color = Plum) },
            confirmButton = {
                TextButton(onClick = { about = false }) { Text("ठीक है", color = DeepPink) }
            }
        )
    }

    if (customize) {
        AlertDialog(
            onDismissRequest = { customize = false },
            containerColor = NeviaTheme.current.cardTop,
            title = { Text(active.title, color = Plum, fontSize = 18.sp) },
            text = {
                Column {
                    optionNames.forEach { (key, names) ->
                        var value by remember { mutableIntStateOf(NeviaPersona.option(context, key)) }
                        Text(names[0], color = Plum, fontWeight = FontWeight.Bold)
                        Row {
                            listOf(1 to names[1], 0 to "सामान्य", 2 to names[2]).forEach { (number, label) ->
                                TextButton(onClick = {
                                    value = number
                                    NeviaPersona.setOption(context, key, number)
                                }) {
                                    Text(
                                        label,
                                        color = if (value == number) DeepPink else SoftText.copy(alpha = 0.5f),
                                        fontWeight = if (value == number) FontWeight.ExtraBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { customize = false }) { Text("ठीक है", color = DeepPink) }
            }
        )
    }
}

private const val ABOUT_MODES =
    "यह मोड तय करता है कि NEVIA कैसे बात करेगी, कैसा जवाब देगी और आपके काम कैसे करेगी।"

private fun Modifier.softCard(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    val theme = NeviaTheme.current
    return this
        .shadow(6.dp, shape, clip = false, ambientColor = DeepPink, spotColor = DeepPink)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(theme.cardTop, theme.cardBottom)))
        .border(2.dp, CardBorder, shape)
}

@Composable
private fun TitleLine(modifier: Modifier) {
    Box(
        modifier.height(2.dp).clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(DeepPink.copy(alpha = 0.4f), DeepPurple)))
    )
}

@Composable
private fun VoiceBars(modifier: Modifier) {
    Canvas(modifier) {
        val heights = listOf(0.25f, 0.45f, 0.35f, 0.7f, 1f, 0.6f, 0.85f, 0.4f, 0.55f, 0.25f)
        val step = size.width / heights.size
        heights.forEachIndexed { i, h ->
            val x = step * i + step / 2f
            drawLine(
                DeepPink,
                Offset(x, center.y - size.height * h / 2f),
                Offset(x, center.y + size.height * h / 2f),
                strokeWidth = step * 0.55f,
                cap = StrokeCap.Round
            )
        }
    }
}

// गहरा गोला, चमकता अनंत निशान, दो घेरे और नीचे चबूतरा
@Composable
private fun InfinityOrb(modifier: Modifier) {
    Canvas(modifier) {
        val u = size.height / 100f
        val cx = size.width / 2f
        val cy = 44f * u
        fun oval(w: Float, h: Float, y: Float, color: Color) =
            drawOval(color, Offset(cx - w * u / 2f, (y - h / 2f) * u), Size(w * u, h * u))
        oval(104f, 16f, 90f, Color.White.copy(alpha = 0.55f))
        oval(82f, 12f, 86f, lerp(NeonPink, Color.White, 0.4f))
        oval(60f, 8f, 83f, lerp(NeonPink, Color.White, 0.85f))
        val r = 39f * u
        drawCircle(
            Brush.radialGradient(
                listOf(NeonPink.copy(alpha = 0.6f), Color.Transparent), Offset(cx, cy), r * 1.35f
            ),
            r * 1.35f, Offset(cx, cy)
        )
        drawCircle(
            Brush.radialGradient(
                listOf(
                    lerp(DeepPurple, Color.Black, 0.7f),
                    lerp(DeepPurple, Color.Black, 0.45f),
                    DeepPink
                ),
                Offset(cx, cy), r
            ),
            r, Offset(cx, cy)
        )
        drawCircle(lerp(NeonPink, Color.White, 0.65f), r, Offset(cx, cy), style = Stroke(1.2f * u))

        val w = 27f * u
        val h = 15f * u
        val sign = Path().apply {
            moveTo(cx, cy)
            cubicTo(cx - w * 0.45f, cy - h, cx - w, cy - h, cx - w, cy)
            cubicTo(cx - w, cy + h, cx - w * 0.45f, cy + h, cx, cy)
            cubicTo(cx + w * 0.45f, cy - h, cx + w, cy - h, cx + w, cy)
            cubicTo(cx + w, cy + h, cx + w * 0.45f, cy + h, cx, cy)
        }
        val glow = Brush.horizontalGradient(
            listOf(NeonPink, DeepPink, CyanAccent), cx - w, cx + w
        )
        drawPath(sign, glow, alpha = 0.3f, style = Stroke(10f * u, cap = StrokeCap.Round))
        drawPath(sign, glow, style = Stroke(5f * u, cap = StrokeCap.Round))
        drawPath(sign, Color.White, alpha = 0.7f, style = Stroke(1.2f * u))

        listOf(-12f, 11f).forEach { angle ->
            rotate(angle, Offset(cx, cy)) {
                drawOval(
                    Brush.horizontalGradient(listOf(NeonPink, Color.White, DeepPink)),
                    Offset(cx - 60f * u, cy - 16f * u),
                    Size(120f * u, 32f * u),
                    style = Stroke(1.1f * u)
                )
            }
        }
    }
}

private fun DrawScope.heart(cx: Float, cy: Float, s: Float, color: Color, style: Stroke? = null) {
    val p = Path().apply {
        moveTo(cx, cy + s * 0.45f)
        cubicTo(cx - s * 0.75f, cy, cx - s * 0.5f, cy - s * 0.6f, cx, cy - s * 0.2f)
        cubicTo(cx + s * 0.5f, cy - s * 0.6f, cx + s * 0.75f, cy, cx, cy + s * 0.45f)
        close()
    }
    if (style == null) drawPath(p, color) else drawPath(p, color, style = style)
}

private fun DrawScope.crown(cx: Float, cy: Float, w: Float, h: Float) {
    val p = Path().apply {
        moveTo(cx - w * 0.4f, cy + h * 0.5f)
        lineTo(cx - w * 0.5f, cy - h * 0.35f)
        lineTo(cx - w * 0.2f, cy)
        lineTo(cx, cy - h * 0.55f)
        lineTo(cx + w * 0.2f, cy)
        lineTo(cx + w * 0.5f, cy - h * 0.35f)
        lineTo(cx + w * 0.4f, cy + h * 0.5f)
        close()
    }
    drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFE27A), Color(0xFFF2A100)), cy - h / 2f, cy + h / 2f))
}

// हँसता चेहरा
private fun DrawScope.face(laugh: Boolean) {
    val d = size.minDimension
    val c = center
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE45C), Color(0xFFF59E0B)), c, d * 0.36f), d * 0.34f, c)
    val ink = Color(0xFF5A2A00)
    listOf(-0.12f, 0.12f).forEach { dx ->
        drawArc(
            ink, 200f, 140f, false,
            Offset(c.x + d * dx - d * 0.06f, c.y - d * 0.14f), Size(d * 0.12f, d * 0.12f),
            style = Stroke(d * 0.035f, cap = StrokeCap.Round)
        )
    }
    drawArc(
        ink, 0f, 180f, true,
        Offset(c.x - d * 0.18f, c.y - d * 0.1f), Size(d * 0.36f, d * if (laugh) 0.36f else 0.28f)
    )
}

@Composable
private fun ModeIcon(id: String, size: Int = 50) {
    val (middle, edge) = looks.getValue(id)
    Box(
        Modifier
            .size(size.dp)
            .shadow(6.dp, CircleShape, ambientColor = middle, spotColor = middle)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(middle, edge)))
            .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val icon: ImageVector? = when (id) {
            "bestfriend" -> Icons.Rounded.Group
            "serious" -> Icons.Rounded.VerifiedUser
            "mentor" -> Icons.Rounded.School
            else -> null
        }
        if (icon != null) {
            Icon(icon, null, tint = Color(0xFFBFE4FF), modifier = Modifier.size((size * 0.66f).dp))
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val d = this.size.minDimension
                val c = center
                when (id) {
                    "girlfriend" -> {
                        heart(c.x, c.y + d * 0.06f, d * 0.62f, Color(0xFFF0158C))
                        crown(c.x, c.y - d * 0.27f, d * 0.34f, d * 0.2f)
                    }
                    "boss" -> crown(c.x, c.y, d * 0.64f, d * 0.44f)
                    "friendly" -> face(false)
                    "funny" -> face(true)
                    "expert" -> {
                        listOf(0f, 60f, 120f).forEach { angle ->
                            rotate(angle, c) {
                                drawOval(
                                    Color(0xFF8FE3FF),
                                    Offset(c.x - d * 0.36f, c.y - d * 0.13f),
                                    Size(d * 0.72f, d * 0.26f),
                                    style = Stroke(d * 0.035f)
                                )
                            }
                        }
                        drawCircle(Color.White, d * 0.07f, c)
                    }
                }
            }
        }
    }
}

// ऊपर वाले कार्ड का आइकन: गहरा गोला और दो दिल (बाकी mode में वही आइकन)
@Composable
private fun ActiveIcon(id: String) {
    if (id != "girlfriend") {
        ModeIcon(id, 48)
        return
    }
    Canvas(
        Modifier.size(48.dp).clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(
                        lerp(DeepPurple, Color.Black, 0.45f),
                        lerp(DeepPurple, Color.Black, 0.7f)
                    )
                )
            )
            .border(2.dp, NeonPink, CircleShape)
    ) {
        val d = size.minDimension
        val pink = lerp(NeonPink, Color.White, 0.2f)
        val line = Stroke(d * 0.055f)
        heart(center.x - d * 0.08f, center.y, d * 0.5f, pink, line)
        heart(center.x + d * 0.18f, center.y + d * 0.1f, d * 0.3f, pink, line)
    }
}

@Composable
private fun ModeCard(mode: Persona, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(modifier) {
        Row(
            Modifier
                .fillMaxSize()
                .heightIn(min = 76.dp)
                .softCard(22)
                .border(
                    if (selected) 3.dp else 0.dp,
                    if (selected) NeonPink else Color.Transparent,
                    shape
                )
                .clickable(onClick = onClick)
                .padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeIcon(mode.id)
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text(mode.title, color = Plum, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    if (mode.id == "girlfriend") "प्यार भरी बातों का खास अंदाज़।" else mode.about,
                    color = Plum,
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(DeepPurple),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        if (selected) {
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 8.dp)
                    .clip(CircleShape)
                    .background(DeepPurple)
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Color.White, modifier = Modifier.size(10.dp))
                Spacer(Modifier.width(3.dp))
                Text("Active", color = Color.White, fontSize = 9.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
