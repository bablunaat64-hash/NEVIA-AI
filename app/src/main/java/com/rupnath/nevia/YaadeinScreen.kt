package com.rupnath.nevia

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DeleteRed = Color(0xFFD81B45)

private class MemoryEdit(val title: String, val value: String, val save: (String) -> Unit)
private class MemoryConfirm(val message: String, val action: () -> Unit)

@Composable
fun YaadeinScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var data by remember { mutableStateOf(NeviaMemory.load(context)) }
    var edit by remember { mutableStateOf<MemoryEdit?>(null) }
    var confirm by remember { mutableStateOf<MemoryConfirm?>(null) }

    BackHandler(onBack = onBack)

    fun update(new: MemoryData) {
        data = new
        NeviaMemory.save(context, new)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .neviaBackground()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // ऊपर: वापस, नाम और एक लाइन
        Box(Modifier.fillMaxWidth()) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onBack)
            Row(Modifier.align(Alignment.Center)) {
                Text("यादें", color = Plum, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                Icon(Icons.Rounded.AutoAwesome, null, tint = NeonPink, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            "NEVIA आपके बारे में क्या याद रखती है",
            color = Plum,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        // चालू / बंद
        Row(
            Modifier.fillMaxWidth().glass(24).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Psychology, null, tint = DeepPink, modifier = Modifier.size(38.dp))
            Spacer(Modifier.width(14.dp))
            Text(
                "यादें चालू",
                color = Plum,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = data.enabled,
                onCheckedChange = { update(data.copy(enabled = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = DeepPink
                )
            )
        }
        Spacer(Modifier.height(14.dp))

        // मेरे बारे में
        Column(Modifier.fillMaxWidth().glass(24).padding(16.dp)) {
            MemoryHeading(Icons.Rounded.Person, "मेरे बारे में")
            AboutRow("नाम", data.name) {
                edit = MemoryEdit("नाम", data.name) { update(data.copy(name = it)) }
            }
            HorizontalDivider(color = SoftPink)
            AboutRow("मुझे क्या बुलाएँ", data.callMe) {
                edit = MemoryEdit("मुझे क्या बुलाएँ", data.callMe) { update(data.copy(callMe = it)) }
            }
            HorizontalDivider(color = SoftPink)
            AboutRow("भाषा", data.language) {
                edit = MemoryEdit("भाषा", data.language) { update(data.copy(language = it)) }
            }
            HorizontalDivider(color = SoftPink)
            AboutRow("पसंद", data.likes) {
                edit = MemoryEdit("पसंद", data.likes) { update(data.copy(likes = it)) }
            }
        }
        Spacer(Modifier.height(14.dp))

        // याद रखी बातें
        MemoryHeading(Icons.Rounded.Star, "याद रखी बातें")
        if (data.items.isEmpty()) {
            Text("अभी कोई याद नहीं", color = SoftText, fontSize = 14.sp, modifier = Modifier.padding(12.dp))
        }
        data.items.forEach { item ->
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().glass(20).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(memoryIcon(item.text), null, tint = DeepPink, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Text(item.text, color = Plum, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                SmallButton(Icons.Rounded.Edit, "बदलें", DeepPink) {
                    edit = MemoryEdit("याद बदलें", item.text) { text ->
                        if (text.isNotEmpty()) {
                            update(data.copy(items = data.items.map {
                                if (it.id == item.id) it.copy(text = text) else it
                            }))
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                SmallButton(Icons.Rounded.Delete, "मिटाएँ", DeleteRed) {
                    confirm = MemoryConfirm("यह याद मिटाएँ?") {
                        update(data.copy(items = data.items.filter { it.id != item.id }))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // नई याद
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(DeepPurple, DeepPink, NeonPink)))
                .clickable {
                    edit = MemoryEdit("नई याद", "") { text ->
                        if (text.isNotEmpty()) {
                            val item = MemoryItem(System.currentTimeMillis(), text)
                            update(data.copy(items = data.items + item))
                        }
                    }
                }
                .padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.AddCircleOutline, null, tint = Color.White, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text("नई याद जोड़ें", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }

        Text(
            "सब मिटाएँ",
            color = DeleteRed,
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable {
                    confirm = MemoryConfirm("सारी यादें और आपकी जानकारी मिटाएँ?") {
                        update(MemoryData(enabled = data.enabled))
                    }
                }
                .padding(16.dp)
        )

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, DeepPink.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.6f))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Lock, null, tint = Plum)
            Spacer(Modifier.width(12.dp))
            Text("Password या बैंक की जानकारी यहाँ न लिखें", color = Plum, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
    }

    edit?.let { current ->
        var text by remember(current) { mutableStateOf(current.value) }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text(current.title, color = Plum) },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it.take(300) })
            },
            confirmButton = {
                TextButton(onClick = {
                    current.save(text.trim())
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

@Composable
private fun MemoryHeading(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, color = Plum, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AboutRow(label: String, value: String, onEdit: () -> Unit) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Plum, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value.ifBlank { "-" }, color = Plum, fontSize = 14.sp, modifier = Modifier.weight(1f))
        SmallButton(Icons.Rounded.Edit, "$label बदलें", DeepPink, onEdit)
    }
}

@Composable
private fun SmallButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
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
