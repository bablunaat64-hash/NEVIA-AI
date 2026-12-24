package com.rupnath.nevia

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhoneCallback
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SmsFailed
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private class PermItem(
    val perm: String,
    val title: String,
    val about: String,
    val icon: ImageVector
)

// नई permission जोड़नी हो तो इस list में जोड़ें (AndroidManifest में भी होनी चाहिए)
private val normalPerms = listOf(
    PermItem(Manifest.permission.RECORD_AUDIO, "Mic", "बात सुनने के लिए", Icons.Rounded.Mic),
    PermItem(Manifest.permission.CALL_PHONE, "Phone call", "नाम या नंबर पर call करने के लिए", Icons.Rounded.Call),
    PermItem(Manifest.permission.ANSWER_PHONE_CALLS, "Call उठाना", "आने वाली call उठाने के लिए", Icons.Rounded.PhoneCallback),
    PermItem(Manifest.permission.READ_PHONE_STATE, "Phone की स्थिति", "call की स्थिति जानने के लिए", Icons.Rounded.Call),
    PermItem(Manifest.permission.SEND_SMS, "SMS भेजना", "message भेजने के लिए", Icons.Rounded.Sms),
    PermItem(Manifest.permission.READ_SMS, "SMS पढ़ना", "message पढ़ने के लिए", Icons.Rounded.SmsFailed),
    PermItem(Manifest.permission.READ_CONTACTS, "Contacts", "नाम से contact ढूँढने के लिए", Icons.Rounded.Contacts),
    PermItem(Manifest.permission.POST_NOTIFICATIONS, "Notifications", "ऐप की सूचनाएँ दिखाने के लिए", Icons.Rounded.Notifications),
    PermItem(Manifest.permission.CAMERA, "कैमरा", "फ़ोटो खींचने के लिए", Icons.Rounded.CameraAlt),
    PermItem(Manifest.permission.ACCESS_FINE_LOCATION, "Location", "जगह जानने के लिए", Icons.Rounded.LocationOn),
    PermItem(
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE,
        "फ़ोटो और फ़ाइलें",
        "गैलरी की फ़ोटो और फ़ाइलें चुनने के लिए",
        Icons.Rounded.PermMedia
    )
)

@Composable
fun PermissionsSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    // Settings से वापस आने या permission बदलने पर status दोबारा पढ़ा जाता है
    var tick by remember { mutableIntStateOf(0) }
    val asked = remember { mutableStateListOf<String>() }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { tick++ }

    BackHandler(onBack = onBack)

    fun granted(perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        context.startActivity(intent)
    }

    fun onSwitch(item: PermItem) {
        when {
            granted(item.perm) -> openAppSettings()
            asked.contains(item.perm) -> openAppSettings()
            else -> {
                asked.add(item.perm)
                launcher.launch(item.perm)
            }
        }
    }

    // tick बदलने पर status दोबारा पढ़ा जाता है
    key(tick) {
        Column(
            Modifier
                .fillMaxSize()
                .neviaBackground()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onBack)
                Spacer(Modifier.width(14.dp))
                Text("Permissions", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "चालू या बंद करने के लिए switch दबाइए। बंद करने पर App settings खुलेंगी।",
                color = SoftText,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(16.dp))

            normalPerms.forEach { item ->
                val on = granted(item.perm)
                PermRow(
                    icon = item.icon,
                    title = item.title,
                    about = item.about,
                    on = on,
                    onToggle = { onSwitch(item) }
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun PermRow(
    icon: ImageVector,
    title: String,
    about: String,
    on: Boolean,
    onToggle: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(24)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(about, color = SoftText, fontSize = 12.sp)
            Text(
                if (on) "चालू है" else "बंद है",
                color = if (on) Color(0xFF1B8A3E) else Color(0xFFC62828),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Switch(
            checked = on,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = DeepPink,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = SoftPink
            )
        )
    }
}
