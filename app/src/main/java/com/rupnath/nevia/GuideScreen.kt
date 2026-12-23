package com.rupnath.nevia

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Step(val title: String, val text: String, val files: Boolean = false)

private val website = listOf(
    Step("GitHub account", "github.com खोलें, Sign up दबाएँ और email से account बनाएँ। पहले से है तो Sign in करें।"),
    Step("Repository बनाएँ", "ऊपर + दबाकर New repository चुनें। नाम लिखें, Public रखें और Create repository दबाएँ। Public repo का code सबको दिखता है।"),
    Step("Files डालें", "Add file → Create new file दबाएँ। नीचे से file का नाम copy करके नाम वाले box में डालें, फिर code copy करके paste करें और Commit करें। हर file के लिए यही करें।", true),
    Step("Pages चालू करें", "Repo में Settings → Pages खोलें। Source में Deploy from a branch चुनें, branch main और folder / (root) रखें, फिर Save दबाएँ।"),
    Step("Link पाएँ", "कुछ मिनट बाद Pages वाले page को refresh करें। वहाँ आपकी website का link दिखेगा। link खोलकर जाँचें।")
)

private val androidApp = listOf(
    Step("Project तैयार करें", "Create में लिखें: पूरा Android project दो, और GitHub Actions से APK बनाने वाली workflow भी।"),
    Step("Repository बनाएँ", "github.com पर + दबाकर New repository चुनें, नाम लिखें और Create repository दबाएँ।"),
    Step("Files डालें", "Add file → Create new file दबाएँ। पूरा नाम / के साथ डालें, इससे folder अपने आप बनते हैं। code paste करके Commit करें। हर file के लिए यही करें।", true),
    Step("APK build करें", "Actions tab खोलें, Build वाली workflow चुनें और Run workflow दबाएँ। अगर button न दिखे तो आख़िरी build खोलें।"),
    Step("APK download करें", "हरा ✅ आने पर build खोलें और नीचे Artifacts से ZIP download करें। ZIP खोलकर APK install करें। लाल ❌ आए तो error का screenshot Create में भेजें।"),
    Step("Share करें", "Repo में Releases → Create a new release खोलें। tag v1.0 लिखें, APK जोड़ें और Publish release दबाएँ। उस page का link share करें।")
)

@Composable
fun GuideScreen(files: Map<String, String>, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var steps by remember { mutableStateOf<List<Step>?>(null) }
    var index by remember { mutableStateOf(0) }

    fun back() {
        when {
            steps == null -> onBack()
            index > 0 -> index--
            else -> steps = null
        }
    }

    fun copy(value: String) {
        clipboard.setText(AnnotatedString(value))
        Toast.makeText(context, "Copy हो गया", Toast.LENGTH_SHORT).show()
    }

    BackHandler { back() }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding().padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "पीछे") { back() }
            Text(
                "Launch Guide",
                color = Plum, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        Spacer(Modifier.height(16.dp))

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val list = steps
            if (list == null) {
                GuideButton("Website launch करनी है") {
                    steps = website
                    index = 0
                }
                GuideButton("Android APK बनानी है") {
                    steps = androidApp
                    index = 0
                }
            } else {
                val step = list[index]
                Column(Modifier.fillMaxWidth().glass(20).padding(16.dp)) {
                    Text(
                        "Step ${index + 1}/${list.size}: ${step.title}",
                        color = DeepPink, fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(step.text, color = Plum, fontSize = 15.sp)
                }
                if (step.files) {
                    if (files.isEmpty()) {
                        Text("पहले Create में project बनवाइए।", color = SoftText)
                    }
                    files.forEach { (name, code) ->
                        Column(Modifier.fillMaxWidth().glass(16).padding(12.dp)) {
                            Text(name, color = Plum, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                CopyLink("नाम copy करें") { copy(name) }
                                CopyLink("Code copy करें") { copy(code) }
                            }
                        }
                    }
                }
                if (index < list.lastIndex) {
                    GuideButton("हो गया, अगला step") { index++ }
                } else {
                    GuideButton("Guide बंद करें") { onBack() }
                }
            }
        }
    }
}

@Composable
private fun GuideButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(54.dp).glass(27).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = DeepPink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CopyLink(label: String, onClick: () -> Unit) {
    Text(
        label, color = DeepPink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 8.dp)
    )
}
