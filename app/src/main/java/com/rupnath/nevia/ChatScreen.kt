package com.rupnath.nevia

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray

private data class ChatMsg(val fromUser: Boolean, val text: String)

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
            list.add(ChatMsg(item.getString("role") == "user", item.getString("text")))
        }
    } catch (e: Exception) {
        // खराब data हो तो खाली बातचीत दिखाते हैं
    }
    return list
}

@Composable
fun ChatScreen(onBack: () -> Unit, onKey: () -> Unit) {
    val context = LocalContext.current
    var messages by remember { mutableStateOf(readChat(context)) }
    var input by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<String?>(null) }
    // जवाब जैसे-जैसे आ रहा है, उसका टुकड़ा-टुकड़ा जुड़ता रहता है
    var streaming by remember { mutableStateOf<String?>(null) }
    var thinking by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        NeviaBrain.load(context)
        messages = readChat(context)
    }

    // Chat से बाहर जाने पर चल रही आवाज़ नहीं (अभी आवाज़ बोलने का हिस्सा बाद में जुड़ेगा)
    BackHandler(onBack = onBack)

    val display = buildList {
        addAll(messages)
        pending?.let { add(ChatMsg(true, it)) }
        streaming?.let { if (it.isNotEmpty()) add(ChatMsg(false, it)) }
        else if (thinking) add(ChatMsg(false, "सोच रही हूँ..."))
    }

    LaunchedEffect(display.size, streaming?.length) {
        if (display.isNotEmpty()) listState.animateScrollToItem(display.size - 1)
    }

    fun send() {
        val question = input.trim()
        if (question.isEmpty() || thinking) return
        val key = NeviaKey.load(context)
        if (key == null) {
            onKey()
            return
        }
        input = ""
        errorText = ""
        pending = question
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
                input = question
                pending = null
                streaming = null
                thinking = false
                errorText = msg
            },
            searchKey = NeviaKey.load(context, "tavily"),
            onPiece = { piece ->
                // पहला टुकड़ा आते ही "सोच रही हूँ" हट जाता है और लिखना शुरू होता है
                streaming = (streaming ?: "") + piece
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
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onBack)
            Spacer(Modifier.width(14.dp))
            Text(
                "Chat",
                color = Plum,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            RoundButton(Icons.Rounded.Delete, "बातचीत मिटाएँ") {
                NeviaBrain.forget()
                messages = emptyList()
                pending = null
                streaming = null
                thinking = false
                errorText = ""
            }
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(display) { m -> ChatBubble(m) }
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

        Row(
            Modifier.fillMaxWidth().height(58.dp).glass(29).padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                textStyle = TextStyle(color = Plum, fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                decorationBox = { field ->
                    if (input.isEmpty()) {
                        Text("NEVIA se kuch bhi poochho...", color = SoftText, fontSize = 14.sp, maxLines = 1)
                    }
                    field()
                }
            )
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
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChatBubble(m: ChatMsg) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start
    ) {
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
}
