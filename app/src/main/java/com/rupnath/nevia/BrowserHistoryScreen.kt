package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** history की एक बात: search या website */
data class BrowserEntry(val title: String, val isSearch: Boolean, val time: Long)

@Composable
fun BrowserHistoryScreen(onBack: () -> Unit, entries: List<BrowserEntry> = emptyList()) {
    BackHandler(onBack = onBack)

    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val clock = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    val date = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    val days = entries.sortedByDescending { it.time }
        .groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }

    Column(
        Modifier.fillMaxSize().neviaBackground().systemBarsPadding().padding(16.dp)
    ) {
        Box(
            Modifier.glass(20).clickable(onClick = onBack)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Text("वापस", color = Plum, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        Text("Browser", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))

        if (entries.isEmpty()) {
            Text("अभी कोई history नहीं है।", color = SoftText, fontSize = 15.sp)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                days.forEach { (day, list) ->
                    item {
                        val label = when (day) {
                            today -> "आज"
                            today.minusDays(1) -> "कल"
                            else -> day.format(date)
                        }
                        Text(label, color = SoftText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    items(list) { entry ->
                        Row(
                            Modifier.fillMaxWidth().glass(20).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (entry.isSearch) Icons.Rounded.Search else Icons.Rounded.Language,
                                null,
                                tint = DeepPink,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, color = Plum, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                                val at = Instant.ofEpochMilli(entry.time).atZone(zone).format(clock)
                                Text(at, color = SoftText, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
