package com.cangjie.practice.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.clearText
import com.cangjie.practice.data.lookup
import com.cangjie.practice.ui.hanInputTransformation
import com.cangjie.practice.ui.limitCodePoints
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.cangjie.practice.ui.SearchKeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.CharInfo
import com.cangjie.practice.data.CharMeaning
import com.cangjie.practice.data.CharSplit
import com.cangjie.practice.data.LookupMatch
import com.cangjie.practice.data.Prefs
import com.cangjie.practice.data.ReadingDisplay
import com.cangjie.practice.data.ReadingSource
import com.cangjie.practice.ui.tr
import com.cangjie.practice.data.RegionalForms
import com.cangjie.practice.data.RegionalFrequency
import com.cangjie.practice.data.Region
import com.cangjie.practice.data.Sources
import com.cangjie.practice.data.Word
import com.cangjie.practice.data.chinesePreview
import com.cangjie.practice.data.variantOf
import com.cangjie.practice.data.blockLabel
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.LoadingPane
import com.cangjie.practice.ui.SplitBreakdown
import com.cangjie.practice.ui.partColors
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.ui.splitCodeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 字典。撳一個字唔再彈視窗，而係開一版字卡（[CharDetailScreen]）——
 * 咁樣喺闊螢幕度，Nav3 嘅 `ListDetailSceneStrategy` 就會自動將清單同字卡
 * 並排擺，窄機就照樣一版一版噉行。
 */
