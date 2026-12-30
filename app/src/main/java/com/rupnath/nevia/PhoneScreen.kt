package com.rupnath.nevia

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class PhoneApp(val name: String, val icon: ImageBitmap, val game: Boolean)

private class PhoneData(
    val apps: List<PhoneApp>,            // download किए हुए ऐप
    val top: List<Pair<PhoneApp, Long>>, // इस हफ़्ते के 3, मिनट के साथ
    val game: PhoneApp?,
    val access: Boolean
)

private class Placed(
    val index: Int,
    val x: Float,
    val y: Float,
    val depth: Float,
    val ease: Float
)

@Suppress("DEPRECATION")
private fun loadPhone(context: Context): PhoneData {
    val pm = context.packageManager
    val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val homes = pm.queryIntentActivities(home, 0).map { it.activityInfo.packageName }.toSet()

    val infos = pm.queryIntentActivities(launch, 0)
        .map { it.activityInfo.applicationInfo }
        .distinctBy { it.packageName }
        .filter { it.packageName != context.packageName && it.packageName !in homes }

    val all = infos.associate { info ->
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val drawable = pm.getApplicationIcon(info)
        drawable.setBounds(0, 0, 96, 96)
        drawable.draw(android.graphics.Canvas(bitmap))
        val game = info.category == ApplicationInfo.CATEGORY_GAME ||
            info.flags and ApplicationInfo.FLAG_IS_GAME != 0
        info.packageName to PhoneApp(pm.getApplicationLabel(info).toString(), bitmap.asImageBitmap(), game)
    }
    val downloaded = infos.filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
        .mapNotNull { all[it.packageName] }

    val access = NeviaUsage.hasAccess(context)
    var used = emptyList<Pair<PhoneApp, Long>>()
    if (access) {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        used = usm.queryAndAggregateUsageStats(now - 7L * 24 * 60 * 60 * 1000, now).values
            .filter { it.totalTimeInForeground >= 60000 }
            .sortedByDescending { it.totalTimeInForeground }
            .mapNotNull { s -> all[s.packageName]?.let { it to s.totalTimeInForeground / 60000 } }
    }
    val game = used.firstOrNull { it.first.game }?.first ?: downloaded.firstOrNull { it.game }
    return PhoneData(downloaded, used.take(3), game, access)
}

private fun gb(bytes: Long) = "%.1f GB".format(bytes / 1073741824.0)

private fun timeText(minutes: Long) =
    if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"

private fun beep(context: Context) {
    val id = context.resources.getIdentifier("beep", "raw", context.packageName)
    if (id == 0) return
    MediaPlayer.create(context, id)?.apply {
        setOnCompletionListener { release() }
        start()
    }
}

