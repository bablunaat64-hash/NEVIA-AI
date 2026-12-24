package com.rupnath.nevia

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.FileProvider
import java.io.File

// + दबाने पर खुलने वाला छोटा menu: फ़ोटो, फ़ाइल, कैमरा
@Composable
fun AttachMenu(open: Boolean, onClose: () -> Unit, onPicked: (Uri) -> Unit) {
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf("") }
    val toast: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }

    val photo = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPicked(uri) }

    val file = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onPicked(uri) }

    val camera = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok -> if (ok && cameraUri.isNotEmpty()) onPicked(Uri.parse(cameraUri)) }

    fun openCamera() {
        try {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", target)
            cameraUri = uri.toString()
            camera.launch(uri)
        } catch (e: Exception) {
            toast("कैमरा नहीं खुल पाया")
        }
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) openCamera() else toast("कैमरा permission के बिना फ़ोटो नहीं ले सकती")
    }

    if (!open) return

    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    // menu को + बटन वाली पट्टी के ठीक ऊपर रखता है
    val position = remember(gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ) = IntOffset(anchorBounds.left, anchorBounds.top - popupContentSize.height - gap)
        }
    }

    Popup(
        popupPositionProvider = position,
        onDismissRequest = onClose,
        properties = PopupProperties(focusable = true)
    ) {
        Column(
            Modifier
                .width(180.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFECEAFF))))
                .border(1.5.dp, CardBorder, RoundedCornerShape(22.dp))
                .padding(vertical = 6.dp)
        ) {
            AttachRow(Icons.Rounded.Image, "फ़ोटो") {
                onClose()
                photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            AttachRow(Icons.Rounded.Description, "फ़ाइल") {
                onClose()
                file.launch(arrayOf("image/*", "application/pdf", "text/*"))
            }
            AttachRow(Icons.Rounded.PhotoCamera, "कैमरा") {
                onClose()
                val state = context.checkSelfPermission(Manifest.permission.CAMERA)
                if (state == PackageManager.PERMISSION_GRANTED) openCamera()
                else permission.launch(Manifest.permission.CAMERA)
            }
        }
    }
}

@Composable
private fun AttachRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = DeepPink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
