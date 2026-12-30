package com.rupnath.nevia

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

fun hasMicPermission(context: Context): Boolean =
    has(context, Manifest.permission.RECORD_AUDIO)

private fun has(context: Context, p: String) =
    ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

private const val BASIC_TEXT =
    "Boss, I need a few permissions to help with calls, messages and more. Without them, some features will be limited. It's your choice."
private const val ADVANCED_TEXT = "Give me a little more access to help you better."

private class Basic(val name: String, val perms: List<String>)

private fun basicList(): List<Basic> {
    val sdk = Build.VERSION.SDK_INT
    return listOf(
        Basic("Microphone", listOf(Manifest.permission.RECORD_AUDIO)),
        Basic("Notifications",
            if (sdk >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()),
        Basic("Camera", listOf(Manifest.permission.CAMERA)),
        Basic("Phone Calls", listOf(Manifest.permission.CALL_PHONE)),
        Basic("Contacts", listOf(Manifest.permission.READ_CONTACTS)),
        Basic("SMS", listOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_SMS)),
        Basic("Location", listOf(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION)),
        Basic("Gallery & Files",
            if (sdk >= 33) listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            ) else listOf(Manifest.permission.READ_EXTERNAL_STORAGE)),
        Basic("Call Handling", listOf(Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.READ_PHONE_STATE)),
        Basic("Bluetooth",
            if (sdk >= 31) listOf(Manifest.permission.BLUETOOTH_CONNECT) else emptyList())
    )
}

private fun basicOk(context: Context, item: Basic): Boolean =
    if (item.name == "Location") item.perms.any { has(context, it) }
    else item.perms.all { has(context, it) }

private val advancedList = listOf(
    "Battery Optimization",
    "Display Over Other Apps",
    "Notification Access",
    "Accessibility Service",
    "Default Assistant",
    "Usage Access",
    "Alarms & Reminders"
)

private const val PHONE =
    "M6.62,10.79c1.44,2.83 3.76,5.14 6.59,6.59l2.2,-2.2c0.27,-0.27 0.67,-0.36 1.02,-0.24 1.12,0.37 2.33,0.57 3.57,0.57 0.55,0 1,0.45 1,1V20c0,0.55 -0.45,1 -1,1 -9.39,0 -17,-7.61 -17,-17 0,-0.55 0.45,-1 1,-1h3.5c0.55,0 1,0.45 1,1 0,1.25 0.2,2.45 0.57,3.57 0.11,0.35 0.03,0.74 -0.25,1.02l-2.2,2.2z"
private const val BELL =
    "M12,22c1.1,0 2,-0.9 2,-2h-4c0,1.1 0.89,2 2,2zM18,16v-5c0,-3.07 -1.64,-5.64 -4.5,-6.32V4c0,-0.83 -0.67,-1.5 -1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68C7.63,5.36 6,7.92 6,11v5l-2,2v1h16v-1l-2,-2z"

