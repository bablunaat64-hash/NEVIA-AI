package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

// रंग चुनी हुई theme से आते हैं
private val DeleteRed: Color
    get() = if (NeviaTheme.current.dark) Color(0xFFFF8A80) else Color(0xFFD81B45)
private val LineColor: Color get() = CardBorder.copy(alpha = 0.45f)

// item = null मतलब नई याद
private class ItemEdit(val item: MemoryItem?)
private class MemoryConfirm(val message: String, val action: () -> Unit)

@Composable
fun YaadeinScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var data by remember { mutableStateOf(NeviaMemory.load(context)) }
    var edit by remember { mutableStateOf<ItemEdit?>(null) }
    var confirm by remember { mutableStateOf<MemoryConfirm?>(null) }

    BackHandler(onBack = onBack)

    // Live में बोली गई नई याद भी तुरंत दिखे
    LaunchedEffect(Unit) {
        while (true) {
            delay(1500)
            data = NeviaMemory.load(context)
        }
    }

    // हर बदलाव ताज़ा data पर, ताकि Live वाली याद न मिटे
    fun update(change: (MemoryData) -> MemoryData) {
        val new = change(NeviaMemory.load(context))
        NeviaMemory.save(context, new)
        data = new
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .neviaBackground()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(58.dp)) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onBack)
            MemoryTitle(Modifier.align(Alignment.Center))
        }
        Spacer(Modifier.height(16.dp))

        // यादें चालू / बंद
        Row(
            Modifier.fillMaxWidth().memoryCard(24).height(70.dp).padding(start = 18.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrainIcon(Modifier.size(42.dp))
            Spacer(Modifier.width(20.dp))
            Text(
                "यादें चालू",
                color = Plum,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            MemorySwitch(data.enabled) { on -> update { it.copy(enabled = on) } }
        }
        Spacer(Modifier.height(18.dp))

        Text(
            if (data.items.isEmpty()) "अभी कोई याद नहीं" else "${data.items.size} बातें याद हैं",
            color = SoftText,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )

        // सबसे नई याद ऊपर
        data.items.asReversed().forEach { item ->
            Row(
                Modifier.fillMaxWidth().memoryCard(20)
                    .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icon = if (item.due.isNotEmpty()) Icons.Rounded.CalendarMonth else memoryIcon(item.text)
                Icon(icon, null, tint = DeepPink, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.text, color = Plum, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
                    if (item.due.isNotEmpty()) {
                        Text(
                            "याद दिलाना: " + niceDate(item.due) + if (item.yearly) " (हर साल)" else "",
                            color = DeepPink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(savedAt(item.id), color = SoftText, fontSize = 11.sp)
                }
                Spacer(Modifier.width(8.dp))
                SmallButton(Icons.Rounded.Edit, "बदलें", DeepPink) { edit = ItemEdit(item) }
                Spacer(Modifier.width(8.dp))
                SmallButton(Icons.Rounded.DeleteOutline, "मिटाएँ", DeleteRed) {
                    confirm = MemoryConfirm("यह याद मिटाएँ?") {
                        update { old -> old.copy(items = old.items.filter { it.id != item.id }) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(6.dp))

        // नई याद
        Row(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .shadow(8.dp, CircleShape, ambientColor = DeepPink, spotColor = DeepPink)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(DeepPurple, DeepPink, NeonPink)))
                .clickable { edit = ItemEdit(null) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.AddCircleOutline, null, tint = Color.White, modifier = Modifier.size(38.dp))
            Spacer(Modifier.width(14.dp))
            Text("नई याद जोड़ें", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "सब मिटाएँ",
            color = DeleteRed,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable {
                    confirm = MemoryConfirm("सारी यादें और आपकी जानकारी मिटाएँ?") {
                        update { MemoryData(enabled = it.enabled) }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, LineColor, RoundedCornerShape(24.dp))
                .background(NeviaTheme.current.cardTop.copy(alpha = 0.8f))
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Lock, null, tint = Plum, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(18.dp))
            Box(Modifier.width(1.5.dp).height(32.dp).background(LineColor))
            Spacer(Modifier.width(14.dp))
            Text("Password या बैंक की जानकारी यहाँ न लिखें", color = Plum, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
    }

    edit?.let { current ->
        var text by remember(current) { mutableStateOf(current.item?.text ?: "") }
        var due by remember(current) { mutableStateOf(current.item?.due ?: "") }
        var yearly by remember(current) { mutableStateOf(current.item?.yearly ?: false) }
        AlertDialog(
            onDismissRequest = { edit = null },
            containerColor = NeviaTheme.current.cardTop,
            title = { Text(if (current.item == null) "नई याद" else "याद बदलें", color = Plum) },
            text = {
                Column {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(300) },
                        textStyle = TextStyle(color = Plum, fontSize = 16.sp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            val start = runCatching { LocalDate.parse(due) }.getOrDefault(LocalDate.now())
                            android.app.DatePickerDialog(
                                context,
                                { _, y, m, d -> due = LocalDate.of(y, m + 1, d).toString() },
                                start.year, start.monthValue - 1, start.dayOfMonth
                            ).show()
                        }) {
                            Text(if (due.isEmpty()) "तारीख चुनें" else niceDate(due), color = DeepPink)
                        }
                        if (due.isNotEmpty()) {
                            TextButton(onClick = {
                                due = ""
                                yearly = false
                            }) { Text("तारीख हटाएँ", color = SoftText) }
                        }
                    }
                    if (due.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = yearly, onCheckedChange = { yearly = it })
                            Text("हर साल याद दिलाएँ", color = Plum, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = text.trim()
                    if (clean.isNotEmpty()) {
                        val item = current.item
                        update { old ->
                            if (item == null) {
                                val new = MemoryItem(System.currentTimeMillis(), clean, due, yearly)
                                old.copy(items = old.items + new)
                            } else {
                                old.copy(items = old.items.map {
                                    if (it.id == item.id) it.copy(text = clean, due = due, yearly = yearly) else it
                                })
                            }
                        }
                    }
                    edit = null
                }) { Text("सेव करें", color = DeepPink) }
            },
            dismissButton = {
                TextButton(onClick = { edit = null }) { Text("रद्द", color = SoftText) }
            }
        )
    }

    confirm?.let { current ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = NeviaTheme.current.cardTop,
            title = { Text(current.message, color = Plum) },
            confirmButton = {
                TextButton(onClick = {
                    current.action()
                    confirm = null
                }) { Text("मिटाएँ", color = DeleteRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text("रद्द", color = SoftText) }
            }
        )
    }
}
private fun Modifier.memoryCard(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    val theme = NeviaTheme.current
    return this
        .shadow(6.dp, shape, clip = false, ambientColor = DeepPink, spotColor = DeepPink)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(theme.cardTop, theme.cardBottom)))
        .border(1.5.dp, CardBorder, shape)
}

// "यादें" के ऊपर घुमाव और तारा
@Composable
private fun MemoryTitle(modifier: Modifier) {
    Box(modifier) {
        Text("यादें", color = Plum, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val arc = Path().apply {
                moveTo(w * 0.66f, h * 0.05f)
                cubicTo(w * 1.05f, -h * 0.12f, w * 1.45f, h * 0.2f, w * 1.22f, h * 0.62f)
            }
            drawPath(
                arc,
                Brush.horizontalGradient(listOf(DeepPink, NeonPink)),
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            )
            val x = w * 0.56f
            val y = h * 0.1f
            val r = 6.dp.toPx()
            val star = Path().apply {
                moveTo(x, y - r)
                quadraticTo(x, y, x + r, y)
                quadraticTo(x, y, x, y + r)
                quadraticTo(x, y, x - r, y)
                quadraticTo(x, y, x, y - r)
                close()
            }
            drawPath(star, DeepPink)
        }
    }
}

// दिमाग का आइकन
@Composable
private fun BrainIcon(modifier: Modifier) {
    Canvas(modifier) {
        val u = size.width / 100f
        val fill = Brush.linearGradient(listOf(DeepPink, DeepPurple))
        // x, y, गोलाई (बायाँ आधा; दायाँ इसका शीशा)
        val lobes = listOf(
            Triple(34f, 22f, 17f), Triple(20f, 39f, 18f), Triple(20f, 60f, 18f),
            Triple(33f, 76f, 17f), Triple(35f, 50f, 15f)
        )
        lobes.forEach { (x, y, r) ->
            drawCircle(fill, r * u, Offset(x * u, y * u))
            drawCircle(fill, r * u, Offset((100f - x) * u, y * u))
        }
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(
            Color.White.copy(alpha = 0.9f),
            Offset(x1 * u, y1 * u),
            Offset(x2 * u, y2 * u),
            strokeWidth = 4f * u,
            cap = StrokeCap.Round
        )
        line(50f, 8f, 50f, 92f)
        line(50f, 38f, 34f, 30f)
        line(34f, 30f, 32f, 20f)
        line(50f, 64f, 32f, 56f)
        line(32f, 56f, 19f, 60f)
        line(50f, 48f, 66f, 40f)
        line(66f, 40f, 68f, 28f)
        line(50f, 74f, 68f, 66f)
        line(68f, 66f, 80f, 70f)
    }
}

@Composable
private fun MemorySwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val off = SoftText.copy(alpha = 0.35f)
    Box(
        Modifier
            .size(width = 70.dp, height = 36.dp)
            .shadow(6.dp, CircleShape, ambientColor = DeepPink, spotColor = DeepPink)
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    if (on) listOf(DeepPurple, DeepPink) else listOf(off, off)
                )
            )
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White))
    }
}
@Composable
private fun SmallButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(35.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.14f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
    }
}

private fun memoryIcon(text: String): ImageVector = when {
    "जन्मदिन" in text || "तारीख" in text -> Icons.Rounded.CalendarMonth
    "पसंद" in text -> Icons.Rounded.Favorite
    "फ़ोन" in text || "मोबाइल" in text || "नंबर" in text -> Icons.Rounded.Call
    else -> Icons.Rounded.Star
}

// "2027-01-05" -> "5 Jan 2027"
private fun niceDate(due: String): String = runCatching {
    val date = LocalDate.parse(due)
    val month = date.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())
    "${date.dayOfMonth} $month ${date.year}"
}.getOrDefault(due)

// id ही सेव करने का समय है
private fun savedAt(time: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(time))
