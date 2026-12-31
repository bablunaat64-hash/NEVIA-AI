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
    // हर नए काम का नया number, ताकि पुराना जवाब बाद में न बोले
    var turn by remember { mutableStateOf(0) }
    var showFiles by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var showImage by remember { mutableStateOf(false) }
    var showYaadein by remember { mutableStateOf(false) }
    var showAssistant by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var showPerms by remember { mutableStateOf(false) }
    var showAdvPerms by remember { mutableStateOf(false) }
    var showBrowser by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var showConnected by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var attachOpen by remember { mutableStateOf(false) }
    var attached by remember { mutableStateOf<NeviaFile?>(null) }
    val open: (String) -> Unit = {
        when (it) {
            "Files" -> showFiles = true
            "Create" -> showCreate = true
            "Image" -> showImage = true
            "Chat" -> showChat = true
            "Yaadein" -> showYaadein = true
            "Connected" -> showConnected = true
            "Assistant" -> showAssistant = true
            "Home" -> Unit
            else -> soon(it)
        }
    }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val cameraOn = NeviaCamera.isOpen

    // Live की हालत अब service से आती है
    val liveOn = NeviaOverlayService.liveOn
    val liveState = NeviaOverlayService.state
    val liveShown = liveOn ||
        (liveState == NeviaState.Error && reply.isEmpty() && state == NeviaState.Idle)
    val shownState = if (liveShown) liveState else state
    val shownReply = if (liveShown) NeviaOverlayService.message else reply

    // पिछली बातचीत वापस लाना
    LaunchedEffect(Unit) { NeviaBrain.load(context) }

    LaunchedEffect(liveOn, liveState) {
        NeviaOrbView.liveState = when {
            !liveOn -> 0
            liveState == NeviaState.Speaking -> 2
            else -> 1
        }
    }

    // फ़ाइल का जवाब बोलते समय Live का mic रोकते हैं
    var micHeld by remember { mutableStateOf(false) }
    fun holdMic() {
        if (NeviaOverlayService.liveOn && !NeviaMute.mic) {
            NeviaMute.mic = true
            micHeld = true
        }
    }
    fun freeMic() {
        if (micHeld) {
            NeviaMute.mic = false
            micHeld = false
        }
    }

    // सिर्फ़ Home की आवाज़ और काम रोकता है, Live चलती रहती है
    fun stopSpeaking() {
        turn++
        NeviaVoice.stop()
        state = NeviaState.Idle
        freeMic()
    }

    fun stopAll() {
        stopSpeaking()
        NeviaOverlayService.finishLive()
        NeviaOrbView.liveState = 0
    }

    fun startLive() {
        stopAll()
        if (NeviaKey.load(context) == null) {
            onKey()
            return
        }
        reply = ""
        if (NeviaAccessibilityService.active == null) {
            toast("रोशनी के लिए NEVIA की Accessibility चालू करें")
        }
        NeviaOverlayService.start(context)
    }

    // mic की permission माँगते समय लिखा हुआ सवाल यहाँ रुकता है
    var waitingText by remember { mutableStateOf<String?>(null) }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val typed = waitingText
        waitingText = null
        when {
            !granted -> {
                if (typed != null) input = typed
                toast("Mic की permission के बिना सुन नहीं सकती")
            }
            typed != null -> {
                reply = ""
                NeviaOverlayService.sendChat(context, typed)
            }
            else -> startLive()
        }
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
            NeviaOverlayService.liveOn -> {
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
            onDone = {
                if (id == turn) {
                    state = NeviaState.Idle
                    freeMic()
                }
            },
            onError = {
                if (id == turn) {
                    state = NeviaState.Idle
                    freeMic()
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
        stopSpeaking()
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
        if (key == null) {
            // बिना key के सिर्फ़ phone command चल सकती है
            val done = if (file == null) NeviaActions.run(context, question) else null
            if (done != null) reply = done else onKey()
            return
        }
        // लिखा हुआ सवाल पूरी Live को जाता है
        if (file == null) {
            reply = ""
            if (NeviaOverlayService.liveOn || hasMicPermission(context)) {
                NeviaOverlayService.sendChat(context, question)
            } else {
                waitingText = question
                permission.launch(Manifest.permission.RECORD_AUDIO)
            }
            return
        }
        // फ़ोटो या फ़ाइल वाला सवाल पुराने तरीके से
        holdMic()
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
                    freeMic()
                }
            },
            searchKey = NeviaKey.load(context, "tavily"),
            file = file
        )
    }

    // Live ने website की बात दी: Create खोलते हैं
    val createAsked = NeviaOverlayService.createRequest
    LaunchedEffect(createAsked) {
        val asked = createAsked ?: return@LaunchedEffect
        NeviaOverlayService.createRequest = null
        reply = ""
        showFiles = false
        showImage = false
        showChat = false
        showYaadein = false
        showConnected = false
        showAssistant = false
        showBrowser = false
        CreateRequest.pending = asked
        showCreate = true
    }

    val view = LocalView.current
    SideEffect { view.keepScreenOn = liveOn }

    // app से बाहर जाने पर Live चालू रहती है, कैमरा बंद होता है
    DisposableEffect(Unit) {
        val owner = context as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                NeviaCamera.close()
                if (!NeviaOverlayService.liveOn) stopAll()
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
        }
    }

    // दूसरी screen और Chat पर भी Live चालू; Voice screen की अपनी आवाज़ है, वहाँ बंद
    val away = showFiles || showCreate || showImage || showChat || showConnected ||
        showNotes || showVoice || showPerms || showAdvPerms || showYaadein || showAssistant || showBrowser
    LaunchedEffect(away, showChat, showVoice) {
        if (away) {
            NeviaCamera.close()
            if (!NeviaOverlayService.liveOn || showVoice) stopAll()
            else if (showChat) stopSpeaking()
        }
    }

    // Create, Files, Chat, Yaadein और Connected पर भी नीचे की पट्टी
    val tab = when {
        showFiles -> "Files"
        showCreate -> "Create"
        showYaadein -> "Yaadein"
        showChat -> "Chat"
        showConnected -> "Connected"
        else -> null
    }
    if (tab != null) {
        Column(Modifier.fillMaxSize().neviaBackground()) {
            // नीचे की जगह पट्टी लेती है, इसलिए screen दोबारा खाली जगह न छोड़े
            val body = if (typing) Modifier else Modifier.consumeWindowInsets(WindowInsets.navigationBars)
            Box(Modifier.weight(1f).fillMaxWidth().then(body)) {
                when (tab) {
                    "Files" -> FilesScreen(onBack = { showFiles = false })
                    "Create" -> CreateScreen(onBack = { showCreate = false })
                    "Yaadein" -> YaadeinScreen(onBack = { showYaadein = false })
                    "Connected" -> ConnectedScreen(onBack = { showConnected = false })
                    else -> ChatScreen(onBack = { showChat = false }, onKey = onKey)
                }
            }
            if (!typing) {
                NeviaNavBar(
                    onMic = {
                        // Stop दबाने पर यहीं रहते हैं, Live शुरू करनी हो तो Home पर
                        if (!NeviaOverlayService.liveOn) showChat = false
                        tapMic()
                    },
                    liveOn = liveOn,
                    current = tab,
                    onSoon = {
                        showFiles = false
                        showCreate = false
                        showYaadein = false
                        showChat = false
                        showConnected = false
                        open(it)
                    }
                )
            }
        }
        return
    }
    if (showAssistant) {
        AssistantScreen(
            onBack = { showAssistant = false },
            onOpen = { showAssistant = false; open(it) },
            onMenu = { showAssistant = false; settingsOpen = true },
            onBell = { showAssistant = false; showNotes = true },
            onMic = { tapMic() },
            liveOn = liveOn
        )
        return
    }
    if (showImage) {
        ImageScreen(onBack = { showImage = false })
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
    if (showBrowser) {
        BrowserHistoryScreen(onBack = { showBrowser = false })
        return
    }
    if (showAdvPerms) {
        AdvancedPermissionsScreen(onBack = { showAdvPerms = false })
        return
    }

    // Home: हल्का lavender background (पहले जैसा)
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
                        SideWaves(shownState, Modifier.weight(1f))
                        // menu खुले तो लड़की छिपती है, ताकि उसके ऊपर न आए
                        if (settingsOpen || attachOpen) Spacer(Modifier.width(120.dp).fillMaxHeight())
                        else LiveAwareVisual(true, Modifier.width(120.dp).fillMaxHeight(), shownState)
                        SideWaves(shownState, Modifier.weight(1f))
                    }
                }
            } else {
                if (!typing) HomeGreeting()
                // menu खुले तो लड़की छिपती है, ताकि उसके ऊपर न आए
                if (settingsOpen || attachOpen) Spacer(Modifier.fillMaxWidth().weight(1f))
                else LiveAwareVisual(true, Modifier.fillMaxWidth().weight(1f), shownState)
            }
            if (shownReply.isNotEmpty()) {
                Box(
                    Modifier.fillMaxWidth().heightIn(max = if (cameraOn) 70.dp else 110.dp)
                        .glass(20).verticalScroll(rememberScrollState()).padding(14.dp)
                ) {
                    Text(shownReply, color = Plum, fontSize = 15.sp)
                }
                Spacer(Modifier.height(10.dp))
            }
            if (!typing) {
                MenuRow(open)
                Spacer(Modifier.height(8.dp))
                if (!cameraOn) {
                    InfoRow(onMemory = { open("Yaadein") })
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
                        if (NeviaOverlayService.liveOn) toast("Live सुन रही है, सीधे बोलिए")
                        else stopSpeaking()
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        if (!typing) NeviaNavBar(onMic = { tapMic() }, liveOn = liveOn, current = "Home", controls = liveOn, onSoon = open)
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
                "browser" -> showBrowser = true
                "notes" -> showNotes = true
                else -> soon(id)
            }
        }
    )
}

// गोले के दोनों तरफ़ आवाज़ की तरंगें
@Composable
fun SideWaves(state: NeviaState, modifier: Modifier) {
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
