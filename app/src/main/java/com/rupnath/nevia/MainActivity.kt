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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// पुराने नाम रखे हैं, रंग नए हैं
val DeepPink = Color(0xFF7138E8)   // Primary Purple
val NeonPink = Color(0xFFEC4CCB)   // Pink accent
val SoftPink = Color(0xFFEEF0FF)   // Lavender
val LightPink = Color(0xFFF7F8FF)  // Main background
val Plum = Color(0xFF202A55)       // Primary text
val DeepPurple = Color(0xFF4B2BBE)
val CyanAccent = Color(0xFF42D9FF)
val CardBorder = Color(0xFFE5E7FF)
val SoftText = Color(0xFF68749B)
val SoftShadow = Color(0xFFD9DDF7)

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
        .shadow(8.dp, shape, clip = false, ambientColor = DeepPurple, spotColor = DeepPurple)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFAFAFF))))
        .border(1.dp, CardBorder, shape)
}

@Composable
fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).glass(24).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = DeepPurple)
    }
}

@Composable
fun InfoCard(icon: ImageVector, title: String, subtitle: String, modifier: Modifier) {
    Column(
        modifier = modifier.height(92.dp).glass(24).padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(subtitle, color = SoftText, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Color.White else DeepPurple
    val fill = if (selected) listOf(DeepPink, DeepPurple)
    else listOf(Color.Transparent, Color.Transparent)
    Column(
        modifier = Modifier
            .size(width = 58.dp, height = 58.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(fill))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = color)
        Text(label, color = color, fontSize = 11.sp, maxLines = 1)
    }
}