private fun iconFor(name: String): String = when (name) {
    "Microphone" -> "M12,14c1.66,0 3,-1.34 3,-3V5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17,11c0,2.76 -2.24,5 -5,5s-5,-2.24 -5,-5H5c0,3.53 2.61,6.43 6,6.92V21h2v-3.08c3.39,-0.49 6,-3.39 6,-6.92h-2z"
    "Notifications" -> BELL
    "Camera" -> "M9,2L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2H9zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5zM12,9a3,3 0,1 0,0 6a3,3 0,1 0,0 -6z"
    "Phone Calls" -> PHONE
    "Contacts" -> "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z"
    "SMS" -> "M20,2H4c-1.1,0 -1.99,0.9 -1.99,2L2,22l4,-4h14c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM9,11H7V9h2v2zM13,11h-2V9h2v2zM17,11h-2V9h2v2z"
    "Location" -> "M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13c0,-3.87 -3.13,-7 -7,-7zM12,11.5c-1.38,0 -2.5,-1.12 -2.5,-2.5s1.12,-2.5 2.5,-2.5 2.5,1.12 2.5,2.5 -1.12,2.5 -2.5,2.5z"
    "Gallery & Files" -> "M21,19V5c0,-1.1 -0.9,-2 -2,-2H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2zM8.5,13.5l2.5,3.01L14.5,12l4.5,6H5l3.5,-4.5z"
    "Call Handling" -> PHONE + "M19,12h2c0,-4.97 -4.03,-9 -9,-9v2c3.87,0 7,3.13 7,7zM15,12h2c0,-2.76 -2.24,-5 -5,-5v2c1.66,0 3,1.34 3,3z"
    "Bluetooth" -> "M17.71,7.71L12,2h-1v7.59L6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 11,14.41V22h1l5.71,-5.71 -4.3,-4.29 4.3,-4.29zM13,5.83l1.88,1.88L13,9.59V5.83zM14.88,16.29L13,18.17v-3.76l1.88,1.88z"
    "Battery Optimization" -> "M15.67,4H14V2h-4v2H8.33C7.6,4 7,4.6 7,5.33v15.33C7,21.4 7.6,22 8.33,22h7.33c0.74,0 1.34,-0.6 1.34,-1.33V5.33C17,4.6 16.4,4 15.67,4z"
    "Display Over Other Apps" -> "M11.99,18.54l-7.37,-5.73L3,14.07l9,7 9,-7 -1.63,-1.27 -7.38,5.74zM12,16l7.36,-5.73L21,9l-9,-7 -9,7 1.63,1.27L12,16z"
    "Notification Access" -> BELL + "M7.58,4.08L6.15,2.65C3.75,4.48 2.17,7.3 2.03,10.5h2c0.15,-2.65 1.51,-4.97 3.55,-6.42zM19.97,10.5h2c-0.15,-3.2 -1.73,-6.02 -4.12,-7.85l-1.42,1.43c2.02,1.45 3.39,3.77 3.54,6.42z"
    "Accessibility Service" -> "M12,2c1.1,0 2,0.9 2,2s-0.9,2 -2,2 -2,-0.9 -2,-2 0.9,-2 2,-2zM21,9h-6v13h-2v-6h-2v6H9V9H3V7h18v2z"
    "Usage Access" -> "M5,9.2h3V19H5zM10.6,5h2.8v14h-2.8zM16.2,13H19v6h-2.8z"
    "Alarms & Reminders" -> "M12,4c-4.97,0 -9,4.03 -9,9s4.03,9 9,9 9,-4.03 9,-9 -4.03,-9 -9,-9zM13,14h-2V8h2zM7.88,3.39L6.6,1.86 2,5.71l1.29,1.53zM22,5.72l-4.6,-3.86 -1.29,1.53 4.6,3.86z"
    else -> "M19,9l1.25,-2.75L23,5l-2.75,-1.25L19,1l-1.25,2.75L15,5l2.75,1.25zM11.5,9.5L9,4 6.5,9.5 1,12l5.5,2.5L9,20l2.5,-5.5L17,12zM19,15l-1.25,2.75L15,19l2.75,1.25L19,23l1.25,-2.75L23,19l-2.75,-1.25z"
}

private fun secureHas(context: Context, key: String): Boolean =
    Settings.Secure.getString(context.contentResolver, key)
        ?.contains(context.packageName + "/") == true

private fun advancedOk(context: Context, i: Int): Boolean = when (i) {
    0 -> context.getSystemService(PowerManager::class.java)
        .isIgnoringBatteryOptimizations(context.packageName)
    1 -> Settings.canDrawOverlays(context)
    2 -> secureHas(context, "enabled_notification_listeners")
    3 -> secureHas(context, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    4 -> Build.VERSION.SDK_INT >= 29 &&
        context.getSystemService(RoleManager::class.java)
            ?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
    5 -> NeviaUsage.hasAccess(context)
    else -> Build.VERSION.SDK_INT < 31 ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}

private fun appPage(context: Context) = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.parse("package:" + context.packageName)
)

private fun advancedIntent(context: Context, i: Int): Intent {
    val pkg = Uri.parse("package:" + context.packageName)
    return when (i) {
        0 -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg)
        1 -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg)
        2 -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        3 -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        4 -> Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
        5 -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        else -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
    }
}

