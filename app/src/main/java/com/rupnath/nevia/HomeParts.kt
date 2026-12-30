package com.rupnath.nevia

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.*

// Home के गहरे रंग (KeyScreen वाले रंगों के साथ मेल)
private val homeText = Color(0xFFF4ECFF)
private val homeSoft = Color(0xFFBBA8E0)
private val homeIcon = Color(0xFFFF8CF0)
private val homeGlassTop = Color(0x991B0B45)
private val homeGlassBottom = Color(0x66120833)
private val purple = Brush.verticalGradient(listOf(Color(0xFF906CEB), Color(0xFF5731D9)))

// पुराने हल्के background के रंग (Files, Chat, Create आदि screens के लिए)
private val lightViolet = Color(0xFF906CEB)
private val lightRoyal = Color(0xFF5731D9)
private val lightCyan = Color(0xFF5A99F2)
private val lightPink = Color(0xFFC575F0)
private val lightPeri = Color(0xFF695DE4)

// Home का गहरा काँच: पारदर्शी बैंगनी सतह, चमकती pink-blue किनारी
fun Modifier.homeGlass(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return this
        .shadow(10.dp, shape, clip = false, ambientColor = SpacePink, spotColor = SpacePink)
        .clip(shape)
        .background(Brush.linearGradient(listOf(homeGlassTop, homeGlassBottom, homeGlassTop)))
        .border(
            1.5.dp,
            Brush.linearGradient(listOf(SpacePink, Color(0x88FF5CE1), SpaceBlue)),
            shape
        )
}

// Home का गहरा अंतरिक्ष background (onboarding जैसा)
fun Modifier.homeBackground(): Modifier = this
    .background(
        Brush.verticalGradient(
            listOf(Color(0xFF07021A), Color(0xFF16044A), Color(0xFF0D0233))
        )
    )
    .drawBehind {
        fun glow(x: Float, y: Float, color: Color) {
            val center = Offset(size.width * x, size.height * y)
            val radius = size.width * 0.6f
            drawCircle(
                Brush.radialGradient(listOf(color, Color.Transparent), center, radius),
                radius, center
            )
        }
        glow(0.5f, 0.4f, SpacePurple.copy(alpha = 0.45f))
        glow(1f, 0.85f, SpaceBlue.copy(alpha = 0.25f))
        glow(0f, 0.6f, SpacePink.copy(alpha = 0.2f))
    }

// Files, Chat, Create आदि screens का हल्का lavender background (पहले जैसा)
fun Modifier.neviaBackground(): Modifier = this
    .background(
        Brush.verticalGradient(
            listOf(Color(0xFFD4CFF7), Color(0xFFE6E2FB), Color(0xFFC6B7F4), Color(0xFFD4CFF7))
        )
    )
    .drawBehind {
        fun glow(x: Float, y: Float, color: Color) {
            val center = Offset(size.width * x, size.height * y)
            val radius = size.width * 0.55f
            drawCircle(
                Brush.radialGradient(listOf(color, Color.Transparent), center, radius),
                radius, center
            )
        }
        fun wave(y: Float, colors: List<Color>) {
            val path = Path().apply {
                moveTo(0f, size.height * y)
                cubicTo(
                    size.width * 0.3f, size.height * (y + 0.12f),
                    size.width * 0.65f, size.height * (y - 0.1f),
                    size.width, size.height * (y - 0.06f)
                )
                lineTo(size.width, size.height * (y + 0.08f))
                cubicTo(
                    size.width * 0.6f, size.height * (y + 0.02f),
                    size.width * 0.3f, size.height * (y + 0.2f),
                    0f, size.height * (y + 0.09f)
                )
                close()
            }
            drawPath(path, Brush.horizontalGradient(colors))
            drawPath(path, Color.White.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
        }
        glow(0f, 0f, lightViolet.copy(alpha = 0.4f))
        glow(1f, 1f, lightRoyal.copy(alpha = 0.3f))
        glow(0f, 0.55f, lightCyan.copy(alpha = 0.3f))
        glow(1f, 0.4f, lightPink.copy(alpha = 0.3f))
        wave(0.29f, listOf(Color.White.copy(alpha = 0.3f), lightViolet.copy(alpha = 0.3f)))
        wave(0.47f, listOf(lightPeri.copy(alpha = 0.3f), lightPink.copy(alpha = 0.4f)))
        wave(0.78f, listOf(lightViolet.copy(alpha = 0.25f), Color.White.copy(alpha = 0.4f)))
    }

@Composable
private fun GlassButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(50.dp).homeGlass(25).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = homeIcon, modifier = Modifier.size(28.dp)) }
}

