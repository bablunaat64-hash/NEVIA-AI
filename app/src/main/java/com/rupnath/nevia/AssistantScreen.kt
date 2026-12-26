package com.rupnath.nevia

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val looks: Map<String, Pair<ImageVector, Color>> = mapOf(
    "girlfriend" to (Icons.Rounded.Favorite to Color(0xFFE91E8C)),
    "bestfriend" to (Icons.Rounded.Group to Color(0xFF1E88E5)),
    "boss" to (Icons.Rounded.WorkspacePremium to Color(0xFFD48A00)),
    "serious" to (Icons.Rounded.VerifiedUser to Color(0xFF1565C0)),
    "friendly" to (Icons.Rounded.SentimentSatisfied to Color(0xFFEF7D00)),
    "mentor" to (Icons.Rounded.School to Color(0xFF4527A0)),
    "funny" to (Icons.Rounded.SentimentVerySatisfied to Color(0xFF9C27B0)),
    "expert" to (Icons.Rounded.Science to Color(0xFF0277BD))
)

private val optionNames = mapOf(
    "affection" to listOf("अपनापन", "कम", "ज़्यादा"),
    "humor" to listOf("मज़ाक", "कम", "ज़्यादा"),
    "length" to listOf("जवाब", "छोटा", "विस्तार"),
    "formal" to listOf("लहजा", "Casual", "Formal")
)

@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onMenu: () -> Unit,
    onBell: () -> Unit,
    onMic: () -> Unit,
    liveOn: Boolean
) {
    val context = LocalContext.current
    var active by remember { mutableStateOf(NeviaPersona.selected(context)) }
    var customize by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().neviaBackground().statusBarsPadding()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HomeHeader(onMenu = onMenu, onBell = onBell)
            Text("Personality Modes", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "अपनी पसंद का मोड चुनें, और NEVIA को अपने अंदाज़ में बात करने दें।",
                color = Color.White,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.clip(CircleShape).background(DeepPink).padding(horizontal = 14.dp, vertical = 6.dp)
            )
            Row(Modifier.fillMaxWidth().height(170.dp), verticalAlignment = Alignment.CenterVertically) {
                SideWaves(NeviaState.Idle, Modifier.weight(1f))
                NeviaVisual(Modifier.width(180.dp).fillMaxHeight(), NeviaState.Idle)
                SideWaves(NeviaState.Idle, Modifier.weight(1f))
            }

            // अभी चालू mode
            Text("Currently Active Mode", color = DeepPink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().glass(24).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeIcon(active.id)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(active.title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(active.about, color = SoftText, fontSize = 11.sp)
                }
                TextButton(onClick = { customize = true }) {
                    Icon(Icons.Rounded.Settings, null, tint = DeepPink, modifier = Modifier.size(18.dp))
                    Text(" Customize", color = DeepPink, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))

            NeviaPersona.modes.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { mode ->
                        ModeCard(mode, mode.id == active.id, Modifier.weight(1f)) {
                            NeviaPersona.select(context, mode.id)
                            active = mode
                            Toast.makeText(context, mode.confirm, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Column(Modifier.fillMaxWidth().glass(24).padding(14.dp)) {
                Text("क्या है Personality Mode?", color = Plum, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "यह तय करता है कि NEVIA Live और Chat में किस अंदाज़ से बात करेगी।",
                    color = SoftText,
                    fontSize = 12.sp
                )
            }
        }
        NeviaNavBar(onMic = onMic, liveOn = liveOn, current = "Assistant", onSoon = onOpen)
    }

    if (customize) {
        AlertDialog(
            onDismissRequest = { customize = false },
            title = { Text(active.title, color = Plum, fontSize = 18.sp) },
            text = {
                Column {
                    optionNames.forEach { (key, names) ->
                        var value by remember { mutableIntStateOf(NeviaPersona.option(context, key)) }
                        Text(names[0], color = Plum, fontWeight = FontWeight.Bold)
                        Row {
                            listOf(1 to names[1], 0 to "सामान्य", 2 to names[2]).forEach { (number, label) ->
                                TextButton(onClick = {
                                    value = number
                                    NeviaPersona.setOption(context, key, number)
                                }) {
                                    Text(
                                        label,
                                        color = if (value == number) DeepPink else SoftText.copy(alpha = 0.5f),
                                        fontWeight = if (value == number) FontWeight.ExtraBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { customize = false }) { Text("ठीक है", color = DeepPink) }
            }
        )
    }
}

@Composable
private fun ModeIcon(id: String) {
    val (icon, color) = looks.getValue(id)
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun ModeCard(mode: Persona, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .height(150.dp)
            .glass(20)
            .border(
                if (selected) 3.dp else 0.dp,
                if (selected) NeonPink else Color.Transparent,
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ModeIcon(mode.id)
            Spacer(Modifier.weight(1f))
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, "Active", tint = DeepPink)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(mode.title, color = Plum, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(mode.about, color = SoftText, fontSize = 11.sp, lineHeight = 15.sp)
    }
}
