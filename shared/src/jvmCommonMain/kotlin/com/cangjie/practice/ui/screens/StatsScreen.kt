package com.cangjie.practice.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.ui.tr
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.CharInfo
import com.cangjie.practice.data.DayStat
import com.cangjie.practice.data.MistakeRow
import com.cangjie.practice.data.RetentionStat
import com.cangjie.practice.data.Summary
import com.cangjie.practice.ui.EmptyPane
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.LoadingPane
import com.cangjie.practice.ui.noFocus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatsScreen(vm: AppViewModel, onReview: () -> Unit, modifier: Modifier = Modifier) {
    val gen = vm.prefs.generation
    var summary by remember { mutableStateOf<Summary?>(null) }
    var daily by remember { mutableStateOf<List<DayStat>>(emptyList()) }
    var mistakes by remember { mutableStateOf<List<MistakeRow>>(emptyList()) }
    // 錯字嘅字料一次過喺背景查定。之前係喺每個 list item 度即場查，
    // 即係碌到邊查到邊，成條 list 都喺主執行緒撞資料庫，碌落去會窒。
    var mistakeInfos by remember { mutableStateOf<Map<Int, CharInfo>>(emptyMap()) }
    var today by remember { mutableIntStateOf(0) }
    var forgetting by remember { mutableStateOf<Int?>(null) }
    var retention by remember { mutableStateOf<RetentionStat?>(null) }

    // vm.dataVersion：清除、還原備份或者剔走錯字之後要重新查。呢版嘅 state 會俾 Nav3 保住，
    // 唔跟住呢個數就會喺設定度清完，撳返嚟仲見返啲舊數。
    LaunchedEffect(gen, vm.ready, vm.dataVersion) {
        // 喺背景一次過查齊，查完先喺主執行緒一齊寫返落 state —— 唔好喺 IO 線度逐個寫，
        // 畫面會逐格跳（數字出咗、錯字簿未出），而且同 AppViewModel 講嗰個 invalidation 問題一樣危險
        val loaded = withContext(Dispatchers.IO) {
            val rows = vm.progress.allMistakes(gen, 200)
            StatsData(
                summary = vm.progress.summary(gen),
                daily = vm.progress.dailyStats(SPAN),
                today = vm.progress.todayCount(),
                retention = vm.progress.retentionStat(),
                mistakes = rows,
                infos = if (vm.ready) vm.db.infos(rows.map { it.cp }) else emptyMap()
            )
        }
        summary = loaded.summary
        daily = loaded.daily
        today = loaded.today
        retention = loaded.retention
        mistakeInfos = loaded.infos
        mistakes = loaded.mistakes
    }

    val s = summary
    LazyColumn(modifier.fillMaxSize().readablePane(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(16.dp)) {
                if (s != null) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val gap = 10.dp
                        val minCardWidth = 90.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                        val columns = ((maxWidth + gap) / (minCardWidth + gap)).toInt().coerceIn(1, 3)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            verticalArrangement = Arrangement.spacedBy(gap),
                            maxItemsInEachRow = columns
                        ) {
                            val card = Modifier.weight(1f)
                            StatCard("${s.streak}", tr("連續日數", "連續天數"), card)
                            StatCard("${s.total}", "累計練習", card)
                            StatCard("${if (s.total == 0) 0 else s.correct * 100 / s.total}%", "準確率", card)
                            StatCard("${s.bestCpm}", "最快字／分", card)
                            StatCard("${s.learned}", "已掌握", card)
                            StatCard("${s.dueCount}", tr("待重溫", "待複習"), card)
                        }
                    }
                }
                // Show the current review calibration when enough results are available.
                retention?.let { r ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        buildString {
                            append(tr("重溫目標 ${vm.prefs.targetRetention}%", "複習目標 ${vm.prefs.targetRetention}%"))
                            if (r.measured > 0) append("・實測 ${r.measured}%")
                            append("・間隔 ×")
                            append("%.2f".format(r.multiplier / 100.0))
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
                val goal = vm.prefs.dailyGoal
                Text("今日目標 $today / $goal", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                LinearWavyProgressIndicator(
                    progress = { if (goal == 0) 0f else (today.toFloat() / goal).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
                Text("最近練習量", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                DailyChart(daily)
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("錯字簿", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    if (mistakes.isNotEmpty()) {
                        // 未有到期嘅字，重溫頁會攞返成本錯字簿出題，唔好寫「重溫 1 個」
                        val due = s?.dueCount ?: 0
                        Button(onClick = onReview) { Text(if (due > 0) tr("重溫 $due 個字", "複習 $due 個字") else tr("重溫錯字", "複習錯字")) }
                    }
                }
                if (mistakes.isEmpty()) {
                    Text(
                        tr("暫時未有錯字。答錯或者用過提示嘅字會記喺呢度。", "目前沒有錯字。答錯或使用提示的字會記錄在這裡。"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(mistakes, key = { it.cp }) { m ->
            val info = mistakeInfos[m.cp]
            if (info != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        // 撳一下就由錯字簿剔走 —— 咁樣嘅動作要問一問，
                        // 唔係碌緊個名單撞親就靜靜雞冇咗個字，仲要冇得還原
                        .clickable { forgetting = m.cp }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HanText(info.text, fontSize = 30.sp, modifier = Modifier.width(46.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${Cangjie.toRadicals(info.primary(gen))}　${info.primary(gen).uppercase()}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            // 「級」係由排程器嗰個間隔換算出嚟（1／3／7／21 日做界），
                            // 唔再係 Leitner 嗰五格固定間隔，所以叫「級」唔叫「格」
                            tr("錯 ${m.wrong} 次・啱 ${m.right} 次・第 ${m.box + 1} 級", "答錯 ${m.wrong} 次・答對 ${m.right} 次・第 ${m.box + 1} 級"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LeitnerDots(m.box)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            }
        }
    }

    forgetting?.let { cp ->
        val ch = mistakeInfos[cp]?.text ?: ""
        AlertDialog(
            onDismissRequest = { forgetting = null },
            title = { Text(tr("由錯字簿刪走「$ch」？", "從錯字簿移除「$ch」？")) },
            text = { Text(tr("之後再答錯會加返入錯字簿。", "再次答錯時會重新加入。")) },
            confirmButton = {
                TextButton(onClick = { vm.forget(cp, gen); forgetting = null }) {
                    Text(tr("刪走", "移除"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { forgetting = null }) { Text("取消") } }
        )
    }
}

private class StatsData(
    val summary: Summary,
    val daily: List<DayStat>,
    val today: Int,
    val retention: RetentionStat,
    val mistakes: List<MistakeRow>,
    val infos: Map<Int, CharInfo>
)

@Composable
private fun LeitnerDots(box: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(5) { i ->
            Box(
                Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (i <= box) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
            )
        }
    }
}

@Composable
fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Text(
            label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

private const val SPAN = 21

@Composable
private fun DailyChart(days: List<DayStat>) {
    if (days.isEmpty()) {
        Text(tr("未有紀錄", "尚無紀錄"), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    // 砌二十一格日子要開 SimpleDateFormat／Calendar，唔好每次 recompose 都砌過
    val slots = remember(days) {
        val byDay = days.associateBy { it.day }
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, -(SPAN - 1))
        (0 until SPAN).map {
            val key = fmt.format(cal.time)
            cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
            key to (byDay[key]?.total ?: 0)
        }
    }
    val max = slots.maxOf { it.second }.coerceAtLeast(1)
    Row(
        Modifier
            .fillMaxWidth()
            .height(90.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        slots.forEachIndexed { i, (day, total) ->
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((70 * total / max).dp.coerceAtLeast(3.dp))
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(
                            if (total > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
                Text(
                    if (i % 5 == 0 || i == SPAN - 1) day.takeLast(2) else " ",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ReviewScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val prefs = vm.prefs
    val session = vm.review
    val gen = prefs.generation
    // 呢個 entry 出過邊一代嘅題。轉咗去第個 tab 再返嚟，rememberSaveable 會攞返呢個數，
    // 就知道唔使重新出題 —— 以前一轉 tab 返嚟就由頭重溫過，做到一半嘅冇晒。
    var loadedGen by rememberSaveable { mutableIntStateOf(0) }
    val resumable = loadedGen == gen && session.loaded
    var loading by remember { mutableStateOf(!resumable) }
    // 撳「重新開始」：再攞一批到期嘅字。以前嗰粒 Refresh 係「返回」，同練習頁同一個圖示兩個意思
    var reloads by remember { mutableIntStateOf(0) }

    LaunchedEffect(gen, reloads) {
        if (reloads == 0 && loadedGen == gen && session.loaded) return@LaunchedEffect
        loading = true
        val loaded = withContext(Dispatchers.IO) {
            // 到期嘅嘢由排程器揀；一個都未到期就攞返本錯字簿出嚟練（好過話你聽「冇嘢做」）
            val cap = prefs.reviewCap.coerceIn(5, 200)
            val due = vm.progress.dueChars(gen, cap)
            val cps = due.ifEmpty { vm.progress.allMistakes(gen, cap).map { it.cp } }
            cps to vm.db.infos(cps.distinct())
        }
        session.load(loaded.first, loaded.second)
        loadedGen = gen
        loading = false
    }

    Column(modifier.fillMaxSize()) {
        SessionBar(
            left = tr("錯字重溫", "錯字複習"),
            middle = if (session.total > 0) "${session.index + 1} / ${session.total}" else "",
            right = if (session.answered > 0) "準確率 ${session.accuracy}%" else "",
            progress = session.progress,
            onRestart = { reloads++ }
        )
        when {
            loading -> LoadingPane()
            session.total == 0 -> EmptyPane(
                tr("暫時冇字要重溫", "目前沒有待複習的字"),
                tr("答錯或用過提示嘅字，到期就會喺呢度出現。", "答錯或使用提示的字會在複習到期時出現。"),
                action = { Button(onClick = onBack, modifier = Modifier.noFocus()) { Text("返回") } }
            )
            // 做完一節：「再嚟一組」就再攞一批到期嘅字（冇就攞返錯字簿），唔係彈返出去
            session.finished -> RoundResult(session.correct, session.wrong, session.charsPerMinute(), onAgain = { reloads++ })
            else -> TypingArea(
                session = session,
                prefs = prefs,
                onAnswered = { ok, ms, hinted ->
                    vm.record(
                        session.current?.cp ?: 0, gen, ok, ms, hinted, "review",
                        hintLevel = session.hintLevel,
                        codeLen = session.suggestedCode(gen).length
                    )
                },
                onAdvance = { session.next() }
            )
        }
    }
}
