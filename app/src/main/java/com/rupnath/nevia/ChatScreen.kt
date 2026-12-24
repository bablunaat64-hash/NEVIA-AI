package com.rupnath.nevia

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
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
import androidx.compose.ui.graphics.vector.ImageVector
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

@Composable
fun ChatScreen(onBack: () -> Unit, onKey: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var messages by remember { mutableStateOf(readChat(context)) }
    var input by remember { mutableStateOf("") }
    var attached by remember { mutableStateOf<NeviaFile?>(null) }
    var attachOpen by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    var streaming by remember { mutableStateOf<String?>(null) }
    var thinking by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    // पूरी स्क्रीन पर खुली फ़ोटो (Base64), null = कुछ नहीं खुला
    var fullPhoto by remember { mutableStateOf<String?>(null) }
    // messages की index -> true = पसंद, false = पसंद नहीं (यह screen बंद होने पर खो जाता है)
    val votes = remember { mutableStateMapOf<Int, Boolean>() }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        NeviaBrain.load(context)
        messages = readChat(context)
    }

    // Chat से बाहर जाने पर आवाज़ बंद
    BackHandler {
        if (fullPhoto != null) {
            fullPhoto = null
        } else {
            NeviaVoice.stop()
            onBack()
        }
    }
    DisposableEffect(Unit) {
        onDispose { NeviaVoice.stop() }
    }

    // बोली हुई बात box में लिखते हैं
    val voice = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input = if (input.isBlank()) spoken else "$input $spoken"
            }
        }
    }

    fun listen() {
        NeviaVoice.stop()
        playing = false
        errorText = ""
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        try {
            voice.launch(intent)
        } catch (e: Exception) {
            errorText = "इस phone में voice input नहीं मिला"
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
        else if (thinking) add(ChatMsg(false, "सोच रही हूँ..."))
    }

    LaunchedEffect(display.size, streaming?.length) {
        if (display.isNotEmpty()) listState.animateScrollToItem(display.size - 1)
    }

    fun startAsk(question: String, key: String, file: NeviaFile?) {
        NeviaVoice.stop()
        playing = false
        errorText = ""
        pending = if (file == null) question else "$question [फ़ाइल: ${file.name}]"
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
            },
            onError = { msg ->
                // सवाल वापस input में, ताकि दोबारा भेज सकें
                input = if (file == null) question else ""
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
        if (thinking) return
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        input = ""
        attached = null
        startAsk(question, key, file)
    }

    fun regenerate() {
        if (thinking) return
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        // आख़िरी जवाब हटाकर उसी सवाल को फिर से भेजते हैं
        val question = NeviaBrain.dropLastReply() ?: return
        votes.clear()
        messages = readChat(context)
        startAsk(question, key, null)
    }

    fun play(text: String) {
        if (playing) {
            NeviaVoice.stop()
            playing = false
            return
        }
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        playing = true
        NeviaVoice.speak(
            context,
            key,
            text.substringBefore("\n\nSources:"),
            onStart = {},
            onDone = { playing = false },
            onError = {
                playing = false
                errorText = it
            }
        )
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
                NeviaVoice.stop()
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
            RoundButton(Icons.Rounded.Delete, "बातचीत मिटाएँ") {
                NeviaVoice.stop()
                NeviaBrain.forget()
                messages = emptyList()
                pending = null
                streaming = null
                thinking = false
                playing = false
                errorText = ""
                votes.clear()
            }
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(display) { i, m ->
                ChatItem(
                    m = m,
                    done = i < messages.size,
                    vote = votes[i],
                    playing = playing,
                    onCopy = { clipboard.setText(AnnotatedString(m.text)) },
                    onEdit = { input = m.text },
                    onPlay = { play(m.text) },
                    onVote = { v ->
                        if (votes[i] == v) votes.remove(i) else votes[i] = v
                    },
                    onRegen = { regenerate() },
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
            Row(
                Modifier.fillMaxWidth().height(58.dp).glass(29).padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // + (Add) बटन, छोटा menu खोलता है
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFECEAFF))))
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
                        .clickable { listen() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Mic, "बोलें", tint = DeepPink, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFF7A22F0), Color(0xFF3D14B8))))
                        .clickable { send() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "भेजें", tint = Color.White)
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
private fun ActionIcon(
    icon: ImageVector,
    desc: String,
    tint: Color = SoftText,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ChatItem(
    m: ChatMsg,
    done: Boolean,
    vote: Boolean?,
    playing: Boolean,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onPlay: () -> Unit,
    onVote: (Boolean) -> Unit,
    onRegen: () -> Unit,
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
            Box(
                Modifier
                    .widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (m.fromUser) {
                            Brush.verticalGradient(listOf(Color(0xFF7A22F0), Color(0xFF3D14B8)))
                        } else {
                            Brush.verticalGradient(listOf(Color.White, Color(0xFFECEAFF)))
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    m.text,
                    color = if (m.fromUser) Color.White else Plum,
                    fontSize = 15.sp
                )
            }
        }

        if (done) {
            Row(Modifier.padding(top = 2.dp)) {
                ActionIcon(Icons.Rounded.ContentCopy, "कॉपी करें", onClick = onCopy)
                if (m.fromUser) {
                    ActionIcon(Icons.Rounded.Edit, "बदलकर भेजें", onClick = onEdit)
                } else {
                    ActionIcon(
                        if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        if (playing) "रोकें" else "सुनें",
                        onClick = onPlay
                    )
                    ActionIcon(
                        Icons.Rounded.ThumbUp,
                        "पसंद",
                        tint = if (vote == true) DeepPink else SoftText,
                        onClick = { onVote(true) }
                    )
                    ActionIcon(
                        Icons.Rounded.ThumbDown,
                        "पसंद नहीं",
                        tint = if (vote == false) DeepPink else SoftText,
                        onClick = { onVote(false) }
                    )
                    ActionIcon(Icons.Rounded.Refresh, "दोबारा बनाएँ", onClick = onRegen)
                }
            }
        }
    }
}
