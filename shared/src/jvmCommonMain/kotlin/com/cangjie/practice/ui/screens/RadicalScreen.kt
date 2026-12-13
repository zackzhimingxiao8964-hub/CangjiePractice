package com.cangjie.practice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.cangjie.practice.ui.SearchKeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.data.auxiliaryShapes
import com.cangjie.practice.data.AuxShape
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.ui.AuxDesc
import com.cangjie.practice.ui.AuxGlyph
import com.cangjie.practice.ui.ExampleChars
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.fixedSp
import com.cangjie.practice.ui.rememberTeachingCodes
import com.cangjie.practice.ui.tr

@Composable
fun RadicalScreen(vm: AppViewModel, onQuiz: () -> Unit = {}, modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val codes = rememberTeachingCodes(vm)
    val groups = auxiliaryShapes(vm.prefs.generation)
    val chartState = rememberLazyListState()

    Column(modifier.fillMaxSize().readablePane()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("總表") })
            Tab(tab == 1, { tab = 1 }, text = { Text(tr("逐個字根", "字根詳情")) })
        }
        if (tab == 0) {
            ChartTab(groups, chartState, onQuiz) { key ->
                expanded = key.toString()
                tab = 1
            }
        } else {
            DetailTab(expanded, { expanded = it }, codes, groups)
        }
    }
}

// ---------------------------------------------------------------- 總表

@Composable
private fun ChartTab(
    shapes: Map<Char, List<AuxShape>>, state: LazyListState, onQuiz: () -> Unit, onPick: (Char) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(16.dp)) {
                Text(
                    Cangjie.mnemonic,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.primary
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(onClick = onQuiz) {
                    Icon(Icons.Default.Quiz, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("字根測驗")
                }
            }
        }
        Cangjie.categories.forEach { (cat, keys) ->
            item(key = "c$cat") {
                val groups = keys.sumOf { shapes[it.uppercaseChar()].orEmpty().size }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(cat, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (groups > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${keys.length} 個字母・$groups 組輔助字形",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                    SpecialKeysNote(cat)
                }
            }
            keys.forEach { key ->
                item(key = "r$key") { ChartRow(key, shapes[key.uppercaseChar()].orEmpty(), onPick) }
            }
        }
        item { SourceNote() }
    }
}

@Composable
private fun ChartRow(key: Char, groups: List<AuxShape>, onPick: (Char) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val glyphs = groups.flatMap { it.glyphs }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceVariant.copy(alpha = 0.3f))
            .clickable(enabled = glyphs.isNotEmpty()) { onPick(key) }
            .padding(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .size(44.dp, 50.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // 44×50dp 嘅盒：字級用 fixedSp，系統字型開大都唔會爆格
                HanText(
                    Cangjie.radicalOf[key]?.toString() ?: "",
                    fontSize = fixedSp(24.dp),
                    lineHeight = fixedSp(28.dp),
                    color = cs.onPrimaryContainer,
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium)
                )
                Text(
                    key.uppercase(),
                    fontSize = fixedSp(11.dp),
                    lineHeight = fixedSp(13.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onPrimaryContainer.copy(alpha = 0.7f)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        if (glyphs.isEmpty()) {
            Text(
                tr("冇輔助字形", "無輔助字形"),
                Modifier.padding(top = 14.dp),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        } else {
            GlyphGrid(glyphs, cell = 28.dp, perRow = 7)
        }
    }
}

// ---------------------------------------------------------------- 逐個字母

@Composable
private fun DetailTab(
    expanded: String?,
    onExpand: (String?) -> Unit,
    codes: Map<String, String>,
    shapes: Map<Char, List<AuxShape>>
) {
    val cs = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val q = query.trim()
    // 搵字例（照）、字形所屬字母（F）、主根（火），或者說明入面嘅字眼
    val matches = remember(q, codes, shapes) {
        if (q.isEmpty()) emptyList() else {
            val key = when {
                q.length == 1 && q[0].code < 128 && q[0].isLetter() -> q[0].uppercaseChar()
                q.length == 1 -> Cangjie.keyOf(q[0])?.uppercaseChar()
                else -> null
            }
            shapes.entries.flatMap { (k, list) ->
                list.mapIndexed { i, s -> Triple(k, i + 1, s) }
            }.filter { (k, _, s) ->
                k == key || s.examplesFor(k, codes).any { it.contains(q) } || s.desc.contains(q)
            }
        }
    }
    // One heading precedes each group of keys. Opening a chart row must put
    // that key in view, even when its expanded content is taller than the screen.
    val target = remember(expanded) {
        Cangjie.categories.flatMap { (category, letters) ->
            listOf(category) + letters.map { it.toString() }
        }.indexOf(expanded).coerceAtLeast(0)
    }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = if (q.isEmpty()) target else 0)
    LaunchedEffect(q, expanded) {
        if (q.isNotEmpty()) state.scrollToItem(0)
        else if (expanded != null) state.scrollToItem(target)
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(tr("搵字形", "搜尋字形")) },
            placeholder = {
                Text(tr("字例「照」、字母 F 或字根「火」", "例字「照」、字母 F 或字根「火」"))
            },
            singleLine = true,
            keyboardOptions = SearchKeyboardOptions,
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "清除") }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            state = state,
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (q.isNotEmpty()) {
                item {
                    Text(
                        if (matches.isEmpty()) tr("搵唔到「$q」", "查無「$q」")
                        else tr("搵到 ${matches.size} 組", "找到 ${matches.size} 組"),
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                items(matches.size, key = { "m${matches[it].first}${matches[it].second}" }) { i ->
                    val (key, no, shape) = matches[i]
                    Column(
                        Modifier
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceVariant.copy(alpha = 0.3f))
                            .padding(12.dp)
                    ) {
                        Text(
                            "${Cangjie.radicalOf[key.lowercaseChar()]}　${key.uppercase()} 鍵・第 $no 組",
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        ShapeRow(key, no, shape, codes)
                    }
                }
                item { SourceNote() }
                return@LazyColumn
            }
            Cangjie.categories.forEach { (cat, keys) ->
                item(key = "d$cat") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text(cat, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SpecialKeysNote(cat)
                    }
                }
                keys.forEach { key ->
                    item(key = "k$key") {
                        KeyEntry(
                            key = key,
                            shapes = shapes[key.uppercaseChar()].orEmpty(),
                            expanded = expanded == key.toString(),
                            onToggle = { onExpand(if (expanded == key.toString()) null else key.toString()) },
                            codes = codes
                        )
                    }
                }
            }
            item { SourceNote() }
        }
    }
}