/** stage: 0 apps, 1 गिनती, 2 top 3, 3 सबसे पसंदीदा, 4 game, 5 phone */
@Composable
fun PhoneScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<PhoneData?>(null) }
    var speaking by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf("") }
    var run by remember { mutableIntStateOf(0) }    // रुकने के बाद दोबारा चलाने के लिए
    var finished by remember { mutableStateOf(false) }
    val time = rememberIntroTime()
    val appear = remember { Animatable(0f) }        // icons का ज़ूम होकर आना
    val gather = remember { Animatable(0f) }        // icons का बिंदी में समाना

    LaunchedEffect(refresh) {
        data = withContext(Dispatchers.IO) { loadPhone(context) }
    }

    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                NeviaVoice.stop()
                speaking = false
            }
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh++
                run++
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            NeviaVoice.stop()
        }
    }
    LaunchedEffect(muted) {
        if (muted) {
            NeviaVoice.stop()
            speaking = false
        }
    }

    // Icons का ज़ूम और beep
    LaunchedEffect(data?.apps?.size) {
        val d = data ?: return@LaunchedEffect
        if (d.apps.isEmpty()) return@LaunchedEffect
        launch {
            appear.animateTo(1f, tween(d.apps.size * 120 + 900, easing = LinearEasing))
        }
        d.apps.indices.forEach { _ ->
            if (!muted) beep(context)
            delay(120L)
        }
    }

    // Stage 2 पर जाते ही icons बिंदी में समाएँ
    LaunchedEffect(stage) {
        if (stage >= 2 && gather.value < 1f) gather.animateTo(1f, tween(900))
    }

    KeyMusic(muted, if (speaking) 0.18f else 0.6f, R.raw.apps_music)

    val info = data
    val best = info?.top?.firstOrNull()?.first

    // Gemini की आवाज़। दो-दो lines साथ, ताकि free limit कम खर्च हो
    LaunchedEffect(info != null, info?.top?.isEmpty(), run) {
        val d = info ?: return@LaunchedEffect
        val key = NeviaKey.load(context)

        suspend fun say(first: String, second: String?, secondStage: Int) {
            var started = false
            var done = muted || key == null
            if (!done && key != null) {
                NeviaVoice.speak(
                    context, key, if (second == null) first else "$first $second",
                    onStart = {
                        started = true
                        speaking = true
                    },
                    onDone = { done = true },
                    onError = {
                        voiceError = it
                        done = true
                    }
                )
            }
            var left = 200
            while (!started && !done && left-- > 0) delay(100)
            if (second != null) {
                delay(if (started) first.length * 75L else 3500L)
                stage = secondStage
            }
            left = 300
            while (!done && !muted && left-- > 0) delay(100)
            speaking = false
            delay(if (started) 1500L else 3500L)
        }

        if (stage <= 1) {
            stage = 0
            say(
                "वाह बॉस! आपके फ़ोन में तो इतने सारे ऐप हैं।",
                "आपने कुल ${d.apps.size} ऐप डाउनलोड किए हैं।", 1
            )
            stage = 2
        }
        if (stage <= 3) {
            // top ऐप न मिलें तो button का इंतज़ार
            if (d.top.isEmpty()) return@LaunchedEffect
            stage = 2
            say(
                "इस हफ़्ते आपने ये ऐप सबसे ज़्यादा चलाए: ${d.top.joinToString(", ") { it.first.name }}।",
                "ओह! तो आप सबसे ज़्यादा ${d.top.first().first.name} चलाते हैं।", 3
            )
            stage = 4
        }
        val phone = "अब देखती हूँ आपका फ़ोन कैसा है। ये है ${NeviaDeviceInfo.model()}।"
        if (stage == 4 && d.game != null) {
            say("ओह! तो आपको गेमिंग पसंद है। मुझे ${d.game.name} दिख रहा है।", phone, 5)
        } else {
            stage = 5
            say(phone, null, 5)
        }
        finished = true
    }

    // सब बोल जाने के बाद अपने आप Welcome
    LaunchedEffect(finished) {
        if (finished) {
            delay(800L)
            onDone()
        }
    }

    KeySpaceBackground(stage == 5) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                KeyMuteButton(muted, SpaceText) { muted = !muted }
            }
            val caption = when {
                info == null -> "Looking at your apps..."
                stage == 0 -> "Boss, look at all your apps!"
                stage == 1 -> "You have ${info.apps.size} downloaded apps."
                stage == 2 && info.top.isEmpty() ->
                    if (info.access) "Not enough app usage to show yet." else "I need Usage access to see your top apps."
                stage == 2 -> "Your most used apps this week."
                stage == 3 -> "Oh, you love ${best?.name.orEmpty()} the most!"
                stage == 4 -> "Oh, you like gaming! I see ${info.game?.name.orEmpty()}."
                else -> "Now let me check your phone."
            }
            Text(
                caption,
                color = SpaceText,
                fontSize = 26.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (info != null) {
                    if (stage <= 1 || gather.value < 1f) {
                        AppGlobe(
                            apps = info.apps,
                            appear = { appear.value },
                            gather = { gather.value },
                            time = { time.value }
                        )
                    }
                    when (stage) {
                        1 -> Text(
                            "${info.apps.size}",
                            color = Color.White,
                            fontSize = 84.sp,
                            fontWeight = FontWeight.Bold
                        )
                        2 -> Column(Modifier.verticalScroll(rememberScrollState())) {
                            info.top.forEachIndexed { i, (app, minutes) ->
                                PhoneCard {
                                    Text("${i + 1}", color = SpacePink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(12.dp))
                                    Image(app.icon, null, Modifier.size(46.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text(app.name, color = SpaceText, fontSize = 16.sp, modifier = Modifier.weight(1f))
                                    Text(timeText(minutes), color = SpaceSoft, fontSize = 14.sp)
                                }
                            }
                        }
                        3, 4 -> {
                            val app = if (stage == 3) best else info.game
                            if (app != null) Image(app.icon, app.name, Modifier.size(170.dp))
                        }
                        5 -> PhoneDetails()
                    }
                }
            }

            if (stage == 2 && info != null && info.top.isEmpty()) {
                if (!info.access) {
                    KeyPill("Turn on Usage access", phoneFill) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        } catch (e: Exception) {
                            stage = 4
                            run++
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                KeyPill("Continue", phoneFill) {
                    stage = if (info.game != null) 4 else 5
                    run++
                }
            }
            if (voiceError.isNotEmpty()) Text(voiceError, color = SpaceSoft, fontSize = 12.sp)
            Spacer(Modifier.height(20.dp))
        }
    }
}

