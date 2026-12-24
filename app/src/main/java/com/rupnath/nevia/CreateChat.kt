package com.rupnath.nevia

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Chat screen वाले ही रंग
private val purpleFill = Brush.verticalGradient(listOf(Color(0xFF7A22F0), Color(0xFF3D14B8)))
private val whiteFill = Brush.verticalGradient(listOf(Color.White, Color(0xFFECEAFF)))

private fun Modifier.bubble(fill: Brush): Modifier = this
    .widthIn(max = 300.dp)
    .clip(RoundedCornerShape(18.dp))
    .background(fill)
    .padding(horizontal = 14.dp, vertical = 10.dp)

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

// User का message: दाईं तरफ़ बैंगनी bubble, नीचे Copy और पेंसिल
@Composable
fun UserMessage(message: CreateMessage, onEdit: () -> Unit = {}) {
    val clipboard = LocalClipboardManager.current
    val long = message.text.length > 140 || message.text.count { it == '\n' } > 2
    var open by rememberSaveable(message.text) { mutableStateOf(false) }
    val lines = message.text.split('\n').sumOf { it.length / 40 + 1 }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Column(Modifier.bubble(purpleFill).animateContentSize()) {
            if (!open) {
                Text(
                    message.text, color = Color.White, fontSize = 15.sp,
                    maxLines = if (long) 3 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Box(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    SelectionContainer {
                        Text(message.text, color = Color.White, fontSize = 15.sp)
                    }
                }
            }
            if (long) {
                Row(
                    Modifier.padding(top = 8.dp).clickable { open = !open }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Description, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (open) "Prompt बंद करें" else "पूरा Prompt देखें · ≈ $lines lines",
                        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Row(Modifier.padding(top = 2.dp)) {
            ActionIcon(Icons.Rounded.ContentCopy, "कॉपी करें") {
                clipboard.setText(AnnotatedString(message.text))
            }
            ActionIcon(Icons.Rounded.Edit, "बदलकर भेजें", onClick = onEdit)
        }
    }
}

// NEVIA का जवाब: बाईं तरफ़ सफ़ेद bubble
@Composable
fun AiMessage(
    text: String,
    time: Long? = null,
    typing: Boolean = false,
    building: Boolean = false,
    error: String = "",
    onRetry: (() -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    card: @Composable () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    // 1 = पसंद, -1 = पसंद नहीं
    var vote by rememberSaveable(text) { mutableStateOf(0) }

    Column(Modifier.fillMaxWidth()) {
        if (text.isNotEmpty() || typing || building || error.isNotEmpty()) {
            Column(Modifier.bubble(whiteFill)) {
                if (typing && text.isEmpty()) TypingDots()
                if (text.isNotEmpty()) MarkdownText(text)
                if (building) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Code बन रहा है", color = SoftText, fontSize = 13.sp)
                        Spacer(Modifier.width(8.dp))
                        TypingDots()
                    }
                }
                if (error.isNotEmpty()) {
                    Text(error, color = Color(0xFFC62828), fontSize = 13.sp)
                    if (onRetry != null) {
                        Row(
                            Modifier.clickable(onClick = onRetry).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = DeepPink, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "दोबारा बनाएँ", color = DeepPink,
                                fontSize = 14.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        if (!typing && text.isNotEmpty()) {
            Row(Modifier.padding(top = 2.dp)) {
                ActionIcon(Icons.Rounded.ContentCopy, "कॉपी करें") {
                    clipboard.setText(AnnotatedString(text))
                }
                ActionIcon(
                    Icons.Rounded.ThumbUp, "पसंद",
                    tint = if (vote == 1) DeepPink else SoftText
                ) { vote = if (vote == 1) 0 else 1 }
                ActionIcon(
                    Icons.Rounded.ThumbDown, "पसंद नहीं",
                    tint = if (vote == -1) DeepPink else SoftText
                ) { vote = if (vote == -1) 0 else -1 }
                if (onRegenerate != null) {
                    ActionIcon(Icons.Rounded.Refresh, "फिर से बनाओ", onClick = onRegenerate)
                }
            }
        }
        card()
    }
}

// Create का लिखने वाला box: 7 लाइन तक बढ़ता है, फिर scroll
@Composable
fun CreateInputBar(
    input: String,
    onChange: (String) -> Unit,
    onAttach: () -> Unit,
    onSend: () -> Unit
) {
    val context = LocalContext.current
    val voice = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onChange(if (input.isBlank()) spoken else "$input $spoken")
            }
        }
    }

    fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        try {
            voice.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "इस phone में voice input नहीं मिला", Toast.LENGTH_SHORT).show()
        }
    }

    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).glass(29)
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(whiteFill)
                .border(1.5.dp, CardBorder, CircleShape)
                .clickable(onClick = onAttach),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Add, "फ़ाइल जोड़ें", tint = DeepPink) }
        BasicTextField(
            value = input,
            onValueChange = onChange,
            maxLines = 7,
            textStyle = TextStyle(color = Plum, fontSize = 15.sp),
            modifier = Modifier.weight(1f).align(Alignment.CenterVertically)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            decorationBox = { field ->
                if (input.isEmpty()) {
                    Text("NEVIA se kuch bhi poochho...", color = SoftText, fontSize = 14.sp, maxLines = 1)
                }
                field()
            }
        )
        Box(
            Modifier.size(40.dp).align(Alignment.CenterVertically)
                .clip(CircleShape).clickable { listen() },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Mic, "बोलें", tint = DeepPink, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(purpleFill).clickable(onClick = onSend),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = Color.White) }
    }
}

