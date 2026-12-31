package com.rupnath.nevia

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val SUPPORT_EMAIL = "teamneviaai@gmail.com"

private class Problem(val title: String, val icon: ImageVector, val fix: String)

private val problems = listOf(
    Problem(
        "NEVIA cannot hear me", Icons.Rounded.Mic,
        "1. Open Permissions and allow Microphone.\n2. Check your internet.\n3. Close Live and start it again."
    ),
    Problem(
        "API key is not working", Icons.Rounded.VpnKey,
        "1. Open API Key and paste your Gemini key again.\n2. If it says the free limit is over, wait and try later.\n3. Check your internet."
    ),
    Problem(
        "Call or message is not working", Icons.Rounded.Call,
        "1. Allow Contacts and Phone permissions.\n2. Say the name exactly as saved in your contacts.\n3. For SMS and WhatsApp, press Send yourself."
    ),
    Problem(
        "Lock or unlock is not working", Icons.Rounded.Lock,
        "1. Turn on Accessibility in Advanced Permissions.\n2. Open Voice Unlock and save your PIN, password or pattern.\n3. After a timer lock, say your secret code."
    ),
    Problem(
        "Gmail or Calendar stopped working", Icons.Rounded.Email,
        "1. Open Connected.\n2. Connect the service again.\nDuring Google testing, access can expire after 7 days."
    ),
    Problem(
        "Replies are slow", Icons.Rounded.HourglassEmpty,
        "1. Check your internet speed.\n2. Close NEVIA and open it again.\n3. If the free limit is over, wait and try later."
    )
)

@Composable
fun HelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val t = NeviaTheme.current
    var open by remember { mutableStateOf(-1) }
    var page by remember { mutableStateOf("") }
    val close: () -> Unit = { page = "" }
    BackHandler { if (page.isNotEmpty()) close() else onBack() }

    if (page.isNotEmpty()) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
            when (page) {
                "key" -> KeySettingsScreen(onDone = close)
                "permissions" -> PermissionsSettingsScreen(onBack = close)
                "advanced" -> AdvancedPermissionsScreen(onBack = close)
                else -> UserGuideScreen(onBack = close)
            }
        }
        return
    }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(t.background, t.soft, t.background)))
            // पीछे वाली screen पर touch न जाए
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { onBack() }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ArrowBack, "Back", tint = t.primary)
            Spacer(Modifier.width(12.dp))
            Text("Help & Support", color = t.primary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        HelpTitle("Common problems")
        problems.forEachIndexed { i, problem ->
            HelpCard(problem.icon, problem.title, onClick = { open = if (open == i) -1 else i }) {
                if (open == i) {
                    Text(problem.fix, color = t.softText, fontSize = 17.sp, lineHeight = 26.sp)
                }
            }
        }

        HelpTitle("Quick actions")
        HelpCard(Icons.Rounded.VpnKey, "API Key", onClick = { page = "key" })
        HelpCard(Icons.Rounded.Security, "Permissions", onClick = { page = "permissions" })
        HelpCard(Icons.Rounded.Accessibility, "Advanced Permissions", onClick = { page = "advanced" })
        HelpCard(Icons.Rounded.MenuBook, "User Guide", onClick = { page = "guide" })

        HelpTitle("Still not solved?")
        Text(
            "Email us at $SUPPORT_EMAIL and describe your problem. We will do our best to help you.",
            color = t.softText, fontSize = 17.sp, lineHeight = 26.sp
        )
        HelpCard(Icons.Rounded.Send, "Email Support", onClick = { emailSupport(context) })
        HelpCard(Icons.Rounded.PlayArrow, "YouTube: Rupnath AI Lab", onClick = {
            openHelpLink(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/@RupnathAILab")))
        })
    }
}

private fun emailSupport(context: Context) {
    val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "--"
    val body = "My problem:\n\n\n----\nNEVIA version: $version\n" +
        "Phone: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE}"
    val link = "mailto:$SUPPORT_EMAIL?subject=" + Uri.encode("NEVIA Support") + "&body=" + Uri.encode(body)
    openHelpLink(context, Intent(Intent.ACTION_SENDTO, Uri.parse(link)))
}

private fun openHelpLink(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure {
            Toast.makeText(context, "No app found. Write to $SUPPORT_EMAIL", Toast.LENGTH_LONG).show()
        }
}

@Composable
private fun HelpTitle(text: String) {
    Text(text, color = NeviaTheme.current.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun HelpCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit = {}
) {
    val t = NeviaTheme.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(t.cardTop, t.cardBottom)))
            .border(1.dp, t.border, shape).clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(t.primary, t.deep))),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, Modifier.size(26.dp), tint = Color.White) }
            Spacer(Modifier.width(14.dp))
            Text(title, color = t.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        content()
    }
}
