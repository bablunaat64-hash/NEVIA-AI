package com.rupnath.nevia

import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

// रंग चुनी हुई theme से आते हैं
private val deep: Brush
    get() = Brush.horizontalGradient(listOf(DeepPink, DeepPurple))
private val pale: Brush
    get() = Brush.horizontalGradient(listOf(NeviaTheme.current.cardTop, SoftPink))

// Website बनने के बाद वाला Result Card
@Composable
fun CreateResultCard(
    files: Map<String, String>,
    features: List<String>,
    onPreview: () -> Unit,
    onDownload: () -> Unit,
    onOpen: (String) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val html = remember(files) { pageHtml(files) }

    Column(Modifier.fillMaxWidth().padding(top = 8.dp).glass(18).padding(12.dp)) {
        Text(
            "● तैयार", color = Color(0xFF0B7A3E), fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier
                .background(Color(0xFFD9F5E5), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().height(260.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(lerp(DeepPurple, Color.Black, 0.75f))
                .border(1.dp, DeepPink.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (html != null) {
                Thumbnail(html)
                // झलक पर दबाने से Preview खुलता है
                Box(Modifier.matchParentSize().clickable(onClick = onPreview))
            } else {
                Icon(Icons.Rounded.Code, null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
        if (features.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                features.take(4).forEach {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = DeepPink, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(it, color = Plum, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (html != null) {
                CardButton(
                    "Preview Website", Icons.Rounded.OpenInNew, deep, Color.White,
                    Modifier.weight(1.5f), onPreview
                )
            }
            CardButton("Download", Icons.Rounded.Download, pale, DeepPink, Modifier.weight(1f), onDownload)
        }
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(pale)
                .animateContentSize()
        ) {
            Row(
                Modifier.fillMaxWidth().clickable { open = !open }.padding(10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    null, tint = DeepPink
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (open) "जानकारी बंद करें" else "और जानकारी देखें",
                    color = DeepPink, fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
            }
            if (open) {
                files.forEach { (name, code) ->
                    Text(
                        "📄 $name  (${code.length / 1024 + 1} KB)",
                        color = Plum, fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onOpen(name) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CardButton(
    label: String,
    icon: ImageVector,
    fill: Brush,
    tint: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier.height(42.dp)
            .clip(RoundedCornerShape(50))
            .background(fill)
            .border(1.dp, DeepPink.copy(alpha = 0.4f), RoundedCornerShape(50))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

// Website के पहले हिस्से की चलती झलक
@Composable
private fun Thumbnail(html: String) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                isVerticalScrollBarEnabled = false
                // झलक किसी दूसरे page पर न जाए
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?, request: WebResourceRequest?
                    ) = true
                }
            }
        },
        update = { view ->
            if (view.tag != html) {
                view.tag = html
                view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        }
    )
}

// HTML के साथ CSS और JS जोड़कर एक page बनाता है
private fun pageHtml(files: Map<String, String>): String? {
    val name = files.keys.firstOrNull { it.equals("index.html", true) }
        ?: files.keys.firstOrNull { it.endsWith(".html", true) }
        ?: return null
    var html = files.getValue(name)
    files.filterKeys { it.endsWith(".css", true) }.forEach { (file, css) ->
        val link = Regex("<link[^>]*href=[\"'](?:\\./)?${Regex.escape(file)}[\"'][^>]*>")
        html = link.replace(html) { "<style>$css</style>" }
    }
    files.filterKeys { it.endsWith(".js", true) }.forEach { (file, js) ->
        val tag = Regex("<script[^>]*src=[\"'](?:\\./)?${Regex.escape(file)}[\"'][^>]*>\\s*</script>")
        if (tag.containsMatchIn(html)) {
            html = tag.replace(html, "")
            val script = "<script>$js</script>"
            html = if (html.contains("</body>")) {
                html.replace("</body>", "$script</body>")
            } else html + script
        }
    }
    val viewport = Regex("<meta[^>]*name=[\"']viewport[\"'][^>]*>", RegexOption.IGNORE_CASE)
    return viewport.replace(html) { "<meta name='viewport' content='width=420'>" }
}
