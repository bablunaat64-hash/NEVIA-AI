package com.rupnath.nevia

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class ChangeItem(val title: String, val detail: String)

// New version ke changes yahan badlein.
private val whatsNewItems = listOf(
    ChangeItem("About NEVIA AI", "A new About page with app info, guide, help and developer story."),
    ChangeItem("User Guide & Commands", "See what you can say and what NEVIA will do."),
    ChangeItem("Meet the Developer", "Read the story behind NEVIA AI and connect with the developer."),
    ChangeItem("Help & Support", "Quick help buttons and direct email support."),
    ChangeItem("Weather screen", "Check weather information inside the app."),
    ChangeItem("Speed screen", "Check speed information inside the app."),
    ChangeItem("Settings menu", "New About NEVIA AI entry and new button design.")
)

@Composable
fun WhatsNewScreen(onBack: () -> Unit) {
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
            Text("What's New", color = Plum, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }

        WhatsNewIcon(Icons.Rounded.AutoAwesome, 96)
        Text("NEVIA AI", color = Plum, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text("New changes in this version", color = SoftText, fontSize = 13.sp)

        whatsNewItems.forEach { item ->
            Column(Modifier.fillMaxWidth().homeGlass(22).padding(16.dp)) {
                Text(item.title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(item.detail, color = Plum, fontSize = 14.sp, lineHeight = 21.sp)
            }
        }
    }
}

@Composable
private fun WhatsNewIcon(icon: ImageVector, size: Int) {
    Box(
        Modifier.size(size.dp)
            .background(Brush.verticalGradient(listOf(DeepPink, DeepPurple)), CircleShape)
            .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size((size / 2).dp), tint = Color.White)
    }
}
