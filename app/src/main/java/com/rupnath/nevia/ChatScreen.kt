package com.rupnath.nevia

import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import android.Manifest
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ChatMsg(val fromUser: Boolean, val text: String, val photo: String = "")

// NeviaBrain में save बातचीत को सीधे "nevia_chat" से पढ़ते हैं
private fun readChat(context: Context): List<ChatMsg> {
    val raw = context.applicationContext
        .getSharedPreferences("nevia_chat", Context.MODE_PRIVATE)
        .getString("history", null) ?: return emptyList()
    val list = mutableListOf<ChatMsg>()
    try {
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            list.add(
                ChatMsg(
                    item.getString("role") == "user",
                    item.getString("text"),
                    item.optString("photo", "")
                )
            )
        }
    } catch (e: Exception) {
        // खराब data हो तो खाली बातचीत दिखाते हैं
    }
    return list
}

// Base64 से bitmap बनाना (खराब data हो तो null)
private fun decodeImage(data: String, maxSide: Int): ImageBitmap? {
    return try {
        val bytes = Base64.decode(data, Base64.NO_WRAP)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > maxSide) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}

// पहला पूरा वाक्य, अभी पूरा न हुआ हो तो null
private fun firstSentence(text: String): String? {
    if (text.length <= 20) return null
    val end = Regex("[।?!\\n]|\\.\\s").find(text, 20) ?: return null
    return text.substring(0, end.range.last + 1)
}

