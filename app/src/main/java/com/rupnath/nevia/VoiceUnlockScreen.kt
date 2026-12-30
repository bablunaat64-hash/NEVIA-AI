package com.rupnath.nevia

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// हरा भरने के लिए; लिखावट के रंग theme के हिसाब से
private val GoodFill = Color(0xFF1B8A3E)
private val Good: Color
    get() = if (NeviaTheme.current.dark) Color(0xFF6EE7A0) else GoodFill
private val Bad: Color
    get() = if (NeviaTheme.current.dark) Color(0xFFFF8A80) else Color(0xFFC62828)

private enum class Page { Summary, Menu, Lock, Code }

@Composable
fun VoiceUnlockScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("nevia_unlock", Context.MODE_PRIVATE) }

    var on by remember { mutableStateOf(NeviaUnlock.isOn(context)) }
    var type by remember { mutableStateOf(NeviaUnlock.type(context)) }
    // टेस्ट पास हो चुका lock
    var saved by remember {
        mutableStateOf(NeviaUnlock.hasSecret(context) && prefs.getBoolean("tested", false))
    }
    var hasCode by remember {
        mutableStateOf(!NeviaKey.load(context, "secret_code").isNullOrBlank())
    }
    var page by remember { mutableStateOf(if (saved) Page.Summary else Page.Menu) }
    var secret by remember { mutableStateOf("") }
    // पहली बार डाला हुआ lock, दूसरी बार से मिलाने के लिए
    var firstEntry by remember { mutableStateOf<String?>(null) }
    var newCode by remember { mutableStateOf("") }
    var againCode by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(SoftText) }

    fun show(text: String, newColor: Color) {
        status = text
        color = newColor
    }

    fun clearInput() {
        secret = ""
        firstEntry = null
        newCode = ""
        againCode = ""
        visible = false
    }

    fun go(next: Page) {
        clearInput()
        status = ""
        page = next
    }

    fun back() {
        when {
            page == Page.Lock || page == Page.Code -> go(Page.Menu)
            page == Page.Menu && saved -> go(Page.Summary)
            else -> onBack()
        }
    }
    BackHandler { back() }

    // Secret Code खोलने से पहले फ़ोन का अपना lock
    val confirm = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) go(Page.Code)
    }

    fun openCode() {
        if (testing) return
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        @Suppress("DEPRECATION")
        val intent = keyguard.createConfirmDeviceCredentialIntent(
            "Secret Code", "अपने फ़ोन का लॉक डालें"
        )
        if (intent == null) show("पहले फ़ोन की Settings में स्क्रीन लॉक लगाएँ", Bad)
        else confirm.launch(intent)
    }

    fun openLock(wanted: String) {
        type = wanted
        go(Page.Lock)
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
            firstEntry = secret
            secret = ""
            show("अब वही लॉक दोबारा डालें", DeepPink)
            return
        }
        if (secret != first) {
            clearInput()
            show("लॉक मेल नहीं खाया, फिर से बनाएँ", Bad)
            return
        }
        NeviaUnlock.save(context, type, first)
        prefs.edit().putBoolean("tested", false).apply()
        clearInput()
        on = false
        saved = false
        testing = true
        show("अब फ़ोन लॉक होकर अपने-आप खुलेगा…", DeepPink)
        scope.launch {
            delay(2500)
            NeviaUnlock.test(context) { result ->
                testing = false
                on = NeviaUnlock.isOn(context)
                prefs.edit().putBoolean("tested", result.ok).apply()
                saved = result.ok
                if (result.ok) {
                    go(Page.Summary)
                    show("टेस्ट सफल ✅", Good)
                } else {
                    show(result.message, Bad)
                }
            }
        }
    }

    fun saveCode() {
        val code = NeviaCode.normal(newCode)
        when {
            code.length < 4 -> show("कम से कम 4 अक्षर या अंक रखें", Bad)
            code != NeviaCode.normal(againCode) -> show("दोनों कोड मेल नहीं खाए", Bad)
            else -> {
                NeviaKey.save(context, newCode.trim(), "secret_code")
                hasCode = true
                go(if (saved) Page.Summary else Page.Menu)
                show(
                    if (saved) "सीक्रेट कोड सेव हो गया ✅"
                    else "कोड सेव हो गया ✅ अब PIN, Password या Pattern सेव करें", Good
                )
            }
        }
    }

    // लॉक और सीक्रेट कोड दोनों हटाते हैं
    fun deleteAll() {
        NeviaKey.save(context, "", "unlock_secret")
        NeviaKey.save(context, "", "secret_code")
        NeviaUnlock.setOn(context, false)
        prefs.edit().putBoolean("tested", false).apply()
        on = false
        saved = false
        hasCode = false
        askDelete = false
        go(Page.Menu)
        show("लॉक और सीक्रेट कोड हटा दिए गए", DeepPink)
    }

    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            containerColor = NeviaTheme.current.cardTop,
            title = { Text("लॉक और कोड हटाएँ?", color = Plum, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "लॉक और सीक्रेट कोड दोनों हट जाएँगे और Voice Unlock बंद हो जाएगा।",
                    color = SoftText
                )
            },
            confirmButton = {
                TextButton(onClick = { deleteAll() }) {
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
                Modifier.glass(24).clickable { back() }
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
                Text("NEVIA", color = DeepPink, fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold)
                Text("Your Intelligent Phone Companion", color = Plum, fontSize = 11.sp,
                    textAlign = TextAlign.Center)
            }
        }

        Column {
            Text(
                if (page == Page.Code) "Voice Unlock – Secret Code" else "Voice Unlock",
                color = Plum,
                fontSize = if (page == Page.Code) 22.sp else 28.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Box(
                Modifier.width(170.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(NeonPink, Color.Transparent)))
            )
        }

        if (page == Page.Menu) UnlockBanner(Icons.Rounded.Mic)

        if (page != Page.Code) {
            Row(
                Modifier.fillMaxWidth().glass(22).padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Mic, null, tint = DeepPink, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("आवाज़ से अनलॉक", color = Plum, fontSize = 17.sp,
                        fontWeight = FontWeight.Bold)
                    if (page == Page.Menu) {
                        Text("आवाज़ से फ़ोन अनलॉक करने की सुविधा", color = SoftText,
                            fontSize = 12.sp)
                    }
                }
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
        }

        when (page) {
            Page.Summary -> {
                SavedRow(typeIcon(type), "${typeName(type)} Lock", "लॉक सफलतापूर्वक सेव है", true)
                SavedRow(
                    Icons.Rounded.VpnKey,
                    "Secret Code",
                    if (hasCode) "सीक्रेट कोड सेव है" else "सेव नहीं है, यहाँ दबाएँ",
                    hasCode
                ) { openCode() }

                Row(
                    Modifier.fillMaxWidth().glass(22).padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Shield, null, tint = DeepPink,
                        modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Encryption Status", color = Plum, fontSize = 16.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Row(
                        Modifier.clip(RoundedCornerShape(20.dp)).background(GoodFill)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = Color.White,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("सुरक्षित", color = Color.White, fontSize = 14.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    Modifier.fillMaxWidth().glass(22).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShieldIcon(Icons.Rounded.Lock, 80.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("आपका लॉक सुरक्षित है!", color = Plum, fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold)
                        Text(
                            if (hasCode) "अब आप इसे आवाज़ से अनलॉक कर सकते हैं।"
                            else "आवाज़ से खोलने के लिए Secret Code भी सेव करें।",
                            color = SoftText, fontSize = 13.sp
                        )
                    }
                }

                StatusLine(status, color)

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(32.dp))
                            .background(Brush.horizontalGradient(listOf(DeepPink, DeepPurple)))
                            .clickable { go(Page.Menu) }
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shield, null, tint = Color.White,
                            modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("लॉक / कोड बदलें", color = Color.White, fontSize = 14.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Row(
                        Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(32.dp))
                            .background(NeviaTheme.current.cardTop)
                            .border(2.dp, CardBorder, RoundedCornerShape(32.dp))
                            .clickable { askDelete = true }
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Delete, null, tint = Bad, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("डिलीट", color = Bad, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Page.Menu -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OptionBox(Icons.Rounded.Dialpad, "PIN", "अपने PIN से अनलॉक करें") {
                        openLock(NeviaUnlock.PIN)
                    }
                    OptionBox(Icons.Rounded.Lock, "Password", "अपने Password से अनलॉक करें") {
                        openLock(NeviaUnlock.PASSWORD)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OptionBox(Icons.Rounded.Apps, "Pattern", "अपने Pattern से अनलॉक करें") {
                        openLock(NeviaUnlock.PATTERN)
                    }
                    OptionBox(Icons.Rounded.VpnKey, "Secret Code", "अनलॉक के लिए सीक्रेट कोड सेट करें") {
                        openCode()
                    }
                }
                StatusLine(status, color)
                MainButton("Save करें") {
                    if (saved) go(Page.Summary)
                    else show("पहले PIN, Password या Pattern सेव करें", Bad)
                }
            }

            Page.Lock -> {
                Row(
                    Modifier.fillMaxWidth().glass(22).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TypeChip("PIN", Icons.Rounded.Dialpad, type == NeviaUnlock.PIN) {
                        pick(NeviaUnlock.PIN)
                    }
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

                StatusLine(status, color)
                MainButton(
                    when {
                        testing -> "टेस्ट चल रहा है…"
                        firstEntry == null -> "Save करें"
                        else -> "दोबारा Save करें"
                    }
                ) { save() }
            }

            Page.Code -> {
                Row(
                    Modifier.fillMaxWidth().glass(22).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShieldIcon(Icons.Rounded.VpnKey, 64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Secret Code Security", color = Plum, fontSize = 18.sp,
                            fontWeight = FontWeight.Bold)
                        Text("अनलॉक कमांड की अनुमति के लिए एक अलग सीक्रेट कोड सेट करें।",
                            color = SoftText, fontSize = 12.sp)
                    }
                }
                UnlockBanner(Icons.Rounded.VpnKey)
                CodeCard(
                    Icons.Rounded.Lock, "नया सीक्रेट कोड डालें", "उदाहरण: नीला 786, मेरी नेविया आदि",
                    "अपना सीक्रेट कोड यहाँ लिखें", newCode
                ) { newCode = it }
                CodeCard(
                    Icons.Rounded.Sync, "सीक्रेट कोड दोबारा डालें", "कृपया ऊपर जैसा ही कोड दोबारा लिखें",
                    "सीक्रेट कोड दोबारा लिखें", againCode
                ) { againCode = it }
                StatusLine(status, color)
                MainButton("सीक्रेट कोड सेव करें", Icons.Rounded.Save) { saveCode() }
                Row(
                    Modifier.fillMaxWidth().glass(20).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Info, null, tint = DeepPink)
                    Spacer(Modifier.width(12.dp))
                    Text("सही सीक्रेट कोड के बिना NEVIA आवाज़ से फ़ोन अनलॉक नहीं करेगी।",
                        color = Plum, fontSize = 12.sp)
                }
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
private fun StatusLine(text: String, color: Color) {
    if (text.isNotEmpty()) {
        Text(text, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ShieldIcon(icon: ImageVector, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Shield, null, tint = DeepPurple, modifier = Modifier.size(size))
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.36f))
    }
}

@Composable
private fun SavedRow(
    icon: ImageVector, title: String, line: String, done: Boolean, onClick: (() -> Unit)? = null
) {
    val tap = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(
        Modifier.fillMaxWidth().glass(22).then(tap).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(62.dp).clip(RoundedCornerShape(18.dp)).background(SoftPink),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = DeepPink, modifier = Modifier.size(30.dp))
            if (done) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp)
                        .clip(CircleShape).background(GoodFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White,
                        modifier = Modifier.size(14.dp))
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Plum, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(line, color = if (done) Good else Bad, fontSize = 14.sp,
                fontWeight = FontWeight.Bold)
        }
        ShieldIcon(Icons.Rounded.Lock, 52.dp)
    }
}

