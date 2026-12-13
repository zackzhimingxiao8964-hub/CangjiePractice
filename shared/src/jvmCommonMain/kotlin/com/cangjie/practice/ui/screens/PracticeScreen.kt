package com.cangjie.practice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.ui.tr
import androidx.compose.foundation.clickable
import com.cangjie.practice.data.Scope
import com.cangjie.practice.data.ScopeGroup
import com.cangjie.practice.data.PracticeOptions
import com.cangjie.practice.data.Prefs
import com.cangjie.practice.data.Region
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import com.cangjie.practice.platform.hasHardwareKeyboard
import com.cangjie.practice.ui.CenteredPane
import com.cangjie.practice.ui.EmptyPane
import com.cangjie.practice.ui.LoadingPane
import com.cangjie.practice.ui.noFocus
import com.cangjie.practice.ui.submitOnEnter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun PracticeScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val prefs = vm.prefs
    val session = vm.practice
    val gen = prefs.generation
    val scope = prefs.scope
    val cscope = rememberCoroutineScope()
    var showScopePicker by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    val loadJob = remember { mutableStateOf<Job?>(null) }

    // 版本、範圍同重溫設定；任何一樣轉咗就要重新出題
    val options = prefs.practiceOptions
    val configKey = "$gen/${scope.name}/$options/${prefs.sessionSize}/${prefs.reviewFirst}/${prefs.reviewInScope}/${prefs.reviewShare}"

    /**
     * 出一組新題。之前嗰次未查完就取消佢 —— 唔係兩次一齊跑，邊個遲到邊個贏，
     * 可能出咗舊範圍嘅字，但係頂欄已經寫住新範圍。
     *
     * 出好先至記低 [TypingSession.configKey]。以前係未出題就記低：查緊嗰陣轉走咗第個 tab，
     * 查詢跟住畫面一齊取消，返嚟就以為出好咗，頂住新範圍個名照打舊範圍嗰批字。
     */
    fun newRound() {
        loading = true
        loadJob.value?.cancel()
        val key = configKey
        val size = prefs.sessionSize
        loadJob.value = cscope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val round = buildRound(
                        vm, scope, gen, size,
                        options = options,
                        reviewFirst = prefs.reviewFirst,
                        reviewInScope = prefs.reviewInScope,
                        reviewShare = prefs.reviewShare
                    )
                    round to vm.db.infos(round.cps.distinct())
                }
                session.load(loaded.first.cps, loaded.second, loaded.first.review)
                session.configKey = key
            } finally {
                // 俾下一次 newRound 取消咗嘅話，由新嗰次負責收起轉圈；
                // 查詢出錯就一定要收，唔係會永遠轉落去
                if (loadJob.value === coroutineContext[Job]) loading = false
            }
        }
    }

    LaunchedEffect(configKey) {
        if (session.configKey != configKey || !session.loaded) newRound()
    }

    Column(modifier.fillMaxSize()) {
        SessionBar(
            left = buildString {
                append(scope.title(options.region))
                append("・倉頡")
                append(if (gen == 3) "三" else "五")
                append("代")
                val r = session.reviewCount
                if (r > 0) append(tr("・重溫 $r", "・複習 $r"))
            },
            middle = if (session.total > 0) "${session.index + 1} / ${session.total}" else "",
            right = if (session.answered > 0) "準確率 ${session.accuracy}%" else "",
            progress = session.progress,
            onSettings = { showScopePicker = true },
            onRestart = { newRound() }
        )

        when {
            loading -> LoadingPane()
            // 範圍入面呢一代一隻有碼嘅字都冇（例如三代嘅「相容漢字補充」）。
            // 以前會直接彈「完成！0%」，好似做完咗一組咁
            session.finished && session.total == 0 -> EmptyPane(
                tr("呢個範圍冇字練", "此範圍沒有可練習的字"),
                tr("換個範圍，或者試吓另一代倉頡。", "請更換範圍或切換倉頡版本。"),
                action = {
                    Button(onClick = { showScopePicker = true }, modifier = Modifier.noFocus()) { Text(tr("換範圍", "更換範圍")) }
                }
            )
            session.finished -> RoundResult(
                correct = session.correct,
                wrong = session.wrong,
                cpm = session.charsPerMinute(),
                reviewed = session.reviewCount,
                skipped = session.skipped,
                onAgain = { newRound() }
            )
            else -> TypingArea(
                session = session,
                prefs = prefs,
                onAnswered = { ok, ms, hinted ->
                    // 提示級數同碼長要一齊交俾排程器：佢分得出「淨係睇咗碼長」同「露咗成個答案」，
                    // 又要將毫秒換算做「每碼幾多毫秒」先至比較到你今次答得快定慢
                    vm.record(
                        session.current?.cp ?: 0, gen, ok, ms, hinted, "practice",
                        hintLevel = session.hintLevel,
                        codeLen = session.suggestedCode(gen).length
                    )
                },
                onAdvance = { session.next() }
            )
        }
    }

    if (showScopePicker) {
        ScopeDialog(
            prefs = prefs,
            current = scope,
            countOf = { s -> vm.scopeCount(s, gen) },
            // 唔使自己 newRound()：範圍一變 configKey 就變，上面個 LaunchedEffect 會出題。
            // 以前喺度再叫多次，用嘅仲係呢次 composition 影低嘅舊範圍，兩批字鬥快。
            onPick = { prefs.scope = it; showScopePicker = false },
            onDismiss = { showScopePicker = false },
            showsExtra = true,
            extra = {
                Text(
                    tr("錯字重溫", "錯字複習"),
                    Modifier.padding(bottom = 2.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                ReviewOptions(prefs)
            }
        )
    }
}

/**
 * 錯字重溫嘅開關，練習頁同設定頁共用。
 *
 * 「只限本範圍」預設開：錯字簿唔記得隻字當初喺邊個範圍答錯，閂咗佢就會出現
 * 揀住「只練罕用字」但係彈返啲小學常用字出嚟嘅情況。
 */
@Composable
fun ReviewOptions(prefs: com.cangjie.practice.data.Prefs) {
    SwitchRow(tr("優先重溫錯字", "優先複習錯字"), tr("每組先練到期嘅錯字", "每組先練習到期的錯字"), prefs.reviewFirst, Icons.Default.History) {
        prefs.reviewFirst = it
    }
    AnimatedVisibility(prefs.reviewFirst) {
        Column {
            SwitchRow(
                tr("只重溫範圍內嘅字", "僅複習範圍內的字"),
                "",
                prefs.reviewInScope,
                Icons.Default.FilterAlt
            ) { prefs.reviewInScope = it }
            val share = prefs.reviewShare
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PieChart, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(16.dp))
                    Text(tr("每組重溫上限", "每組複習上限"), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.weight(1f))
                    // 同設定頁啲拉桿一樣，數值用藥丸顯示
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            shareLabel(share),
                            Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                com.cangjie.practice.ui.SettingSlider(
                    value = (6 - share).toFloat(),
                    onValueChange = { prefs.reviewShare = 6 - it.roundToInt() },
                    valueRange = 1f..5f,
                    steps = 3,
                    modifier = Modifier.padding(start = 40.dp)
                )
            }
        }
    }
}