@Composable
fun ChatScreen(onBack: () -> Unit, onKey: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var messages by remember { mutableStateOf(readChat(context)) }
    var input by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var attached by remember { mutableStateOf<NeviaFile?>(null) }
    var attachOpen by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    var streaming by remember { mutableStateOf<String?>(null) }
    var thinking by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    // हर नई आवाज़ का नंबर, ताकि पुरानी आवाज़ का नतीजा नई को न छेड़े
    var voiceTurn by remember { mutableStateOf(0) }
    // पूरी स्क्रीन पर खुली फ़ोटो (Base64), null = कुछ नहीं खुला
    var fullPhoto by remember { mutableStateOf<String?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Live से आने वाली चीज़ें
    val liveVersion = NeviaOverlayService.chatVersion
    val livePartial = NeviaOverlayService.chatPartial
    val liveWaiting = NeviaOverlayService.chatWaiting
    val liveError = NeviaOverlayService.chatError

    LaunchedEffect(Unit) {
        NeviaBrain.load(context)
        messages = readChat(context)
    }
    LaunchedEffect(liveVersion) { messages = readChat(context) }
    val liveOn = NeviaOverlayService.liveOn
    LaunchedEffect(liveOn) { if (liveOn) listening = false }
    LaunchedEffect(liveError) { if (liveError.isNotEmpty()) errorText = liveError }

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

    // सिर्फ़ फ़ाइल वाले जवाब की आवाज़ रोकता है
    fun stopVoice() {
        voiceTurn++
        NeviaVoice.stop()
        playing = false
        freeMic()
    }

    // Chat की आवाज़ और इंतज़ार रोकता है, Live चलती रहती है
    fun stopAll() {
        stopVoice()
        NeviaOverlayService.endChat()
    }

    // Chat से बाहर जाने पर फ़ाइल वाली आवाज़ बंद, Live चालू रहती है
    BackHandler {
        if (fullPhoto != null) {
            fullPhoto = null
        } else if (listening) {
            listening = false
        } else {
            stopVoice()
            onBack()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            voiceTurn++
            NeviaVoice.stop()
            freeMic()
        }
    }

    // फ़ोटो, फ़ाइल या कैमरे से आई चीज़ यहाँ लगती है
    fun attachFile(uri: Uri) {
        errorText = ""
        NeviaBrain.readFile(
            context,
            uri,
            onDone = { attached = it },
            onError = { errorText = it }
        )
    }

    val display = buildList {
        addAll(messages)
        pending?.let { add(ChatMsg(true, it)) }
        val s = streaming
        if (!s.isNullOrEmpty()) add(ChatMsg(false, s))
        else if (livePartial.isNotEmpty()) add(ChatMsg(false, livePartial))
        else if (thinking || liveWaiting) add(ChatMsg(false, "सोच रही हूँ..."))
    }

    LaunchedEffect(display.size, streaming?.length, livePartial.length) {
        if (display.isNotEmpty()) listState.animateScrollToItem(display.size - 1)
    }

    // फ़ोटो या फ़ाइल वाला सवाल पुराने तरीके से जाता है
    fun askFile(question: String, key: String, file: NeviaFile) {
        stopAll()
        holdMic()
        val turn = voiceTurn
        val voiceId = NeviaVoice.begin(
            onDone = {
                if (turn == voiceTurn) {
                    playing = false
                    freeMic()
                }
            },
            onError = {
                if (turn == voiceTurn) {
                    errorText = it
                    freeMic()
                }
            }
        )
        playing = true
        val reply = StringBuilder()
        // पहला वाक्य, जो जवाब पूरा होने से पहले बोलने भेजा गया
        var first = ""
        errorText = ""
        pending = "$question [फ़ाइल: ${file.name}]"
        streaming = null
        thinking = true
        NeviaBrain.ask(
            key,
            question,
            onReply = {
                // जवाब NeviaBrain में save हो चुका होता है, इसलिए दोबारा पढ़ते हैं
                messages = readChat(context)
                pending = null
                streaming = null
                thinking = false
                val last = messages.lastOrNull()
                if (turn == voiceTurn && last != null && !last.fromUser) {
                    val full = last.text.substringBefore("\n\nSources:")
                    val rest = if (full.startsWith(first)) full.substring(first.length)
                    else full.drop(first.length)
                    if (rest.isNotBlank()) NeviaVoice.add(context, key, voiceId, rest.trim())
                    NeviaVoice.finish(voiceId)
                }
            },
            onError = { msg ->
                // सवाल वापस input में, ताकि दोबारा भेज सकें
                stopVoice()
                input = question
                attached = file
                pending = null
                streaming = null
                thinking = false
                errorText = msg
            },
            searchKey = NeviaKey.load(context, "tavily"),
            file = file,
            onPiece = { piece ->
                streaming = (streaming ?: "") + piece
                reply.append(piece)
                if (first.isEmpty() && turn == voiceTurn) {
                    firstSentence(reply.toString())?.let {
                        first = it
                        NeviaVoice.add(context, key, voiceId, it.trim())
                    }
                }
            },
            persona = true
        )
    }

    // mic की permission माँगते समय लिखा हुआ सवाल यहाँ रुकता है
    var waitingText by remember { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val typed = waitingText
        waitingText = null
        if (typed != null) {
            if (granted) NeviaOverlayService.sendChat(context, typed)
            else {
                input = typed
                errorText = "Mic की permission के बिना Live चालू नहीं होगी"
            }
        }
    }

    fun send() {
        val file = attached
        var question = input.trim()
        if (question.isEmpty()) {
            if (file == null) return
            question = "इस फ़ाइल में क्या है? आसान भाषा में बताइए।"
        }
        if (thinking) return
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        input = ""
        attached = null
        if (file == null) {
            // लिखा message Live को, जवाब उसी की आवाज़ में
            stopVoice()
            errorText = ""
            if (NeviaOverlayService.liveOn || hasMicPermission(context)) {
                NeviaOverlayService.sendChat(context, question)
            } else {
                waitingText = question
                permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            askFile(question, key, file)
        }
    }

    // History खुली हो तो chat की जगह वही दिखती है
    if (showHistory) {
        HistoryScreen(onClose = {
            showHistory = false
            messages = readChat(context)
        })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .neviaBackground()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस") {
                stopVoice()
                onBack()
            }
            Spacer(Modifier.width(14.dp))
            Text(
                "Chat",
                color = Plum,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            RoundButton(Icons.Rounded.History, "पुरानी चैट") {
                stopVoice()
                showHistory = true
            }
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(display.size) { i ->
                val m = display[i]
                ChatItem(
                    m = m,
                    done = i < messages.size,
                    onCopy = { clipboard.setText(AnnotatedString(m.text)) },
                    onPhoto = { fullPhoto = m.photo }
                )
            }
        }

        if (errorText.isNotEmpty()) {
            Text(
                errorText,
                color = Color(0xFFC62828),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        if (playing || liveWaiting) {
            Text(
                "रोकें",
                color = Plum,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .glass(20)
                    .clickable { stopAll() }
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            )
            Spacer(Modifier.height(8.dp))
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
            if (listening) {
                VoiceBar(
                    startText = input,
                    onStop = {
                        input = it
                        listening = false
                    },
                    onCancel = { listening = false },
                    onSend = {
                        input = it
                        listening = false
                        send()
                    }
                )
            } else {
                Row(
                    Modifier.fillMaxWidth().height(58.dp).glass(29).padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // + (Add) बटन, छोटा menu खोलता है
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, CardBorder, CircleShape)
                            .clickable { attachOpen = true },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Add, "फ़ाइल जोड़ें", tint = DeepPink) }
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
                                Text("NEVIA से कुछ भी पूछिए...", color = SoftText, fontSize = 14.sp, maxLines = 1)
                            }
                            field()
                        }
                    )
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable {
                                // Live का अपना mic चालू है, दूसरा नहीं खोलते
                                if (NeviaOverlayService.liveOn) {
                                    Toast.makeText(context, "Live सुन रही है, सीधे बोलिए", Toast.LENGTH_SHORT).show()
                                } else {
                                    stopAll()
                                    errorText = ""
                                    listening = true
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Mic, "बोलें", tint = DeepPink, modifier = Modifier.size(22.dp)) }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(DeepPink, lerp(DeepPink, Color.Black, 0.25f))))
                            .clickable { send() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, "भेजें", tint = Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    // पूरी स्क्रीन पर फ़ोटो: tap करने पर बंद
    fullPhoto?.let { data ->
        val full = remember(data) { decodeImage(data, 2048) }
        Dialog(
            onDismissRequest = { fullPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { fullPhoto = null },
                contentAlignment = Alignment.Center
            ) {
                if (full != null) {
                    Image(
                        bitmap = full,
                        contentDescription = "फ़ोटो",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("फ़ोटो नहीं खुली", color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun ChatItem(
    m: ChatMsg,
    done: Boolean,
    onCopy: () -> Unit,
    onPhoto: () -> Unit
) {
    // छोटा thumbnail (पहली बार decode होने पर cache में रहता है)
    val thumb = remember(m.photo) { if (m.photo.isEmpty()) null else decodeImage(m.photo, 256) }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start
    ) {
        if (thumb != null) {
            // फ़ोटो का छोटा बॉक्स, tap करने पर पूरी स्क्रीन पर
            Box(
                Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(2.dp, CardBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onPhoto)
            ) {
                Image(
                    bitmap = thumb,
                    contentDescription = "फ़ोटो",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(4.dp))
        }
        if (m.text.isNotEmpty()) {
            val bubble = if (m.fromUser) {
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(listOf(DeepPink, lerp(DeepPink, Color.Black, 0.25f)))
                    )
            } else {
                Modifier.glass(18)
            }
            Box(
                Modifier
                    .widthIn(max = 300.dp)
                    .then(bubble)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    m.text,
                    color = if (m.fromUser) Color.White else Plum,
                    fontSize = 15.sp
                )
            }
        }
        if (done && !m.fromUser) {
            Box(
                Modifier.padding(top = 2.dp).size(34.dp).clip(CircleShape)
                    .clickable(onClick = onCopy),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.ContentCopy, "कॉपी करें",
                    tint = SoftText, modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// पुरानी चैट की list, और चुनी हुई चैट सिर्फ़ पढ़ने के लिए
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var sessions by remember { mutableStateOf(NeviaBrain.sessions(context)) }
    var openId by remember { mutableStateOf<Long?>(null) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var toDelete by remember { mutableStateOf<Set<Long>?>(null) }
    var newName by remember { mutableStateOf<String?>(null) }
    var fullPhoto by remember { mutableStateOf<String?>(null) }
    val open = sessions.firstOrNull { it.id == openId }

    fun back() {
        when {
            open != null -> openId = null
            selecting -> {
                selecting = false
                selected = emptySet()
            }
            else -> onClose()
        }
    }
    BackHandler { back() }

    Column(
        Modifier
            .fillMaxSize()
            .neviaBackground()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस") { back() }
            Spacer(Modifier.width(14.dp))
            Text(
                open?.name ?: if (selecting) "${selected.size} चुनी" else "History",
                color = Plum,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (open != null) {
                RoundButton(Icons.Rounded.Edit, "नाम बदलें") { newName = open.name }
                Spacer(Modifier.width(8.dp))
                RoundButton(Icons.Rounded.Delete, "चैट मिटाएँ") { toDelete = setOf(open.id) }
            } else if (selecting && selected.isNotEmpty()) {
                RoundButton(Icons.Rounded.Delete, "चुनी हुई मिटाएँ") { toDelete = selected }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (open != null) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(open.messages) { (role, text, photo) ->
                    ChatItem(
                        m = ChatMsg(role == "user", text, photo),
                        done = true,
                        onCopy = { clipboard.setText(AnnotatedString(text)) },
                        onPhoto = { fullPhoto = photo }
                    )
                }
            }
        } else if (sessions.isEmpty()) {
            Text("अभी कोई पुरानी चैट नहीं है", color = SoftText, fontSize = 14.sp)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sessions) { s ->
                    fun toggle() {
                        selected = if (s.id in selected) selected - s.id else selected + s.id
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glass(20)
                            .combinedClickable(
                                onClick = { if (selecting) toggle() else openId = s.id },
                                onLongClick = {
                                    selecting = true
                                    selected = selected + s.id
                                }
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selecting) {
                            Checkbox(
                                checked = s.id in selected,
                                onCheckedChange = { toggle() },
                                colors = CheckboxDefaults.colors(checkedColor = DeepPink)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Column {
                            Text(s.name, color = Plum, fontSize = 15.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(
                                SimpleDateFormat("d MMM, h:mm a", Locale.getDefault())
                                    .format(Date(s.time)),
                                color = SoftText, fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // मिटाने से पहले एक बार पूछते हैं
    toDelete?.let { ids ->
        Dialog(onDismissRequest = { toDelete = null }) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .neviaBackground()
                    .border(1.5.dp, CardBorder, RoundedCornerShape(22.dp))
                    .padding(20.dp)
            ) {
                Text("पक्का मिटाएँ?", color = Plum, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("नहीं", color = SoftText, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { toDelete = null }.padding(14.dp))
                    Text("मिटाएँ", color = Color(0xFFC62828), fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            NeviaBrain.delete(context, ids)
                            sessions = NeviaBrain.sessions(context)
                            toDelete = null
                            openId = null
                            selecting = false
                            selected = emptySet()
                        }.padding(14.dp))
                }
            }
        }
    }

    newName?.let { name ->
        Dialog(onDismissRequest = { newName = null }) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .neviaBackground()
                    .border(1.5.dp, CardBorder, RoundedCornerShape(22.dp))
                    .padding(20.dp)
            ) {
                Text("नया नाम", color = SoftText, fontSize = 12.sp)
                BasicTextField(
                    value = name,
                    onValueChange = { newName = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Plum, fontSize = 18.sp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("रद्द", color = SoftText, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { newName = null }.padding(14.dp))
                    Text("सेव करें", color = DeepPink, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            openId?.let { NeviaBrain.rename(context, it, name) }
                            sessions = NeviaBrain.sessions(context)
                            newName = null
                        }.padding(14.dp))
                }
            }
        }
    }

    // पुरानी चैट की फ़ोटो पूरी स्क्रीन पर
    fullPhoto?.let { data ->
        val full = remember(data) { decodeImage(data, 2048) }
        Dialog(
            onDismissRequest = { fullPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier.fillMaxSize().background(Color.Black).clickable { fullPhoto = null },
                contentAlignment = Alignment.Center
            ) {
                if (full != null) {
                    Image(
                        bitmap = full,
                        contentDescription = "फ़ोटो",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("फ़ोटो नहीं खुली", color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }
}
