package com.rupnath.nevia

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Home के गहरे रंग
private val cardText = Color(0xFFF4ECFF)
private val cardSoft = Color(0xFFBBA8E0)
private val cardAccent = Color(0xFFFF5CE1)   // pink
private val cardBlue = Color(0xFF2FB4FF)     // blue
private val green = Color(0xFF12B76A)

@Composable
private fun CardBox(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.height(96.dp).homeGlass(24).padding(8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
fun BatteryCard(modifier: Modifier) {
    val context = LocalContext.current
    var percent by remember { mutableStateOf(-1) }
    var charging by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val max = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && max > 0) percent = level * 100 / max
                val state = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = state == BatteryManager.BATTERY_STATUS_CHARGING ||
                    state == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }

    CardBox(modifier) {
        Canvas(Modifier.size(32.dp, 50.dp)) {
            val w = size.width
            val h = size.height
            val top = h * 0.1f
            drawRoundRect(
                cardAccent, Offset(w * 0.3f, 0f), Size(w * 0.4f, top * 1.5f),
                CornerRadius(3.dp.toPx())
            )
            drawRoundRect(
                cardAccent, Offset(0f, top), Size(w, h - top),
                CornerRadius(7.dp.toPx()), style = Stroke(2.5.dp.toPx())
            )
            val gap = 4.dp.toPx()
            val full = h - top - gap * 2
            val fill = full * percent.coerceIn(0, 100) / 100f
            val color = when {
                charging -> green
                percent in 0..20 -> Color(0xFFE5484D)
                else -> cardBlue
            }
            drawRoundRect(
                color, Offset(gap, h - gap - fill), Size(w - gap * 2, fill),
                CornerRadius(3.dp.toPx())
            )
            if (charging) {
                val cy = top + (h - top) / 2
                val s = w * 0.3f
                val bolt = Path().apply {
                    moveTo(w / 2 + s * 0.3f, cy - s * 1.4f)
                    lineTo(w / 2 - s, cy + s * 0.2f)
                    lineTo(w / 2, cy + s * 0.2f)
                    lineTo(w / 2 - s * 0.3f, cy + s * 1.4f)
                    lineTo(w / 2 + s, cy - s * 0.2f)
                    lineTo(w / 2, cy - s * 0.2f)
                    close()
                }
                drawPath(bolt, Color.White)
                drawPath(bolt, Color(0xFF1B0B45), style = Stroke(1.dp.toPx()))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (percent < 0) "--" else "$percent%",
            color = cardText, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun NetworkCard(modifier: Modifier) {
    val net = rememberNetworkStatus()
    val offline = net.label == "Offline"

    CardBox(modifier) {
        Box(Modifier.size(84.dp, 60.dp)) {
            Canvas(Modifier.size(52.dp, 44.dp).align(Alignment.TopCenter)) {
                val faded = cardAccent.copy(alpha = 0.2f)
                fun color(i: Int) = when {
                    net.level < 0 -> cardAccent.copy(alpha = 0.45f)
                    i <= net.level -> cardAccent
                    else -> faded
                }
                if (net.isWifi) {
                    val center = Offset(size.width / 2, size.height * 0.88f)
                    drawCircle(color(1), 4.dp.toPx(), center)
                    for (i in 2..4) {
                        val r = (i - 1) * 11.dp.toPx()
                        drawArc(
                            color(i), 225f, 90f, false,
                            Offset(center.x - r, center.y - r), Size(r * 2, r * 2),
                            style = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                } else {
                    val bar = size.width / 7
                    for (i in 1..4) {
                        val barHeight = size.height * i / 4
                        drawRoundRect(
                            color(i),
                            Offset((i - 1) * bar * 2, size.height - barHeight),
                            Size(bar, barHeight), CornerRadius(bar / 2)
                        )
                    }
                }
            }
            if (offline) {
                Text(
                    "Offline", color = cardSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else {
                // नीचे दाईं तरफ़ गोले में 5G / 4G
                Box(
                    Modifier.align(Alignment.BottomEnd).size(34.dp)
                        .background(Brush.verticalGradient(listOf(Color(0xFF906CEB), Color(0xFF5731D9))), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        net.label, color = Color.White, maxLines = 1,
                        fontSize = if (net.label.length > 2) 9.sp else 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

// एक धड़कन का आकार (x: 0 से 1, y: -1 से 1)
private val beat = listOf(
    0f to 0f, 0.3f to 0f, 0.4f to 0.35f, 0.5f to -1f,
    0.6f to 0.8f, 0.7f to 0f, 1f to 0f
)

private fun ecg(t: Float): Float {
    val i = beat.indexOfFirst { it.first >= t }.coerceAtLeast(1)
    val (x1, y1) = beat[i - 1]
    val (x2, y2) = beat[i]
    return y1 + (y2 - y1) * (t - x1) / (x2 - x1)
}

@Composable
fun PulseCard(modifier: Modifier) {
    val motion = rememberInfiniteTransition(label = "pulse")
    val heart by motion.animateFloat(
        0.88f, 1.12f,
        infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "heart"
    )
    val angle by motion.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(2500, easing = LinearEasing)), label = "ring"
    )
    val move by motion.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "ecg"
    )

    CardBox(modifier) {
        Canvas(Modifier.size(70.dp, 46.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2
            scale(heart, Offset(cx, h * 0.45f)) {
                val path = Path().apply {
                    moveTo(cx, h * 0.8f)
                    cubicTo(cx - w * 0.38f, h * 0.45f, cx - w * 0.22f, -h * 0.05f, cx, h * 0.25f)
                    cubicTo(cx + w * 0.22f, -h * 0.05f, cx + w * 0.38f, h * 0.45f, cx, h * 0.8f)
                    close()
                }
                drawPath(path, cardAccent)
            }
            drawArc(
                cardBlue, angle, 270f, false,
                Offset(0f, h * 0.55f), Size(w, h * 0.4f),
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            val period = size.width / 2
            val path = Path()
            var x = 0f
            while (x <= size.width) {
                val y = size.height / 2 + ecg((x / period + move) % 1f) * size.height * 0.45f
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += 2f
            }
            drawPath(
                path, cardAccent,
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