private fun aboutFor(name: String): String = when (name) {
    "Microphone" -> "So you can talk to NEVIA. Required."
    "Notifications" -> "Keeps NEVIA running in the background."
    "Camera" -> "Take photos and see what you show."
    "Phone Calls" -> "Make calls for you."
    "Contacts" -> "Find people by name."
    "SMS" -> "Send and read text messages."
    "Location" -> "Weather and directions."
    "Gallery & Files" -> "Find your photos and files."
    "Call Handling" -> "Answer and manage calls."
    "Bluetooth" -> "Use your earphones and speakers."
    "Battery Optimization" -> "Stay awake when the screen is off."
    "Display Over Other Apps" -> "Show NEVIA on top of other apps."
    "Notification Access" -> "Read messages and caller alerts."
    "Accessibility Service" -> "Open apps and tap for you."
    "Usage Access" -> "Tell you which apps you use the most."
    "Alarms & Reminders" -> "Lock and unlock exactly on time."
    else -> "Call NEVIA with the power button."
}

@Composable
fun PermissionScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val basics = remember { basicList() }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var step by rememberSaveable { mutableIntStateOf(-1) }
    var waiting by rememberSaveable { mutableStateOf(false) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var help by remember { mutableStateOf(false) }
    // आगे बढ़ने से पहले हर बाकी permission एक बार खुले
    var asked by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableIntStateOf(0) }
    val blocked = remember { mutableStateListOf<String>() }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val item = basics.getOrNull(step)
        if (item != null && !basicOk(context, item)) {
            val activity = context as? Activity
            if (activity != null &&
                item.perms.none { activity.shouldShowRequestPermissionRationale(it) }
            ) blocked.add(item.name)
        }
        waiting = false
        step++
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        waiting = false
        if (step >= 0) step++
        refresh++
    }

    // एक-एक करके सारी permissions
    LaunchedEffect(step, page) {
        if (step < 0 || waiting) return@LaunchedEffect
        val size = if (page == 0) basics.size else advancedList.size
        if (step >= size) {
            step = -1
            return@LaunchedEffect
        }
        if (page == 0) {
            val item = basics[step]
            if (basicOk(context, item) || item.name in blocked) {
                step++
            } else {
                waiting = true
                permLauncher.launch(item.perms.toTypedArray())
            }
        } else {
            if (advancedOk(context, step)) {
                step++
            } else {
                waiting = true
                try {
                    settingsLauncher.launch(advancedIntent(context, step))
                } catch (e: Exception) {
                    try {
                        settingsLauncher.launch(appPage(context))
                    } catch (e2: Exception) {
                        waiting = false
                        step++
                    }
                }
            }
        }
    }

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    // आवाज़ की file न हो तो सिर्फ़ text दिखेगा
    val voiceName = if (page == 0) "onboard_basic" else "onboard_advanced"
    val res = context.resources.getIdentifier(voiceName, "raw", context.packageName)
    val voice = if (res != 0) rememberOnboardVoice(res, muted, 0) else null

    val states = remember(refresh, step, page) {
        if (page == 0) basics.map { basicOk(context, it) }
        else advancedList.indices.map { advancedOk(context, it) }
    }

    // आवाज़ चलते समय music धीमा
    KeyMusic(muted, if (voice != null && !voice.done) 0.18f else 0.55f)

    // हर page ऊपर से शुरू हो
    val scroll = key(page) { rememberScrollState() }
    val micOk = remember(refresh, step) { hasMicPermission(context) }
    val allOk = states.all { it }

    KeySpaceBackground(allOk, if (page == 0) Color(0xFF007F9E) else Color(0xFF9E2A7A)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                KeyMuteButton(muted, SpaceText) { muted = !muted }
            }

            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                KeyCaption(
                    if (page == 0) BASIC_TEXT else ADVANCED_TEXT,
                    voice?.progress ?: 1f,
                    if (page == 0) listOf("permissions", "calls, messages") else listOf("more access"),
                    size = if (page == 0) 22 else 26
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    if (page == 0) "Tap Allow all. Android will ask one by one. Only the microphone is required."
                    else "Tap a card marked Pending. Its Settings screen opens; switch it on and come back.",
                    color = SpaceSoft,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(14.dp))

                if (page == 0) {
                    basics.forEachIndexed { i, item ->
                        val ok = states.getOrElse(i) { false }
                        val off = item.name in blocked
                        PermCard(item.name, if (off) "Open Settings" else "Pending", ok) {
                            if (ok || step >= 0) return@PermCard
                            if (off) settingsLauncher.launch(appPage(context)) else step = 0
                        }
                    }
                } else {
                    advancedList.forEachIndexed { i, name ->
                        val ok = states.getOrElse(i) { false }
                        PermCard(name, "Pending", ok) {
                            if (!ok && step < 0) {
                                try {
                                    settingsLauncher.launch(advancedIntent(context, i))
                                } catch (e: Exception) {
                                    settingsLauncher.launch(appPage(context))
                                }
                            }
                        }
                    }
                    Text(
                        "Switch greyed out?  How to fix ▾",
                        color = SpacePink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { help = !help }.padding(8.dp)
                    )
                    val stuck = listOf(2, 3).any { opened and (1 shl it) != 0 && !states.getOrElse(it) { false } }
                    if (help || stuck) {
                        Text(
                            "यहाँ दबाएँ → App info खुलेगा → ऊपर ⋮ → Allow restricted settings",
                            color = SpaceText,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clickable {
                                    if (step < 0) settingsLauncher.launch(appPage(context))
                                }
                                .padding(8.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            if (page == 0) {
                KeyPill(
                    if (allOk) "✓   All allowed" else "✓   Allow all",
                    Brush.horizontalGradient(listOf(Color(0xFFC800F0), Color(0xFF5A10E0), Color(0xFF0090FF))),
                    onClick = {
                        if (!allOk && step < 0) {
                            asked = true
                            step = 0
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                // microphone मिलते ही आगे का button चालू
                KeyPill(
                    "→   Continue",
                    Brush.horizontalGradient(listOf(Color(0x66401090), Color(0x66102890))),
                    enabled = micOk,
                    onClick = {
                        if (step < 0) {
                            if (!allOk && !asked) {
                                asked = true
                                step = 0
                            } else {
                                page = 1
                            }
                        }
                    }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (micOk) "Microphone is on. You can continue."
                    else "Continue unlocks once the microphone is allowed.",
                    color = SpaceSoft,
                    fontSize = 11.sp
                )
            } else {
                KeyPill(
                    "✓   Done",
                    Brush.horizontalGradient(listOf(Color(0xFFC800F0), Color(0xFF5A10E0), Color(0xFF0090FF))),
                    onClick = {
                        step = -1
                        val next = advancedList.indices.firstOrNull {
                            opened and (1 shl it) == 0 && !advancedOk(context, it)
                        }
                        if (next == null) {
                            onDone()
                        } else {
                            opened = opened or (1 shl next)
                            try {
                                settingsLauncher.launch(advancedIntent(context, next))
                            } catch (e: Exception) {
                                settingsLauncher.launch(appPage(context))
                            }
                        }
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
            KeyDots(current = if (page == 0) 2 else 3)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PermIcon(name: String, color: Color) {
    val path = remember(name) {
        PathParser().parsePathString(iconFor(name)).toPath().apply {
            fillType = PathFillType.EvenOdd
        }
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(24.dp)) {
            scale(size.width / 24f, pivot = Offset.Zero) {
                drawPath(path, color)
            }
        }
    }
}

@Composable
private fun PermCard(name: String, status: String, ok: Boolean, onClick: () -> Unit) {
    val accent = if (ok) SpaceBlue else SpacePink
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(shape)
            .background(SpaceCard)
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PermIcon(name, accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = SpaceText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(aboutFor(name), color = SpaceSoft, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        if (ok) {
            Text("✓", color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        } else {
            Text(
                status,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .border(1.dp, accent, RoundedCornerShape(50))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}
