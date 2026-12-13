package com.cangjie.practice.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.engine.SurvivalGame
import com.cangjie.practice.ui.CenteredPane
import com.cangjie.practice.ui.EmptyPane
import com.cangjie.practice.ui.LoadingPane
import com.cangjie.practice.ui.KeyHint
import com.cangjie.practice.ui.cangjieHardwareKeys
import com.cangjie.practice.ui.noFocus
import com.cangjie.practice.ui.showKeyHints
import com.cangjie.practice.ui.submitOnEnter
import com.cangjie.practice.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val DURATIONS = listOf(60, 120, 180)

/**
 * 挑戰頁：揀玩法。
 *
 * 兩隻玩法性格好唔同 ——「限時挑戰」係鬥快、鬥準；
 * 「生存挑戰」係逐題倒數、扣命、越打越難，容錯低好多。
 */
@Composable
fun ChallengeHubScreen(
    vm: AppViewModel,
    onTimeAttack: () -> Unit,
    onSurvival: () -> Unit,
    modifier: Modifier = Modifier
) {
    var bests by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(Unit) {
        bests = withContext(Dispatchers.IO) { vm.progress.allBests() }
    }

    CenteredPane(modifier) {
        GameCard(
            icon = Icons.Default.Timer,
            title = "限時挑戰",
            desc = tr("限時 1 至 3 分鐘，鬥快鬥準。", "在 1 至 3 分鐘內挑戰打字速度與準確率。"),
            best = bests["cpm"]?.takeIf { it > 0 }?.let { "個人最佳 $it 字／分" },
            onClick = onTimeAttack
        )
        Spacer(Modifier.height(12.dp))
        GameCard(
            icon = Icons.Default.Favorite,
            title = "生存挑戰",
            desc = tr("三條命，每題倒數。過關之後會越嚟越難。", "三條命，每題倒數，難度隨關卡提高。"),
            best = bests[SurvivalGame.BEST_KEY]?.takeIf { it > 0 }?.let { "最高分 $it" },
            onClick = onSurvival
        )
    }
}

