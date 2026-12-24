package com.rupnath.nevia

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Screen बंद होने पर भी चलता जवाब याद रहे
private object CreateState {
    var busy by mutableStateOf(false)
    var version by mutableStateOf(0)
    var live by mutableStateOf("")
    var building by mutableStateOf(false)
    var lastImage: ByteArray? = null
    var lastType = "image/jpeg"
}

// Live से आई website की बात यहाँ रखी जाती है
object CreateRequest {
    var pending: String? = null
}

private const val MAX_IMAGE = 4 * 1024 * 1024

@Composable
fun CreateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var image by remember { mutableStateOf<Uri?>(null) }
    var opened by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf(false) }
    val files = remember(CreateState.version) { NeviaCoder.files() }
    val messages = remember(CreateState.version) { NeviaCoder.messages() }

    val listState = rememberLazyListState()
    val dragged by listState.interactionSource.collectIsDraggedAsState()
    var follow by remember { mutableStateOf(true) }

    // आप ऊपर पढ़ रहे हों तो screen नीचे नहीं खींचते
    LaunchedEffect(dragged) {
        follow = if (dragged) false else !listState.canScrollForward
    }
    LaunchedEffect(messages.size, CreateState.live, CreateState.building, follow, preview, opened) {
        if (follow && messages.isNotEmpty()) listState.scrollToItem(messages.size + 3)
    }

    // पिछला project वापस लाना
    LaunchedEffect(Unit) {
        NeviaCoder.load(context)
        CreateState.version++
    }

    fun toast(message: String) =
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) image = uri
    }

    fun start(key: String, request: String, bytes: ByteArray?, type: String) {
        CreateState.busy = true
        CreateState.live = ""
        CreateState.building = false
        CreateState.lastImage = bytes
        CreateState.lastType = type
        follow = true

        fun finished() {
            CreateState.busy = false
            CreateState.live = ""
            CreateState.building = false
            CreateState.version++
        }

        NeviaCoder.send(
            key, request, bytes, type,
            onText = { text, building ->
                CreateState.live = text
                CreateState.building = building
            },
            onDone = { finished() },
            onError = { finished() }
        )
        CreateState.version++
    }

    // Live से आई नई website: पुरानी को Files में रखकर शुरू करते हैं
    fun startFromLive(request: String) {
        if (CreateState.busy) {
            toast("पहली website अभी बन रही है, बाद में बोलिए")
            return
        }
        val key = NeviaKey.load(context)
        if (key == null) {
            toast("पहले Gemini key डालें")
            return
        }
        val old = NeviaCoder.files()
        if (old.isNotEmpty()) {
            val saved = old.count { NeviaFiles.save(context, it.key, it.value) != null }
            if (saved < old.size) {
                toast("पुरानी website save नहीं हुई, इसलिए नई शुरू नहीं की")
                input = request
                return
            }
            toast("पुरानी website Files में save हुई")
            NeviaCoder.reset()
        }
        opened = null
        start(key, request, null, "image/jpeg")
    }

    fun send() {
        val request = input.trim()
        if (request.isEmpty() || CreateState.busy) return
        val key = NeviaKey.load(context)
        if (key == null) {
            toast("पहले Gemini key डालें")
            return
        }
        var bytes: ByteArray? = null
        var type = "image/jpeg"
        image?.let { uri ->
            bytes = try {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (e: Exception) {
                null
            }
            type = context.contentResolver.getType(uri) ?: type
            if (bytes == null || bytes!!.size > MAX_IMAGE) {
                toast("Image नहीं जुड़ी, 4 MB से छोटी चुनें")
                image = null
                return
            }
        }
        input = ""
        image = null
        start(key, request, bytes, type)
    }

    fun retry() {
        if (CreateState.busy) return
        val key = NeviaKey.load(context)
        if (key == null) {
            toast("पहले Gemini key डालें")
            return
        }
        val question = NeviaCoder.dropFailed() ?: return
        start(key, question, CreateState.lastImage, CreateState.lastType)
    }

    fun regenerate() {
        if (CreateState.busy) return
        val key = NeviaKey.load(context)
        if (key == null) {
            toast("पहले Gemini key डालें")
            return
        }
        val question = NeviaCoder.dropLast() ?: return
        start(key, question, CreateState.lastImage, CreateState.lastType)
    }

    // Save और Download दोनों NEVIA के Files में रखते हैं
    fun saveAll() {
        if (files.isEmpty()) {
            toast("अभी कोई file नहीं बनी")
            return
        }
        val saved = files.count { NeviaFiles.save(context, it.key, it.value) != null }
        toast("$saved file Files में save हुई")
    }

    // Live से कोई बात आई हो तो अपने आप बनाना शुरू
    LaunchedEffect(Unit) {
        val asked = CreateRequest.pending ?: return@LaunchedEffect
        CreateRequest.pending = null
        NeviaCoder.load(context)
        startFromLive(asked)
    }

    if (preview) {
        PreviewScreen(files, onBack = { preview = false })
        return
    }

    BackHandler { if (opened != null) opened = null else onBack() }

    val resultCard: @Composable (List<String>) -> Unit = { features ->
        CreateResultCard(
            files, features,
            onPreview = { preview = true },
            onDownload = { saveAll() },
            onOpen = { opened = it }
        )
    }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding()
            .imePadding().padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "पीछे") {
                if (opened != null) opened = null else onBack()
            }
            Text(
                opened ?: "Create",
                color = Plum, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            RoundButton(Icons.Rounded.PlayArrow, "Preview") { preview = true }
            Spacer(Modifier.width(8.dp))
            RoundButton(Icons.Rounded.Save, "Save") { saveAll() }
            Spacer(Modifier.width(8.dp))
            RoundButton(Icons.Rounded.Add, "नया project") {
                if (!CreateState.busy) {
                    NeviaCoder.reset()
                    CreateState.lastImage = null
                    CreateState.version++
                    opened = null
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        val code = opened?.let { files[it] }
        if (code != null) {
            // सिर्फ़ देखने के लिए, यहाँ edit नहीं होता
            Box(
                Modifier.fillMaxWidth().weight(1f).glass(20)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState()).padding(14.dp)
            ) {
                Text(code, color = Plum, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        } else {
            val cardAt = messages.indexOfLast { it.files.isNotEmpty() }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item { Text("बताइए क्या बनाना है?", color = SoftText) }
                }
                // पहले से बने project का card
                if (cardAt < 0 && files.isNotEmpty()) {
                    item { AiMessage("आपका पिछला project", card = { resultCard(emptyList()) }) }
                }
                itemsIndexed(messages) { index, message ->
                    if (message.fromUser) {
                        UserMessage(message, onEdit = { input = message.text })
                    } else {
                        val last = index == messages.lastIndex
                        AiMessage(
                            text = message.text,
                            time = message.time,
                            error = message.error,
                            onRetry = if (last) ({ retry() }) else null,
                            onRegenerate = if (last && message.error.isEmpty() && !CreateState.busy)
                                ({ regenerate() }) else null,
                            card = { if (index == cardAt) resultCard(message.features) }
                        )
                    }
                }
                if (CreateState.busy) {
                    item {
                        AiMessage(
                            text = CreateState.live,
                            typing = true,
                            building = CreateState.building
                        )
                    }
                }
                item { Spacer(Modifier.height(1.dp)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (image != null) {
            Text(
                "Image जुड़ी है (हटाने के लिए दबाएँ)",
                color = SoftText, fontSize = 12.sp,
                modifier = Modifier.clickable { image = null }.padding(4.dp)
            )
        }
        CreateInputBar(input, { input = it }, { picker.launch(arrayOf("image/*")) }, { send() })
    }
}