private fun shareLabel(share: Int): String = when (share) {
    1 -> "全組"
    2 -> "一半"
    else -> "${share} 分之一"
}

/** 成行都撳得嘅開關，同設定頁嗰個一樣。[icon] 係左邊個圖示（設定頁用，其他地方唔使）。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onChange: (Boolean) -> Unit
) {
    ListItem(
        onClick = { onChange(!checked) },
        leadingContent = icon?.let { { Icon(it, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
        supportingContent = if (subtitle.isEmpty()) null else ({ Text(subtitle) }),
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
    ) { Text(title) }
}

/** 一組練習：出題次序，同埋入面邊幾個字係翻叮返嚟嘅錯字。 */
data class Round(val cps: List<Int>, val review: Set<Int>)

/**
 * 先安排到期重溫嘅錯字，再用範圍內隨機字補足。
 *
 * 錯字簿嗰啲字要再驗兩樣嘢：
 * 一、呢一代有冇碼 —— 冇碼嘅字答極都判唔到啱錯，會卡死喺嗰題；
 * 二、[reviewInScope] 開咗嘅話，仲要真係喺而家揀嗰個範圍入面。錯字簿只記得碼位，
 *     唔記得當初喺邊個範圍答錯，唔篩就會出現揀住「只練罕用字」但彈返啲常用字出嚟。
 *
 * 範圍窄嗰陣（例如只練某個擴展區）篩剩冇幾隻，所以要多攞幾倍返嚟先篩。
 */
