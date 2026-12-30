package com.rupnath.nevia

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ThemeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var chosen by remember { mutableIntStateOf(NeviaTheme.current.id) }
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LightPink, SoftPink)))
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", color = Plum, fontSize = 28.sp,
                modifier = Modifier.clickable(onClick = onBack).padding(8.dp))
            Spacer(Modifier.width(8.dp))
            Text("Theme", color = Plum, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(NeviaTheme.all) { p -> ThemeCard(p, p.id == chosen) { chosen = p.id } }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.horizontalGradient(listOf(DeepPink, DeepPurple)))
                .clickable {
                    NeviaTheme.select(context, chosen)
                    onBack()
                }
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Next", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ThemeCard(p: NeviaPalette, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val move = rememberInfiniteTransition(label = "preview")
    val angle = move.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "angle"
    )
    Column(
        Modifier
            .clip(shape)
            .background(p.cardTop)
            .border(if (selected) 4.dp else 1.dp, if (selected) p.primary else p.border, shape)
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.56f).clip(RoundedCornerShape(12.dp))) {
            Canvas(Modifier.fillMaxSize()) { drawPreview(p) }
            // घूमती mic परतें अलग Canvas पर
            Canvas(Modifier.fillMaxSize()) {
                asPhone {
                    translate(top = size.height * 0.38f) {
                        drawMicRings(p.id, angle.value, false, size.width * 0.095f, p)
                    }
                }
            }
        }
        Text(
            if (selected) "✓ " + p.name else p.name,
            color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(6.dp)
        )
    }
}

// पूरे phone के नाप पर बनाकर छोटा करते हैं, ताकि design असली जैसा दिखे
private fun DrawScope.asPhone(block: DrawScope.() -> Unit) {
    val k = size.width / 360.dp.toPx()
    val extraWidth = size.width - size.width / k
    val extraHeight = size.height - size.height / k
    scale(k, Offset.Zero) {
        inset(0f, 0f, extraWidth, extraHeight, block)
    }
}

// छोटी Home screen का नक्शा
private fun DrawScope.drawPreview(p: NeviaPalette) {
    val w = size.width
    val h = size.height
    fun at(x: Float, y: Float) = Offset(w * x, h * y)
    fun box(x: Float, y: Float, bw: Float, bh: Float, color: Color) =
        drawRoundRect(color, at(x, y), Size(w * bw, h * bh), CornerRadius(w * 0.05f))

    drawRect(Brush.verticalGradient(listOf(p.background, p.soft)))
    asPhone { drawNeviaWaves(p) }

    drawCircle(p.primary, w * 0.06f, at(0.12f, 0.07f))
    drawCircle(p.primary, w * 0.06f, at(0.88f, 0.07f))
    box(0.32f, 0.055f, 0.36f, 0.03f, p.primary)
    box(0.08f, 0.13f, 0.34f, 0.025f, p.text)

    // लड़की
    drawCircle(
        Brush.radialGradient(listOf(p.primary.copy(alpha = 0.5f), Color.Transparent), at(0.5f, 0.34f), w * 0.4f),
        w * 0.4f, at(0.5f, 0.34f)
    )
    val girl = Brush.verticalGradient(listOf(p.highlight, p.accent), h * 0.2f, h * 0.47f)
    drawOval(girl, at(0.34f, 0.19f), Size(w * 0.32f, h * 0.18f), alpha = 0.55f)
    drawCircle(girl, w * 0.11f, at(0.5f, 0.28f))
    drawArc(girl, 180f, 180f, true, at(0.27f, 0.36f), Size(w * 0.46f, h * 0.18f))
    drawOval(p.accent, at(0.22f, 0.445f), Size(w * 0.56f, h * 0.045f), style = Stroke(w * 0.015f))

    for (i in 0..2) {
        val x = 0.07f + i * 0.3f
        box(x, 0.54f, 0.26f, 0.045f, p.cardTop)
        box(x, 0.61f, 0.26f, 0.12f, p.cardBottom)
        drawCircle(if (i == 2) p.accent else p.primary, w * 0.055f, at(x + 0.13f, 0.67f))
    }
    box(0.07f, 0.76f, 0.86f, 0.055f, p.cardTop)
    drawCircle(p.primary, w * 0.05f, at(0.85f, 0.788f))

    box(0.02f, 0.87f, 0.96f, 0.14f, p.cardBottom)
    for (x in listOf(0.13f, 0.3f, 0.7f, 0.87f)) drawCircle(p.text, w * 0.028f, at(x, 0.93f))
    drawCircle(p.primary, w * 0.095f, at(0.5f, 0.88f))
}