private val phoneFill
    get() = Brush.horizontalGradient(listOf(Color(0xFFC800F0), Color(0xFF5A10E0), Color(0xFF0090FF)))

/** सारे ऐप के icons अलग-अलग गोल रास्तों (rings) पर घूमते हुए */
@Composable
private fun AppGlobe(
    apps: List<PhoneApp>,
    appear: () -> Float,
    gather: () -> Float,
    time: () -> Float
) {
    Canvas(Modifier.fillMaxSize()) {
        val count = apps.size
        if (count == 0) return@Canvas
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(size.width, size.height) * 0.46f
        val rings = minOf(6, maxOf(1, (count + 7) / 8))
        val side = (if (count > 30) 30.dp else 40.dp).toPx()
        val totalMs = count * 120f + 900f
        val appearMs = appear() * totalMs
        val g = gather()
        val t = time()

        // बीच की चमकती बिंदी, धीरे-धीरे बड़ी होती हुई
        val dot = (appearMs / 800f).coerceIn(0f, 1f)
        val glowR = 70.dp.toPx() * (0.4f + 0.6f * dot)
        drawCircle(
            Brush.radialGradient(listOf(SpacePink.copy(alpha = 0.7f * dot), Color.Transparent), Offset(cx, cy), glowR),
            glowR,
            Offset(cx, cy)
        )
        drawCircle(Color.White, 6.dp.toPx() * dot, Offset(cx, cy))

        // पतले गोल रास्ते
        for (r in 0 until rings) {
            val rr = maxR * (0.3f + 0.7f * (r + 1f) / rings)
            drawCircle(SpacePurple, rr, Offset(cx, cy), alpha = 0.25f, style = Stroke(1.dp.toPx()))
        }

        val placed = apps.indices.map { i ->
            val r = i % rings
            val slot = i / rings
            val perRing = (count - r + rings - 1) / rings
            val rr = maxR * (0.3f + 0.7f * (r + 1f) / rings)
            val dir = if (r % 2 == 0) 1f else -1f
            val angle = slot * (2f * PI.toFloat() / perRing) + dir * t * (0.10f + 0.04f * r) + r * 0.7f
            val ex = cx + cos(angle) * rr
            val ey = cy + sin(angle) * rr * 0.82f
            val p = ((appearMs - i * 120f) / 900f).coerceIn(0f, 1f)
            val ease = 1f - (1f - p) * (1f - p) * (1f - p)
            val pull = ease * (1f - g)
            Placed(
                index = i,
                x = cx + (ex - cx) * pull,
                y = cy + (ey - cy) * pull,
                depth = (sin(angle) + 1f) / 2f,
                ease = pull
            )
        }

        placed.sortedBy { it.depth }.forEach { p ->
            if (p.ease <= 0.01f) return@forEach
            val s = side * (0.6f + 0.4f * p.depth) * p.ease.coerceAtLeast(0.2f)
            drawImage(
                apps[p.index].icon,
                dstOffset = IntOffset((p.x - s / 2f).toInt(), (p.y - s / 2f).toInt()),
                dstSize = IntSize(s.toInt().coerceAtLeast(1), s.toInt().coerceAtLeast(1)),
                alpha = (0.25f + 0.75f * p.depth) * p.ease.coerceIn(0f, 1f)
            )
        }
    }
}

@Composable
private fun PhoneCard(content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(SpaceCard)
            .border(1.dp, SpacePurple, shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun PhoneDetails() {
    val context = LocalContext.current
    val memory = remember {
        ActivityManager.MemoryInfo().also {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it)
        }
    }
    val disk = remember { StatFs(Environment.getDataDirectory().path) }
    val time = rememberIntroTime()

    @Composable
    fun meter(title: String, free: Long, total: Long) {
        val used = (total - free).toFloat() / total.coerceAtLeast(1L)
        PhoneCard {
            Column(Modifier.weight(1f)) {
                Text(title, color = SpaceText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("${gb(free)} free of ${gb(total)}", color = SpaceSoft, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x44FFFFFF))) {
                    Box(
                        Modifier
                            .fillMaxWidth(used * (time.value / 1.5f).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(SpacePink, SpaceBlue)))
                    )
                }
            }
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        PhoneCard {
            Column {
                Text(NeviaDeviceInfo.model(), color = SpaceText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Android ${android.os.Build.VERSION.RELEASE}", color = SpaceSoft, fontSize = 13.sp)
            }
        }
        meter("RAM", memory.availMem, memory.totalMem)
        meter("Storage", disk.availableBytes, disk.totalBytes)
    }
}
