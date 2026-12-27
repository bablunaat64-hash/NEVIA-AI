package com.rupnath.nevia

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Good = Color(0xFF1B8A3E)
private val Bad = Color(0xFFC62828)

@Composable
fun VoiceUnlockScreen(onBack: () -> Unit) {
 val context = LocalContext.current
 val scope = rememberCoroutineScope()
 val prefs = remember { context.getSharedPreferences("nevia_unlock", Context.MODE_PRIVATE) }

 var on by remember { mutableStateOf(NeviaUnlock.isOn(context)) }
 var type by remember { mutableStateOf(NeviaUnlock.type(context)) }
 // टेस्ट पास हो चुका है तो सेव वाली screen दिखेगी
 var saved by remember {
 mutableStateOf(NeviaUnlock.hasSecret(context) && prefs.getBoolean("tested", false))
 }
 var secret by remember { mutableStateOf("") }
 // पहली बार डाला हुआ lock, दूसरी बार से मिलाने के लिए
 var firstEntry by remember { mutableStateOf<String?>(null) }
 var visible by remember { mutableStateOf(false) }
 var testing by remember { mutableStateOf(false) }
 var askDelete by remember { mutableStateOf(false) }
 var status by remember { mutableStateOf("") }
 var color by remember { mutableStateOf(SoftText) }

 BackHandler(onBack = onBack)

 fun show(text: String, newColor: Color) {
 status = text
 color = newColor
 }

 fun clearInput() {
 secret = ""
 firstEntry = null
 visible = false
 }

 fun pick(wanted: String) {
 if (testing) return
 type = wanted
 clearInput()
 status = ""
 }

 fun save() {
 if (testing) return
 if (secret.length < 4) {
 show(
 if (type == NeviaUnlock.PATTERN) "कम से कम 4 dots जोड़ें"
 else "कम से कम 4 अक्षर या अंक डालें", Bad
 )
 return
 }
 if (NeviaAccessibilityService.active == null) {
 show("पहले एडवांस परमिशन में Accessibility चालू करें", Bad)
 return
 }
 val first = firstEntry
 if (first == null) {
 // पहली बार डाला, अब दोबारा डालना है
 firstEntry = secret
 secret = ""
 show("अब वही लॉक दोबारा डालें", DeepPink)
 return
 }
 if (secret != first) {
 // दोनों अलग हैं, फिर से पहली बार से
 clearInput()
 show("लॉक मेल नहीं खाया, फिर से बनाएँ", Bad)
 return
 }
 NeviaUnlock.save(context, type, first)
 prefs.edit().putBoolean("tested", false).apply()
 clearInput()
 on = false
 testing = true
 show("अब फ़ोन लॉक होकर अपने-आप खुलेगा…", DeepPink)
 scope.launch {
 delay(2500)
 NeviaUnlock.test(context) { result ->
 testing = false
 on = NeviaUnlock.isOn(context)
 prefs.edit().putBoolean("tested", result.ok).apply()
 saved = result.ok
 if (result.ok) show("टेस्ट सफल ✅", Good) else show(result.message, Bad)
 }
 }
 }

 fun deleteLock() {
 // NeviaUnlock में यही नाम है; खाली value डालने से lock हट जाता है
 NeviaKey.save(context, "", "unlock_secret")
 NeviaUnlock.setOn(context, false)
 prefs.edit().putBoolean("tested", false).apply()
 on = false
 saved = false
 askDelete = false
 clearInput()
 show("लॉक हटा दिया गया", DeepPink)
 }

 if (askDelete) {
 AlertDialog(
 onDismissRequest = { askDelete = false },
 title = { Text("लॉक हटाएँ?", color = Plum, fontWeight = FontWeight.Bold) },
 text = {
 Text(
 "क्या आप सच में लॉक हटाना चाहते हैं? इसके बाद Voice Unlock बंद हो जाएगा।",
 color = SoftText
 )
 },
 confirmButton = {
 TextButton(onClick = { deleteLock() }) {
 Text("हाँ, हटाएँ", color = Bad, fontWeight = FontWeight.Bold)
 }
 },
 dismissButton = {
 TextButton(onClick = { askDelete = false }) {
 Text("रद्द करें", color = Plum)
 }
 }
 )
 }

 Column(
 Modifier.fillMaxSize().neviaBackground().systemBarsPadding().imePadding()
 .verticalScroll(rememberScrollState())
 .padding(horizontal = 16.dp, vertical = 10.dp),
 verticalArrangement = Arrangement.spacedBy(12.dp)
 ) {
 Box(Modifier.fillMaxWidth()) {
 Row(
 Modifier.glass(24).clickable(onClick = onBack)
 .padding(horizontal = 14.dp, vertical = 12.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = DeepPink,
 modifier = Modifier.size(20.dp))
 Spacer(Modifier.width(4.dp))
 Text("वापस", color = Plum, fontSize = 13.sp, fontWeight = FontWeight.Bold)
 }
 Column(
 Modifier.align(Alignment.Center).padding(start = 80.dp),
 horizontalAlignment = Alignment.CenterHorizontally
 ) {
 Text("NEVIA", color = DeepPink, fontSize = 30.sp, fontWeight =
FontWeight.ExtraBold)
 Text("Your Intelligent Phone Companion", color = Plum, fontSize = 11.sp,
 textAlign = TextAlign.Center)
 }
 }

 Column {
 Text("Voice Unlock", color = Plum, fontSize = 28.sp, fontWeight =
FontWeight.ExtraBold)
 Box(
 Modifier.width(170.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
 .background(Brush.horizontalGradient(listOf(NeonPink, Color.Transparent)))
 )
 }

 Row(
 Modifier.fillMaxWidth().glass(22).padding(horizontal = 18.dp, vertical = 8.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 Icon(Icons.Rounded.Mic, null, tint = DeepPink, modifier = Modifier.size(30.dp))
 Spacer(Modifier.width(14.dp))
 Text("आवाज़ से अनलॉक", color = Plum, fontSize = 17.sp, fontWeight = FontWeight.Bold,
 modifier = Modifier.weight(1f))
 Switch(
 checked = on,
 enabled = !testing,
 onCheckedChange = { wanted ->
 if (wanted && !saved) {
 show("पहले लॉक सेव करके टेस्ट पास करें", Bad)
 } else {
 NeviaUnlock.setOn(context, wanted)
 on = wanted
 }
 },
 colors = SwitchDefaults.colors(
 checkedTrackColor = DeepPink, checkedThumbColor = Color.White
 )
 )
 }

 if (saved) {
 // सेव हो चुका lock: यही screen हर बार दिखेगी
 Row(
 Modifier.fillMaxWidth().glass(22).padding(16.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 Box(
 Modifier.size(68.dp).clip(RoundedCornerShape(18.dp))
 .background(Color(0xFFF3E8FF)),
 contentAlignment = Alignment.Center
 ) {
 Icon(typeIcon(type), null, tint = DeepPurple, modifier = Modifier.size(32.dp))
 Box(
 Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp)
 .clip(RoundedCornerShape(10.dp)).background(Good),
 contentAlignment = Alignment.Center
 ) {
 Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
 }
 }
 Spacer(Modifier.width(14.dp))
 Column(Modifier.weight(1f)) {
 Text("${typeName(type)} Lock", color = Plum, fontSize = 18.sp,
 fontWeight = FontWeight.Bold)
 Text("लॉक सफलतापूर्वक सेव है", color = Good, fontSize = 14.sp,
 fontWeight = FontWeight.Bold)
 Text("एनक्रिप्टेड सेव है आपके फ़ोन के अंदर", color = SoftText, fontSize = 12.sp)
 }
 Spacer(Modifier.width(10.dp))
 ShieldLock(60.dp)
 }

 Row(
 Modifier.fillMaxWidth().glass(22).padding(horizontal = 18.dp, vertical = 14.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 Icon(Icons.Rounded.Shield, null, tint = DeepPurple, modifier = Modifier.size(26.dp))
 Spacer(Modifier.width(12.dp))
 Text("Encryption Status", color = Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold,
 modifier = Modifier.weight(1f))
 Row(
 Modifier.clip(RoundedCornerShape(20.dp)).background(Good)
 .padding(horizontal = 14.dp, vertical = 6.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
 Spacer(Modifier.width(4.dp))
 Text("सुरक्षित", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
 }
 }

 Row(
 Modifier.fillMaxWidth().glass(22).padding(16.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 ShieldLock(80.dp)
 Spacer(Modifier.width(12.dp))
 Column(Modifier.weight(1f)) {
 Text("आपका लॉक सुरक्षित है!", color = Plum, fontSize = 18.sp,
 fontWeight = FontWeight.ExtraBold)
 Text("अब आप इसे आवाज़ से अनलॉक कर सकते हैं।", color = SoftText, fontSize = 13.sp)
 }
 }

 if (status.isNotEmpty()) {
 Text(status, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold,
 textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
 }

 Row(
 Modifier.fillMaxWidth(),
 horizontalArrangement = Arrangement.spacedBy(12.dp)
 ) {
 Row(
 Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(32.dp))
 .background(Brush.horizontalGradient(listOf(DeepPink, DeepPurple)))
 .clickable(enabled = !testing) {
 clearInput()
 status = ""
 saved = false
 }
 .padding(horizontal = 8.dp),
 horizontalArrangement = Arrangement.Center,
 verticalAlignment = Alignment.CenterVertically
 ) {
 Icon(Icons.Rounded.Shield, null, tint = Color.White, modifier = Modifier.size(22.dp))
 Spacer(Modifier.width(6.dp))
 Text("सुरक्षा पिन सेट करें", color = Color.White, fontSize = 14.sp,
 fontWeight = FontWeight.Bold, maxLines = 1)
 }
 Row(
 Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(32.dp))
 .background(Color.White)
 .border(2.dp, CardBorder, RoundedCornerShape(32.dp))
 .clickable(enabled = !testing) { askDelete = true }
 .padding(horizontal = 8.dp),
 horizontalArrangement = Arrangement.Center,
 verticalAlignment = Alignment.CenterVertically
 ) {
 Icon(Icons.Rounded.Delete, null, tint = Bad, modifier = Modifier.size(24.dp))
 Spacer(Modifier.width(6.dp))
 Text("डिलीट", color = Bad, fontSize = 16.sp, fontWeight = FontWeight.Bold)
 }
 }
 } else {
 // लॉक बनाने की screen
 Row(
 Modifier.fillMaxWidth().glass(22).padding(horizontal = 14.dp, vertical = 10.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 TypeChip("PIN", Icons.Rounded.Dialpad, type == NeviaUnlock.PIN) { pick(NeviaUnlock.PIN) }
 Spacer(Modifier.width(8.dp))
 TypeChip("Password", Icons.Rounded.Lock, type == NeviaUnlock.PASSWORD) {
 pick(NeviaUnlock.PASSWORD)
 }
 Spacer(Modifier.width(8.dp))
 TypeChip("Pattern", Icons.Rounded.Apps, type == NeviaUnlock.PATTERN) {
 pick(NeviaUnlock.PATTERN)
 }
 }

 val label = if (firstEntry == null) "नया ${typeName(type)} डालें" else "दोबारा डालें"

 when (type) {
 NeviaUnlock.PIN -> {
 Row(
 Modifier.fillMaxWidth().glass(22).padding(16.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 Icon(Icons.Rounded.Dialpad, null, tint = DeepPink)
 Spacer(Modifier.width(14.dp))
 Column(Modifier.weight(1f)) {
 Text(label, color = SoftText, fontSize = 13.sp)
 Text("●".repeat(secret.length), color = Plum, fontSize = 18.sp)
 }
 Icon(Icons.Rounded.Close, "मिटाएँ", tint = DeepPink,
 modifier = Modifier.clickable { secret = "" })
 }
 listOf("123", "456", "789", "<0>").forEach { row ->
 Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
 row.forEach { key ->
 PinKey(key, key == '>') {
 when (key) {
 '<' -> secret = secret.dropLast(1)
 '>' -> save()
 else -> if (secret.length < 16) secret += key
 }
 }
 }
 }
 }
 }
 NeviaUnlock.PASSWORD -> {
 Row(
 Modifier.fillMaxWidth().glass(22).padding(16.dp),
 verticalAlignment = Alignment.CenterVertically
 ) {
 Icon(Icons.Rounded.Lock, null, tint = DeepPink)
 Spacer(Modifier.width(14.dp))
 Column(Modifier.weight(1f)) {
 Text(label, color = SoftText, fontSize = 13.sp)
 BasicTextField(
 value = secret,
 onValueChange = { secret = it },
 singleLine = true,
 textStyle = TextStyle(color = Plum, fontSize = 18.sp),
 keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
 visualTransformation = if (visible) VisualTransformation.None
 else PasswordVisualTransformation(),
 modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
 )
 }
 Icon(
 if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
 "दिखाएँ या छिपाएँ", tint = DeepPink,
 modifier = Modifier.clickable { visible = !visible }
 )
 }
 }
 else -> {
 Column(
 Modifier.fillMaxWidth().glass(22).padding(16.dp),
 horizontalAlignment = Alignment.CenterHorizontally
 ) {
 Text(label, color = SoftText, fontSize = 13.sp)
 PatternPad(secret) { secret = it }
 }
 }
 }

 if (status.isNotEmpty()) {
 Text(status, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold,
 textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
 }

 Box(
 Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
 .background(Brush.verticalGradient(listOf(DeepPink, DeepPurple)))
 .clickable(enabled = !testing) { save() }
 .padding(vertical = 16.dp),
 contentAlignment = Alignment.Center
 ) {
 Text(
 when {
 testing -> "टेस्ट चल रहा है…"
 firstEntry == null -> "Save करें"
 else -> "दोबारा Save करें"
 },
 color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold
 )
 }
 }

 Row(Modifier.align(Alignment.CenterHorizontally)) {
 Icon(Icons.Rounded.Shield, null, tint = DeepPink, modifier = Modifier.size(18.dp))
 Spacer(Modifier.width(6.dp))
 Text("यह जानकारी सिर्फ़ आपके फ़ोन में encrypted रहेगी", color = Plum, fontSize = 12.sp)
 }
 }
}

private fun typeName(type: String): String = when (type) {
 NeviaUnlock.PASSWORD -> "Password"
 NeviaUnlock.PATTERN -> "Pattern"
 else -> "PIN"
}

private fun typeIcon(type: String): ImageVector = when (type) {
 NeviaUnlock.PASSWORD -> Icons.Rounded.Lock
 NeviaUnlock.PATTERN -> Icons.Rounded.Apps
 else -> Icons.Rounded.Dialpad
}

@Composable
private fun ShieldLock(size: androidx.compose.ui.unit.Dp) {
 Box(Modifier.size(size), contentAlignment = Alignment.Center) {
 Icon(Icons.Rounded.Shield, null, tint = DeepPurple, modifier = Modifier.size(size))
 Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(size * 0.36f))
 }
}

@Composable
private fun RowScope.TypeChip(
 label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit
) {
 val look = if (selected) {
 Modifier.clip(RoundedCornerShape(24.dp))
 .background(Brush.verticalGradient(listOf(DeepPink, DeepPurple)))
 } else {
 Modifier.glass(24)
 }
 Row(
 Modifier.weight(1f).then(look).clickable(onClick = onClick).padding(vertical = 14.dp),
 horizontalArrangement = Arrangement.Center,
 verticalAlignment = Alignment.CenterVertically
 ) {
 val tint = if (selected) Color.White else DeepPink
 Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
 Spacer(Modifier.width(6.dp))
 Text(label, color = if (selected) Color.White else Plum, fontSize = 13.sp,
 fontWeight = FontWeight.Bold, maxLines = 1)
 }
}

@Composable
private fun RowScope.PinKey(key: Char, filled: Boolean, onClick: () -> Unit) {
 val look = if (filled) {
 Modifier.clip(RoundedCornerShape(24.dp)).background(DeepPink)
 } else {
 Modifier.glass(24)
 }
 Box(
 Modifier.weight(1f).height(48.dp).then(look).clickable(onClick = onClick),
 contentAlignment = Alignment.Center
 ) {
 when (key) {
 '<' -> Icon(Icons.AutoMirrored.Rounded.Backspace, "मिटाएँ", tint = DeepPink)
 '>' -> Icon(Icons.Rounded.Check, "Save", tint = Color.White)
 else -> Text(key.toString(), color = Plum, fontSize = 22.sp,
 fontWeight = FontWeight.Bold)
 }
 }
}

// 9 dots, बाएँ से दाएँ 1 से 9
@Composable
private fun PatternPad(value: String, onChange: (String) -> Unit) {
 val change by rememberUpdatedState(onChange)
 Canvas(
 Modifier.fillMaxWidth(0.8f).aspectRatio(1f).pointerInput(Unit) {
 awaitEachGesture {
 var drawn = ""
 fun touch(point: Offset) {
 for (i in 0..8) {
 val x = size.width * (i % 3 * 2 + 1) / 6f
 val y = size.height * (i / 3 * 2 + 1) / 6f
 if ((point - Offset(x, y)).getDistance() > size.width / 9f) continue
 val dot = '1' + i
 if (dot in drawn) return
 // बीच वाला dot अपने आप जुड़ता है, जैसे lock screen पर
 if (drawn.isNotEmpty()) {
 val last = drawn.last() - '1'
 if ((last / 3 + i / 3) % 2 == 0 && (last % 3 + i % 3) % 2 == 0) {
 val middle = '1' + (last + i) / 2
 if (middle !in drawn) drawn += middle
 }
 }
 drawn += dot
 change(drawn)
 }
 }
 val down = awaitFirstDown()
 down.consume()
 change("")
 touch(down.position)
 while (true) {
 val event = awaitPointerEvent()
 val finger = event.changes.firstOrNull { it.id == down.id } ?: break
 if (!finger.pressed) break
 finger.consume()
 touch(finger.position)
 }
 }
 }
 ) {
 fun center(i: Int) = Offset(
 size.width * (i % 3 * 2 + 1) / 6f, size.height * (i / 3 * 2 + 1) / 6f
 )
 value.zipWithNext().forEach { (a, b) ->
 drawLine(DeepPink, center(a - '1'), center(b - '1'), 4.dp.toPx(), StrokeCap.Round)
 }
 for (i in 0..8) {
 val used = ('1' + i) in value
 drawCircle(if (used) DeepPink else Color(0xFFC9BCF7), 13.dp.toPx(), center(i))
 }
 }
}
