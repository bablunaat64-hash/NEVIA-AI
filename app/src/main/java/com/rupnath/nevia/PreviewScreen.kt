package com.rupnath.nevia

import android.content.Intent
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

// यह नकली पता है, files इंटरनेट से नहीं बल्कि app के अंदर से मिलती हैं
private const val HOST = "appassets.androidplatform.net"

private val types = mapOf(
    "html" to "text/html", "htm" to "text/html", "css" to "text/css",
    "js" to "application/javascript", "json" to "application/json",
    "svg" to "image/svg+xml", "txt" to "text/plain"
)

@Composable
fun PreviewScreen(files: Map<String, String>, onBack: () -> Unit) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var guide by remember { mutableStateOf(false) }
    val start = if ("index.html" in files) "index.html"
    else files.keys.firstOrNull { it.endsWith(".html") }

    if (guide) {
        GuideScreen(files, onBack = { guide = false })
        return
    }

    fun back() {
        val view = web
        if (view != null && view.canGoBack()) view.goBack() else onBack()
    }

    BackHandler { back() }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding().padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "पीछे") { back() }
            Text(
                "Preview",
                color = Plum, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            RoundButton(Icons.Rounded.RocketLaunch, "Launch Guide") { guide = true }
            Spacer(Modifier.width(8.dp))
            RoundButton(Icons.Rounded.Refresh, "Reload") { web?.reload() }
        }
        Spacer(Modifier.height(8.dp))

        if (start == null) {
            Text("Preview के लिए HTML file चाहिए। Create में website बनवाइए।", color = SoftText)
        } else {
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView, request: WebResourceRequest
                            ): WebResourceResponse? {
                                if (request.url.host != HOST) return null
                                val name = request.url.path.orEmpty().trimStart('/')
                                return response(name, files[name])
                            }

                            // बाहर के link फ़ोन के browser में खुलें
                            override fun shouldOverrideUrlLoading(
                                view: WebView, request: WebResourceRequest
                            ): Boolean {
                                if (request.url.host == HOST) return false
                                try {
                                    view.context.startActivity(
                                        Intent(Intent.ACTION_VIEW, request.url)
                                    )
                                } catch (e: Exception) {
                                    // कोई app न हो तो कुछ नहीं करते
                                }
                                return true
                            }
                        }
                        loadUrl("https://$HOST/$start")
                        web = this
                    }
                },
                onRelease = {
                    web = null
                    it.destroy()
                }
            )
        }
    }
}

private fun response(name: String, content: String?): WebResourceResponse {
    val type = types[name.substringAfterLast('.').lowercase()] ?: "text/plain"
    val data = (content ?: "").byteInputStream()
    return if (content != null) {
        WebResourceResponse(type, "utf-8", data)
    } else {
        WebResourceResponse(type, "utf-8", 404, "Not Found", emptyMap(), data)
    }
}
