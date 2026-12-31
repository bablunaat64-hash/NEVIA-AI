package com.rupnath.nevia

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun FullScreen(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        val theme = NeviaTheme.current
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(theme.cardTop, theme.background)))
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "←  $title", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(vertical = 8.dp)
            )
            content()
        }
    }
}

@Composable
private fun Stats(vararg items: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (label, value) ->
            Column(Modifier.weight(1f).homeGlass(20).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, color = Plum, fontSize = 12.sp)
                Text(value, color = Plum, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun sky(code: Int) = when (code) {
    0, 1 -> "☀️" to "धूप / साफ़"
    2, 3 -> "☁️" to "बादल"
    45, 48 -> "🌫️" to "कोहरा"
    in 51..67, in 80..82 -> "🌧️" to "बारिश"
    in 71..77, 85, 86 -> "❄️" to "बर्फ़"
    in 95..99 -> "⛈️" to "तूफ़ान"
    else -> "🌡️" to "मौसम"
}

private fun part(answer: String, key: String) =
    JSONObject(answer.substringAfter("$key=").substringBefore('\n'))

@Composable
fun WeatherScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    var answer by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { NeviaOutside.run(context, "weather here") { answer = it } }
    val beat by rememberInfiniteTransition(label = "sky").animateFloat(
        0.9f, 1.1f, infiniteRepeatable(tween(1500), RepeatMode.Reverse), label = "beat"
    )

    FullScreen("मौसम", onClose) {
        val data = remember(answer) {
            runCatching {
                Triple(part(answer, "current"), part(answer, "next_12_hours"), part(answer, "next_7_days"))
            }.getOrNull()
        }
        if (data == null) {
            Text(answer.ifEmpty { "मौसम ला रही हूँ..." }, color = Plum, textAlign = TextAlign.Center)
            return@FullScreen
        }
        val (now, hours, days) = data
        val code = now.optInt("weather_code")
        Text(sky(code).first, fontSize = (84 * beat).sp)
        Text("${now.optDouble("temperature_2m").roundToInt()}°C", color = Plum, fontSize = 60.sp, fontWeight = FontWeight.ExtraBold)
        Text("${sky(code).second} · महसूस ${now.optDouble("apparent_temperature").roundToInt()}°C", color = Plum)
        Stats(
            "नमी" to "${now.optInt("relative_humidity_2m")}%",
            "हवा" to "${now.optDouble("wind_speed_10m").roundToInt()} km/h",
            "बारिश" to "${hours.optJSONArray("precipitation_probability")?.optInt(0) ?: 0}%"
        )
        Text("आने वाले घंटे", color = Plum, fontWeight = FontWeight.Bold)
        Stats(*listOf(0, 3, 6, 9).map {
            val time = hours.optJSONArray("time")?.optString(it).orEmpty().substringAfter('T')
            time to "${hours.optJSONArray("temperature_2m")?.optDouble(it)?.roundToInt() ?: 0}°"
        }.toTypedArray())
        Text("7 दिन", color = Plum, fontWeight = FontWeight.Bold)
        Column(Modifier.fillMaxWidth().homeGlass(22).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val dates = days.getJSONArray("time")
            for (i in 0 until dates.length()) {
                val day = LocalDate.parse(dates.getString(i)).dayOfWeek.getDisplayName(TextStyle.FULL, Locale("hi", "IN"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (i == 0) "आज" else day, color = Plum, modifier = Modifier.weight(1f))
                    Text(sky(days.getJSONArray("weather_code").getInt(i)).first, modifier = Modifier.weight(1f))
                    Text(
                        "${days.getJSONArray("temperature_2m_max").getDouble(i).roundToInt()}° / " +
                            "${days.getJSONArray("temperature_2m_min").getDouble(i).roundToInt()}°",
                        color = Plum, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Text("Weather data by Open-Meteo.com", color = SoftText, fontSize = 11.sp)
    }
}

private const val SERVER = "https://speed.cloudflare.com"

private fun open(path: String) = (URL(SERVER + path).openConnection() as HttpURLConnection).apply {
    connectTimeout = 10000
    readTimeout = 10000
    useCaches = false
}

private fun mbps(bytes: Long, start: Long) =
    bytes * 8f / ((System.nanoTime() - start) / 1e9f) / 1_000_000f

private fun pingTest(): Long = (1..3).minOf {
    val start = System.nanoTime()
    open("/__down?bytes=0").inputStream.use { it.readBytes() }
    (System.nanoTime() - start) / 1_000_000
}

// ज़्यादा से ज़्यादा 10 MB या लगभग 8 सेकंड
private fun downloadTest(onSpeed: (Float) -> Unit): Float {
    val input = open("/__down?bytes=10000000").inputStream
    val start = System.nanoTime()
    val buffer = ByteArray(16384)
    var total = 0L
    input.use {
        while (System.nanoTime() - start < 8_000_000_000L) {
            val n = it.read(buffer)
            if (n < 0) break
            total += n
            onSpeed(mbps(total, start))
        }
    }
    return mbps(total, start)
}

// 2 MB भेजकर
private fun uploadTest(): Float {
    val data = ByteArray(2_000_000)
    val connection = open("/__up")
    connection.requestMethod = "POST"
    connection.doOutput = true
    connection.setFixedLengthStreamingMode(data.size)
    val start = System.nanoTime()
    connection.outputStream.use { it.write(data) }
    check(connection.responseCode == 200)
    return mbps(data.size.toLong(), start)
}

private fun one(value: Float) = if (value < 0) "--" else String.format(Locale.US, "%.1f", value)

@Composable
fun SpeedScreen(onClose: () -> Unit) {
    val net = rememberNetworkStatus()
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf(-1f) }
    var down by remember { mutableStateOf(-1f) }
    var up by remember { mutableStateOf(-1f) }
    var ping by remember { mutableStateOf(-1L) }
    var problem by remember { mutableStateOf("") }
    val spin by rememberInfiniteTransition(label = "meter").animateFloat(
        0f, 360f, infiniteRepeatable(tween(2500, easing = LinearEasing)), label = "spin"
    )

    fun start() {
        if (running) return
        running = true
        problem = ""
        live = -1f
        down = -1f
        up = -1f
        ping = -1L
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ping = pingTest()
                    down = downloadTest { live = it }
                    up = uploadTest()
                }
            } catch (e: Exception) {
                problem = "Test पूरा नहीं हुआ। Internet check कीजिए"
            }
            running = false
        }
    }

    FullScreen("Internet Speed", onClose) {
        Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
            val colors = listOf(Color.Transparent, DeepPink, NeonPink, Color.Transparent)
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                drawCircle(DeepPink.copy(alpha = 0.2f), style = Stroke(16.dp.toPx()))
                rotate(if (running) spin * 2 else spin) {
                    drawArc(Brush.sweepGradient(colors), 0f, 360f, false, style = Stroke(16.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(one(if (down >= 0) down else live), color = Plum, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
                Text("Mbps download", color = Plum, fontSize = 13.sp)
            }
        }
        Stats(
            "Download" to one(down),
            "Upload" to one(up),
            "Ping" to if (ping < 0) "--" else "$ping ms"
        )
        Stats("Network" to if (net.isWifi) "Wi-Fi" else net.label)
        Text(
            if (running) "Test चल रहा है..." else "Test शुरू करें",
            color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(DeepPurple, DeepPink)), androidx.compose.foundation.shape.CircleShape)
                .clickable(enabled = !running) { start() }.padding(16.dp)
        )
        Text(problem.ifEmpty { "हर test में लगभग 12 MB तक data खर्च होता है" }, color = SoftText, fontSize = 12.sp)
    }
}