@Composable
fun LookupScreen(vm: AppViewModel, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    val input = rememberTextFieldState()
    val query = input.text.toString()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val gen = vm.prefs.generation
    var results by remember(gen) { mutableStateOf<List<LookupMatch>>(emptyList()) }
    // 呢批結果係查緊邊個字串。打緊字、未查完嗰陣唔好彈「查唔到」出嚟
    var resultsFor by remember(gen) { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(query, gen, tab) {
        if (tab != 0) return@LaunchedEffect
        val q = query.trim()
        if (q.isNotEmpty()) delay(120)   // 打字期間唔好每一下都查
        results = withContext(Dispatchers.IO) { vm.db.lookup(q, gen) }
        resultsFor = q
    }

    Column(modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("查字") })
            Tab(tab == 1, { tab = 1 }, text = { Text("三五代差異") })
        }
        if (tab == 0) {
            OutlinedTextField(
                state = input,
                inputTransformation = remember { limitCodePoints(2_048) },
                outputTransformation = hanInputTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 12.dp, end = 12.dp),
                label = { Text("漢字、倉頡碼、字根或 Unicode") },
                placeholder = { Text("倉　OIAR　U+5009") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { input.clearText() }) { Icon(Icons.Default.Close, "清除") }
                    }
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = SearchKeyboardOptions,
                // 撳鍵盤個「搜尋」就收起鍵盤，睇晒結果
                onKeyboardAction = { keyboard?.hide() }
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("* 配任意數量嘅碼，? 配一個碼", "* 比對任意數量的碼，? 比對單一碼"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                DictionaryReadingMenu(vm.prefs)
            }
            if (query.isBlank()) {
                BrowseList(vm, gen, onOpen)
                return@Column
            }
            // Android 15 起強制 edge-to-edge，adjustResize 唔再縮個版面：唔加 imePadding
            // 嘅話，軟鍵盤會遮住結果清單下半截，而且碌唔到上嚟
            LazyColumn(Modifier.fillMaxSize().imePadding()) {
                items(results, key = { it.info.cp }) { (info, code) ->
                    CharRow(info, gen, vm.prefs.region, vm.prefs.dictionaryReadings, code) { onOpen(info.cp) }
                }
                if (results.isEmpty() && query.isNotBlank() && resultsFor == query.trim()) {
                    item {
                        Text(
                            tr("查唔到，試吓另一個字或碼。", "查無結果，請試試其他字或倉頡碼。"),
                            Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            DiffList(vm) { onOpen(it.cp) }
        }
    }

}

/** 字典清單同單獨開嘅字卡都可以改。揀完一項保持選單開啟，方便一次改幾項。 */
@Composable
private fun DictionaryReadingMenu(prefs: Prefs) {
    var expanded by remember { mutableStateOf(false) }
    val shown = prefs.dictionaryReadings
    Box {
        TextButton(onClick = { expanded = true }) {
            Text(if (shown.count == 3) "讀音" else "讀音 ${shown.count}/3")
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            Text(
                "字典讀音",
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            ReadingOption("粵拼", shown.jyutping) { prefs.dictionaryJyutping = it }
            ReadingOption(tr("普通話拼音", "漢語拼音"), shown.pinyin) { prefs.dictionaryPinyin = it }
            ReadingOption("注音（ㄅㄆㄇㄈ）", shown.bopomofo) { prefs.dictionaryBopomofo = it }
        }
    }
}

@Composable
private fun ReadingOption(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked, onCheckedChange = null)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** 瀏覽清單一次攞幾多隻字嘅字料。 */
private const val BROWSE_PAGE = 40

/**
 * 未輸入時按地區首三千字排序，接着列出字庫其餘字。
 * 以前「拆碼表 → 逐字拆解」先有呢個清單；拆解併咗入字卡之後，搬咗嚟字典度。
 */
@Composable
private fun BrowseList(vm: AppViewModel, gen: Int, onOpen: (Int) -> Unit) {
    // null = 查緊。唔好用空陣列做初始值，唔係會閃一下「冇字」
    val region = vm.prefs.region
    val pool by produceState<IntArray?>(null, gen, region) {
        value = withContext(Dispatchers.IO) { vm.db.browsePool(gen, region) }
    }
    var rows by remember(pool) { mutableStateOf<List<CharInfo>>(emptyList()) }
    var want by remember(pool) { mutableIntStateOf(BROWSE_PAGE) }
    LaunchedEffect(pool, want) {
        val p = pool ?: return@LaunchedEffect
        val end = want.coerceAtMost(p.size)
        if (end > rows.size) {
            val cps = p.copyOfRange(rows.size, end).toList()
            val infos = withContext(Dispatchers.IO) { vm.db.infos(cps) }
            rows = rows + cps.mapNotNull { infos[it] }
        }
    }
    val total = pool?.size
    LazyColumn(Modifier.fillMaxSize().imePadding()) {
        itemsIndexed(rows, key = { _, r -> r.cp }) { i, info ->
            CharRow(info, gen, vm.prefs.region, vm.prefs.dictionaryReadings) { onOpen(info.cp) }
            if (i == rows.lastIndex && rows.size < (total ?: 0)) {
                LaunchedEffect(i) { want = rows.size + BROWSE_PAGE }
            }
        }
    }
}

/**
 * 一版字卡。窄機係獨立一頁，闊螢幕就係字典右邊嗰欄。
 * 字料同拆碼一律喺背景查 —— 開一版嘢唔應該喺主執行緒撞資料庫。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharDetailScreen(
    vm: AppViewModel,
    cp: Int,
    modifier: Modifier = Modifier,
    onOpenSources: () -> Unit = {}
) {
    val gen = vm.prefs.generation
    val loaded by produceState<Detail?>(null, cp) {
        value = withContext(Dispatchers.IO) {
            // 兩代各自查一次：split 表除咗兩代通用嗰批（gen=0），仲有 2370 個字兩代
            // 各有自己一行，當中 1915 個連拆解碼都唔同（作 OHS／OOS、面 MWYL／MWSL）。
            // 淨係查用家嗰代嘅話，另一格嗰啲色就係借返嚟嘅，指錯部件。
            val s3 = vm.db.split(cp, 3)
            val s5 = vm.db.split(cp, 5)
            // 部件本身嘅碼一次過查埋：拆解動畫要靠佢演「言本身係卜一一口，喺呢度只取頭尾」
            val comps = listOfNotNull(s3, s5).flatMap { sp -> sp.parts.map { it.comp.codePointAt(0) } }.distinct()
            val compInfos = vm.db.infos(comps)
            fun own(sp: CharSplit?, gen: Int) =
                sp?.parts?.map { compInfos[it.comp.codePointAt(0)]?.primary(gen).orEmpty() }.orEmpty()
            Detail(vm.db.info(cp), s3, s5, own(s3, 3), own(s5, 5), vm.db.words(cp))
        }
    }
    val detail = loaded
    val info = detail?.info
    if (detail == null || info == null) {
        Box(modifier.fillMaxSize(), Alignment.Center) {
            if (detail == null) LoadingPane() else Text(tr("搵唔到呢個字", "找不到這個字"))
        }
        return
    }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .readablePane()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HanText(info.text, fontSize = 56.sp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(info.unicodeLabel, style = MaterialTheme.typography.titleMedium)
                    Text(
                        info.blockLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            DictionaryReadingMenu(vm.prefs)
        }
        Spacer(Modifier.height(16.dp))
        CharDetailBody(info, detail, gen, vm.prefs.region, vm.prefs.dictionaryReadings, onOpenSources)
    }
}

/** 字卡要嘅嘢，一次過喺背景查齊。兩代嘅拆解分開攞，因為佢哋真係可以唔同。 */
private class Detail(
    val info: CharInfo?,
    val split3: CharSplit?,
    val split5: CharSplit?,
    /** 兩代拆解入面每個部件**自己**嘅碼，次序同 `parts` 一樣。 */
    val own3: List<String>,
    val own5: List<String>,
    val words: List<Word>
)

/** 闊螢幕嗰陣，重未揀字時右邊嗰欄擺乜。 */
@Composable
fun CharDetailPlaceholder() {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Text(
            tr("揀一個字睇詳情", "選擇字元以查看詳細資料"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharRow(
    info: CharInfo,
    gen: Int,
    region: Region,
    display: ReadingDisplay,
    code: String = info.primary(gen),
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HanText(info.text, fontSize = 34.sp, modifier = Modifier.widthIn(min = 52.dp))
        Column(Modifier.weight(1f)) {
            // 差異標籤跟倉頡碼排；窄畫面換行，唔好壓縮下面三組讀音。
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (code.isEmpty()) tr("呢代冇碼", "此版本無收錄碼") else "${Cangjie.toRadicals(code)}　${code.uppercase()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (info.gensDiffer) {
                    MetaPill(
                        "三、五代碼不同",
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            val shown = display.forChar(info)
            val pinyinLabel = tr("普", "拼")
            val meta = buildList {
                // 推返嚟嘅音（字典冇收）加個「?」，詳情喺字卡度講
                if (shown.jyutping)
                    add("粵 ${info.jyutping}${if (info.jyutpingSource.isInferred) " ?" else ""}")
                if (shown.pinyin)
                    add("$pinyinLabel ${info.pinyin}${if (info.pinyinSource.isInferred) " ?" else ""}")
                if (shown.bopomofo)
                    add("注 ${info.bopomofo}" + (if (info.bopomofoSource.isInferred) " ?" else "") +
                        if (info.taiwanDiffers) "（台）" else "")
                if (info.strokes > 0) add("${info.strokes} 畫")
                add(info.unicodeLabel)
            }.joinToString("　")
            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // 有中文釋義就出中文（邊本行先跟字義標準），冇（多數係擴展區罕用字）先出英文
            val gloss = info.chinesePreview(region).ifEmpty { info.englishGloss }
            if (gloss.isNotEmpty()) {
                Text(
                    gloss,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
}

/**
 * 字卡入面嘅內容：兩代嘅碼、拆解、讀音、部首、港台字形標準、釋義（粵典同教育部，
 * 邊本行先跟 [region]）、英文、常用詞語，最底係出處標籤（撳落去開「資料來源與授權」）。
 */
@Composable
private fun CharDetailBody(
    info: CharInfo,
    detail: Detail,
    gen: Int,
    region: Region,
    display: ReadingDisplay,
    onOpenSources: () -> Unit
) {
    val split3 = detail.split3
    val split5 = detail.split5
    val words = detail.words
    Column {
                /*
                 * 十個常用字有九個，三代同五代嘅碼係逐個字元一樣（22230/24551），
                 * 出兩格即係將同一串碼上下抄多次 —— 染咗色之後兩團一樣嘅彩色大字疊住，
                 * 重複度由「睇唔太覺」變成「成版都係佢」。所以一樣就併做一格。
                 *
                 * 唔一樣先分開，而且用家練緊嗰代行先：有色又排第一會讀成「呢行先係重點」，
                 * 而左邊個清單出嘅係 primary(gen)，字卡最當眼嗰行唔應該係另一代。
                 * 兩個標題照樣寫得明明白白，唔靠位置認。
                 *
                 * 邊代根本冇碼就唔出嗰格 —— 千幾個字（常用 468 個）淨係有五代碼，
                 * 出個「倉頡三代 —」空格幫唔到人。
                 */
                /*
                 * 併格嘅條件唔淨係「兩串碼一樣」，仲要「兩代嘅拆解都一樣」——
                 * 有 455 個字兩代同碼但拆法唔同（「曬」三代拆 日｜丽｜鹿、五代拆 日｜麗），
                 * 併埋一格寫住「三代／五代」但啲色淨係其中一代嘅分段，就係講大話。
                 */
                if (info.cp == 0x2B81E) {
                    Text(
                        tr("三代 ANO 係本程式補碼，五代由原表收錄。", "三代 ANO 為本程式補碼，五代收錄於原表。"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (info.cj3 == info.cj5 && split3 == split5) {
                    CodeBlock("倉頡三代／五代", info.cj5, split5)
                } else {
                    val blocks = if (gen == 3)
                        listOf(Triple("倉頡三代", info.cj3, split3), Triple("倉頡五代", info.cj5, split5))
                    else
                        listOf(Triple("倉頡五代", info.cj5, split5), Triple("倉頡三代", info.cj3, split3))
                    blocks.filter { it.second.isNotEmpty() }.forEachIndexed { i, (label, codes, sp) ->
                        if (i > 0) Spacer(Modifier.height(8.dp))
                        CodeBlock(label, codes, sp)
                    }
                }
                // 「拆碼」呢段係講用家練緊嗰代點拆，所以攞返嗰代嘅。
                // 拆唔開（連體字）都照出：講明係連體字、逐個字根取，動畫一樣播得
                if (info.primary(gen).isNotEmpty()) {
                    DetailHeader("拆碼", if (gen == 3) "倉頡三代" else "倉頡五代")
                    SplitBreakdown(
                        info,
                        if (gen == 3) split3 else split5,
                        gen,
                        if (gen == 3) detail.own3 else detail.own5
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 10.dp))
        ReadingLines(info, display.forChar(info))
        if (info.strokes > 0) InfoLine("總筆畫", "${info.strokes}")
        if (info.radical in 1..214) InfoLine("部首", "${com.cangjie.practice.data.KANGXI_RADICALS[info.radical - 1]}（第 ${info.radical} 部）")
        StandardsBlock(info, region)
        if (region == Region.HK) {
            CantoneseBlock(info, display.jyutping)
            MoeBlock(info, display.bopomofo)
        } else {
            MoeBlock(info, display.bopomofo)
            CantoneseBlock(info, display.jyutping)
        }
        EnglishBlock(info, display.pinyin)
        WordsBlock(words, display)
        SourceChips(info, words, display, onOpenSources)
    }
}

/** 推測來源嘅說明每種只出一次。只顯示注音都要有返推測提示。 */
@Composable
private fun ReadingLines(info: CharInfo, shown: ReadingDisplay) {
    if (shown.jyutping) InfoLine("粵拼", info.jyutping, info.jyutpingSource)
    if (shown.pinyin) {
        InfoLine(
            tr("普通話拼音", "漢語拼音"), info.pinyin, info.pinyinSource,
            withNote = !shown.jyutping || info.pinyinSource != info.jyutpingSource
        )
    }
    if (shown.bopomofo) {
        val source = info.bopomofoSource
        val explained = (shown.jyutping && info.jyutpingSource == source) ||
            (shown.pinyin && info.pinyinSource == source)
        val origin = if (info.bopomofoFromPinyin) "由拼音轉寫。"
            else tr("台灣教育部辭典讀音。", "臺灣教育部辭典讀音。")
        val note = if (shown.pinyin && info.taiwanDiffers)
            origin + tr("讀音或次序可能同拼音唔同。", "讀音或順序可能與拼音不同。")
            else origin
        InfoLine("注音", info.bopomofo, source, withNote = !explained, extraNote = note)
    }
}

/** 字卡入面每一段嘅標題：分隔線、標題、細字出處。 */
@Composable
private fun DetailHeader(title: String, source: String = "") {
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        if (source.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Spacer(Modifier.height(4.dp))
}

/**
 * 港台字形標準：呢個字喺香港同台灣係咪標準寫法，唔係嘅話標準寫法係邊個。
 * 揀咗嗰個地區排先。
 */
@Composable
private fun StandardsBlock(info: CharInfo, region: Region) {
    val regions = Region.entries.sortedBy { it != region }
    val ranks = regions.map { r -> r to RegionalFrequency.rank(r, info.cp) }
    if (ranks.any { it.second != null }) {
        DetailHeader("日常字頻", "練習選字排名 · 各地語料分開計算")
        ranks.forEach { (r, rank) ->
            val label = when {
                rank == null -> "未列入首 3,000 字"
                rank <= 1000 -> "常用 · 第 $rank 位"
                rank <= 2000 -> "次常用 · 第 $rank 位"
                else -> "較少用 · 第 $rank 位"
            }
            InfoLine(r.label, label)
        }
    }
    val notes = regions.mapNotNull { r -> RegionalForms.regionNote(info, r)?.let { r.label to it } }
    val script = RegionalForms.scriptNote(info.cp)
    val history = RegionalForms.historyNote(info.cp)
    if (notes.isEmpty() && script == null && history == null) return
    DetailHeader("字形與用法", "字表、辭典及 Unihan 對照")
    notes.forEach { (label, note) -> InfoLine(label, note) }
    script?.let { InfoLine("繁簡", it) }
    history?.let { InfoLine("古今", it) }
}

/** 粵典（香港粵語）釋義：每個讀音、詞性一段，逐個義項連英文同例句。 */
@Composable
private fun CantoneseBlock(info: CharInfo, showJyutping: Boolean) {
    val own = info.cantonese
    val entries = own.ifEmpty { info.cantoneseStd }
    if (entries.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    DetailHeader("香港粵語釋義", "粵典 words.hk")
    if (own.isEmpty()) {
        info.otherForm(Region.HK)?.let {
            Text(tr("以下係粵典「$it」嘅釋義。", "以下為粵典字形「$it」的釋義。"), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
    }
    entries.forEach { e ->
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showJyutping) Text(e.jyutping, style = MaterialTheme.typography.labelLarge, color = cs.primary)
            if (e.pos.isNotEmpty()) {
                if (showJyutping) Spacer(Modifier.width(8.dp))
                MetaPill(e.pos)
            }
        }
        e.senses.forEachIndexed { i, s ->
            Row(Modifier.padding(top = 4.dp)) {
                Text(
                    if (e.senses.size > 1) "${i + 1}." else "・",
                    Modifier.width(22.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
                Column {
                    if (s.yue.isNotEmpty()) Text(s.yue, style = MaterialTheme.typography.bodyMedium)
                    if (s.eng.isNotEmpty()) {
                        Text(s.eng, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    if (s.example.isNotEmpty()) {
                        Text(
                            "例：${s.example}" + if (s.exampleEng.isNotEmpty()) "　${s.exampleEng}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.tertiary
                        )
                    }
                }
            }
        }
    }
}

/**
 * 教育部（台灣國語）釋義：完整原文，一個字都冇少。
 *
 * 教育部個授權係「禁止改作」，所以呢度唔會摘要、唔會淨係攞第一條 ——
 * 多音字每個音一段，一段入面幾多條就出幾多條。出題卡位細先至截住尾，完整版就喺呢度。
 * 異體字（「綫」教育部淨係寫「「線」的異體字。」）照出原文，再喺下面出正字「線」嗰份原文。
 */
@Composable
private fun MoeBlock(info: CharInfo, showBopomofo: Boolean) {
    val own = info.meanings
    val std = info.standardMeanings
    if (own.isEmpty() && std.isEmpty()) return
    DetailHeader("台灣國語釋義", "教育部《重編國語辭典修訂本》")
    MeaningEntries(own, showBopomofo)
    val target = own.variantOf() ?: if (own.isEmpty()) info.otherForm(Region.TW) else null
    if (std.isNotEmpty() && target != null) {
        Spacer(Modifier.height(8.dp))
        Text(
            tr("以下係「$target」嘅釋義。", "以下為「$target」的釋義。"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        MeaningEntries(std, showBopomofo)
    }
    Spacer(Modifier.height(6.dp))
    Text(
        "原文（CC BY-ND 3.0 TW）",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun MeaningEntries(meanings: List<CharMeaning>, showBopomofo: Boolean) {
    meanings.forEach { m ->
        Spacer(Modifier.height(6.dp))
        if (showBopomofo && m.bopomofo.isNotEmpty()) {
            Text(
                m.bopomofo,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(m.text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** 英文：Unihan 嗰句最精簡；CC-CEDICT 按讀音分，常用音行先。 */
@Composable
private fun EnglishBlock(info: CharInfo, showPinyin: Boolean) {
    val senses = info.englishSenses
    if (info.definition.isEmpty() && senses.isEmpty()) return
    DetailHeader("英文", "Unihan・CC-CEDICT")
    if (info.definition.isNotEmpty()) InfoLine("Unihan", info.definition)
    senses.forEach { InfoLine(if (showPinyin) it.pinyin else "CC-CEDICT", it.defs) }
}

/**
 * 常用詞語：按常用度排（SUBTLEX-CH 同粵典語料兩個詞頻一齊計），每個詞連所選讀音同英文；
 * 粵典有收嘅詞仲有粵語解釋。
 */
@Composable
private fun WordsBlock(words: List<Word>, display: ReadingDisplay) {
    if (words.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    val derived = display.bopomofo && words.any { it.bopomofo.isNotBlank() && it.bopomofoFromPinyin }
    DetailHeader("常用詞語", if (derived) "＊注音由拼音轉寫" else "")
    words.forEach { w ->
        Column(Modifier.padding(vertical = 4.dp)) {
            HanText(w.text, fontSize = 18.sp)
            val readings = display.wordText(w)
            if (readings.isNotEmpty()) {
                Text(
                    readings,
                    Modifier.padding(bottom = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
            if (w.gloss.isNotEmpty()) Text(w.gloss, style = MaterialTheme.typography.bodySmall)
            if (w.yue.isNotEmpty()) {
                Text(
                    w.yue,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 呢張字卡用咗邊啲資料。撳任何一個都開「資料來源與授權」，睇完整書目同授權。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceChips(info: CharInfo, words: List<Word>, display: ReadingDisplay, onOpenSources: () -> Unit) {
    val hasMoeReading = display.bopomofo && (
        (info.bopomofo.isNotBlank() && !info.bopomofoFromPinyin) ||
            words.any { it.bopomofo.isNotBlank() && !it.bopomofoFromPinyin }
        )
    val keys = buildList {
        if (info.cantonese.isNotEmpty() || info.cantoneseStd.isNotEmpty() || words.any { it.fromWordsHk }) add("粵典")
        if (info.meanings.isNotEmpty() || info.standardMeanings.isNotEmpty() || hasMoeReading) add(Sources.MOE.key)
        if (display.bopomofo && (info.bopomofoFromPinyin || words.any { it.bopomofoFromPinyin })) {
            add(Sources.MOE_PINYIN.key)
        }
        if (display.jyutping && words.any { it.jyutping.isNotBlank() && it.fromCedict }) add(Sources.CANTO_READINGS.key)
        if (info.englishSenses.isNotEmpty() || words.any { it.fromCedict }) add("CC-CEDICT")
        add("Unihan")
        if (info.hkForm > 0) add("字形表")
        if (info.hkForm > 0 || info.twForm > 0) add("OpenCC")
        if (words.isNotEmpty()) add("SUBTLEX-CH")
    }
    HorizontalDivider(Modifier.padding(vertical = 12.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text("出處", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        keys.forEach { k ->
            SuggestionChip(onClick = onOpenSources, label = { Text(k, style = MaterialTheme.typography.labelSmall) })
        }
    }
}

@Composable
private fun CodeBlock(label: String, codes: List<String>, split: CharSplit? = null) {
    val colors = partColors()
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (codes.isEmpty()) {
            Text("—", style = MaterialTheme.typography.titleMedium)
        } else {
            /*
             * 拆解係跟住**某一個**碼嚟嘅，而嗰個碼未必係主碼 ——「亮」五代收 YRBN、YRBU、
             * XYRBN 三個，拆解跟住嘅係第二個 YRBU。所以唔可以淨係對主碼：對主碼嘅話，
             * 呢類字（常用字入面有二百幾個）上面兩格一個色都冇，下面拆碼行就一行彩色，
             * 啲色指住嘅嘢成張卡搵唔到。逐個碼對，邊個對得上就染邊個。
             */
            fun splitFor(code: String) = split?.takeIf { it.code == code }
            val sp = splitFor(codes.first())
            // 字根一行、字母一行。夾埋一行嘅話，五碼字喺窄機度一定會斷行斷到唔知邊個係邊個
            Text(
                if (split != null && sp == null) AnnotatedString(Cangjie.toRadicals(codes.first()))
                else splitCodeText(sp, codes.first(), colors),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (split != null && sp == null) AnnotatedString(codes.first().uppercase())
                else splitCodeText(sp, codes.first(), colors, radicals = false),
                style = MaterialTheme.typography.labelMedium,
                // 有得染色嗰陣，逐段嘅 SpanStyle 會蓋過呢隻色（同下面拆碼嗰段一樣，
                // 字母行一樣跟部件色）；呢個 color 淨係為冇拆解、成行淨字母嗰個情況而設
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (codes.size > 1) {
                Text(
                    buildAnnotatedString {
                        append("其他碼：")
                        codes.drop(1).forEachIndexed { i, c ->
                            if (i > 0) append("、")
                            val other = splitFor(c)
                            if (other == null) {
                                append("${Cangjie.toRadicals(c)}（${c.uppercase()}）")
                            } else {
                                append(splitCodeText(other, c, colors))
                                append("（")
                                append(splitCodeText(other, c, colors, radicals = false))
                                append("）")
                            }
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoLine(
    label: String,
    value: String,
    source: ReadingSource = ReadingSource.NONE,
    withNote: Boolean = true,
    /** 同讀音來源無關嘅補充（例如注音跟台灣音）。 */
    extraNote: String? = null
) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(label, Modifier.width(64.dp), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                HanText(value, style = MaterialTheme.typography.bodyMedium)
                // 字典冇收音、要靠異體字或者聲旁推返嚟嗰啲，一定要標返出嚟
                if (source.isInferred) {
                    Text(
                        source.label,
                        Modifier
                            .background(
                                MaterialTheme.colorScheme.tertiaryContainer,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            if (source.isInferred && withNote) {
                Text(
                    when (source) {
                        ReadingSource.VARIANT -> tr("跟異體字讀。", "採異體字讀音。")
                        ReadingSource.PHONETIC -> tr("按聲旁推算，聲調可能有出入。", "依聲旁推估，聲調可能有誤。")
                        ReadingSource.GUESS -> tr("按聲旁估，讀音未核實。", "依聲旁推估，讀音尚待確認。")
                        else -> ""
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (extraNote != null) {
                Text(
                    extraNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DiffList(vm: AppViewModel, onPick: (CharInfo) -> Unit) {
    var rows by remember { mutableStateOf<List<CharInfo>>(emptyList()) }
    var count by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        // 喺背景查，查完先喺主執行緒寫返落 state
        val (n, list) = withContext(Dispatchers.IO) { vm.db.countDiffering() to vm.db.differingChars(400, 0) }
        count = n
        rows = list
    }
    val n = count
    if (n == null) {
        LoadingPane()
        return
    }
    Column {
        Text(
            tr("有 ${"%,d".format(n)} 個字取碼唔同，以下列出最常用嘅 ${rows.size} 個。", "共 ${"%,d".format(n)} 個字的取碼不同，以下列出最常用的 ${rows.size} 個。"),
            Modifier.padding(14.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyColumn {
            items(rows) { info ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPick(info) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HanText(info.text, fontSize = 32.sp, modifier = Modifier.width(48.dp))
                    Column(Modifier.weight(1f)) {
                        Text("三代　${Cangjie.toRadicals(info.cj3.first())}　${info.cj3.first().uppercase()}",
                            style = MaterialTheme.typography.bodyMedium)
                        Text("五代　${Cangjie.toRadicals(info.cj5.first())}　${info.cj5.first().uppercase()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            }
        }
    }
}
