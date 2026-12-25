package com.rupnath.nevia

import android.Manifest
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun HomeScreen(onKey: () -> Unit) {
    val context = LocalContext.current
    val toast: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    val soon: (String) -> Unit = { toast("$it जल्द आ रहा है") }
    var input by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(NeviaState.Idle) }
    var liveOn by remember { mutableStateOf(false) }
    // हर नए काम का नया number, ताकि पुराना जवाब बाद में न बोले
    var turn by remember { mutableStateOf(0) }
    var showFiles by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var showImage by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var showPerms by remember { mutableStateOf(false) }
    var showAdvPerms by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var attachOpen by remember { mutableStateOf(false) }
    var attached by remember { mutableStateOf<NeviaFile?>(null) }
    // Live से आई website की बात
    var createAsked by remember { mutableStateOf<String?>(null) }
    val open: (String) -> Unit = {
        when (it) {
            "Files" -> showFiles = true
            "Create" -> showCreate = true
            "Image" -> showImage = true
            "Chat" -> showChat = true
            else -> soon(it)
        }
    }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val cameraOn = NeviaCamera.isOpen

    // पिछली बातचीत वापस लाना
    LaunchedEffect(Unit) { NeviaBrain.load(context) }

    val live = remember {
        NeviaLive(
            context,
            onState = {
                state = it
                reply = if (it == NeviaState.Speaking) "बोल रही हूँ..." else "सुन रही हूँ, Boss..."
                // बबल की लहरें Live के साथ चलें
                NeviaOrbView.liveState = if (it == NeviaState.Speaking) 2 else 1
            },
            onError = {
                liveOn = false
                state = NeviaState.Error
                reply = it
                NeviaOrbView.liveState = 0
            },
            // Live बातचीत का text सीधे chat history में जाता है
            onLiveText = { role, text -> NeviaBrain.addLive(role, text) },
            // website बनाने की बात मिली
            onCreate = { createAsked = it }
        )
    }

    fun stopAll() {
        turn++
        liveOn = false
        live.stop()
        NeviaVoice.stop()
        state = NeviaState.Idle
        NeviaOrbView.liveState = 0
    }

    fun startLive() {
        stopAll()
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        liveOn = true
        // बाहर जाने पर भी Live चालू रखने वाली service
        NeviaOverlayService.start(context)
        state = NeviaState.Thinking
        reply = "जुड़ रही हूँ..."
        live.start(key)
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startLive() else toast("Mic की permission के बिना सुन नहीं सकती")
    }

    // फ़ोटो, फ़ाइल या कैमरे से आई चीज़ यहाँ लगती है
    fun attachFile(uri: Uri) {
        reply = "फ़ाइल खोल रही हूँ..."
        NeviaBrain.readFile(
            context,
            uri,
            onDone = {
                attached = it
                reply = "फ़ाइल लग गई, Boss। अब सवाल पूछिए।"
            },
            onError = { reply = it }
        )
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
            // links सिर्फ़ दिखाने हैं, बोलने नहीं
            answer.substringBefore("\n\nSources:"),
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
        val file = attached
        var question = input.trim()
        if (question.isEmpty()) {
            if (file == null) return
            question = "इस फ़ाइल में क्या है? आसान भाषा में बताइए।"
        }
        input = ""
        stopAll()
        val id = turn

        // Tavily key यहीं save होती है, Gemini को कभी नहीं जाती
        if (question.contains("tvly-", ignoreCase = true)) {
            val found = Regex("(?i)^search\\s*key\\s*:?\\s*(tvly-\\S+)$").find(question)
            reply = if (found != null) {
                NeviaKey.save(context, found.groupValues[1], "tavily")
                "Search key save हो गई, Boss। अब मैं web search कर सकती हूँ।"
            } else {
                "Key ऐसे भेजिए: search key tvly-आपकी-key"
            }
            return
        }

        // पुरानी बातचीत मिटाना
        if (Regex("(?i)^(history|chat|हिस्ट्री|चैट)\\s*(मिटाओ|मिटा दो|साफ़ करो|delete|clear|mitao)[।.!]?$")
                .matches(question)
        ) {
            NeviaBrain.forget()
            reply = "पुरानी बातचीत मिटा दी, Boss।"
            return
        }

        val key = NeviaKey.load(context)
        // फ़ाइल लगी हो तो सवाल फ़ाइल के बारे में है, phone command नहीं
        val done = if (file == null) NeviaActions.run(context, question) else null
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
            },
            searchKey = NeviaKey.load(context, "tavily"),
            file = file
        )
    }

    // Live ने website की बात दी: mic बंद करके Create खोलते हैं
    LaunchedEffect(createAsked) {
        val asked = createAsked ?: return@LaunchedEffect
        createAsked = null
        stopAll()
        reply = ""
        CreateRequest.pending = asked
        showCreate = true
    }

    val view = LocalView.current
    SideEffect { view.keepScreenOn = liveOn }

    // दूसरी screen खुलने पर Home हटता है, तो mic अपने आप बंद हो जाता है
    if (showFiles) {
        FilesScreen(onBack = { showFiles = false })
        return
    }
    if (showCreate) {
        CreateScreen(onBack = { showCreate = false })
        return
    }
    if (showImage) {
        ImageScreen(onBack = { showImage = false })
        return
    }
    if (showChat) {
        ChatScreen(onBack = { showChat = false }, onKey = onKey)
        return
    }
    if (showNotes) {
        NotificationsScreen(onBack = { showNotes = false }, onKey = onKey)
        return
    }
    if (showVoice) {
        VoiceScreen(onBack = { showVoice = false }, onKey = onKey)
        return
    }
    if (showPerms) {
        PermissionsSettingsScreen(onBack = { showPerms = false })
        return
    }
    if (showAdvPerms) {
        AdvancedPermissionsScreen(onBack = { showAdvPerms = false })
        return
    }

    // बाहर जाने पर Live चालू रहे; screen बदलने पर mic बंद
    DisposableEffect(Unit) {
        val owner = context as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                // Live और service चालू हों तो आवाज़ चलती रहे, कैमरा बंद हो
                if (liveOn && NeviaOverlayService.running) NeviaCamera.close() else stopAll()
            }
        }
        NeviaBridge.stopLive = {
            stopAll()
            reply = ""
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            NeviaBridge.stopLive = null
            stopAll()
        }
    }

    Column(
        Modifier.fillMaxSize().neviaBackground().statusBarsPadding().imePadding()
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)
        ) {
            HomeHeader(onMenu = { settingsOpen = true }, onBell = { showNotes = true })
            if (!typing && !cameraOn) NeviaBubbleCard()
            if (cameraOn) {
                Spacer(Modifier.height(8.dp))
                CameraPanel(Modifier.weight(1f))
                if (!typing) {
                    Row(
                        Modifier.fillMaxWidth().height(96.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SideWaves(state, Modifier.weight(1f))
                        NeviaVisual(Modifier.width(120.dp).fillMaxHeight(), state)
                        SideWaves(state, Modifier.weight(1f))
                    }
                }
            } else {
                if (!typing) HomeGreeting()
                NeviaVisual(Modifier.fillMaxWidth().weight(1f), state)
            }
            if (reply.isNotEmpty()) {
                Box(
                    Modifier.fillMaxWidth().heightIn(max = if (cameraOn) 70.dp else 110.dp)
                        .glass(20).verticalScroll(rememberScrollState()).padding(14.dp)
                ) {
                    Text(reply, color = Plum, fontSize = 15.sp)
                }
                Spacer(Modifier.height(10.dp))
            }
            if (!typing) {
                MenuRow(open)
                Spacer(Modifier.height(8.dp))
                if (!cameraOn) {
                    InfoRow()
                    Spacer(Modifier.height(12.dp))
                }
            }
            attached?.let { file ->
                Row(
                    Modifier.fillMaxWidth().glass(20).padding(start = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(file.name, color = Plum, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(
                        "हटाएँ",
                        color = Plum,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { attached = null }.padding(14.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Box {
                AttachMenu(
                    open = attachOpen,
                    onClose = { attachOpen = false },
                    onPicked = { attachFile(it) }
                )
                ChatBar(
                    input,
                    { input = it },
                    { attachOpen = true },
                    { send() },
                    onMic = {
                        if (liveOn) reply = ""
                        stopAll()
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        if (!typing) NeviaNavBar(onMic = { tapMic() }, liveOn = liveOn, onSoon = open)
    }

    SettingsMenu(
        open = settingsOpen,
        onClose = { settingsOpen = false },
        onPick = { id ->
            settingsOpen = false
            when (id) {
                "key" -> onKey()
                "voice" -> showVoice = true
                "permissions" -> showPerms = true
                "advanced" -> showAdvPerms = true
                else -> soon(id)
            }
        }
    )
}

// गोले के दोनों तरफ़ आवाज़ की तरंगें
@Composable
private fun SideWaves(state: NeviaState, modifier: Modifier) {
    val move = rememberInfiniteTransition(label = "waves")
    val phase by move.animateFloat(
        0f, 6.283f,
        infiniteRepeatable(tween(900, easing = LinearEasing)), label = "phase"
    )
    val strong = state == NeviaState.Speaking || state == NeviaState.Listening
    Canvas(modifier.height(50.dp)) {
        val bars = 9
        val step = size.width / bars
        for (i in 0 until bars) {
            val shape = 1f - abs(i - 4) / 6f
            val wave = if (strong) 0.35f + 0.65f * abs(sin(phase + i)) else 0.3f
            val half = size.height * shape * wave / 2f
            val x = step * i + step / 2f
            drawLine(
                DeepPink,
                Offset(x, center.y - half), Offset(x, center.y + half),
                5.dp.toPx(), StrokeCap.Round
            )
        }
    }
}