suspend fun buildRound(
    vm: AppViewModel,
    scope: Scope,
    gen: Int,
    size: Int,
    reviewFirst: Boolean,
    reviewInScope: Boolean = true,
    reviewShare: Int = 3,
    options: PracticeOptions = vm.prefs.practiceOptions
): Round = withContext(Dispatchers.IO) {
    val selected = if (scope.regional || scope == Scope.HISTORICAL) vm.db.pool(scope, gen, options) else null
    val review = LinkedHashSet<Int>()
    if (reviewFirst && size > 0) {
        val quota = (size / reviewShare.coerceAtLeast(1)).coerceAtLeast(1)
        // 到期嘅字由自適應排程器揀（唔淨係答錯過嗰啲）。多攞幾倍返嚟，因為下面
        // 仲要篩「呢一代有冇碼」同埋「喺唔喺而家個範圍入面」，篩完隨時剩返冇幾隻。
        val due = vm.progress.dueChars(gen, (quota * 6).coerceIn(20, 200))
        val infos = vm.db.infos(due)
        for (cp in due) {
            if (review.size >= quota) break
            val info = infos[cp] ?: continue
            if (!info.hasGen(gen)) continue
            if (reviewInScope) {
                val included = if (selected != null) cp in selected
                    else info.tier in scope.minTier..scope.maxTier && cp in scope.cpFrom..scope.cpTo
                if (!included) continue
            } else if (scope.regional && !options.allows(cp)) continue
            review.add(cp)
        }
    }
    val out = LinkedHashSet<Int>(review)
    val fresh = selected?.apply { shuffle() }?.take(size * 2) ?: vm.db.randomFrom(scope, gen, size * 2, options)
    for (cp in fresh) {
        if (out.size >= size) break
        out.add(cp)
    }
    Round(out.toList().shuffled(), review.toSet())
}

