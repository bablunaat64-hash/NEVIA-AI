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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

private val purple = Brush.verticalGradient(listOf(DeepPink, DeepPurple))

// हल्का lavender background और नरम लहरें
fun Modifier.neviaBackground(): Modifier = this
    .background(Brush.verticalGradient(listOf(LightPink, SoftPink, LightPink)))
    .drawBehind {
        fun wave(y: Float, color: Color) {
            val path = Path().apply {
                moveTo(0f, size.height * y)
                cubicTo(
                    size.width * 0.3f, size.height * (y + 0.12f),
                    size.width * 0.65f, size.height * (y - 0.1f),
                    size.width, size.height * (y - 0.04f)
                )
                lineTo(size.width, size.height * (y + 0.12f))
                cubicTo(
                    size.width * 0.6f, size.height * (y + 0.04f),
                    size.width * 0.3f, size.height * (y + 0.2f),
                    0f, size.height * (y + 0.08f)
                )
                close()
            }
            drawPath(path, color)
        }
        wave(0.3f, DeepPink.copy(alpha = 0.05f))
        wave(0.46f, NeonPink.copy(alpha = 0.07f))
    }

@Composable
fun HomeHeader(onMenu: () -> Unit, onBell: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Icons.Rounded.Menu, "Gemini key", onMenu)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "NEVIA",
                style = TextStyle(brush = purple, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.drawBehind {
                    drawArc(
                        Brush.horizontalGradient(listOf(DeepPink, NeonPink)),
                        startAngle = 250f, sweepAngle = 120f, useCenter = false,
                        topLeft = Offset(size.width * 0.5f, 0f),
                        size = size.copy(width = size.width * 0.6f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())
                    )
                }
            )
            Text("Your Intelligent Phone Companion", color = Plum, fontSize = 11.sp)
        }
        RoundButton(Icons.Rounded.Notifications, "Notifications", onBell)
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
    Text(greeting, color = Plum, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Text(
        "Boss",
        style = TextStyle(brush = purple, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
    )
    Box(
        Modifier.width(100.dp).height(3.dp).rotate(-4f)
            .background(Brush.horizontalGradient(listOf(NeonPink, DeepPink)), CircleShape)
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
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(menu) { item ->
            Row(
                Modifier.fillParentMaxWidth(0.31f).padding(vertical = 4.dp).height(52.dp)
                    .glass(24).clickable { onClick(item.label) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(item.icon, null, tint = DeepPink, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text(item.label, color = Plum, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun InfoRow() {
    val now = Date()
    val day = SimpleDateFormat("d", Locale.ENGLISH).format(now)
    val date = SimpleDateFormat("EEE, MMM", Locale.ENGLISH).format(now)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InfoTile(Icons.Rounded.Cloud, "Mausam", "--", "Data nahi", Modifier.weight(1f))
        InfoTile(Icons.Rounded.CalendarMonth, "Aaj", day, date, Modifier.weight(1f))
        InfoTile(Icons.Rounded.Favorite, "Mood", "Set", "karein", Modifier.weight(1f))
    }
}

@Composable
private fun InfoTile(
    icon: ImageVector, title: String, value: String, note: String, modifier: Modifier
) {
    Column(
        modifier.height(96.dp).glass(24).padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = DeepPink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text(title, color = Plum, fontSize = 12.sp, maxLines = 1)
        }
        Text(value, color = Plum, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(note, color = SoftText, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun ChatBar(input: String, onChange: (String) -> Unit, onAttach: () -> Unit, onSend: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(58.dp).glass(29)
            .border(1.dp, DeepPink.copy(alpha = 0.25f), RoundedCornerShape(29.dp))
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onAttach),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.AttachFile, "Attach", tint = DeepPink) }
        BasicTextField(
            value = input,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = Plum, fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            decorationBox = { field ->
                if (input.isEmpty()) {
                    Text("NEVIA se kuch bhi poochho...", color = SoftText, fontSize = 14.sp, maxLines = 1)
                }
                field()
            }
        )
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
            Modifier.size(68.dp)
                .shadow(14.dp, CircleShape, ambientColor = NeonPink, spotColor = NeonPink)
                .clip(CircleShape).background(purple)
                .border(3.dp, Color.White, CircleShape).clickable(onClick = onMic),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Mic, "Mic", tint = Color.White, modifier = Modifier.size(34.dp)) }
        NavItem(Icons.Rounded.Psychology, "Yaadein", false) { onSoon("Yaadein") }
        NavItem(Icons.Rounded.Forum, "Chat", false) { onSoon("Chat") }
    }
}
