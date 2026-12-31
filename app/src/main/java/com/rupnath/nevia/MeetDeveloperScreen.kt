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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val NEVIA_VERSION = "0.1"
private const val SUPPORT_EMAIL = "teamneviaai@gmail.com"

private const val STORY_TEXT =
    "Hi, I'm Rupnath. I wanted an assistant that understands the way I speak and " +
        "helps with everyday things on my phone. So I started building NEVIA.\n\n" +
        "NEVIA can talk with you, remember what matters and help you get things done " +
        "by voice. It is still growing, and I am improving it step by step.\n\n" +
        "Thank you for trying NEVIA."

@Composable
fun MeetDeveloperScreen(onBack: () -> Unit) {
    val t = NeviaTheme.current
    BackHandler { onBack() }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(t.background, t.soft, t.background)))
            // पीछे वाली screen पर touch न जाए
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { onBack() }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ArrowBack, "Back", tint = t.primary)
            Spacer(Modifier.width(12.dp))
            Text("Meet the Developer", color = t.primary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }

        DevPhoto("developer_top", Modifier.fillMaxWidth())
        Text("RUPNATH", color = t.primary, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "FOUNDER & DEVELOPER OF NEVIA", color = t.text, fontSize = 17.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AppCard()
            AboutCard()
            DevPhotoCard("developer_story")
            StoryCard()
            DeveloperInfoCard()
            SectionHeader("Gallery")
            GalleryCard("developer_story")
            GalleryCard("developer_bottom")
            MadeInIndiaCard()
            SectionHeader("Connect With Me")
            ConnectWithMe()
            SectionHeader("App Information")
            AppInfoCard()
            SectionHeader("Contact & Support")
            ContactCard()
        }
    }
}

