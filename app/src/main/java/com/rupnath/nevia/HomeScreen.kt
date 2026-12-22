package com.rupnath.nevia

import android.Manifest
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(onKey: () -> Unit) {
    val context = LocalContext.current
    val toast: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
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
    var liveOn by remember { mutableStateOf(false) }
    // हर नए काम का नया number, ताकि पुराना जवाब बाद में न बोले
    var turn by remember { mutableStateOf(0) }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val live = remember {
        NeviaLive(
            context,
            onState = {
                state = it
                reply = if (it == NeviaState.Speaking) "बोल रही हूँ..." else "सुन रही हूँ, Boss..."
            },
            onError = {
                liveOn = false
                state = NeviaState.Error
                reply = it
            }
        )
    }

    fun stopAll() {
        turn++
        liveOn = false
        live.stop()
        NeviaVoice.stop()
        state = NeviaState.Idle
    }

    fun startLive() {
        stopAll()
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        liveOn = true
        state = NeviaState.Thinking
        reply = "जुड़ रही हूँ..."
        live.start(key)
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startLive() else toast("Mic की permission के बिना सुन नहीं सकती")
    }

    fun tapMic() {
        when {
            liveOn -> {
                stopAll()
                reply = ""
            }
            hasMicPermission(context) -> startLive()
            else -> permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun say(key: String, answer: String, id: Int) {
        reply = answer
        NeviaVoice.speak(
            context,
            key,
            answer,
            onStart = { if (id == turn) state = NeviaState.Speaking },
            onDone = { if (id == turn) state = NeviaState.Idle },
            onError = {
                if (id == turn) {
                    state = NeviaState.Idle
                    toast(it)
                }
            }
        )
    }

    fun send() {
        val question = input.trim()
        if (question.isEmpty()) return
        input = ""
        stopAll()
        val id = turn
        val key = NeviaKey.load(context)
        val done = NeviaActions.run(context, question)
        if (done != null) {
            reply = done
            if (key != null) say(key, done, id)
            return
        }
        if (key == null) {
            onKey()
            return
        }
        state = NeviaState.Thinking
        reply = "सोच रही हूँ..."
        NeviaBrain.ask(
            key,
            question,
            onReply = { if (id == turn) say(key, it, id) },
            onError = {
                if (id == turn) {
                    reply = it
                    state = NeviaState.Error
                }
            }
        )
    }

    // App से बाहर जाने या screen बदलने पर mic बंद
    DisposableEffect(Unit) {
        val owner = context as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stopAll()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            stopAll()
        }
    }
    val view = LocalView.current
    SideEffect { view.keepScreenOn = liveOn }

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
                Modifier.fillMaxWidth().heightIn(max = 130.dp).glass(20)
                    .verticalScroll(rememberScrollState()).padding(14.dp)
            ) {
                Text(reply, color = Plum, fontSize = 15.sp)
            }
            Spacer(Modifier.height(10.dp))
        }
        if (!typing) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(menu) { item ->
                    Row(
                        modifier = Modifier.fillParentMaxWidth(0.31f).height(48.dp).glass(24)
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
                            color = Plum.copy(alpha = 0.5f), fontSize = 14.sp, maxLines = 1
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
                    modifier = Modifier.size(64.dp).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(NeonPink, DeepPink)))
                        .border(2.dp, Color.White, CircleShape)
                        .clickable { tapMic() },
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
