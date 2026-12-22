package com.rupnath.nevia

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val DeepPink = Color(0xFFD81B7A)
val NeonPink = Color(0xFFFF3D9A)
val SoftPink = Color(0xFFFFB3D1)
val LightPink = Color(0xFFFFF0F6)
val Plum = Color(0xFF2E0A24)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0, 0),
            navigationBarStyle = SystemBarStyle.light(0, 0)
        )
        setContent { NeviaApp() }
    }
}

// Intro एक बार दिखाने का flag
private const val ONBOARD_PREFS = "nevia_onboarding"
private const val ONBOARD_DONE = "intro_done"

fun isIntroDone(context: Context): Boolean =
    context.getSharedPreferences(ONBOARD_PREFS, Context.MODE_PRIVATE)
        .getBoolean(ONBOARD_DONE, false)

fun markIntroDone(context: Context) {
    context.getSharedPreferences(ONBOARD_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(ONBOARD_DONE, true)
        .apply()
}

@Composable
fun NeviaApp() {
    val context = LocalContext.current
    var showIntro by remember { mutableStateOf(!isIntroDone(context)) }
    var showPermission by remember { mutableStateOf(!hasMicPermission(context)) }
    var showKey by remember { mutableStateOf(NeviaKey.load(context) == null) }

    if (showIntro) {
        IntroScreen(onFinish = {
            markIntroDone(context)
            showIntro = false
        })
    } else if (showPermission) {
        PermissionScreen(onDone = { showPermission = false })
    } else if (showKey) {
        KeyScreen(onDone = { showKey = false })
    } else {
        HomeScreen(onKey = { showKey = true })
    }
}

data class MenuItem(val label: String, val icon: ImageVector)

fun Modifier.glass(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return this
        .clip(shape)
        .background(Color.White.copy(alpha = 0.55f))
        .border(1.dp, Color.White.copy(alpha = 0.9f), shape)
}

@Composable
fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).glass(24).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = DeepPink)
    }
}

@Composable
fun InfoCard(icon: ImageVector, title: String, subtitle: String, modifier: Modifier) {
    Row(
        modifier = modifier.height(56.dp).glass(18).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(title, color = Plum, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, color = Plum, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Color.White else Plum
    Column(
        modifier = Modifier
            .size(width = 58.dp, height = 56.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) DeepPink else Color.Transparent)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = color)
        Text(label, color = color, fontSize = 11.sp, maxLines = 1)
    }
}