@Composable
fun TypingDots() {
    val motion = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { i ->
            val alpha by motion.animateFloat(
                0.25f, 1f,
                infiniteRepeatable(tween(450), RepeatMode.Reverse, StartOffset(i * 150)),
                label = "dot"
            )
            Box(Modifier.size(8.dp).background(DeepPink.copy(alpha = alpha), CircleShape))
        }
    }
}

// Headings, bullets, numbers, **bold**, `code` और code block
@Composable
private fun MarkdownText(source: String) {
    val numbered = Regex("^(\\d+)[.)]\\s+(.*)")
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            source.split("```").forEachIndexed { index, part ->
                if (index % 2 == 1) {
                    CodeBlock(part.substringAfter('\n', part).trimEnd())
                } else part.trim('\n').split('\n').forEach { line ->
                    val t = line.trim()
                    val number = numbered.find(t)
                    when {
                        t.isEmpty() -> Spacer(Modifier.height(4.dp))
                        t.startsWith("#") -> Text(
                            styled(t.trimStart('#').trim()), color = Plum,
                            fontSize = 17.sp, fontWeight = FontWeight.ExtraBold
                        )
                        t.startsWith("- ") || t.startsWith("* ") -> ListLine("•", t.drop(2).trim())
                        number != null ->
                            ListLine("${number.groupValues[1]}.", number.groupValues[2])
                        else -> Text(styled(t), color = Plum, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ListLine(mark: String, text: String) {
    Row {
        Text(mark, color = DeepPink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(styled(text), color = Plum, fontSize = 15.sp)
    }
}

@Composable
private fun CodeBlock(code: String) {
    Box(
        Modifier.fillMaxWidth()
            .background(Color(0xFF1E1246), RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
            .padding(10.dp)
    ) {
        Text(code, color = Color(0xFF8BEAFF), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

// **bold**, *bold* और `code`, ताकि * के निशान न दिखें
private fun styled(line: String): AnnotatedString = buildAnnotatedString {
    var last = 0
    Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`|\\*(?!\\s)([^*]+?)(?<!\\s)\\*")
        .findAll(line).forEach { match ->
            append(line.substring(last, match.range.first))
            val bold = match.groups[1] ?: match.groups[3]
            if (bold != null) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold.value) }
            } else {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = DeepPink)) {
                    append(match.groups[2]!!.value)
                }
            }
            last = match.range.last + 1
        }
    append(line.substring(last))
}
