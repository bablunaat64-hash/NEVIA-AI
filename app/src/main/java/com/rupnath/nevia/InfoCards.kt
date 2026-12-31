package com.rupnath.nevia

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.TrafficStats
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.log10
import kotlin.math.roundToInt

private val Sun = Color(0xFFFFC53D)
private val SunLine = Color(0xFF8A4B00)

@Composable
private fun CardBox(
    modifier: Modifier,
    onClick: () -> Unit,
    value: String,
    label: String,
    picture: DrawScope.() -> Unit
) {
    Column(
        modifier.height(108.dp).homeGlass(24).clickable(onClick = onClick).padding(6.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.size(64.dp, 52.dp), onDraw = picture)
        Text(value, color = Plum, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, color = Plum, fontSize = 11.sp, maxLines = 1)
    }
}

// ---------- मौसम ----------

private class Weather(val temp: Int, val code: Int)

// बार-बार internet से न माँगें, 15 मिनट तक यही
private object WeatherCache {
    var value: Weather? = null
    var time = 0L
}

private fun locationAllowed(context: Context) =
    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private fun loadWeather(context: Context, onDone: (Weather?) -> Unit) {
    NeviaOutside.run(context, "weather here") { answer ->
        // जवाब में "current={...}" वाली लाइन से तापमान पढ़ते हैं
        val weather = runCatching {
            val json = JSONObject(answer.substringAfter("current=").substringBefore('\n'))
            Weather(json.getDouble("temperature_2m").roundToInt(), json.getInt("weather_code"))
        }.getOrNull()
        if (weather != null) {
            WeatherCache.value = weather
            WeatherCache.time = System.currentTimeMillis()
        }
        onDone(weather)
    }
}

private fun weatherName(code: Int, night: Boolean) = when (code) {
    0, 1 -> if (night) "Clear" else "Sunny"
    2, 3 -> "Cloudy"
    45, 48 -> "Fog"
    in 51..67, in 80..82 -> "Rain"
    in 71..77, 85, 86 -> "Snow"
    in 95..99 -> "Storm"
    else -> "Weather"
}

@Composable
fun WeatherCard(modifier: Modifier) {
    val context = LocalContext.current
    var weather by remember { mutableStateOf(WeatherCache.value) }
    var loading by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(locationAllowed(context)) }

    fun refresh() {
        if (loading) return
        loading = true
        loadWeather(context) {
            if (it != null) weather = it
            loading = false
        }
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        allowed = locationAllowed(context)
        if (allowed) refresh()
    }

    LaunchedEffect(allowed) {
        while (allowed) {
            if (System.currentTimeMillis() - WeatherCache.time > 900_000) refresh()
            else weather = WeatherCache.value
            delay(60_000)
        }
    }

    val motion = rememberInfiniteTransition(label = "weather")
    val spin by motion.animateFloat(
        0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "sun"
    )
    val drift by motion.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "cloud"
    )
    val hour = LocalTime.now().hour
    val night = hour >= 19 || hour < 6
    val code = weather?.code ?: 0

    var open by remember { mutableStateOf(false) }
    if (open) WeatherScreen { open = false }

    CardBox(
        modifier,
        onClick = {
            if (allowed) {
                refresh()
                open = true
            }
            else permission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        },
        value = weather?.let { "${it.temp}°C" } ?: "--°",
        label = when {
            !allowed -> "दबाकर चालू करें"
            weather != null -> weatherName(code, night)
            loading -> "Loading..."
            else -> "फिर दबाएँ"
        }
    ) {
        val c = Offset(size.width * 0.4f, size.height * 0.4f)
        val r = size.height * 0.24f
        if (night) {
            drawCircle(Color(0xFFB9B0FF), r, c)
        } else {
            rotate(spin, c) {
                for (i in 0 until 8) rotate(i * 45f, c) {
                    drawLine(
                        Sun, Offset(c.x, c.y - r - 3.dp.toPx()), Offset(c.x, c.y - r - 7.dp.toPx()),
                        3.dp.toPx(), StrokeCap.Round
                    )
                }
            }
            drawCircle(Sun, r, c)
        }
        // हँसता चेहरा
        val eye = 1.6.dp.toPx()
        val face = if (night) Color(0xFF2A1E6B) else SunLine
        drawCircle(face, eye, Offset(c.x - r * 0.35f, c.y - r * 0.2f))
        drawCircle(face, eye, Offset(c.x + r * 0.35f, c.y - r * 0.2f))
        drawArc(
            face, 20f, 140f, false, Offset(c.x - r * 0.45f, c.y - r * 0.35f),
            Size(r * 0.9f, r * 0.8f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
        )
        // बादल
        if (code >= 2) {
            val x = size.width * 0.6f + drift * 3.dp.toPx()
            val y = size.height * 0.68f
            drawCircle(Color.White, size.height * 0.17f, Offset(x - size.width * 0.12f, y))
            drawCircle(Color.White, size.height * 0.24f, Offset(x + size.width * 0.04f, y - size.height * 0.07f))
            drawCircle(Color.White, size.height * 0.16f, Offset(x + size.width * 0.21f, y + size.height * 0.02f))
            drawRoundRect(
                Color.White, Offset(x - size.width * 0.2f, y), Size(size.width * 0.5f, size.height * 0.18f),
                CornerRadius(size.height * 0.09f)
            )
        }
        // बारिश
        if (code in 51..67 || code in 80..99) {
            for (i in 0..2) {
                val x = size.width * (0.5f + i * 0.14f)
                val y = size.height * 0.88f + drift * 2.dp.toPx()
                drawLine(
                    Color(0xFF4C9BFF), Offset(x, y), Offset(x - 2.dp.toPx(), y + 5.dp.toPx()),
                    2.dp.toPx(), StrokeCap.Round
                )
            }
        }
    }
}

