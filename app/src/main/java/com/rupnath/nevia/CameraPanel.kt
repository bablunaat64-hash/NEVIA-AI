package com.rupnath.nevia

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Size
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

// कैमरे की हालत: आवाज़ से और buttons से यहीं बदलती है
object NeviaCamera {
    var isOpen by mutableStateOf(false)
        private set
    var isFront by mutableStateOf(false)
        private set

    // हर सेकंड की तस्वीर live बातचीत को यहाँ से मिलती है
    @Volatile
    var onFrame: ((ByteArray) -> Unit)? = null

    fun open(front: Boolean) {
        isFront = front
        isOpen = true
    }

    fun flip() {
        isFront = !isFront
    }

    fun close() {
        isOpen = false
    }
}

private val Cyan = Color(0xFF22D3EE)

@Composable
fun CameraPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = context as? ComponentActivity ?: return
    var granted by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val ask = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        granted = it
        if (!it) {
            Toast.makeText(context, "कैमरा permission चाहिए", Toast.LENGTH_SHORT).show()
            NeviaCamera.close()
        }
    }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    val view = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    val front = NeviaCamera.isFront
    DisposableEffect(granted, front) {
        var provider: ProcessCameraProvider? = null
        var disposed = false
        if (granted) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (disposed) return@addListener
                try {
                    val cameras = future.get()
                    provider = cameras
                    val preview = Preview.Builder().build()
                    preview.setSurfaceProvider(view.surfaceProvider)
                    val resolution = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        ).build()
                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolution)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    var last = 0L
                    analysis.setAnalyzer(executor) { image ->
                        val now = SystemClock.elapsedRealtime()
                        val send = NeviaCamera.onFrame
                        if (send != null && now - last >= 1000) {
                            last = now
                            try {
                                send(toJpeg(image))
                            } catch (e: Exception) {
                                // एक तस्वीर छूट जाए तो अगली भेज देंगे
                            }
                        }
                        image.close()
                    }
                    cameras.unbindAll()
                    cameras.bindToLifecycle(
                        owner,
                        if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } catch (e: Exception) {
                    Toast.makeText(context, "कैमरा नहीं खुल पाया", Toast.LENGTH_SHORT).show()
                    NeviaCamera.close()
                }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            disposed = true
            provider?.unbindAll()
        }
    }

    val move = rememberInfiniteTransition(label = "scan")
    val line by move.animateFloat(
        0.08f, 0.92f,
        infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "line"
    )
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black)
            .border(2.dp, Brush.linearGradient(listOf(DeepPink, Cyan)), shape)
    ) {
        AndroidView({ view }, Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height * line
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, DeepPink, Color.Transparent)),
                Offset(0f, y), Offset(size.width, y), 3.dp.toPx()
            )
            val gap = 10.dp.toPx()
            val len = 26.dp.toPx()
            val w = 3.dp.toPx()
            val bottom = size.height - gap
            listOf(gap to 1f, size.width - gap to -1f).forEach { (x, side) ->
                drawLine(Cyan, Offset(x, bottom), Offset(x + side * len, bottom), w, StrokeCap.Round)
                drawLine(Cyan, Offset(x, bottom), Offset(x, bottom - len), w, StrokeCap.Round)
            }
        }
        CamButton(Icons.Rounded.Close, "कैमरा बंद करें", Modifier.align(Alignment.TopStart).padding(12.dp)) {
            NeviaCamera.close()
        }
        Column(
            Modifier.align(Alignment.TopEnd).padding(12.dp),
            horizontalAlignment = Alignment.End
        ) {
            Row(
                Modifier.clip(CircleShape).background(Color(0xB3140B33))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(Color.Red))
                Spacer(Modifier.width(6.dp))
                Text("LIVE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            CamButton(Icons.Rounded.Cameraswitch, "कैमरा बदलें", Modifier) { NeviaCamera.flip() }
        }
        BrainWidget(Modifier.align(Alignment.BottomStart).padding(18.dp))
    }
}

@Composable
private fun CamButton(icon: ImageVector, desc: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(42.dp).clip(CircleShape).background(Color(0xB3140B33))
            .border(1.5.dp, DeepPink, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = Color.White, modifier = Modifier.size(22.dp)) }
}

// तस्वीर को सीधा और छोटा करके JPEG बनाते हैं
private fun toJpeg(image: ImageProxy): ByteArray {
    val source = image.toBitmap()
    val scale = minOf(1f, 1024f / maxOf(source.width, source.height))
    val matrix = Matrix().apply {
        postScale(scale, scale)
        postRotate(image.imageInfo.rotationDegrees.toFloat())
    }
    val small = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    val out = ByteArrayOutputStream()
    small.compress(Bitmap.CompressFormat.JPEG, 70, out)
    return out.toByteArray()
}