@Composable
fun RoundResult(
    correct: Int,
    wrong: Int,
    cpm: Int,
    reviewed: Int = 0,
    skipped: Int = 0,
    onAgain: () -> Unit
) {
    val total = correct + wrong
    // Enter／Space 即刻再嚟一組，打完唔使伸手摸滑鼠
    CenteredPane(Modifier.submitOnEnter(Unit, onAgain)) {
        Text("練習完成", style = MaterialTheme.typography.headlineMediumEmphasized)
        Spacer(Modifier.height(20.dp))
        StatRow(
            "${if (total == 0) 0 else correct * 100 / total}%" to "準確率",
            "$correct" to tr("答啱", "答對"),
            "$wrong" to "答錯",
            "$cpm" to "字／分"
        )
        if (reviewed > 0 || skipped > 0) {
            Spacer(Modifier.height(16.dp))
            Text(
                buildString {
                    if (reviewed > 0) append(tr("重溫咗 $reviewed 個錯字", "複習 $reviewed 個錯字"))
                    if (reviewed > 0 && skipped > 0) append("，")
                    if (skipped > 0) append(tr("跳過咗 $skipped 題（唔計分）", "略過 $skipped 題（不計分）"))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(28.dp))
        Button(onClick = onAgain, modifier = Modifier.noFocus()) { EnterLabel(tr("再嚟一組", "再練一組")) }
        Spacer(Modifier.height(4.dp))
    }
}

/** 大掣上面嘅字；接咗實體鍵盤就加粒「↵」鍵帽，話你知撳 Enter 都得。 */
@Composable
fun EnterLabel(text: String, fontSize: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = fontSize)
        if (hasHardwareKeyboard()) {
            Spacer(Modifier.width(8.dp))
            Text(
                "↵",
                Modifier
                    .border(1.dp, LocalContentColor.current.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

/** 一行大數字。窄機或者字型開大咗擺唔落就自動換行，唔會撐爆。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatRow(vararg stats: Pair<String, String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        stats.forEach { (value, label) -> BigStat(value, label) }
    }
}

@Composable
fun BigStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            color = MaterialTheme.colorScheme.primary
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * 練習範圍選單。日常、小學和編碼字集分開選擇。
 * 每項嘅字數由 view model 喺背景計，計好自動填返上去。
 */
@Composable
fun ScopeDialog(
    prefs: Prefs,
    current: Scope,
    countOf: (Scope) -> Int?,
    onPick: (Scope) -> Unit,
    onDismiss: () -> Unit,
    showsExtra: Boolean = false,
    extra: @Composable () -> Unit = {}
) {
    val counts: Map<Scope, Int> = Scope.entries.mapNotNull { sc -> countOf(sc)?.let { sc to it } }.toMap()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (showsExtra) "練習設定" else "練習範圍") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                RegionChoice(prefs)
                Text(
                    if (prefs.region == Region.HK)
                        "香港粵語語料 · 參考粵典詞頻" else "台灣書面與口語語料 · 參考國教院詞頻",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ScopeGroup.entries.forEach { group ->
                    if (group != ScopeGroup.DAILY) HorizontalDivider(Modifier.padding(top = 10.dp))
                    Text(
                        if (group == ScopeGroup.SCHOOL && prefs.region == Region.TW) "國小參考" else group.title,
                        Modifier.padding(top = 10.dp, bottom = 2.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (group == ScopeGroup.SCHOOL) {
                        Text(
                            if (prefs.region == Region.HK) "朗文 2001 分級參考 · 經 Unihan 收錄"
                            else "依國小字頻調查編選，非指定年級字表",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SchoolFilter(prefs)
                    }
                    Scope.entries.filter { it.group == group }.forEach { s ->
                        // 呢一代一隻字都冇嘅範圍唔畀揀（揀咗都係出一版空白）；未數好就照畀揀
                        val n = counts[s]
                        val usable = n != 0 || s == current
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = usable) { onPick(s) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = s == current, onClick = { onPick(s) }, enabled = usable)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    s.title(prefs.region),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (usable) Color.Unspecified
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                )
                                val countLabel = when (n) {
                                    null -> ""
                                    0 -> tr("呢代冇字", "此版本無可用字")
                                    else -> "${"%,d".format(n)} 字"
                                }
                                val detail = listOf(s.description(prefs.practiceOptions), countLabel).filter(String::isNotEmpty).joinToString("・")
                                if (detail.isNotEmpty()) {
                                    Text(detail, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    if (group == ScopeGroup.FORMS && showsExtra) {
                        HorizontalDivider(Modifier.padding(vertical = 10.dp))
                        extra()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("關閉") } }
    )
}

@Composable
internal fun SchoolFilter(prefs: Prefs) {
    SwitchRow(
        "按年級練習時篩選常見字",
        "低、中、高年級分別取當地前 1,000、2,000、3,000 字的交集。",
        prefs.frequentSchoolOnly
    ) { prefs.frequentSchoolOnly = it }
}
