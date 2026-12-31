package com.rupnath.nevia

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DevAccent = Color(0xFFA78BFA)
private val DevMuted = Color(0xFFC9C2EA)

@Composable
fun MeetDeveloperScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1E1040), Color(0xFF08070D))))
            // पीछे वाली screen पर touch न जाए
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { onBack() }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ArrowBack, "Back", tint = DevAccent)
            Spacer(Modifier.width(12.dp))
            Text("Meet the Developer", color = DevAccent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        DevPhoto("developer_top")
        Text("RUPNATH", color = DevAccent, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "FOUNDER & DEVELOPER OF NEVIA", color = Color.White, fontSize = 17.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        DevPhoto("developer_story")
        DevCard(
            "The story behind NEVIA",
            "Hi, I'm Rupnath. I wanted an assistant that understands the way I speak and " +
                "helps with everyday things on my phone. So I started building NEVIA.\n\n" +
                "NEVIA can talk with you, remember what matters and help you get things done " +
                "by voice. It is still growing, and I am improving it step by step.\n\n" +
                "Thank you for trying NEVIA."
        )
        DevCard(
            "About the Developer",
            "Name: RUPNATH\n" +
                "App: NEVIA\n" +
                "Role: Founder & Developer\n" +
                "Address: Kekri, Ajmer, Rajasthan, India"
        )

        ConnectWithMe()

        DevPhoto("developer_bottom")
    }
}

private class Social(
    val label: String, val link: String, val logo: String, val icon: ImageVector, val color: Color
)

private val socials = listOf(
    Social("YouTube", "https://www.youtube.com/@RupnathAILab", "ic_youtube",
        Icons.Rounded.PlayArrow, Color(0xFFD93025)),
    Social("Instagram", "https://www.instagram.com/rupnathailab", "ic_instagram",
        Icons.Rounded.PhotoCamera, Color(0xFFC13584)),
    Social("Facebook", "https://www.facebook.com/share/1LzTTtpBeo/", "ic_facebook",
        Icons.Rounded.ThumbUp, Color(0xFF1877F2)),
    Social("Email", "mailto:teamneviaai@gmail.com", "ic_email",
        Icons.Rounded.Email, Color(0xFF7C4DFF))
)

@Composable
private fun ConnectWithMe() {
    val context = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Connect With Me", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            socials.forEach { item ->
                // drawable में official logo हो तो वही दिखेगा, वरना सादा icon
                val logo = remember(item.logo) { loadPhoto(context, item.logo) }
                Column(
                    Modifier.weight(1f).clip(shape).background(Color(0xFF17122B))
                        .border(1.dp, Color(0xFF3B2D63), shape)
                        .clickable { openLink(context, item.link) }
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (logo != null) {
                        Image(logo, item.label, Modifier.size(48.dp))
                    } else {
                        Box(
                            Modifier.size(48.dp).background(item.color, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(item.icon, item.label, Modifier.size(28.dp), tint = Color.White)
                        }
                    }
                    Text(item.label, color = DevMuted, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

private fun openLink(context: Context, link: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, "Link नहीं खुला", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun DevPhoto(name: String) {
    val context = LocalContext.current
    val image = remember(name) { loadPhoto(context, name) } ?: return
    Image(
        image, contentDescription = "Rupnath",
        modifier = Modifier.fillMaxWidth(),
        contentScale = ContentScale.FillWidth
    )
}

// photo न मिले तो build या app नहीं रुकेगी
private fun loadPhoto(context: Context, name: String) = run {
    val id = context.resources.getIdentifier(name, "drawable", context.packageName)
    // बड़ी photo को screen density से और बड़ा न करें
    val options = BitmapFactory.Options().apply { inScaled = false }
    if (id == 0) null
    else BitmapFactory.decodeResource(context.resources, id, options)?.asImageBitmap()
}

@Composable
private fun DevCard(title: String, text: String) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape)
            .background(Color(0xFF17122B))
            .border(1.dp, Color(0xFF3B2D63), shape).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(text, color = DevMuted, fontSize = 17.sp, lineHeight = 26.sp)
    }
}
