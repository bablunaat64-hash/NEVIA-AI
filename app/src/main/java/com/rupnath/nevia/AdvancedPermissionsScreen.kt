package com.rupnath.nevia

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class AdvItem(
    val title: String,
    val about: String,
    val icon: ImageVector,
    val action: String
)

// नई advanced permission जोड़नी हो तो इस list में जोड़ें
private val advItems = listOf(
    AdvItem(
        "Accessibility",
        "फ़ोन के काम अपने आप करने के लिए (Settings में चालू करें)",
        Icons.Rounded.Accessibility,
        Settings.ACTION_ACCESSIBILITY_SETTINGS
    ),
    AdvItem(
        "Notification access",
        "सूचनाएँ पढ़ने के लिए (Settings में चालू करें)",
        Icons.Rounded.Notifications,
        "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"
    ),
    AdvItem(
        "Battery",
        "बैकग्राउंड में चलते रहने के लिए battery छूट",
        Icons.Rounded.BatteryChargingFull,
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
    ),
    AdvItem(
        "दूसरी apps के ऊपर दिखना",
        "छोटी NEVIA बॉक्स दूसरी apps के ऊपर दिखाने के लिए",
        Icons.Rounded.Layers,
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION
    )
)

@Composable
fun AdvancedPermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    fun open(action: String) {
        val intent = Intent(action)
        if (action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS ||
            action == Settings.ACTION_MANAGE_OVERLAY_PERMISSION
        ) {
            intent.data = Uri.parse("package:${context.packageName}")
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // कुछ phones पर यह screen नहीं होती, तो App settings खोलते हैं
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
            )
        }
    }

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
            Text("एडवांस परमिशन", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "ये खास permissions हैं। इन्हें इस app की system Settings में चालू करना होता है।",
            color = SoftText,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(16.dp))

        advItems.forEach { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .glass(24)
                    .clickable { open(item.action) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(item.icon, null, tint = DeepPink, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, color = Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(item.about, color = SoftText, fontSize = 12.sp)
                }
                Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    "खोलें",
                    tint = DeepPink,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
