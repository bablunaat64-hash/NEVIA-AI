package com.rupnath.nevia

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val textTypes = setOf(
    "txt", "md", "kt", "kts", "java", "xml", "json", "html", "htm",
    "css", "js", "py", "yml", "yaml", "csv", "gradle", "properties"
)

@Composable
fun FilesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf(NeviaFiles.list(context)) }
    var opened by remember { mutableStateOf<File?>(null) }
    var deleting by remember { mutableStateOf<File?>(null) }
    var exporting by remember { mutableStateOf<File?>(null) }

    fun toast(message: String) =
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        scope.launch {
            val failed = withContext(Dispatchers.IO) {
                uris.count { NeviaFiles.importFile(context, it) == null }
            }
            files = NeviaFiles.list(context)
            if (failed > 0) toast("$failed file upload नहीं हो पाई")
        }
    }

    // चुनी हुई जगह (जैसे Downloads) पर file की copy
    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val source = exporting
        exporting = null
        if (uri != null && source != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            source.inputStream().use { it.copyTo(out) }
                            true
                        } ?: false
                    } catch (e: Exception) {
                        false
                    }
                }
                toast(if (saved) "फ़ोन में save हो गई" else "File save नहीं हुई")
            }
        }
    }

    BackHandler { if (opened != null) opened = null else onBack() }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding().padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "पीछे") {
                if (opened != null) opened = null else onBack()
            }
            Text(
                opened?.name ?: "Files",
                color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            if (opened == null) {
                RoundButton(Icons.Rounded.UploadFile, "Upload") {
                    picker.launch(arrayOf("*/*"))
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        val file = opened
        if (file != null) {
            val content = remember(file) { preview(file) }
            Box(
                Modifier.fillMaxWidth().weight(1f).glass(20)
                    .verticalScroll(rememberScrollState()).padding(14.dp)
            ) {
                Text(content, color = Plum, fontSize = 13.sp)
            }
        } else if (files.isEmpty()) {
            Text("अभी कोई file नहीं है। ऊपर वाले button से upload करें।", color = SoftText)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(files, key = { it.name }) { item ->
                    Row(
                        Modifier.fillMaxWidth().glass(20)
                            .clickable { opened = item }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Description, null, tint = DeepPink)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                item.name, color = Plum, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(sizeText(item.length()), color = SoftText, fontSize = 12.sp)
                        }
                        Icon(
                            Icons.Rounded.Download, "Download", tint = DeepPink,
                            modifier = Modifier.clickable {
                                exporting = item
                                exporter.launch(item.name)
                            }.padding(8.dp)
                        )
                        Icon(
                            Icons.Rounded.Delete, "हटाएँ", tint = DeepPink,
                            modifier = Modifier.clickable { deleting = item }
                                .padding(8.dp)
                        )
                    }
                }
            }
        }
    }

    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("File हटाएँ?") },
            text = { Text(target.name) },
            confirmButton = {
                TextButton(onClick = {
                    if (!NeviaFiles.delete(target)) toast("File नहीं हटी")
                    files = NeviaFiles.list(context)
                    deleting = null
                }) { Text("हटाएँ") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("रहने दें") }
            }
        )
    }
}

private fun preview(file: File): String = when {
    file.extension.lowercase() !in textTypes -> "इस तरह की file अभी app में नहीं खुलती।"
    file.length() > 100_000 -> "File बहुत बड़ी है, अभी नहीं खुलेगी।"
    else -> try {
        file.readText()
    } catch (e: Exception) {
        "File पढ़ी नहीं गई।"
    }
}

private fun sizeText(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "${bytes / (1024 * 1024)} MB"
}
