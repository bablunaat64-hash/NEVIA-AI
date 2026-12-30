package com.rupnath.nevia

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// नया menu जोड़ना हो तो इस list में जोड़ें (हर पन्ने पर 4)
// Settings अब नीचे के menu में नहीं है; वह ☰ menu से खुलता है
private val navItems = listOf(
    MenuItem("Home", Icons.Rounded.Home),
    MenuItem("Assistant", Icons.Rounded.SmartToy),
    MenuItem("Connected", Icons.Rounded.Link),
    MenuItem("Files", Icons.Rounded.Folder),
    MenuItem("Yaadein", Icons.Rounded.Psychology),
    MenuItem("Chat", Icons.Rounded.Forum),
    MenuItem("Create", Icons.Rounded.Code)
)

// Home का गहरा ग्लास रंग
private val BarTop = Color(0xE61A0B45)
private val BarBottom = Color(0xF20B0328)
private val BarEdge = Color(0xFFFF5CE1)
private val DotOff = Color(0x55FFFFFF)

@Composable
fun NeviaNavBar(
    onMic: () -> Unit,
    liveOn: Boolean = false,
    current: String? = null,
    controls: Boolean = false,
    onSoon: (String) -> Unit
) {
    val pages = navItems.chunked(4)
    // खुली स्क्रीन का बटन जिस पन्ने पर है, वही पहले दिखे
    val startPage = pages.indexOfFirst { page -> page.any { it.label == current } }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = startPage, pageCount = { pages.size })

    // Ring को घुमाने वाला animation (सिर्फ़ listening के समय दिखता है)
    val infinite = rememberInfiniteTransition(label = "ring")
    val ringAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringAngle"
    )

    // mute buttons दिखें तो पट्टी थोड़ी नीचे से शुरू होती है, ताकि टकराव न हो
    val extra = if (controls) 30.dp else 0.dp

    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .padding(top = 22.dp + extra)
                .fillMaxWidth()
                .drawBehind {
                    val w = size.width
                    val side = 70.dp.toPx()
                    val bend = 30.dp.toPx()
                    val top = 6.dp.toPx()
                    // गोल कमान वाला ऊपरी किनारा
                    fun edge() = Path().apply {
                        moveTo(0f, side)
                        cubicTo(0f, bend, w * 0.07f, top, w * 0.34f, top)
                        cubicTo(w * 0.42f, top, w * 0.44f, 0f, w * 0.5f, 0f)
                        cubicTo(w * 0.56f, 0f, w * 0.58f, top, w * 0.66f, top)
                        cubicTo(w * 0.93f, top, w, bend, w, side)
                    }
                    val fill = edge().apply {
                        lineTo(w, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    // गहरा पारदर्शी ग्लास
                    drawPath(fill, Brush.verticalGradient(listOf(BarTop, BarBottom)))
                    // ऊपर की pink चमक वाली लकीर
                    drawPath(edge(), BarEdge.copy(alpha = 0.35f), style = Stroke(10.dp.toPx()))
                    drawPath(edge(), BarEdge.copy(alpha = 0.9f), style = Stroke(1.5.dp.toPx()))
                }
                .navigationBarsPadding()
                .height(80.dp)
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Row(
                    Modifier.fillMaxSize().padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // mic के बाईं और दाईं तरफ़ बराबर जगह (3 items हों तो 1 बाईं, 2 दाईं)
                    val items = pages[page]
                    val middle = if (items.size >= 4) 2 else 1
                    listOf(items.take(middle), items.drop(middle)).forEachIndexed { side, part ->
                        if (side == 1) Spacer(Modifier.width(72.dp))
                        Row(
                            Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            part.forEach { item ->
                                NavItem(item.icon, item.label, item.label == current) {
                                    if (item.label != (current ?: "Home")) onSoon(item.label)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mic, glow और rings
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(74.dp)
                .drawBehind {
                    val r = size.minDimension / 2f
                    drawCircle(
                        Brush.radialGradient(
                            listOf(NeonPink.copy(alpha = 0.45f), Color.Transparent),
                            radius = r + 22.dp.toPx()
                        ),
                        radius = r + 22.dp.toPx()
                    )
                    if (!liveOn) {
                        // Idle में पुराने दो स्थिर rings
                        drawCircle(
                            NeonPink.copy(alpha = 0.45f),
                            radius = r + 5.dp.toPx(),
                            style = Stroke(1.dp.toPx())
                        )
                        drawCircle(
                            NeonPink.copy(alpha = 0.25f),
                            radius = r + 10.dp.toPx(),
                            style = Stroke(1.dp.toPx())
                        )
                    } else {
                        // Listening में तीन पतली घूमती neon arcs
                        val arcR = r + 12.dp.toPx()
                        for (k in 0..2) {
                            drawArc(
                                color = NeonPink.copy(alpha = 0.8f),
                                startAngle = ringAngle + k * 120f,
                                sweepAngle = 70f,
                                useCenter = false,
                                topLeft = Offset(center.x - arcR, center.y - arcR),
                                size = Size(arcR * 2, arcR * 2),
                                style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }
                .shadow(14.dp, CircleShape, ambientColor = NeonPink, spotColor = NeonPink)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF906CEB), Color(0xFF5731D9))))
                .border(3.dp, Color.White, CircleShape)
                .clickable(onClick = onMic),
            contentAlignment = Alignment.Center
        ) {
            if (liveOn) {
                // सफ़ेद चौकोर Stop
                Icon(Icons.Rounded.Stop, "Stop", tint = Color.White, modifier = Modifier.size(30.dp))
            } else {
                // सफ़ेद Mic
                Icon(Icons.Rounded.Mic, "Mic", tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }

        // Live के mute buttons: बाईं तरफ़ mic, दाईं तरफ़ speaker
        if (controls) {
            MuteButton(
                icon = if (NeviaMute.mic) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = if (NeviaMute.mic) "Mic चालू करें" else "Mic बंद करें",
                x = (-90).dp,
                modifier = Modifier.align(Alignment.TopCenter)
            ) { NeviaMute.mic = !NeviaMute.mic }
            MuteButton(
                icon = if (NeviaMute.speaker) Icons.AutoMirrored.Rounded.VolumeOff
                else Icons.AutoMirrored.Rounded.VolumeUp,
                label = if (NeviaMute.speaker) "आवाज़ चालू करें" else "आवाज़ बंद करें",
                x = 90.dp,
                modifier = Modifier.align(Alignment.TopCenter)
            ) { NeviaMute.speaker = !NeviaMute.speaker }
        }

        // पन्ने के बिंदु
        Row(
            Modifier.align(Alignment.TopEnd).padding(end = 28.dp, top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(pages.size) { i ->
                Box(
                    Modifier.size(9.dp).clip(CircleShape)
                        .background(if (i == pager.currentPage) NeonPink else DotOff)
                        .border(1.dp, NeonPink, CircleShape)
                )
            }
        }
    }
}

// गहरे काँच जैसा गोल button, पीछे का background दिखता रहता है
@Composable
private fun MuteButton(
    icon: ImageVector,
    label: String,
    x: Dp,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier
            .offset(x = x, y = 11.dp)
            .size(52.dp)
            .clip(CircleShape)
            .background(Color(0x331B0B45))
            .border(2.dp, NeonPink.copy(alpha = 0.6f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = Color(0xFFF4ECFF), modifier = Modifier.size(28.dp))
    }
}