@Composable
private fun RowScope.OptionBox(icon: ImageVector, title: String, line: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).height(150.dp).glass(24).clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(58.dp).clip(CircleShape).background(SoftPink),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = DeepPink, modifier = Modifier.size(32.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(title, color = Plum, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        Text(line, color = Plum, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CodeCard(
    icon: ImageVector, title: String, line: String, hint: String,
    value: String, onChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth().glass(22).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = DeepPink, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, color = Plum, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(line, color = SoftText, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = Plum, fontSize = 17.sp),
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(SoftPink)
                .border(1.5.dp, CardBorder, RoundedCornerShape(24.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            decorationBox = { field ->
                if (value.isEmpty()) Text(hint, color = SoftText, fontSize = 15.sp)
                field()
            }
        )
    }
}

@Composable
private fun MainButton(text: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(DeepPink, DeepPurple)))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Color.White)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

// गहरा डिब्बा: दोनों तरफ़ तरंगें, नीचे घेरे और बीच में चमकता निशान
@Composable
private fun UnlockBanner(icon: ImageVector) {
    val shape = RoundedCornerShape(28.dp)
    val first = NeonPink
    val second = CyanAccent
    val dark = lerp(DeepPurple, Color.Black, 0.7f)
    Box(
        Modifier.fillMaxWidth().height(160.dp).clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        lerp(DeepPurple, Color.Black, 0.5f),
                        dark,
                        lerp(DeepPink, Color.Black, 0.6f)
                    )
                )
            )
            .border(2.dp, DeepPink, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val tall = listOf(0.05f, 0.11f, 0.19f, 0.14f, 0.27f, 0.20f, 0.29f, 0.15f, 0.08f)
            tall.forEachIndexed { i, t ->
                val left = w * (0.10f + i * 0.026f)
                val right = w * (0.69f + i * 0.026f)
                val y = h * 0.47f
                drawLine(first, Offset(left, y - h * t), Offset(left, y + h * t),
                    4.dp.toPx(), StrokeCap.Round)
                drawLine(second, Offset(right, y - h * t), Offset(right, y + h * t),
                    4.dp.toPx(), StrokeCap.Round)
            }
            listOf(0.86f, 0.62f, 0.38f).forEach { part ->
                val ring = Size(w * part, h * 0.2f * part)
                drawOval(
                    Brush.horizontalGradient(listOf(first, second)),
                    Offset((w - ring.width) / 2f, h * 0.86f - ring.height / 2f),
                    ring,
                    style = Stroke(2.dp.toPx())
                )
            }
        }
        Box(
            Modifier.padding(bottom = 10.dp).size(96.dp).clip(CircleShape)
                .background(dark)
                .border(5.dp, Brush.linearGradient(listOf(first, second)), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(46.dp))
        }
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
    val idle = SoftText.copy(alpha = 0.45f)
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
            drawCircle(if (used) DeepPink else idle, 13.dp.toPx(), center(i))
        }
    }
}
