package com.rupnath.nevia

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun NeviaBubbleCard() {
    val context = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tick++
        }
    }

    val overlay = remember(tick) { Settings.canDrawOverlays(context) }
    val access = remember(tick) { NeviaAccessibilityService.active != null }
    val battery = remember(tick) {
        context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName)
    }
    val running = remember(tick) { NeviaOverlayService.running }
    val own = Uri.parse("package:${context.packageName}")

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            if (running) "बबल चालू" else "बबल बंद",
            color = Color.White,
            modifier = Modifier
                .background(
                    if (running) Color(0xFF1B7F4B) else Color(0xFF555566),
                    RoundedCornerShape(50)
                )
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!overlay) {
                AssistChip(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, own)
                        )
                    },
                    label = { Text("1 Overlay") }
                )
            }
            if (!access) {
                AssistChip(
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    label = { Text("2 Access") }
                )
            }
            if (!battery) {
                AssistChip(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, own)
                        )
                    },
                    label = { Text("3 Battery") }
                )
            }
        }
        if (overlay && !running) {
            Button(onClick = {
                val mic = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                if (mic == PackageManager.PERMISSION_GRANTED) {
                    NeviaOverlayService.start(context)
                } else {
                    Toast.makeText(context, "पहले mic की अनुमति दीजिए", Toast.LENGTH_SHORT).show()
                }
            }) {
                Text("बबल चालू करें")
            }
        }
    }
}
