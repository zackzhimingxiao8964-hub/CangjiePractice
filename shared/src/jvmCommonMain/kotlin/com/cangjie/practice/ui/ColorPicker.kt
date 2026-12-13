package com.cangjie.practice.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.cangjie.practice.ui.theme.SEED_PRESETS
import com.cangjie.practice.ui.theme.chromaOf
import com.cangjie.practice.ui.theme.hct
import com.cangjie.practice.ui.theme.hueOf

/**
 * 主色揀色器：先揀預設色板，或者直接拉色相同鮮豔度。
 * 色相條係喺 HCT 度均勻攤開，唔係 HSV —— 咁樣望落每一段闊度先至平均。
 */
@Composable
fun SeedPicker(seed: Color, onSeed: (Color) -> Unit, modifier: Modifier = Modifier) {
    val hue = remember(seed) { hueOf(seed) }
    val chroma = remember(seed) { chromaOf(seed) }

    Column(modifier) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)
        ) {
            items(SEED_PRESETS.size) { i ->
                val (c, name) = SEED_PRESETS[i]
                Swatch(c, name, selected = c.toArgb() == seed.toArgb()) { onSeed(c) }
            }
        }
        Spacer(Modifier.height(14.dp))
        HueBar(
            hue = hue,
            chroma = chroma,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
            // 鮮豔度拉到 0 就淨返灰，拉色相都唔會有反應；所以喺呢度至少補返啲彩度，
            // 見到條色帶係咩色就揀到咩色。
        ) { onSeed(hct(it, chroma.coerceAtLeast(24.0), 45.0)) }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("鮮豔度", style = MaterialTheme.typography.labelMedium)
            SettingSlider(
                value = chroma.toFloat().coerceIn(0f, 120f),
                onValueChange = { onSeed(hct(hue, it.toDouble(), 45.0)) },
                valueRange = 0f..120f,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            )
            Text(
                "%.0f".format(chroma),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Swatch(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    val size by animateDpAsState(if (selected) 52.dp else 44.dp, label = "swatch")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = Color.White)
        }
        Spacer(Modifier.height(4.dp))
        Text(name, style = MaterialTheme.typography.labelSmall)
    }
}

private const val HUE_STEPS = 60

/** 色相條。撳或者拉都得。 */
@Composable
private fun HueBar(hue: Double, chroma: Double, modifier: Modifier, onHue: (Double) -> Unit) {
    val c = chroma.coerceAtLeast(24.0)
    val strip = remember(c) { List(HUE_STEPS) { hct(it * 360.0 / HUE_STEPS, c, 55.0) } }
    val marker = MaterialTheme.colorScheme.onSurface
    // pointerInput(Unit) 入面嘅手勢一直行住第一次 compose 嗰個 lambda；唔經 rememberUpdatedState
    // 嘅話，佢捉住嘅係最初嗰個鮮豔度 —— 拉完「鮮豔度」再撳色相條，鮮豔度會彈返去舊值
    val pickHue by rememberUpdatedState(onHue)

    Box(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .pointerInput(Unit) {
                detectTapGestures { pickHue((it.x / size.width).coerceIn(0f, 1f) * 360.0) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    pickHue((change.position.x / size.width).coerceIn(0f, 1f) * 360.0)
                }
            }
    ) {
        Canvas(Modifier.fillMaxWidth().height(44.dp)) {
            val w = size.width / HUE_STEPS
            strip.forEachIndexed { i, col ->
                // 每格畫闊少少，唔好見到接縫
                drawRect(col, Offset(i * w, 0f), Size(w + 1f, size.height))
            }
            val x = (hue.toFloat() / 360f) * size.width
            drawRoundRect(
                color = marker,
                topLeft = Offset(x - 3.dp.toPx(), 2.dp.toPx()),
                size = Size(6.dp.toPx(), size.height - 4.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(3.dp.toPx())
            )
        }
    }
}

/** 主題預覽：主色、次色、第三色、底色一目了然。 */
@Composable
fun SchemePreview(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cs.surfaceContainer)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            cs.primary to cs.onPrimary,
            cs.primaryContainer to cs.onPrimaryContainer,
            cs.secondaryContainer to cs.onSecondaryContainer,
            cs.tertiaryContainer to cs.onTertiaryContainer,
            cs.surfaceContainerHighest to cs.onSurface
        ).forEachIndexed { i, (bg, fg) ->
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(if (i == 0) 14.dp else 10.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Text("倉頡練習日月金"[i].toString(), color = fg)
            }
        }
    }
}