@Composable
private fun GameCard(
    icon: ImageVector,
    title: String,
    desc: String,
    best: String?,
    onClick: () -> Unit
) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(
                icon, null,
                Modifier.padding(end = 14.dp, top = 2.dp).size(28.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (best != null) {
                    Spacer(Modifier.height(6.dp))
                    MetaPill(
                        best,
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 限時挑戰

@Composable
fun TimeAttackScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val prefs = vm.prefs
    val session = vm.challenge
    val gen = prefs.generation
    val scope = prefs.scope
    val options = prefs.practiceOptions
    val configKey = "$gen/${scope.name}/$options"
    val cscope = rememberCoroutineScope()

    var duration by rememberSaveable { mutableIntStateOf(60) }
    /*
     * 幾時完（epoch 毫秒），0 = 未開始。倒數用牆鐘計，唔再逐秒 `delay(1000)` 減一：
     *  - delay 每次都遲少少，一分鐘累積落嚟會多出一兩秒；
     *  - 行緊嗰陣轉咗去第個 tab，舊做法個倒數會停，但字／分鐘嘅分母（牆鐘）照加，
     *    返嚟打完個成績就無啦啦跌咗一截。
     */
    var endsAt by rememberSaveable { mutableLongStateOf(0L) }
    var done by rememberSaveable { mutableStateOf(false) }
    var remaining by remember { mutableIntStateOf(duration) }
    // 撳咗「開始」、喺背景出緊題。以前呢段時間會閃返個介紹頁出嚟
    var starting by remember { mutableStateOf(false) }
    // best 係「呢一鋪之前」嘅最佳。時間一到就即刻鎖住佢先，然後再寫新紀錄入資料庫，
    // 唔係嘅話寫完再讀返出嚟，best 已經等於今鋪成績，永遠都唔會顯示到「新紀錄」。
    var best by remember { mutableIntStateOf(0) }
    var beatBest by rememberSaveable { mutableStateOf(false) }
    // 出完一批喺背景補緊字。補緊嗰陣再撳下一題唔好又補多一批 ——
    // 兩批一齊到會 next() 兩次，靜靜雞跳走一題。
    var loadingMore by remember { mutableStateOf(false) }
    // 範圍入面呢一代一隻字都冇（例如三代嘅「相容漢字補充」）
    var empty by remember(configKey) { mutableStateOf(false) }
    LaunchedEffect(gen) { best = withContext(Dispatchers.IO) { vm.progress.best("cpm") } }

    // Process 回收後冇咗題目，或者轉咗代／範圍，都用返新設定開局。
    val stale = endsAt > 0L && (!session.loaded || session.configKey != configKey) && !starting
    LaunchedEffect(stale) {
        if (stale) {
            endsAt = 0L
            done = false
        }
    }
    val running = endsAt > 0L && !done && !stale

    LaunchedEffect(endsAt, done, stale) {
        if (endsAt == 0L || done || stale) return@LaunchedEffect
        while (true) {
            val left = endsAt - System.currentTimeMillis()
            remaining = ((left + 999) / 1000).toInt().coerceAtLeast(0)
            if (left <= 0) break
            delay(minOf(left, 250L))
        }
        // 時間到即刻停錶（停喺啱啱夠鐘嗰刻，唔係而家 —— 可能喺第個 tab 過咗鐘先返嚟），
        // 結果頁同最佳紀錄用同一個數
        session.stopClock(at = endsAt)
        val cpm = session.charsPerMinute()
        done = true
        beatBest = cpm > best && cpm > 0
        vm.recordBest("cpm", cpm)
        best = maxOf(best, cpm)
    }

    fun start() {
        if (starting) return
        starting = true
        empty = false
        cscope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val cps = vm.db.randomFrom(scope, gen, 120, options)
                    cps to vm.db.infos(cps.distinct())
                }
                if (prefs.generation != gen || prefs.scope != scope || prefs.practiceOptions != options) return@launch
                if (loaded.first.isEmpty()) {
                    empty = true
                    return@launch
                }
                session.load(loaded.first, loaded.second)
                session.configKey = configKey
                done = false
                remaining = duration
                endsAt = System.currentTimeMillis() + duration * 1000L
            } finally {
                starting = false
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        if (running) {
            SessionBar(
                left = scope.title(options.region),
                middle = "$remaining 秒",
                right = "${session.charsPerMinute()} 字／分",
                progress = 1f - remaining.toFloat() / duration
            )
        }

        when {
            starting -> LoadingPane()
            empty -> EmptyPane(
                tr("呢個範圍冇字練", "這個範圍沒有可練習的字"),
                tr("去設定換個範圍，或者轉另一代倉頡。", "請在設定中變更練習範圍或倉頡版本。"),
                action = { OutlinedButton(onClick = onBack) { Text(tr("換玩法", "返回挑戰")) } }
            )
            done && !stale -> ChallengeResult(
                session.correct, session.wrong, session.charsPerMinute(), beatBest,
                onAgain = { start() }, onBack = onBack
            )
            !running -> ChallengeIntro(duration, { duration = it; remaining = it }, best, prefs.showShortcutHints) { start() }
            else -> TypingArea(
                session = session,
                prefs = prefs,
                // 鬥快嘅玩法：打啱即刻過，唔使逐個字撳剔（除非揀咗嚴格模式）
                mode = prefs.gameJudgeMode,
                onAnswered = { ok, ms, hinted ->
                    vm.record(
                        session.current?.cp ?: 0, gen, ok, ms, hinted, "challenge",
                        hintLevel = session.hintLevel,
                        codeLen = session.suggestedCode(gen).length
                    )
                },
                onAdvance = {
                    if (session.index + 1 < session.total) {
                        session.next()
                    } else if (!loadingMore) {
                        loadingMore = true
                        val roundEnd = endsAt
                        cscope.launch {
                            try {
                                val more = withContext(Dispatchers.IO) {
                                    val cps = vm.db.randomFrom(scope, gen, 120, options)
                                    cps to vm.db.infos(cps.distinct())
                                }
                                // 補題可能喺夠鐘或者下一局開咗之後先返嚟。
                                if (done || endsAt != roundEnd || System.currentTimeMillis() >= roundEnd ||
                                    prefs.generation != gen || prefs.scope != scope || prefs.practiceOptions != options
                                ) return@launch
                                session.append(more.first, more.second)
                                session.next()
                            } finally {
                                loadingMore = false
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ChallengeIntro(
    duration: Int,
    onDuration: (Int) -> Unit,
    best: Int,
    showShortcutHints: Boolean,
    onStart: () -> Unit
) {
    // Enter／Space 開始；1–3 揀分鐘
    CenteredPane(
        Modifier.cangjieHardwareKeys(
            Unit, onKey = {}, onBackspace = {}, onSubmit = onStart,
            onDigit = { n -> DURATIONS.getOrNull(n - 1)?.let(onDuration) }
        )
    ) {
        Text(
            tr("用提示或者睇答案嗰題唔計分。", "使用提示或查看答案的題目不計分。"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            val hints = showKeyHints(showShortcutHints)
            DURATIONS.forEachIndexed { i, d ->
                FilterChip(
                    selected = d == duration,
                    onClick = { onDuration(d) },
                    label = {
                        Text("${d / 60} 分鐘")
                        if (hints) { Spacer(Modifier.width(6.dp)); KeyHint("${i + 1}") }
                    },
                    modifier = Modifier.noFocus()
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        if (best > 0) Text("個人最佳 $best 字／分鐘", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onStart, modifier = Modifier.heightIn(min = 50.dp).noFocus()) {
            EnterLabel("開始", fontSize = 18.sp)
        }
    }
}

@Composable
private fun ChallengeResult(
    correct: Int,
    wrong: Int,
    cpm: Int,
    isRecord: Boolean,
    onAgain: () -> Unit,
    onBack: () -> Unit
) {
    CenteredPane(Modifier.submitOnEnter(Unit, onAgain)) {
        Text(tr("夠鐘喇", "時間到"), fontSize = 30.sp, fontWeight = FontWeight.Bold)
        if (isRecord) {
            Spacer(Modifier.height(6.dp))
            Text("新紀錄", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
        StatRow(
            "$cpm" to "字／分",
            "$correct" to tr("答啱", "答對"),
            "$wrong" to "答錯",
            "${if (correct + wrong == 0) 0 else correct * 100 / (correct + wrong)}%" to "準確率"
        )
        Spacer(Modifier.height(28.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.noFocus()) { Text(tr("換玩法", "返回挑戰")) }
            Button(onClick = onAgain, modifier = Modifier.noFocus()) { EnterLabel("再挑戰") }
        }
    }
}
