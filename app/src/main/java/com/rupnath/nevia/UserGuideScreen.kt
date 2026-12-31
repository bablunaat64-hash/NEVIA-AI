package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val GuideAccent = Color(0xFFA78BFA)
private val GuideMuted = Color(0xFFB4ADD3)
private val GuideCard = Color(0xFF17122B)
private val GuideLine = Color(0xFF3B2D63)

private class GuideStep(val title: String, val say: String, val info: String, val icon: String)
private class GuideTopic(val title: String, val icon: String, val steps: List<GuideStep>)

private const val GEAR = "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6M12 2v4M12 18v4M2 12h4M18 12h4M5 5l3 3M16 16l3 3M19 5l-3 3M8 16l-3 3"
private const val LOCK = "M5 11h14v10H5zM8 11V7a4 4 0 0 1 8 0v4"
private const val UNLOCK = "M5 11h14v10H5zM8 11V7a4 4 0 0 1 8-1"
private const val KEY = "M8 11a4 4 0 1 0 0 8a4 4 0 1 0 0-8M11 12l9-9M17 6l3 3"
private const val CLOCK = "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M12 7v5l4 2"
private const val PHONE = "M5 3h4l2 5-3 2a12 12 0 0 0 6 6l2-3 5 2v4c0 1-1 2-2 2C10 21 3 14 3 5c0-1 1-2 2-2z"
private const val MUSIC = "M9 18V5l11-2v13M6 15a3 3 0 1 0 0 6a3 3 0 1 0 0-6M17 13a3 3 0 1 0 0 6a3 3 0 1 0 0-6"
private const val BELL = "M6 16v-5a6 6 0 0 1 12 0v5l2 2H4zM10 21h4"
private const val CLOUD = "M7 18a4 4 0 0 1 0-8a6 6 0 0 1 11 1a3.5 3.5 0 0 1 0 7z"
private const val MAIL = "M3 5h18v14H3zM3 7l9 7l9-7"
private const val BOOKMARK = "M6 3h12v18l-6-4-6 4z"
private const val FILE = "M6 2h8l5 5v15H6zM14 2v5h5M9 14h6M12 11v6"
private const val MOBILE = "M7 2h10v20H7zM11 18h2"
private const val MIC = "M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0zM5 11a7 7 0 0 0 14 0M12 18v3"

private fun topic(title: String, icon: String, vararg steps: GuideStep) =
    GuideTopic(title, icon, steps.toList())

private fun step(title: String, say: String, info: String, icon: String) =
    GuideStep(title, say, info, icon)

private val guideTopics = listOf(
    topic("Getting started", GEAR,
        step("1. API Key", "", "Open the menu, tap API Key and add your Gemini key.", KEY),
        step("2. Permissions", "", "Open Permissions and Advanced Permissions in the menu. Allow what you need and turn on Accessibility.", GEAR),
        step("3. Talk", "", "Start Live and say your command.", MIC)
    ),
    topic("Phone lock", LOCK,
        step("1. Set up once", "", "Turn on Accessibility. Open Voice Unlock in the menu and save your PIN, password or pattern.", GEAR),
        step("2. Secret code", "", "In Voice Unlock, save your Secret Code.", KEY),
        step("3. Lock now", "Lock karo", "Say this in Live. The phone locks right away.", LOCK),
        step("4. Unlock", "Unlock karo", "After a direct lock, no code is asked. Anyone who says this can open your phone.", UNLOCK),
        step("5. Timer lock", "30 minute baad lock karo", "Or say a time: \"10:21 par lock karo\". To unlock, NEVIA asks for your secret code. After 3 wrong tries, voice unlock stops.", CLOCK),
        step("Coming later", "", "Unlock by timer is not built yet.", CLOCK)
    ),
    topic("Calls and messages", PHONE,
        step("Call", "Mom ko call karo", "Use the name saved in your contacts.", PHONE),
        step("SMS", "Mom ko message bhejo ki main aa raha hoon", "The message is prepared. You press Send.", MAIL),
        step("WhatsApp", "Mom ko WhatsApp bhejo ki main aa raha hoon", "The message opens in WhatsApp. You press Send.", PHONE)
    ),
    topic("Songs and Maps", MUSIC,
        step("Play a song", "YouTube par gaana chalao", "With Accessibility on, NEVIA also tries to pick the song.", MUSIC),
        step("Directions", "Maps mein station ka raasta", "Opens the place in Google Maps.", CLOUD)
    ),
    topic("Alarms and timers", BELL,
        step("Alarm", "Subah 7 baje ka alarm lagao", "Sets an alarm on your phone.", BELL),
        step("Timer", "5 minute ka timer lagao", "Starts a timer.", CLOCK)
    ),
    topic("Weather and time", CLOUD,
        step("Weather", "Aaj ka mausam kaisa hai?", "Allow location, or say the city name.", CLOUD),
        step("Time", "Time batao", "Tells the current time.", CLOCK),
        step("Date", "Aaj ki tarikh batao", "Tells today's date.", CLOCK)
    ),
    topic("Google services", MAIL,
        step("1. Connect", "", "Open Connected and add the Google service you want.", GEAR),
        step("Gmail", "Mera latest email padho", "NEVIA reads your recent email.", MAIL),
        step("Calendar", "Aaj ki meetings batao", "NEVIA reads your events. Adding one needs your yes.", BELL)
    ),
    topic("Memories", BOOKMARK,
        step("Save", "Yaad rakhna, kal Mom ka birthday hai", "Say this in Live. Check or delete it in Yaadein.", BOOKMARK)
    ),
    topic("Create and files", FILE,
        step("Website", "Meri dukaan ki website banao", "Unlock your phone first.", FILE)
    ),
    topic("Phone control", MOBILE,
        step("Torch", "Torch on karo", "Say \"Torch off karo\" to turn it off.", MOBILE),
        step("Volume", "Volume badhao", "Say \"Volume kam karo\" to lower it.", MUSIC),
        step("Open an app", "WhatsApp kholo", "Say the app name, then \"kholo\".", MOBILE),
        step("Battery", "Battery kitni hai?", "Tells the battery level.", MOBILE)
    )
)