// ---------- internet speed ----------

// इस समय आ रहे data की रफ़्तार, अलग से data खर्च नहीं होता
@Composable
private fun rememberSpeed(): Float {
    var mbps by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        var bytes = TrafficStats.getTotalRxBytes()
        var time = SystemClock.elapsedRealtime()
        while (true) {
            delay(1500)
            val newBytes = TrafficStats.getTotalRxBytes()
            val newTime = SystemClock.elapsedRealtime()
            if (bytes >= 0 && newBytes >= bytes && newTime > time) {
                mbps = (newBytes - bytes) * 8f / (newTime - time) / 1000f
            }
            bytes = newBytes
            time = newTime
        }
    }
    return mbps
}

@Composable
fun SpeedCard(modifier: Modifier) {
    val net = rememberNetworkStatus()
    val mbps = rememberSpeed()
    // 0 से 100 Mbps, कम speed पर भी सुई हिले
    val target = (log10(1f + mbps) / 2f).coerceIn(0f, 1f)
    val level by animateFloatAsState(target, tween(800), label = "needle")
    val motion = rememberInfiniteTransition(label = "speed")
    val shake by motion.animateFloat(
        -2f, 2f, infiniteRepeatable(tween(350), RepeatMode.Reverse), label = "shake"
    )
    val value = when {
        net.label == "Offline" -> "Offline"
        mbps >= 10f -> "${mbps.roundToInt()} Mbps"
        mbps >= 1f -> "${(mbps * 10).roundToInt() / 10f} Mbps"
        else -> "${(mbps * 1000).roundToInt()} Kbps"
    }

    var open by remember { mutableStateOf(false) }
    if (open) SpeedScreen { open = false }

    CardBox(
        modifier,
        onClick = { open = true },
        value = value,
        label = if (net.label == "Offline") "Speed" else "${net.label} Speed"
    ) {
        val c = Offset(size.width / 2, size.height * 0.82f)
        val r = size.width * 0.4f
        val corner = Offset(c.x - r, c.y - r)
        val box = Size(r * 2, r * 2)
        drawArc(DeepPink.copy(alpha = 0.22f), 180f, 180f, false, corner, box, style = Stroke(9.dp.toPx()))
        drawArc(DeepPink, 180f, 180f * level, false, corner, box, style = Stroke(9.dp.toPx()))
        for (i in 1..4) rotate(i * 36f, c) {
            drawLine(
                Color.White, Offset(c.x - r - 5.dp.toPx(), c.y), Offset(c.x - r + 5.dp.toPx(), c.y),
                1.5.dp.toPx()
            )
        }
        rotate(180f * level + shake, c) {
            val needle = Path().apply {
                moveTo(c.x - r * 0.85f, c.y)
                lineTo(c.x, c.y - 3.dp.toPx())
                lineTo(c.x, c.y + 3.dp.toPx())
                close()
            }
            drawPath(needle, NeonPink)
        }
        drawCircle(DeepPurple, 5.dp.toPx(), c)
    }
}

