package com.rupnath.nevia

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class ImageMsg(val fromUser: Boolean, val text: String, val image: Bitmap? = null)

// स्क्रीन से बाहर जाने पर भी बातचीत और बन रही इमेज बनी रहे
private val messages = mutableStateListOf<ImageMsg>()
private var busy by mutableStateOf(false)
private val work = CoroutineScope(SupervisorJob() + Dispatchers.Main)

private fun add(message: ImageMsg) {
    messages.add(message)
    // memory न भरे, इसलिए पुराने संदेश हटाते हैं
    while (messages.size > 20) messages.removeAt(0)
}

@Composable
fun ImageScreen(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<NeviaImage.Photo?>(null) }
    val listState = rememberLazyListState()

    BackHandler { onBack() }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun attach(open: () -> Uri) {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    NeviaImage.load(context, open())
                } catch (e: Exception) {
                    null
                }
            }
            if (loaded == null) toast("फ़ोटो खुल नहीं पाई") else photo = loaded
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) attach { uri } }

    fun send() {
        val prompt = input.trim()
        if (prompt.isEmpty() || busy) return
        val used = photo
        add(ImageMsg(true, prompt, used?.preview))
        input = ""
        photo = null
        busy = true
        work.launch {
            try {
                val result = withContext(Dispatchers.IO) { NeviaImage.make(prompt, used) }
                add(ImageMsg(false, "", result))
            } catch (e: Exception) {
                add(ImageMsg(false, e.message ?: "इमेज नहीं बन पाई"))
            } finally {
                busy = false
            }
        }
    }

    fun download(image: Bitmap) {
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    NeviaImage.save(context, image)
                } catch (e: Exception) {
                    false
                }
            }
            toast(if (saved) "गैलरी में save हो गई" else "Save नहीं हो पाई")
        }
    }

    // बनी हुई इमेज को फिर से बदलने के लिए लगाते हैं
    fun editAgain(image: Bitmap) {
        attach {
            val file = File(context.cacheDir, "edit.jpg")
            file.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            Uri.fromFile(file)
        }
    }

    LaunchedEffect(messages.size, busy) {
        val last = messages.size - 1 + if (busy) 1 else 0
        if (last >= 0) listState.animateScrollToItem(last)
    }

    Column(
        Modifier
            .fillMaxSize()
            .neviaBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "वापस", onBack)
            Spacer(Modifier.width(14.dp))
            Text("Image", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        "लिखिए क्या बनाना है, या + से फ़ोटो चुनकर बताइए क्या बदलना है। " +
                            "अंग्रेज़ी में लिखने पर नतीजा बेहतर आ सकता है।",
                        color = SoftText,
                        fontSize = 14.sp
                    )
                }
            }
            items(messages) { message ->
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start
                ) {
                    message.image?.let { image ->
                        Image(
                            bitmap = image.asImageBitmap(),
                            contentDescription = "इमेज",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth(if (message.fromUser) 0.4f else 0.85f)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    if (message.text.isNotEmpty()) {
                        Box(Modifier.widthIn(max = 300.dp).glass(18).padding(14.dp)) {
                            Text(message.text, color = Plum, fontSize = 15.sp)
                        }
                    }
                    val image = message.image
                    if (!message.fromUser && image != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Action(Icons.Rounded.Download, "Download") { download(image) }
                            Action(Icons.Rounded.Edit, "फिर से एडिट") { editAgain(image) }
                        }
                    }
                }
            }
            if (busy) {
                item { Text("इमेज बन रही है...", color = SoftText, fontSize = 14.sp) }
            }
        }

        photo?.let { chosen ->
            Row(
                Modifier.fillMaxWidth().glass(20).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    bitmap = chosen.preview.asImageBitmap(),
                    contentDescription = "चुनी हुई फ़ोटो",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "हटाएँ",
                    color = Plum,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { photo = null }.padding(14.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            Modifier.fillMaxWidth().height(58.dp).glass(29).padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleButton(Icons.Rounded.Add, "फ़ोटो चुनें") {
                picker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                maxLines = 2,
                textStyle = TextStyle(color = Plum, fontSize = 15.sp),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                decorationBox = { field ->
                    if (input.isEmpty()) {
                        Text("क्या बनाऊँ या बदलूँ?", color = SoftText, fontSize = 14.sp)
                    }
                    field()
                }
            )
            CircleButton(Icons.AutoMirrored.Rounded.Send, "भेजें") { send() }
        }
    }
}

@Composable
private fun CircleButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(DeepPink).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = Color.White)
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(top = 4.dp).glass(18).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Plum, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
