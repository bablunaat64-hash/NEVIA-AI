package com.rupnath.nevia

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// नया menu जोड़ना हो तो इस list में जोड़ें (हर पन्ने पर 4)
private val navItems = listOf(
    MenuItem("Home", Icons.Rounded.Home),
    MenuItem("Assistant", Icons.Rounded.SmartToy),
    MenuItem("Create", Icons.Rounded.Code),
    MenuItem("Files", Icons.Rounded.Folder),
    MenuItem("Scan", Icons.Rounded.CenterFocusStrong),
    MenuItem("Yaadein", Icons.Rounded.Psychology),
    MenuItem("Chat", Icons.Rounded.Forum),
    MenuItem("Settings", Icons.Rounded.Settings)
)

@Composable
fun NeviaNavBar(onMic: () -> Unit, onSoon: (String) -> Unit) {
    val pages = navItems.chunked(4)
    val pager = rememberPagerState(pageCount = { pages.size })

    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .padding(top = 22.dp)
                .fillMaxWidth()
                .drawBehind {
                    val w = size.width
                    val top = 16.dp.toPx()
                    val round = 48.dp.toPx()
                    // ऊपर का गोल किनारा
                    fun edge() = Path().apply {
                        moveTo(0f, top + round)
                        quadraticBezierTo(0f, top, round, top * 0.7f)
                        quadraticBezierTo(w / 2f, -top * 0.7f, w - round, top * 0.7f)
                        quadraticBezierTo(w, top, w, top + round)
                    }
                    val fill = edge().apply {
                        lineTo(w, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(fill, Brush.verticalGradient(listOf(Color.White, Color(0xFFECEAFF))))
                    drawPath(edge(), DeepPink.copy(alpha = 0.18f), style = Stroke(8.dp.toPx()))
                    drawPath(edge(), CardBorder, style = Stroke(2.dp.toPx()))
                }
                .navigationBarsPadding()
                .height(76.dp)
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Row(
                    Modifier.fillMaxSize().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages[page].forEachIndexed { index, item ->
                        // बीच में mic की जगह
                        if (index == 2) Spacer(Modifier.width(72.dp))
                        NavItem(item.icon, item.label, false) {
                            if (item.label != "Home") onSoon(item.label)
                        }
                    }
                }
            }
        }

        // Mic हमेशा बीच में
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(74.dp)
                .shadow(14.dp, CircleShape, ambientColor = NeonPink, spotColor = NeonPink)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF9A22F0), DeepPurple)))
                .border(3.dp, Color.White, CircleShape)
                .clickable(onClick = onMic),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Mic, "Mic", tint = Color.White, modifier = Modifier.size(36.dp))
        }

        // पन्ने के बिंदु
        Row(
            Modifier.align(Alignment.TopEnd).padding(end = 28.dp, top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(pages.size) { i ->
                Box(
                    Modifier.size(9.dp).clip(CircleShape)
                        .background(if (i == pager.currentPage) DeepPink else SoftPink)
                        .border(1.dp, DeepPink, CircleShape)
                )
            }
        }
    }
}
