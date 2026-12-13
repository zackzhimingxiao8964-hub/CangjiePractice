package com.cangjie.practice.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.CharInfo
import com.cangjie.practice.data.CharSplit
import com.cangjie.practice.data.SplitPart
import com.cangjie.practice.data.positionLabels

/**
 * 一個字點拆：結構縮圖（撳落去播拆字動畫）、逐件部件（角色、部件本身嘅碼、點取、出邊幾個碼），
 * 未有拆解資料就逐個顯示字根。
 *
 * 以前呢份嘢喺「拆碼表 → 逐字拆解」度自己一套，字典字卡又另外一套簡化版，
 * 兩邊各有各搜尋欄、各有各查法。而家併埋：字典字卡就係睇拆解嘅地方，
 * 課程「本課字例」都係用呢個。
 *
 * @param ownCodes 每個部件**自己**嘅碼（次序同 `split.parts`），動畫要靠佢演「取首尾」。
 * @param showChar 頂頭出唔出個字同彩色碼。字典字卡上面已經有，唔使重複。
 */
@Composable
fun SplitBreakdown(
    info: CharInfo,
    split: CharSplit?,
    gen: Int,
    ownCodes: List<String>,
    modifier: Modifier = Modifier,
    showChar: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    val colors = partColors()
    val code = split?.code ?: info.primary(gen)
    if (code.isEmpty()) return
    var showAnim by rememberSaveable(info.cp, gen) { mutableStateOf(false) }

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showChar) {
                HanText(info.text, fontSize = 40.sp, modifier = Modifier.width(56.dp))
                Column(Modifier.weight(1f)) {
                    // 逐段染色：邊個碼由邊個部件出，望色就知
                    Text(
                        splitCodeText(split, code, colors),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        splitCodeText(split, code, colors, radicals = false),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            // 唔用 ⿰ 呢類部件描述符：好多系統字型都冇，會出豆腐格，所以個結構直接畫出嚟
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .noFocus()
                    .clickable { showAnim = !showAnim }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StructureThumb(split, info.text, size = if (showChar) 44.dp else 40.dp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        if (split == null) "字根順序" else "${split.structure}結構",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (showAnim) Icons.Default.ExpandLess else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = cs.primary
                        )
                        Text(
                            if (showAnim) tr("收埋動畫", "收合動畫") else tr("睇拆字動畫", "查看拆字動畫"),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary
                        )
                    }
                }
            }
        }

        AnimatedVisibility(showAnim) {
            SplitAnimation(info, split, gen, ownCodes, Modifier.padding(top = 10.dp, bottom = 4.dp))
        }

        if (split == null) {
            Spacer(Modifier.height(8.dp))
            SolidBody(code, colors, cs)
        } else {
            Spacer(Modifier.height(6.dp))
            split.parts.forEachIndexed { i, p ->
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                PartRow(split.roleOf(i), p, ownCodes.getOrElse(i) { "" }, colors.part(i), cs)
            }
            val primary = info.primary(gen)
            if (code != primary && primary.isNotEmpty()) {
                Text(
                    tr("拆解用 ${code.uppercase()}，主碼係 ${primary.uppercase()}。", "拆解使用 ${code.uppercase()}，主碼為 ${primary.uppercase()}。"),
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.tertiary
                )
            }
        }
    }
}

/** 一件部件：角色（字首／字身）、部件、佢本身嘅碼同點取、喺呢個字度出嘅碼。 */
@Composable
private fun PartRow(role: String, p: SplitPart, own: String, color: Color, cs: ColorScheme) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            role,
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(cs.secondaryContainer)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSecondaryContainer
        )
        Spacer(Modifier.width(10.dp))
        HanText(p.comp, fontSize = 30.sp, modifier = Modifier.width(42.dp))
        Column(Modifier.weight(1f)) {
            if (own.isNotEmpty()) {
                Text(
                    "${Cangjie.toRadicals(own)}　${own.uppercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            Text(p.takeLabel, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                Cangjie.toRadicals(p.code),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
            Text(p.code.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
    }
}

/** 缺少部件資料時只列出已知字根。 */
@Composable
private fun SolidBody(code: String, colors: List<Color>, cs: ColorScheme) {
    val labels = positionLabels(code.length)
    Text(
        tr("未有部件拆解", "尚無部件拆解"),
        style = MaterialTheme.typography.bodySmall,
        color = cs.onSurfaceVariant
    )
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        code.forEachIndexed { i, c ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // 字根都係漢字，行 HanText 標明繁體字形
                HanText(
                    Cangjie.radicalOf[c.lowercaseChar()]?.toString() ?: c.toString(),
                    fontSize = 24.sp,
                    color = colors.part(i),
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    labels.getOrElse(i) { "" }.ifEmpty { c.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}
