package com.rupnath.nevia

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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import java.text.SimpleDateFormat
import java.util.*

private val sendFill = Brush.verticalGradient(listOf(Color(0xFF7A22F0), Color(0xFF3D14B8)))

private fun timeText(time: Long): String =
    SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(time))

// जवाब के पीछे सफ़ेद परत, screen के एक किनारे से दूसरे किनारे तक
private fun Modifier.answerSheet(): Modifier = drawBehind {
    val side = 16.dp.toPx()
    drawRect(
        Color(0xFFFBFAFF),
        topLeft = Offset(-side, 0f),
        size = Size(size.width + side * 2, size.height)
    )
}

// User का message: हमेशा दाईं तरफ़, एक ही box
@Composable
fun UserMessage(message: CreateMessage) {
    val long = message.text.length > 140 || message.text.count { it == '\n' } > 2
    var open by rememberSaveable { mutableStateOf(false) }
    val lines = message.text.split('\n').sumOf { it.length / 40 + 1 }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Column(
            Modifier.padding(start = 56.dp).glass(18).animateContentSize().padding(12.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (!open) {
                Text(
                    message.text, color = Plum, fontSize = 14.sp,
                    maxLines = if (long) 3 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Box(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    SelectionContainer {
                        Text(message.text, color = Plum, fontSize = 14.sp)
                    }
                }
            }
            if (long) {
                Row(
                    Modifier.padding(top = 8.dp).clickable { open = !open }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Description, null, tint = DeepPink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (open) "Prompt बंद करें" else "पूरा Prompt देखें · ≈ $lines lines",
                        color = DeepPink, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(timeText(message.time), color = SoftText, fontSize = 10.sp)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.DoneAll, null, tint = DeepPink, modifier = Modifier.size(14.dp))
            }
        }
    }
}

// NEVIA का जवाब: बाईं तरफ़, बिना border के
@Composable
fun AiMessage(
    text: String,
    time: Long? = null,
    typing: Boolean = false,
    building: Boolean = false,
    error: String = "",
    onRetry: (() -> Unit)? = null,
    card: @Composable () -> Unit = {}
) {
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().answerSheet().padding(vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(30.dp).background(
                        Brush.verticalGradient(listOf(NeonPink, Color(0xFF5A18D0))), CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("NEVIA AI", color = Plum, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                if (typing && text.isEmpty()) {
                    Spacer(Modifier.width(10.dp))
                    TypingDots()
                }
            }
            if (text.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                MarkdownText(text)
            }
            if (building) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Code बन रहा है", color = SoftText, fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp))
                    TypingDots()
                }
            }
            if (error.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(error, color = Color(0xFFC4282D), fontSize = 13.sp)
                if (onRetry != null) {
                    Text(
                        "↻ दोबारा बनाएँ", color = DeepPink,
                        fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onRetry).padding(vertical = 8.dp)
                    )
                }
            }
            if (time != null) {
                Text(timeText(time), color = SoftText, fontSize = 10.sp)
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
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).glass(29)
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFECEAFF))))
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
            Modifier.size(46.dp).clip(CircleShape).background(sendFill).clickable(onClick = onSend),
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
                            fontSize = 16.sp, fontWeight = FontWeight.ExtraBold
                        )
                        t.startsWith("- ") || t.startsWith("* ") -> ListLine("•", t.drop(2).trim())
                        number != null ->
                            ListLine("${number.groupValues[1]}.", number.groupValues[2])
                        else -> Text(styled(t), color = Plum, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ListLine(mark: String, text: String) {
    Row {
        Text(mark, color = DeepPink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(styled(text), color = Plum, fontSize = 14.sp)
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
