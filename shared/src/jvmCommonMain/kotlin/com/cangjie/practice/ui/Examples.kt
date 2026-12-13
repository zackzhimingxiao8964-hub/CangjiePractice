package com.cangjie.practice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.data.AUX_SHAPES
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.SPECIAL_KEY_EXAMPLES
import com.cangjie.practice.data.SPLIT_RULES
import com.cangjie.practice.data.SplitRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 「字例＋佢嘅字根」呢個組合喺字根表、字根測驗、課程、拆碼法都有出，
 * 以前每版自己砌一次（連查碼都各自查），呢度統一。
 */

/**
 * 一批字嘅主碼（字 → 碼），跟住而家揀嗰一代，喺背景一次過查定。
 * 未查好之前係空 map —— 畫面唔好當「冇碼」處理，淨係唔出字根住。
 */
@Composable
fun rememberCodesOf(vm: AppViewModel, chars: List<String>): Map<String, String> {
    val gen = vm.prefs.generation
    val codes by key(gen, chars) { produceState(emptyMap<String, String>(), vm.ready, gen, chars) {
        if (!vm.ready || chars.isEmpty()) return@produceState
        value = withContext(Dispatchers.IO) {
            val distinct = chars.distinct()
            val infos = vm.db.infos(distinct.map { it.codePointAt(0) })
            distinct.associateWith { infos[it.codePointAt(0)]?.primary(gen).orEmpty() }
        }
    } }
    return codes
}

/** 字根表、特殊鍵同八條拆碼規則嘅字例。 */
val TEACHING_EXAMPLES: List<String> by lazy {
    (AUX_SHAPES.values.flatten().flatMap { it.examples } + SPECIAL_KEY_EXAMPLES.values.flatten() +
        SPLIT_RULES.flatMap { it.examples }).distinct()
}

/** [TEACHING_EXAMPLES] 嘅碼。 */
@Composable
fun rememberTeachingCodes(vm: AppViewModel): Map<String, String> = rememberCodesOf(vm, TEACHING_EXAMPLES)

/**
 * 一排字例，每隻字下面細字出佢嘅字根（「明」下面「日月」）。
 * 用 FlowRow：窄機擺唔落七個字例就自動換行，唔會俾人切走。
 *
 * @param onPick 有就成格撳得（拆碼法嗰版撳落去睇字卡）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExampleChars(
    examples: List<String>,
    codes: Map<String, String>,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp,
    spacing: Dp = 10.dp,
    codeColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    highlightKey: Char? = null,
    onPick: ((String) -> Unit)? = null
) {
    val highlight = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        examples.forEach { ex ->
            Column(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .let { if (onPick != null) it.noFocus().clickable { onPick(ex) } else it }
                    .padding(horizontal = 2.dp, vertical = 1.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HanText(ex, fontSize = fontSize)
                val code = codes[ex].orEmpty()
                if (code.isNotEmpty()) {
                    val roots = buildAnnotatedString {
                        append(Cangjie.toRadicals(code))
                        if (highlightKey != null) code.forEachIndexed { index, ch ->
                            if (ch.equals(highlightKey, ignoreCase = true)) addStyle(highlight, index, index + 1)
                        }
                    }
                    Text(roots, style = MaterialTheme.typography.labelSmall, color = codeColor)
                }
            }
        }
    }
}

/**
 * 一條拆碼規則：標題、內文、字例。拆碼法嗰版同課程「認字根」嗰步共用。
 *
 * @param label 標題前面加嘅字（課程入面寫「拆碼規則・」）。
 */
@Composable
fun RuleCard(
    rule: SplitRule,
    codes: Map<String, String>,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    label: String = "",
    onPick: ((String) -> Unit)? = null
) {
    Column(
        modifier
            // 張張卡一樣闊：唔填滿嘅話，內文短嗰張會縮細，成版望落參差
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(container)
            .padding(14.dp)
    ) {
        Text(
            label + tr(rule.title, rule.taiwanTitle),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = titleColor
        )
        Spacer(Modifier.height(4.dp))
        Text(tr(rule.body, rule.taiwanBody), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        ExampleChars(
            rule.examples, codes,
            fontSize = 26.sp,
            codeColor = MaterialTheme.colorScheme.primary,
            onPick = onPick
        )
    }
}