@Composable
fun UserGuideScreen(onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(-1) }
    fun back() {
        if (open >= 0) {
            open = -1
        } else {
            onBack()
        }
    }
    BackHandler { back() }
    val topic = guideTopics.getOrNull(open)

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1E1040), Color(0xFF08070D))))
            // पीछे वाली screen पर touch न जाए
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        androidx.compose.runtime.key(open) {
            Column(
                Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GuideText("← " + (topic?.title ?: "User Guide"), 26, GuideAccent, true,
                    Modifier.clickable { back() }.padding(vertical = 6.dp))
                GuideHero(topic?.icon ?: BOOKMARK, topic?.title ?: "How to use NEVIA",
                    if (topic == null) "Tap a topic to see what to say." else "Follow these steps.")
                if (topic == null) {
                    guideTopics.forEachIndexed { index, item ->
                        GuideRow(item.icon, Modifier.clickable { open = index }) {
                            GuideText(item.title, 21, Color.White, true)
                        }
                    }
                } else {
                    topic.steps.forEach { step ->
                        GuideRow(step.icon) {
                            GuideText(step.title, 21, Color.White, true)
                            if (step.say.isNotEmpty()) GuideText("\"${step.say}\"", 25, Color.White, true)
                            GuideText(step.info, 17, GuideMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideHero(icon: String, title: String, subtitle: String) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF3B1D8A), Color(0xFF1E1145))))
            .border(1.dp, Color(0xFF6D46D6), shape).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GuideIcon(icon, 64, GuideAccent)
        GuideText(title, 28, Color.White, true)
        GuideText(subtitle, 17, GuideMuted)
    }
}

@Composable
private fun GuideRow(icon: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(GuideCard).border(1.dp, GuideLine, shape)
            .then(modifier).padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF5B2FC9)))),
            contentAlignment = Alignment.Center
        ) { GuideIcon(icon, 28, Color.White) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun GuideText(text: String, size: Int, color: Color, bold: Boolean = false, modifier: Modifier = Modifier) {
    BasicText(
        text, modifier,
        TextStyle(color = color, fontSize = size.sp, lineHeight = (size * 1.4f).sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    )
}

@Composable
private fun GuideIcon(path: String, size: Int, color: Color) {
    val vector = ImageVector.Builder(
        defaultWidth = size.dp, defaultHeight = size.dp, viewportWidth = 24f, viewportHeight = 24f
    ).addPath(
        pathData = addPathNodes(path), stroke = SolidColor(color), strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
    ).build()
    Image(rememberVectorPainter(vector), contentDescription = null, modifier = Modifier.size(size.dp))
}