@Composable
private fun SpecialKeysNote(category: String) {
    if (category != "特殊鍵") return
    Text(
        tr(
            "「難」（X）用嚟取特殊字形；「重」（Z）由三代起已經停用。",
            "「難」（X）用於特殊字形；「重」（Z）自第三代起不再用作字根。"
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun KeyEntry(
    key: Char, shapes: List<AuxShape>, expanded: Boolean, onToggle: () -> Unit, codes: Map<String, String>
) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(enabled = shapes.isNotEmpty(), onClick = onToggle)
                .semantics { if (shapes.isNotEmpty()) stateDescription = if (expanded) "已展開" else "已收起" }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                HanText(
                    Cangjie.radicalOf[key]?.toString() ?: "",
                    fontSize = fixedSp(26.dp),
                    color = cs.onPrimaryContainer,
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${key.uppercase()} 鍵", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (shapes.isEmpty()) tr("冇輔助字形", "無輔助字形")
                    else "${shapes.size} 組輔助字形",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            if (shapes.isNotEmpty()) {
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
        }
        AnimatedVisibility(expanded && shapes.isNotEmpty()) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)) {
                shapes.forEachIndexed { i, s -> ShapeRow(key, i + 1, s, codes) }
            }
        }
    }
}

/** 一組輔助字形：字形本體、說明、字例同佢哋嘅碼。字根表同課程「認字根」共用。 */
@Composable
internal fun ShapeRow(key: Char, no: Int, s: AuxShape, codes: Map<String, String>, maxExamples: Int = Int.MAX_VALUE) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.Top) {
        Text(
            "$no.",
            Modifier.padding(top = 8.dp, end = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant
        )
        GlyphGrid(s.glyphs, cell = 30.dp, perRow = 6)
    }
    AuxDesc(
        s.desc,
        style = MaterialTheme.typography.bodyMedium,
        color = cs.onSurface
    )
    ExampleChars(
        s.examplesFor(key, codes).take(maxExamples), codes,
        Modifier.padding(top = 4.dp, bottom = 12.dp),
        fontSize = 26.sp
    )
}

// ---------------------------------------------------------------- 共用

/** 一格格咁排啲字形本體。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlyphGrid(glyphs: List<String>, cell: Dp, perRow: Int) {
    val cs = MaterialTheme.colorScheme
    FlowRow(
        maxItemsInEachRow = perRow,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        glyphs.forEach { id ->
            Box(
                Modifier.size(cell + 8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(cs.surface),
                contentAlignment = Alignment.Center
            ) {
                AuxGlyph(id, size = cell, color = cs.onSurface)
            }
        }
    }
}

@Composable
private fun SourceNote() {
    Text(
        tr(
            "字例同說明整理自維基教科書《倉頡輸入法》（CC BY-SA）。字形來自維基共享資源 Cjrm／Cjr5m（CC0）。",
            "例字與說明整理自維基教科書《倉頡輸入法》（CC BY-SA）。字形取自維基共享資源 Cjrm／Cjr5m（CC0）。"
        ),
        Modifier.padding(16.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
