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

private const val FEEDBACK_EMAIL = "teamneviaai@gmail.com"

@Composable
fun FeedbackScreen(onBack: () -> Unit) {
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
            Text("Feedback & Suggestions", color = Plum, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }

        FeedbackIcon(Icons.Rounded.Feedback, 96)
        Text("We read every message", color = Plum, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text("Send your ideas, bug reports or problems", color = SoftText, fontSize = 13.sp)

        FeedbackCard("What to include", "Tell us what you tried, what happened, and what you expected to happen.")
        FeedbackCard("Bug reports", "If something is not working, mention the screen name and the phone model.")
        FeedbackCard("Suggestions", "Tell us which feature you want and how you would like it to work.")

        Row(
            Modifier.fillMaxWidth().homeGlass(36)
                .clickable { openFeedbackEmail(context) }
                .padding(start = 3.dp, top = 3.dp, end = 16.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeedbackIcon(Icons.Rounded.Email, 64)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Send Email", color = Plum, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text(FEEDBACK_EMAIL, color = SoftText, fontSize = 11.sp)
            }
        }
    }
}

private fun openFeedbackEmail(context: android.content.Context) {
    val uri = Uri.parse("mailto:$FEEDBACK_EMAIL?subject=" + Uri.encode("NEVIA AI Feedback"))
    runCatching {
        context.startActivity(Intent(Intent.ACTION_SENDTO, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Toast.makeText(context, "Email app नहीं मिला", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun FeedbackCard(title: String, text: String) {
    Column(Modifier.fillMaxWidth().homeGlass(22).padding(16.dp)) {
        Text(title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(text, color = Plum, fontSize = 14.sp, lineHeight = 21.sp)
    }
}

@Composable
private fun FeedbackIcon(icon: ImageVector, size: Int) {
    Box(
        Modifier.size(size.dp)
            .background(Brush.verticalGradient(listOf(DeepPink, DeepPurple)), CircleShape)
            .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size((size / 2).dp), tint = Color.White)
    }
}
