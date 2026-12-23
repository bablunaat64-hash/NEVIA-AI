package com.rupnath.nevia

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

// Screen बंद होने पर भी बातचीत याद रहे
private object CreateState {
    val log = mutableStateListOf<String>()
    var busy by mutableStateOf(false)
    var version by mutableStateOf(0)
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

    // पिछला project वापस लाना
    LaunchedEffect(Unit) {
        NeviaCoder.load(context)
        if (CreateState.log.isEmpty()) {
            NeviaCoder.history().forEach { CreateState.log.add("आप: $it") }
        }
        CreateState.version++
    }

    fun toast(message: String) =
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) image = uri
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
        CreateState.busy = true
        CreateState.log.add("आप: $request")
        NeviaCoder.ask(
            key,
            request,
            bytes,
            type,
            onDone = {
                CreateState.busy = false
                CreateState.version++
                CreateState.log.add("NEVIA: $it")
            },
            onError = {
                CreateState.busy = false
                CreateState.log.add("NEVIA: $it")
            }
        )
    }

    fun saveAll() {
        if (files.isEmpty()) {
            toast("अभी कोई file नहीं बनी")
            return
        }
        val saved = files.count { NeviaFiles.save(context, it.key, it.value) != null }
        toast("$saved file Files में save हुई")
    }

    if (preview) {
        PreviewScreen(files, onBack = { preview = false })
        return
    }

    BackHandler { if (opened != null) opened = null else onBack() }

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
                    CreateState.log.clear()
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
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (CreateState.log.isEmpty()) {
                    item { Text("बताइए क्या बनाना है?", color = SoftText) }
                }
                items(CreateState.log) { line ->
                    Box(Modifier.fillMaxWidth().glass(16).padding(12.dp)) {
                        Text(line, color = Plum, fontSize = 14.sp)
                    }
                }
                if (CreateState.busy) {
                    item { Text("Code बन रहा है...", color = SoftText) }
                }
                items(files.keys.toList()) { name ->
                    Box(
                        Modifier.fillMaxWidth().glass(16)
                            .clickable { opened = name }.padding(12.dp)
                    ) {
                        Text("📄 $name", color = DeepPink, fontWeight = FontWeight.Bold)
                    }
                }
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
        ChatBar(input, { input = it }, { picker.launch(arrayOf("image/*")) }, { send() })
    }
}
