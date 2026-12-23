package com.rupnath.nevia

import android.Manifest
import android.app.Activity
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    "Default Assistant"
)

private fun secureHas(context: Context, key: String): Boolean =
    Settings.Secure.getString(context.contentResolver, key)
        ?.contains(context.packageName + "/") == true

private fun advancedOk(context: Context, i: Int): Boolean = when (i) {
    0 -> context.getSystemService(PowerManager::class.java)
        .isIgnoringBatteryOptimizations(context.packageName)
    1 -> Settings.canDrawOverlays(context)
    2 -> secureHas(context, "enabled_notification_listeners")
    3 -> secureHas(context, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    else -> Build.VERSION.SDK_INT >= 29 &&
        context.getSystemService(RoleManager::class.java)
            ?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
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
        else -> Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
    }
}

@Composable
fun PermissionScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val basics = remember { basicList() }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var step by rememberSaveable { mutableIntStateOf(-1) }
    var waiting by rememberSaveable { mutableStateOf(false) }
    var goNext by rememberSaveable { mutableStateOf(false) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var replay by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var help by remember { mutableStateOf(false) }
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
            if (goNext) {
                goNext = false
                if (page == 0) page = 1 else onDone()
            }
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
    val voiceName = if (page == 0) "onboard_permissions" else "onboard_advanced"
    val res = context.resources.getIdentifier(voiceName, "raw", context.packageName)
    val voice = if (res != 0) rememberOnboardVoice(res, muted, replay) else null

    val states = remember(refresh, step, page) {
        if (page == 0) basics.map { basicOk(context, it) }
        else advancedList.indices.map { advancedOk(context, it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth()) {
            PermMute(muted) { muted = !muted }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OnboardOrb(
                modifier = Modifier.fillMaxWidth().height(150.dp),
                power = 1f,
                nameSize = 14
            )
            Spacer(Modifier.height(8.dp))
            OnboardCaption(
                if (page == 0) BASIC_TEXT else ADVANCED_TEXT,
                voice?.progress ?: 1f
            )
            Spacer(Modifier.height(12.dp))

            if (page == 0) {
                basics.indices.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { i ->
                            val item = basics[i]
                            val ok = states.getOrElse(i) { false }
                            val status = when {
                                ok -> "On"
                                item.name in blocked -> "Settings में चालू करें"
                                else -> "Allow"
                            }
                            PermCard(item.name, status, ok, Modifier.weight(1f)) {
                                if (ok || step >= 0) return@PermCard
                                if (item.name in blocked) {
                                    settingsLauncher.launch(appPage(context))
                                } else {
                                    goNext = false
                                    step = 0
                                }
                            }
                        }
                    }
                }
            } else {
                advancedList.forEachIndexed { i, name ->
                    val ok = states.getOrElse(i) { false }
                    PermCard(name, if (ok) "On" else "Allow", ok, Modifier.fillMaxWidth()) {
                        if (!ok && step < 0) {
                            goNext = false
                            step = 0
                        }
                    }
                }
                Text(
                    "Restricted settings help",
                    color = OnboardBlue,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable { help = !help }
                        .padding(8.dp)
                )
                if (help) {
                    Text(
                        "यहाँ दबाएँ → App info खुलेगा → ऊपर ⋮ → Allow restricted settings",
                        color = Color.White,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clickable {
                                if (step < 0) settingsLauncher.launch(appPage(context))
                            }
                            .padding(8.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(48.dp).clickable { replay++ },
                contentAlignment = Alignment.Center
            ) {
                Text("↺", color = Color.White, fontSize = 32.sp)
            }
            Spacer(Modifier.weight(1f))
            if (page == 1) {
                Text(
                    "Skip",
                    color = OnboardLavender,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clickable {
                            step = -1
                            onDone()
                        }
                        .padding(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.horizontalGradient(listOf(OnboardPurple, OnboardBlue)))
                    .clickable {
                        if (step < 0) {
                            goNext = true
                            step = 0
                        }
                    }
                    .padding(horizontal = 36.dp, vertical = 13.dp)
            ) {
                Text("Next", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PermMute(muted: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(26.dp)) {
            val w = size.width
            val h = size.height
            val speaker = Path().apply {
                moveTo(w * 0.05f, h * 0.35f)
                lineTo(w * 0.25f, h * 0.35f)
                lineTo(w * 0.52f, h * 0.12f)
                lineTo(w * 0.52f, h * 0.88f)
                lineTo(w * 0.25f, h * 0.65f)
                lineTo(w * 0.05f, h * 0.65f)
                close()
            }
            drawPath(speaker, Color.White)
            val line = 2.5.dp.toPx()
            if (muted) {
                drawLine(Color.White, Offset(w * 0.65f, h * 0.35f), Offset(w * 0.95f, h * 0.65f), line, StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.95f, h * 0.35f), Offset(w * 0.65f, h * 0.65f), line, StrokeCap.Round)
            } else {
                drawArc(
                    Color.White, -45f, 90f, false,
                    topLeft = Offset(w * 0.3f, h * 0.2f),
                    size = Size(w * 0.6f, h * 0.6f),
                    style = Stroke(line, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
private fun PermCard(
    name: String,
    status: String,
    ok: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .padding(4.dp)
            .clip(shape)
            .background(Color(0xFF0D0620))
            .border(1.5.dp, if (ok) OnboardBlue else OnboardPurple, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(status, color = if (ok) OnboardBlue else OnboardPink, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}
