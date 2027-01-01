package com.rupnath.nevia

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WakeWordScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val theme = NeviaTheme.current
    var on by remember { mutableStateOf(NeviaHotword.enabled(context)) }
    var word by remember { mutableStateOf(NeviaHotword.word(context)) }
    var saved by remember { mutableStateOf("") }
    var level by remember { mutableStateOf(NeviaHotword.level(context).toFloat()) }

    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .background(theme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        TextButton(onClick = onBack) { Text("← वापस", color = DeepPink) }
        Text("Wake Word", color = Plum, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Background में सुनना", color = Plum, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("बुलाने पर NEVIA जागेगी", color = SoftText, fontSize = 12.sp)
            }
            Switch(
                checked = on,
                onCheckedChange = {
                    if (it && !hasMicPermission(context)) {
                        Toast.makeText(context, "पहले Mic की permission दीजिए", Toast.LENGTH_SHORT).show()
                    } else {
                        on = it
                        NeviaHotword.setEnabled(context, it)
                        NeviaOverlayService.applyWake(context)
                    }
                }
            )
        }
        Spacer(Modifier.height(20.dp))

        Text(
            "Sensitivity: ${level.toInt()} / 5",
            color = Plum, fontSize = 17.sp, fontWeight = FontWeight.Bold
        )
        Slider(
            value = level,
            onValueChange = { level = Math.round(it).toFloat() },
            onValueChangeFinished = {
                NeviaHotword.setLevel(context, level.toInt())
                NeviaOverlayService.applyWake(context)
            },
            valueRange = 1f..5f,
            steps = 3
        )
        Text(
            "बढ़ाने पर आसानी से जागेगी, पर बिना बुलाए भी जाग सकती है",
            color = SoftText, fontSize = 12.sp
        )
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = word,
            onValueChange = {
                word = it
                saved = ""
            },
            label = { Text("अपना wake word (English में)") },
            supportingText = { Text("खाली छोड़ने पर \"Hey Nevia\"") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                // हर शब्द 12 अक्षर तक
                if (word.split(" ").any { it.length > 12 }) {
                    saved = "हर शब्द 12 अक्षर तक रखें"
                } else {
                    NeviaHotword.setWord(context, word)
                    word = NeviaHotword.word(context)
                    saved = "✓ Save हो गया: \"$word\""
                    NeviaOverlayService.applyWake(context)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save") }
        Spacer(Modifier.height(12.dp))
        Text(saved, color = DeepPink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
