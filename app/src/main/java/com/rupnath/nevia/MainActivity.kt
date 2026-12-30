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

// पुराने नाम रखे हैं, रंग गहरे हैं
val DeepPink = Color(0xFF5A1FE0)   // Primary violet
val NeonPink = Color(0xFFD63BF0)   // Pink accent
val SoftPink = Color(0xFFE4E0FF)   // Lavender
val LightPink = Color(0xFFF4F2FF)  // Main background
val Plum = Color(0xFF180E66)       // Navy text
val DeepPurple = Color(0xFF3D14B8)
val CyanAccent = Color(0xFF42D9FF)
val CardBorder = Color(0xFF4B2BBE) // गहरी लकीर
val SoftText = Color(0xFF453C96)
val SoftShadow = Color(0xFFD9DDF7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ऐप नए सिरे से खुला (Recents से हटाने के बाद), तो पिछली चैट History में जाए
        if (savedInstanceState == null) NeviaBrain.newChat(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0, 0),
            navigationBarStyle = SystemBarStyle.light(0, 0)
        )
        setContent { NeviaApp() }
    }
}

// Intro, permissions और welcome एक बार दिखाने के flag
private const val ONBOARD_PREFS = "nevia_onboarding"
private const val ONBOARD_DONE = "intro_done"
private const val PERMS_DONE = "permissions_done"
private const val WELCOME_DONE = "welcome_done"
private const val PHONE_DONE = "phone_done"

private fun onboardPrefs(context: Context) =
    context.getSharedPreferences(ONBOARD_PREFS, Context.MODE_PRIVATE)

fun isIntroDone(context: Context): Boolean =
    onboardPrefs(context).getBoolean(ONBOARD_DONE, false)

fun markIntroDone(context: Context) {
    onboardPrefs(context).edit().putBoolean(ONBOARD_DONE, true).apply()
}

@Composable
fun NeviaApp() {
    val context = LocalContext.current
    var showIntro by remember { mutableStateOf(!isIntroDone(context)) }
    var showKey by remember { mutableStateOf(NeviaKey.load(context) == null) }
    // Settings से API Key खोलने पर यह true होता है (बिना onboarding के)
    var settingsKey by remember { mutableStateOf(false) }
    var showPermission by remember {
        mutableStateOf(!onboardPrefs(context).getBoolean(PERMS_DONE, false))
    }
    var showWelcome by remember {
        mutableStateOf(!onboardPrefs(context).getBoolean(WELCOME_DONE, false))
    }
    var showPhone by remember {
        mutableStateOf(!onboardPrefs(context).getBoolean(PHONE_DONE, false))
    }

    // काली screen पर ऊपर के icons सफ़ेद, Home और Settings पर गहरे
    val darkScreen = showIntro || showKey || showPermission || showWelcome || showPhone
    LaunchedEffect(darkScreen) {
        val style = if (darkScreen) SystemBarStyle.dark(0)
        else SystemBarStyle.light(0, 0)
        (context as? ComponentActivity)?.enableEdgeToEdge(
            statusBarStyle = style,
            navigationBarStyle = style
        )
    }

    // Permission screen सचमुच दिखते ही आवाज़ पहले से बनने लगे
    val permissionShowing = showPermission && !showIntro && !showKey && !settingsKey
    LaunchedEffect(permissionShowing) {
        if (permissionShowing) NeviaVoice.prefetch(context)
    }

    if (showIntro) {
        IntroScreen(onFinish = {
            markIntroDone(context)
            showIntro = false
        })
    } else if (showKey) {
        KeyScreen(fromSettings = false, onDone = { showKey = false })
    } else if (settingsKey) {
        KeySettingsScreen(onDone = { settingsKey = false })
    } else if (showPermission) {
        PermissionScreen(onDone = {
            onboardPrefs(context).edit().putBoolean(PERMS_DONE, true).apply()
            showPermission = false
        })
    } else if (showPhone) {
        PhoneScreen(onDone = {
            onboardPrefs(context).edit().putBoolean(PHONE_DONE, true).apply()
            showPhone = false
        })
    } else if (showWelcome) {
        WelcomeScreen(onDone = {
            onboardPrefs(context).edit().putBoolean(WELCOME_DONE, true).apply()
            showWelcome = false
        })
    } else {
        HomeScreen(onKey = {
            // ☰ या "key चाहिए" दोनों से नई API Key screen खुलेगी
            settingsKey = true
        })
    }
}

data class MenuItem(val label: String, val icon: ImageVector)

fun Modifier.glass(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return this
        .shadow(8.dp, shape, clip = false, ambientColor = DeepPink, spotColor = DeepPink)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFECEAFF))))
        .border(2.dp, CardBorder, shape)
}

@Composable
fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(50.dp).glass(25).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = DeepPink, modifier = Modifier.size(28.dp))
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

// नीचे की पट्टी का icon (पहले जैसा: सफ़ेद-lavender पट्टी पर गहरे icons)
@Composable
fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Color.White else Plum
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
        Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