// ---------- Memory ----------

private fun notedToday(context: Context): Int {
    val today = LocalDate.now()
    return NeviaMemory.load(context).items.count {
        Instant.ofEpochMilli(it.id).atZone(ZoneId.systemDefault()).toLocalDate() == today
    }
}

@Composable
fun MemoryCard(modifier: Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    var count by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            count = notedToday(context)
            delay(2000)
        }
    }

    val motion = rememberInfiniteTransition(label = "memory")
    val beat by motion.animateFloat(
        0.92f, 1.1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "beat"
    )
    val flow by motion.animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "flow"
    )
    val twinkle by motion.animateFloat(
        0.1f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "twinkle"
    )

    CardBox(modifier, onClick, value = "Memory", label = "$count Noted Today") {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2, h / 2)
        val half = h * 0.3f
        // तारों में बहता करंट
        val dash = floatArrayOf(5.dp.toPx(), 5.dp.toPx())
        val effect = PathEffect.dashPathEffect(dash, -flow * 10.dp.toPx())
        for (i in -1..1) {
            val y = c.y + i * half * 0.6f
            val end = y + i * h * 0.16f
            for (side in listOf(-1f, 1f)) {
                val path = Path().apply {
                    moveTo(c.x + side * half, y)
                    lineTo(c.x + side * (half + w * 0.1f), y)
                    lineTo(c.x + side * (half + w * 0.2f), end)
                }
                drawPath(path, DeepPink, style = Stroke(2.dp.toPx(), pathEffect = effect))
            }
        }
        // धड़कती chip और उसमें दिमाग
        scale(beat, c) {
            drawRoundRect(
                DeepPurple, Offset(c.x - half, c.y - half), Size(half * 2, half * 2),
                CornerRadius(7.dp.toPx())
            )
            drawRoundRect(
                DeepPink, Offset(c.x - half * 0.75f, c.y - half * 0.75f),
                Size(half * 1.5f, half * 1.5f), CornerRadius(5.dp.toPx())
            )
            val r = half * 0.24f
            val line = Stroke(1.5.dp.toPx())
            for (x in listOf(-1f, 1f)) for (y in listOf(-1f, 1f)) {
                drawCircle(Color.White, r, Offset(c.x + x * r * 0.9f, c.y + y * r * 0.8f), style = line)
            }
            drawLine(Color.White, Offset(c.x, c.y - r * 1.7f), Offset(c.x, c.y + r * 1.7f), 1.5.dp.toPx())
        }
        // टिमटिमाते सितारे
        fun star(at: Offset, r: Float, alpha: Float) {
            val path = Path().apply {
                moveTo(at.x, at.y - r)
                quadraticTo(at.x, at.y, at.x + r, at.y)
                quadraticTo(at.x, at.y, at.x, at.y + r)
                quadraticTo(at.x, at.y, at.x - r, at.y)
                quadraticTo(at.x, at.y, at.x, at.y - r)
                close()
            }
            drawPath(path, NeonPink.copy(alpha = alpha))
        }
        star(Offset(w * 0.92f, h * 0.1f), 5.dp.toPx(), twinkle)
        star(Offset(w * 0.08f, h * 0.9f), 4.dp.toPx(), 1.1f - twinkle)
    }
}
