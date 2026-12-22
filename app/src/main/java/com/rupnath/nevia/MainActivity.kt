package com.rupnath.nevia

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val DeepPink = Color(0xFFD81B7A)
val NeonPink = Color(0xFFFF3D9A)
val SoftPink = Color(0xFFFFB3D1)
val LightPink = Color(0xFFFFF0F6)
val Plum = Color(0xFF2E0A24)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0, 0),
            navigationBarStyle = SystemBarStyle.light(0, 0)
        )
        setContent { NeviaApp() }
    }
}

@Composable
fun NeviaApp() {
    val context = LocalContext.current
    var showKey by remember { mutableStateOf(NeviaKey.load(context) == null) }

    if (showKey) {
        BackHandler { showKey = false }
        KeyScreen(onDone = { showKey = false })
    } else {
        HomeScreen(onKey = { showKey = true })
    }
}

data class MenuItem(val label: String, val icon: ImageVector)

@Composable
fun HomeScreen(onKey: () -> Unit) {
    val context = LocalContext.current
    val toast: (String) -> Unit = {
        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
    }
    val soon: (String) -> Unit = { toast("$it जल्द आ रहा है") }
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
    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good morning,"
        in 12..16 -> "Good afternoon,"
        else -> "Good evening,"
    }
    val today = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(Date())
    var input by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(NeviaState.Idle) }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    fun send() {
        val question = input.trim()
        if (question.isEmpty() || state == NeviaState.Thinking) return
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        input = ""
        NeviaVoice.stop()
        state = NeviaState.Thinking
        reply = "सोच रही हूँ..."
        NeviaBrain.ask(
            key,
            question,
            onReply = { answer ->
                reply = answer
                NeviaVoice.speak(
                    context,
                    key,
                    answer,
                    onStart = { state = NeviaState.Speaking },
                    onDone = { state = NeviaState.Idle },
                    onError = {
                        state = NeviaState.Idle
                        toast(it)
                    }
                )
            },
            onError = {
                reply = it
                state = NeviaState.Error
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LightPink, SoftPink, Color(0xFFFF8CC6))))
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Rounded.Menu, "Gemini key") { onKey() }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NEVIA", color = DeepPink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text("Your Intelligent Phone Companion", color = Plum, fontSize = 11.sp)
            }
            RoundButton(Icons.Rounded.Notifications, "Notifications") { soon("Notifications") }
        }

        if (!typing) {
            Spacer(Modifier.height(12.dp))
            Text(greeting, color = Plum, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Boss", color = Plum, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
        }

        NeviaVisual(Modifier.fillMaxWidth().weight(1f), state)

        if (reply.isNotEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 130.dp)
                    .glass(20)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(reply, color = Plum, fontSize = 15.sp)
            }
            Spacer(Modifier.height(10.dp))
        }

        if (!typing) {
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
        }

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
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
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
            RoundButton(Icons.AutoMirrored.Rounded.Send, "Send") { send() }
        }

        if (!typing) {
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
                        .clickable {
                            if (state == NeviaState.Idle) {
                                soon("Voice")
                            } else {
                                NeviaVoice.stop()
                                state = NeviaState.Idle
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Mic, "Mic", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                NavItem(Icons.Rounded.Psychology, "Yaadein", false) { soon("Yaadein") }
                NavItem(Icons.Rounded.Forum, "Chat", false) { soon("Chat") }
            }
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
}                        Text(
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
                    .clickable {
                        val all = NeviaState.values()
                        state = all[(state.ordinal + 1) % all.size]
                        Toast.makeText(context, "Demo: ${state.name}", Toast.LENGTH_SHORT).show()
                    },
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
