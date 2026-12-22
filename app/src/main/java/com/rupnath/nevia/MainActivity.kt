package com.rupnath.nevia

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

val DeepPink = Color(0xFFD81B7A)
val NeonPink = Color(0xFFFF3D9A)
val SoftPink = Color(0xFFFFB3D1)
val LightPink = Color(0xFFFFF0F6)
val Plum = Color(0xFF2E0A24)
val Purple = Color(0xFF8B3DFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HomeScreen() }
    }
}

data class MenuItem(val label: String, val icon: ImageVector)

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val soon: (String) -> Unit = { name ->
        Toast.makeText(context, "$name जल्द आ रहा है", Toast.LENGTH_SHORT).show()
    }
    val menu = listOf(
        MenuItem("Gaane", Icons.Rounded.MusicNote),
        MenuItem("Padhai", Icons.Rounded.School),
        MenuItem("Journal", Icons.Rounded.EditNote),
        MenuItem("Chat", Icons.Rounded.ChatBubble),
        MenuItem("AI Tools", Icons.Rounded.AutoFixHigh),
        MenuItem("Files", Icons.Rounded.Folder),
        MenuItem("Studio", Icons.Rounded.Palette),
        MenuItem("Tasks", Icons.Rounded.CheckCircle),
        MenuItem("More", Icons.Rounded.Apps)
    )
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> "Good morning,"
        in 12..16 -> "Good afternoon,"
        else -> "Good evening,"
    }
    val today = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(Date())
    var input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LightPink, SoftPink, Color(0xFFFF8CC6))))
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Rounded.Menu, "Menu") { soon("Menu") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NEVIA", color = DeepPink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text("Your Intelligent Phone Companion", color = Plum, fontSize = 11.sp)
            }
            RoundButton(Icons.Rounded.Notifications, "Notifications") { soon("Notifications") }
        }

        Spacer(Modifier.height(12.dp))
        Text(greeting, color = Plum, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Boss", color = Plum, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)

        Orb(Modifier.fillMaxWidth().weight(1f))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(menu) { item ->
                Row(
                    modifier = Modifier
                        .fillParentMaxWidth(0.31f)
                        .height(48.dp)
                        .glass(24)
                        .clickable { soon(item.label) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(item.icon, null, tint = DeepPink, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(item.label, color = Plum, fontSize = 13.sp, maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoCard(Icons.Rounded.WbSunny, "--", "Mausam", Modifier.weight(1f))
            InfoCard(Icons.Rounded.CalendarMonth, "Aaj", today, Modifier.weight(1f))
            InfoCard(Icons.Rounded.MonitorHeart, "Mood", "Set karein", Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).glass(28).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundButton(Icons.Rounded.AttachFile, "Attach") { soon("Attach") }
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                textStyle = TextStyle(color = Plum, fontSize = 15.sp),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                decorationBox = { field ->
                    if (input.isEmpty()) {
                        Text(
                            "NEVIA se kuch bhi poochho...",
                            color = Plum.copy(alpha = 0.5f),
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                    field()
                }
            )
            RoundButton(Icons.AutoMirrored.Rounded.Send, "Send") { soon("Chat") }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(72.dp).glass(36),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(Icons.Rounded.Home, "Home", true) {}
            NavItem(Icons.Rounded.CenterFocusStrong, "Scan", false) { soon("Scan") }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(NeonPink, DeepPink)))
                    .border(2.dp, Color.White, CircleShape)
                    .clickable { soon("Voice") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Mic, "Mic", tint = Color.White, modifier = Modifier.size(32.dp))
            }
            NavItem(Icons.Rounded.Psychology, "Yaadein", false) { soon("Yaadein") }
            NavItem(Icons.Rounded.Forum, "Chat", false) { soon("Chat") }
        }
    }
}

fun Modifier.glass(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return this
        .clip(shape)
        .background(Color.White.copy(alpha = 0.55f))
        .border(1.dp, Color.White.copy(alpha = 0.9f), shape)
}

@Composable
fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).glass(24).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = DeepPink)
    }
}

@Composable
fun InfoCard(icon: ImageVector, title: String, subtitle: String, modifier: Modifier) {
    Row(
        modifier = modifier.height(56.dp).glass(18).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(title, color = Plum, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, color = Plum, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Color.White else Plum
    Column(
        modifier = Modifier
            .size(width = 58.dp, height = 56.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) DeepPink else Color.Transparent)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = color)
        Text(label, color = color, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun Orb(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "phase"
    )

    Canvas(modifier) {
        if (size.minDimension <= 0f) return@Canvas
        val r = size.minDimension * 0.34f
        val c = center

        drawCircle(
            Brush.radialGradient(
                listOf(NeonPink.copy(alpha = 0.6f), Color.Transparent),
                center = c,
                radius = r * 1.45f
            ),
            radius = r * 1.45f,
            center = c
        )
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF6A0F55), Plum), center = c, radius = r),
            radius = r,
            center = c
        )

        val circle = Path().apply { addOval(Rect(c, r)) }
        clipPath(circle) {
            listOf(NeonPink, Purple, Color.White).forEachIndexed { index, color ->
                val wave = Path()
                for (step in 0..60) {
                    val t = step / 60f
                    val x = c.x - r + 2 * r * t
                    val height = r * 0.28f * sin(PI.toFloat() * t)
                    val y = c.y + height * sin(t * 9f + phase + index * 2f)
                    if (step == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
                }
                drawPath(wave, color.copy(alpha = 0.85f), style = Stroke(width = 3.dp.toPx()))
            }
        }
        drawCircle(SoftPink, radius = r, center = c, style = Stroke(width = 2.dp.toPx()))

        val tilt = -18f + 6f * sin(phase)
        rotate(tilt, c) {
            drawOval(
                color = NeonPink,
                topLeft = Offset(c.x - r * 1.4f, c.y - r * 0.38f),
                size = Size(r * 2.8f, r * 0.76f),
                style = Stroke(width = 4.dp.toPx())
            )
        }
    }
}
