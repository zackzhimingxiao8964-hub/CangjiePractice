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
import com.cangjie.practice.data.SPECIAL_KEY_EXAMPLES
import com.cangjie.practice.data.findRadicalGroups
import com.cangjie.practice.ui.AuxDesc
import com.cangjie.practice.ui.AuxGlyph
import com.cangjie.practice.ui.ExampleChars
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.fixedSp
import com.cangjie.practice.ui.rememberTeachingCodes
import com.cangjie.practice.ui.tr

@Composable
fun RadicalScreen(vm: AppViewModel, onQuiz: () -> Unit, onOpenChar: (Int) -> Unit, modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val codes = rememberTeachingCodes(vm)
    val gen = vm.prefs.generation
    val groups = auxiliaryShapes(gen)
    val chartState = rememberLazyListState()

    Column(modifier.fillMaxSize().readablePane()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("總表") })
            Tab(tab == 1, { tab = 1 }, text = { Text(tr("逐個字根", "字根詳情")) })
        }
        if (tab == 0) {
            ChartTab(gen, groups, chartState, onQuiz) { key ->
                expanded = key.toString()
                tab = 1
            }
        } else {
            DetailTab(expanded, { expanded = it }, codes, groups) { onOpenChar(it.codePointAt(0)) }
        }
    }
}

// ---------------------------------------------------------------- 總表

@Composable
private fun ChartTab(
    gen: Int, shapes: Map<Char, List<AuxShape>>, state: LazyListState, onQuiz: () -> Unit, onPick: (Char) -> Unit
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
                val generation = if (gen == 3) "倉頡三代" else "倉頡五代"
                val total = shapes.values.sumOf { groups -> groups.sumOf { it.glyphs.size } }
                Text(
                    "$generation ・ ${shapes.size} 個主根 ・ $total 幅字形（含變體）",
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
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
            .clickable { onPick(key) }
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
                specialKeyDescription(key),
                Modifier.align(Alignment.CenterVertically),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        } else {
            GlyphGrid(glyphs, cell = 28.dp)
        }
    }
}

// ---------------------------------------------------------------- 逐個字母

@Composable
private fun DetailTab(
    expanded: String?,
    onExpand: (String?) -> Unit,
    codes: Map<String, String>,
    shapes: Map<Char, List<AuxShape>>,
    onPick: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val q = query.trim()
    val matches = remember(q, codes, shapes) { findRadicalGroups(q, shapes, codes) }
    // One heading precedes each group of keys. Opening a chart row must put
    // that key in view, even when its expanded content is taller than the screen.
    val target = remember(expanded) {
        Cangjie.categories.flatMap { (category, letters) ->
            listOf(category) + letters.map { it.toString() }
        }.indexOf(expanded).coerceAtLeast(0)
    }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = if (q.isEmpty()) target else 0)
    // Keep the restored scroll position on return from an example's dictionary card.
    var lastQuery by rememberSaveable { mutableStateOf(q) }
    var lastExpanded by rememberSaveable { mutableStateOf(expanded) }
    LaunchedEffect(q, expanded) {
        if (lastQuery != q || lastExpanded != expanded) {
            if (q.isNotEmpty()) state.scrollToItem(0)
            else if (expanded != null) state.scrollToItem(target)
            lastQuery = q
            lastExpanded = expanded
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(tr("搵字形", "搜尋字形")) },
            placeholder = {
                Text("氵、三點水、江、水、E")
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
                        else tr("搵到 ${matches.size} 項", "找到 ${matches.size} 項"),
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                items(matches.size, key = { "m${matches[it].key}-${matches[it].number}" }) { i ->
                    val (key, no, shape) = matches[i]
                    Column(
                        Modifier
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceVariant.copy(alpha = 0.3f))
                            .padding(12.dp)
                    ) {
                        Text(
                            "${Cangjie.radicalOf[key.lowercaseChar()]}　$key 鍵" +
                                if (shape == null) "・特殊鍵" else "・第 $no 組",
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        if (shape == null) SpecialKeyExamples(key, codes, onPick)
                        else ShapeRow(key, no, shape, codes, onPick = onPick)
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
                            codes = codes,
                            onPick = onPick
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
            "X 同 Z 冇一般輔助字形，唔會喺字根測驗出題。",
            "X 與 Z 沒有一般輔助字形，不列入字根測驗。"
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun specialKeyDescription(key: Char): String = when (key.uppercaseChar()) {
    'X' -> tr("X 代表指定嘅難字部分，例如「臼」取竹難。", "X 代表指定的難字部分，例如「臼」取竹難。")
    else -> tr(
        "三代、五代都唔用 Z 做一般字根。呢份碼表有少數擴展字會用到 Z。",
        "第三代、第五代都不以 Z 為一般字根。此碼表中少數擴充字會用到 Z。"
    )
}

@Composable
private fun SpecialKeyExamples(key: Char, codes: Map<String, String>, onPick: (String) -> Unit) {
    Text(specialKeyDescription(key), style = MaterialTheme.typography.bodyMedium)
    ExampleChars(
        SPECIAL_KEY_EXAMPLES.getValue(key.uppercaseChar()).filter { key.lowercaseChar() in codes[it].orEmpty() },
        codes, Modifier.padding(top = 4.dp, bottom = 12.dp),
        fontSize = 26.sp, highlightKey = key, onPick = onPick
    )
}

@Composable
private fun KeyEntry(
    key: Char, shapes: List<AuxShape>, expanded: Boolean, onToggle: () -> Unit, codes: Map<String, String>,
    onPick: (String) -> Unit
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
                .clickable(onClick = onToggle)
                .semantics { stateDescription = if (expanded) "已展開" else "已收起" }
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
                    if (shapes.isEmpty()) "特殊鍵"
                    else "${shapes.size} 組輔助字形",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)) {
                Text(
                    tr("撳字例睇字卡同拆碼。", "點選例字可查看字卡與拆碼。"),
                    Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                if (shapes.isEmpty()) SpecialKeyExamples(key, codes, onPick)
                shapes.forEachIndexed { i, s -> ShapeRow(key, i + 1, s, codes, onPick = onPick) }
            }
        }
    }
}

/** 一組輔助字形：字形本體、說明、字例同佢哋嘅碼。字根表同課程「認字根」共用。 */
@Composable
internal fun ShapeRow(
    key: Char, no: Int, s: AuxShape, codes: Map<String, String>,
    maxExamples: Int = Int.MAX_VALUE, onPick: ((String) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.Top) {
        Text(
            "$no.",
            Modifier.padding(top = 8.dp, end = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant
        )
        GlyphGrid(s.glyphs, cell = 30.dp)
    }
    AuxDesc(
        s.desc,
        style = MaterialTheme.typography.bodyMedium,
        color = cs.onSurface
    )
    ExampleChars(
        s.examplesFor(key, codes).take(maxExamples), codes,
        Modifier.padding(top = 4.dp, bottom = 12.dp),
        fontSize = 26.sp, highlightKey = key, onPick = onPick
    )
}

// ---------------------------------------------------------------- 共用

/** 一格格咁排啲字形本體。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlyphGrid(glyphs: List<String>, cell: Dp) {
    val cs = MaterialTheme.colorScheme
    FlowRow(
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
