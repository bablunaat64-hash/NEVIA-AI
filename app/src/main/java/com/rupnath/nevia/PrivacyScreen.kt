package com.rupnath.nevia

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val PRIVACY_SUPPORT_EMAIL = "teamneviaai@gmail.com"
private const val PRIVACY_YOUTUBE_URL = "https://www.youtube.com/@RupnathAILab"
private const val PRIVACY_INSTAGRAM_URL = "https://www.instagram.com/rupnathailab"
private const val PRIVACY_FACEBOOK_URL = "https://www.facebook.com/share/1LzTTtpBeo/"

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    BackHandler { onBack() }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFF7F0FF), Color(0xFFEDE3FA), Color(0xFFF7F0FF))))
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth()
                .clickable { onBack() }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ArrowBack, "Back", tint = Plum)
            Spacer(Modifier.width(12.dp))
            Text("Privacy & Security", color = Plum, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }

        PrivacyIcon(Icons.Rounded.Shield, 96)
        Text("NEVIA AI", color = Plum, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text("Your privacy and our terms", color = SoftText, fontSize = 13.sp)

        PrivacyHeading("Privacy & Security")
        PrivacyCard("Your data", "NEVIA does not ask for your phone number or home address.")
        PrivacyCard("Saved memories", "Names and memories you ask NEVIA to keep are saved on your phone.")
        PrivacyCard("AI requests", "When you ask something, the request may be sent to an AI service to get an answer.")
        PrivacyCard("Permissions", "Permissions are used only for the features you use. You can remove them anytime from your phone's Settings.")

        PrivacyHeading("Terms of Use")
        PrivacyCard("Use", "Do not use NEVIA for anything illegal or harmful.")
        PrivacyCard("AI answers", "AI answers can be wrong. Check important information before you act on it.")
        PrivacyCard("No warranty", "NEVIA AI is provided as it is, without any guarantee.")

        PrivacyHeading("Contact")
        ContactRow(Icons.Rounded.Email, "Email", PRIVACY_SUPPORT_EMAIL) {
            openPrivacyLink(context, "mailto:$PRIVACY_SUPPORT_EMAIL")
        }
        ContactRow(Icons.Rounded.PlayCircle, "YouTube", "@RupnathAILab") {
            openPrivacyLink(context, PRIVACY_YOUTUBE_URL)
        }
        ContactRow(Icons.Rounded.CameraAlt, "Instagram", "rupnathailab") {
            openPrivacyLink(context, PRIVACY_INSTAGRAM_URL)
        }
        ContactRow(Icons.Rounded.Public, "Facebook", "Rupnath AI Lab") {
            openPrivacyLink(context, PRIVACY_FACEBOOK_URL)
        }
    }
}

private fun openPrivacyLink(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Toast.makeText(context, "Link नहीं खुल सका", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun PrivacyHeading(text: String) {
    Text(
        text,
        color = Plum,
        fontSize = 18.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
}

@Composable
private fun PrivacyCard(title: String, text: String) {
    Column(Modifier.fillMaxWidth().homeGlass(22).padding(16.dp)) {
        Text(title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(text, color = Plum, fontSize = 14.sp, lineHeight = 21.sp)
    }
}

@Composable
private fun ContactRow(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().homeGlass(36).clickable { onClick() }
            .padding(start = 3.dp, top = 3.dp, end = 16.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PrivacyIcon(icon, 64)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = Plum, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Text(detail, color = SoftText, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PrivacyIcon(icon: ImageVector, size: Int) {
    Box(
        Modifier.size(size.dp)
            .background(Brush.verticalGradient(listOf(DeepPink, DeepPurple)), CircleShape)
            .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size((size / 2).dp), tint = Color.White)
    }
}
