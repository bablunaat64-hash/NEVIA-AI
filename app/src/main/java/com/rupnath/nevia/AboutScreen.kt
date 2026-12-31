package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class Section(val title: String, val about: String, val icon: ImageVector)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var showInfo by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    var showDeveloper by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showWhatsNew by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    BackHandler { if (showInfo) showInfo = false else onBack() }
    if (showGuide) {
        UserGuideScreen(onBack = { showGuide = false })
        return
    }

    if (showDeveloper) {
        MeetDeveloperScreen(onBack = { showDeveloper = false })
        return
    }

    if (showHelp) {
        HelpScreen(onBack = { showHelp = false })
        return
    }

    if (showPrivacy) {
        PrivacyScreen(onBack = { showPrivacy = false })
        return
    }

    if (showWhatsNew) {
        WhatsNewScreen(onBack = { showWhatsNew = false })
        return
    }

    if (showFeedback) {
        FeedbackScreen(onBack = { showFeedback = false })
        return
    }

    val sections = listOf(
        Section("Meet the Developer", "Developer की कहानी", Icons.Rounded.Person),
        Section("About NEVIA AI", "ऐप क्या है, version", Icons.Rounded.Info),
        Section("User Guide & Commands", "क्या बोलें, क्या होगा", Icons.Rounded.MenuBook),
        Section("Help & Support", "सवाल और मदद", Icons.Rounded.HelpOutline),
        Section("Privacy & Security", "आपका data और अनुमतियाँ", Icons.Rounded.Shield),
        Section("What's New", "नए बदलाव", Icons.Rounded.AutoAwesome),
        Section("Feedback & Suggestions", "सुझाव और bug भेजें", Icons.Rounded.Feedback)
    )

    val theme = NeviaTheme.current
    // हर पेज का अपना scroll
    key(showInfo) {
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(theme.background, theme.soft, theme.background)))
                .pointerInput(Unit) { detectTapGestures { } }
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable { if (showInfo) showInfo = false else onBack() }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ArrowBack, "वापस", tint = Plum)
                Spacer(Modifier.width(12.dp))
                Text("About NEVIA AI", color = Plum, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            }

            if (!showInfo) {
                sections.forEachIndexed { i, section ->
                    Row(
                        Modifier.fillMaxWidth().homeGlass(36)
                            .clickable {
                                when (i) {
                                    0 -> showDeveloper = true
                                    1 -> showInfo = true
                                    2 -> showGuide = true
                                    3 -> showHelp = true
                                    4 -> showPrivacy = true
                                    5 -> showWhatsNew = true
                                    6 -> showFeedback = true
                                }
                            }
                            .padding(start = 3.dp, top = 3.dp, end = 16.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Round(section.icon, 64)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(section.title, color = Plum, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                            Text(section.about, color = SoftText, fontSize = 11.sp)
                        }
                    }
                }
            } else {
                val version = remember {
                    runCatching {
                        val info = context.packageManager.getPackageInfo(context.packageName, 0)
                        @Suppress("DEPRECATION")
                        "${info.versionName} (build ${info.versionCode})"
                    }.getOrDefault("--")
                }
                Round(Icons.Rounded.AutoAwesome, 96)
                Text("NEVIA AI", color = Plum, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text("Your Intelligent Phone Companion", color = SoftText, fontSize = 13.sp)
                Note("NEVIA क्या है?", "Android फ़ोन के लिए AI assistant, जिससे बोलकर या लिखकर काम कराया जा सकता है।")
                Note("मकसद", "फ़ोन के रोज़ के काम आसान भाषा में, बातचीत से हो सकें।")
                Note("मुख्य काम", "Live बातचीत · Call और message · Google सेवाएँ · मौसम · यादें · Website बनाना")
                Note("Technology", "Kotlin · Jetpack Compose · Gemini")
                Note("Version", version)
            }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, size: Int) {
    Box(
        Modifier.size(size.dp)
            .background(Brush.verticalGradient(listOf(DeepPink, DeepPurple)), CircleShape)
            .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size((size / 2).dp), tint = Color.White)
    }
}

@Composable
private fun Note(title: String, text: String) {
    Column(Modifier.fillMaxWidth().homeGlass(22).padding(16.dp)) {
        Text(title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(text, color = Plum, fontSize = 14.sp, lineHeight = 21.sp)
    }
}