@Composable
private fun AppCard() {
    val t = NeviaTheme.current
    val context = LocalContext.current
    // App का logo: drawable में "nevia_logo" नाम की फ़ाइल हो तो वही दिखेगा
    val logo = remember { loadPhoto(context, "nevia_logo") }
    DevPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (logo != null) {
                Image(logo, "NEVIA logo", Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
            } else {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(t.primary, t.accent))),
                    contentAlignment = Alignment.Center
                ) {
                    Text("N", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("NEVIA", color = t.primary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("Dream Big... Build Smart...", color = t.softText, fontSize = 13.sp)
            }
            Text("v$NEVIA_VERSION", color = t.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AboutCard() {
    val t = NeviaTheme.current
    DevPanel {
        SectionHeader("About NEVIA")
        Text(
            "NEVIA is an AI-powered voice assistant for Android. It is designed to make everyday " +
                "phone tasks easier. You can talk or type to your phone, manage tasks, open apps, " +
                "communicate and get AI help from one place.",
            color = t.softText, fontSize = 15.sp, lineHeight = 23.sp
        )
    }
}

@Composable
private fun StoryCard() {
    val t = NeviaTheme.current
    DevPanel {
        SectionHeader("The story behind NEVIA")
        Text(STORY_TEXT, color = t.softText, fontSize = 15.sp, lineHeight = 23.sp)
    }
}

@Composable
private fun DeveloperInfoCard() {
    DevPanel {
        SectionHeader("About the Developer")
        InfoRow("Name", "RUPNATH")
        DividerLine()
        InfoRow("App", "NEVIA")
        DividerLine()
        InfoRow("Role", "Founder & Developer")
        DividerLine()
        InfoRow("Address", "Kekri, Ajmer, Rajasthan, India")
    }
}

@Composable
private fun MadeInIndiaCard() {
    val t = NeviaTheme.current
    DevPanel(borderColor = t.primary, borderWidth = 2.dp) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IndiaFlag()
                Spacer(Modifier.width(12.dp))
                Text("MADE IN INDIA", color = t.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(
                "PROUDLY BUILT IN INDIA", color = Color(0xFF15803D), fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFDCFCE7))
                    .border(1.dp, Color(0xFF15803D), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
            DividerLine()
            Text("RUPNATH", color = t.primary, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
            Text("THE MIND BEHIND NEVIA", color = t.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("FOUNDER • CREATOR • DEVELOPER", color = t.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            DividerLine()
            Icon(Icons.Rounded.LocationOn, null, tint = t.primary, modifier = Modifier.size(32.dp))
            Text("KEKRI", color = t.text, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("AJMER • RAJASTHAN • INDIA", color = t.primary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            DividerLine()
            Text(
                "DREAM. CREATE. INNOVATE.", color = t.primary, fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
            )
            Text(
                "BUILDING A SMARTER FUTURE WITH NEVIA AI", color = t.text, fontSize = 14.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
            )
            Text(
                "ONE VISION • ONE CREATION • ENDLESS POSSIBILITIES", color = t.softText, fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun IndiaFlag() {
    Column(Modifier.width(44.dp).height(30.dp).border(1.dp, Color.White.copy(alpha = 0.3f))) {
        Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFFFF9933)))
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.White))
        Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF138808)))
    }
}

@Composable
private fun DevPhotoCard(name: String) {
    val t = NeviaTheme.current
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth().clip(shape).border(1.dp, t.border, shape)) {
        DevPhoto(name, Modifier.fillMaxWidth())
    }
}

@Composable
private fun GalleryCard(name: String) {
    DevPhotoCard(name)
}

private class Social(
    val label: String, val link: String, val logo: String, val icon: ImageVector, val color: Color
)

private val socials = listOf(
    Social("Facebook", "https://www.facebook.com/share/1LzTTtpBeo/", "ic_facebook",
        Icons.Rounded.ThumbUp, Color(0xFF1877F2)),
    Social("Instagram", "https://www.instagram.com/rupnathailab", "ic_instagram",
        Icons.Rounded.PhotoCamera, Color(0xFFC13584)),
    Social("YouTube", "https://www.youtube.com/@RupnathAILab", "ic_youtube",
        Icons.Rounded.PlayArrow, Color(0xFFD93025)),
    Social("Email", "mailto:$SUPPORT_EMAIL", "ic_email",
        Icons.Rounded.Email, Color(0xFF7C4DFF))
)

@Composable
private fun ConnectWithMe() {
    val t = NeviaTheme.current
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        socials.forEach { item ->
            // drawable में official logo हो तो वही दिखेगा, वरना सादा icon
            val logo = remember(item.logo) { loadPhoto(context, item.logo) }
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier.weight(1f).clip(shape)
                    .background(Brush.verticalGradient(listOf(t.cardTop, t.cardBottom)))
                    .border(1.dp, t.border, shape)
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
                        Icon(item.icon, item.label, Modifier.size(26.dp), tint = Color.White)
                    }
                }
                Text(item.label, color = t.softText, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun AppInfoCard() {
    DevPanel {
        InfoRow("App name", "NEVIA")
        DividerLine()
        InfoRow("Version", NEVIA_VERSION)
        DividerLine()
        InfoRow("What's new", "Developer page, About NEVIA, What's New, Privacy & Feedback")
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val t = NeviaTheme.current
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = t.softText, fontSize = 15.sp)
        Spacer(Modifier.width(12.dp))
        Text(
            value, color = t.text, fontSize = 15.sp, textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ContactCard() {
    val context = LocalContext.current
    DevPanel {
        ContactRow(Icons.Rounded.Send, "Contact by Email") {
            openMail(context, "NEVIA AI - Contact")
        }
        DividerLine()
        ContactRow(Icons.Rounded.Warning, "Report a problem") {
            openMail(context, "NEVIA AI - Problem report")
        }
        DividerLine()
        ContactRow(Icons.Rounded.Info, "Send a suggestion") {
            openMail(context, "NEVIA AI - Suggestion")
        }
    }
}

@Composable
private fun ContactRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    val t = NeviaTheme.current
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = t.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, color = t.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, null, tint = t.softText)
    }
}

@Composable
private fun SectionHeader(title: String) {
    val t = NeviaTheme.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(22.dp).clip(RoundedCornerShape(2.dp)).background(t.primary))
        Spacer(Modifier.width(10.dp))
        Text(title, color = t.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun DividerLine() {
    val t = NeviaTheme.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))
}

@Composable
private fun DevPanel(
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val t = NeviaTheme.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(t.cardTop, t.cardBottom)))
            .border(borderWidth, borderColor ?: t.border, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun DevPhoto(name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val image = remember(name) { loadPhoto(context, name) } ?: return
    Image(
        image, contentDescription = "Rupnath",
        modifier = modifier,
        contentScale = ContentScale.FillWidth
    )
}

// photo या logo न मिले तो build या app नहीं रुकेगी
private fun loadPhoto(context: Context, name: String): ImageBitmap? {
    val id = context.resources.getIdentifier(name, "drawable", context.packageName)
    if (id == 0) return null
    // बड़ी photo को screen density से और बड़ा न करें
    val options = BitmapFactory.Options().apply { inScaled = false }
    return BitmapFactory.decodeResource(context.resources, id, options)?.asImageBitmap()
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

private fun openMail(context: Context, subject: String) {
    val uri = Uri.parse("mailto:$SUPPORT_EMAIL?subject=" + Uri.encode(subject))
    runCatching {
        context.startActivity(Intent(Intent.ACTION_SENDTO, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Toast.makeText(context, "Email app नहीं मिला", Toast.LENGTH_SHORT).show()
    }
}