@Composable
fun HomeHeader(onMenu: () -> Unit, onBell: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GlassButton(Icons.Rounded.Menu, "Gemini key", onMenu)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "NEVIA",
                style = TextStyle(
                    brush = Brush.horizontalGradient(listOf(Color(0xFFC9A8FF), SpacePink)),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                modifier = Modifier.drawBehind {
                    drawArc(
                        Brush.horizontalGradient(listOf(SpacePurple, SpacePink)),
                        startAngle = 250f, sweepAngle = 130f, useCenter = false,
                        topLeft = Offset(size.width * 0.52f, 0f),
                        size = size.copy(width = size.width * 0.56f, height = size.height * 0.8f),
                        style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val x = size.width * 0.66f
                    val y = 3.dp.toPx()
                    val s = 6.dp.toPx()
                    val star = Path().apply {
                        moveTo(x, y - s)
                        quadraticBezierTo(x, y, x + s, y)
                        quadraticBezierTo(x, y, x, y + s)
                        quadraticBezierTo(x, y, x - s, y)
                        quadraticBezierTo(x, y, x, y - s)
                        close()
                    }
                    drawPath(star, SpacePink)
                }
            )
            Text(
                "Your Intelligent Phone Companion",
                color = homeSoft, fontSize = 11.sp, fontWeight = FontWeight.Bold
            )
        }
        GlassButton(Icons.Rounded.Notifications, "Notifications", onBell)
    }
}

@Composable
fun HomeGreeting() {
    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good morning,"
        in 12..16 -> "Good afternoon,"
        else -> "Good evening,"
    }
    Spacer(Modifier.height(10.dp))
    Text(greeting, color = homeText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Text("Boss", color = homeText, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
    Box(
        Modifier.width(100.dp).height(4.dp).rotate(-4f)
            .background(Brush.horizontalGradient(listOf(SpacePink, SpacePurple)), CircleShape)
    )
}

@Composable
fun MenuRow(onClick: (String) -> Unit) {
    val menu = listOf(
        MenuItem("Gaane", Icons.Rounded.MusicNote), MenuItem("Padhai", Icons.Rounded.School),
        MenuItem("Journal", Icons.Rounded.Edit), MenuItem("Chat", Icons.Rounded.ChatBubble),
        MenuItem("AI Tools", Icons.Rounded.AutoFixHigh), MenuItem("Files", Icons.Rounded.Folder),
        MenuItem("Studio", Icons.Rounded.Palette), MenuItem("Tasks", Icons.Rounded.CheckCircle),
        MenuItem("More", Icons.Rounded.Apps)
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 8.dp)
    ) {
        items(menu) { item ->
            Row(
                Modifier.fillParentMaxWidth(0.31f).height(52.dp)
                    .homeGlass(24).clickable { onClick(item.label) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(item.icon, null, tint = homeIcon, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    item.label, color = homeText, fontSize = 13.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1
                )
            }
        }
    }
}

@Composable
fun InfoRow() {
    Row(
        Modifier.padding(horizontal = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BatteryCard(Modifier.weight(1f))
        NetworkCard(Modifier.weight(1f))
        PulseCard(Modifier.weight(1f))
    }
}

@Composable
fun ChatBar(
    input: String,
    onChange: (String) -> Unit,
    onAttach: () -> Unit,
    onSend: () -> Unit,
    onMic: () -> Unit = {}
) {
    var listening by remember { mutableStateOf(false) }

    if (listening) {
        VoiceBar(
            startText = input,
            onStop = {
                onChange(it)
                listening = false
            },
            onCancel = { listening = false },
            onSend = {
                onChange(it)
                listening = false
                onSend()
            }
        )
        return
    }

    Row(
        Modifier.fillMaxWidth().height(58.dp).homeGlass(29).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // + (Add) गोल बटन, गहरे काँच जैसा
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0x551B0B45))
                .border(1.5.dp, SpacePink, CircleShape)
                .clickable(onClick = onAttach),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Add, "फ़ाइल जोड़ें", tint = homeIcon) }
        BasicTextField(
            value = input,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = homeText, fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            decorationBox = { field ->
                if (input.isEmpty()) {
                    Text("NEVIA se kuch bhi poochho...", color = homeSoft, fontSize = 14.sp, maxLines = 1)
                }
                field()
            }
        )
        Box(
            Modifier.size(40.dp).clip(CircleShape).clickable {
                onMic()
                listening = true
            },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Mic, "बोलें", tint = homeIcon, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(purple).clickable(onClick = onSend),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = Color.White) }
    }
}

@Composable
fun BottomBar(onMic: () -> Unit, onSoon: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(76.dp).glass(38),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItem(Icons.Rounded.Home, "Home", true) {}
        NavItem(Icons.Rounded.CenterFocusStrong, "Scan", false) { onSoon("Scan") }
        Box(
            Modifier.size(70.dp)
                .shadow(14.dp, CircleShape, ambientColor = DeepPink, spotColor = DeepPink)
                .clip(CircleShape).background(purple)
                .border(2.dp, CardBorder, CircleShape)
                .padding(3.dp).border(2.dp, SoftPink, CircleShape)
                .clickable(onClick = onMic),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Mic, "Mic", tint = Color.White, modifier = Modifier.size(34.dp)) }
        NavItem(Icons.Rounded.Psychology, "Yaadein", false) { onSoon("Yaadein") }
        NavItem(Icons.Rounded.Forum, "Chat", false) { onSoon("Chat") }
    }
}
