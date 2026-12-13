package com.cangjie.practice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.data.Scope
import com.cangjie.practice.engine.SurvivalGame
import com.cangjie.practice.ui.CenteredPane
import com.cangjie.practice.engine.CodeState
import com.cangjie.practice.ui.LoadingPane
import com.cangjie.practice.ui.noFocus
import com.cangjie.practice.ui.submitOnEnter
import com.cangjie.practice.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 每題出幾多隻字落 session 度。太少會太密咁查資料庫，太多就唔夠貼關卡難度。 */
private const val BATCH = 16
private const val TICK_MS = 100L
private const val MAX_TICK_MS = 500L

/** 答錯／爆時間之後停幾耐先出下一題（要俾人望到正確答案）。 */
private const val MISS_PAUSE_MS = 1300L

private enum class Phase { Intro, Playing, Over }

/**
 * 生存挑戰。
 *
 * 規則同計分喺 [SurvivalGame]，出題同判啱錯照用 [TypingArea]／`TypingSession`，
 * 呢度負責將兩邊夾埋：倒數、換題、扣命、升關換字。
 */
@Composable
fun SurvivalScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val prefs = vm.prefs
    val session = vm.survival
    val gen = prefs.generation

    val game = vm.survivalGame
    // 轉方向係同一個 navigation entry；退出返回玩法選單再入就由頭開局。
    val options = prefs.practiceOptions
    var startedInEntry by rememberSaveable(gen, options) { mutableStateOf(false) }
    val phase = when {
        !startedInEntry || game.generation != gen -> Phase.Intro
        game.over -> Phase.Over
        else -> Phase.Playing
    }
    var best by remember { mutableIntStateOf(0) }
    var beatBest by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        best = withContext(Dispatchers.IO) { vm.progress.best(SurvivalGame.BEST_KEY) }
    }

    LaunchedEffect(phase, game.loadingQuestions) {
        if (phase != Phase.Playing || !game.loadingQuestions) return@LaunchedEffect
        val level = game.level
        val band = SurvivalGame.tierBand(level)
        val pool = when (level) {
            1 -> Scope.SCHOOL_DAILY
            2 -> Scope.COMMON
            3 -> Scope.COMMON2
            4 -> Scope.LESS
            else -> null
        }
        val loaded = withContext(Dispatchers.IO) {
            val cps = if (pool == null) vm.db.randomTier(gen, band.first, band.last, BATCH)
                else vm.db.randomFrom(pool, gen, BATCH, options)
            cps to vm.db.infos(cps.distinct())
        }
        if (prefs.generation != gen || prefs.practiceOptions != options) return@LaunchedEffect
        session.load(loaded.first, loaded.second)
        game.questionsLoaded()
    }

    fun start() {
        game.start(gen)
        startedInEntry = true
        beatBest = false
    }

    fun finish() {
        beatBest = game.score > best && game.score > 0
        vm.recordBest(SurvivalGame.BEST_KEY, game.score)
        best = maxOf(best, game.score)
    }

    /**
     * 落下一題。升咗關（或者呢批字用晒）就要喺背景換過一批；唔使換就即刻換題 ——
     * 答啱之後直接打下一個字嘅碼，TypingArea 要見到題號即刻變咗先會入呢個碼。
     * 以前連呢種情況都丟入 coroutine，題號遲一拍先變，第一個碼就靜靜雞冇咗。
     */
    fun advance() {
        if (game.over || game.loadingQuestions || session.state == CodeState.Typing) return
        if (game.level == game.loadedLevel && session.next()) game.beginQuestion()
        else game.requestQuestions()
    }

    fun onMiss(timeout: Boolean) {
        game.onMiss(timeout)
        if (game.over) finish()
    }

    // 轉方向後如果仲喺錯題結果，就繼續安排下一題。
    val token = session.serial
    LaunchedEffect(phase, game.loadingQuestions, token, session.state) {
        if (phase != Phase.Playing || game.loadingQuestions || session.state != CodeState.Wrong) return@LaunchedEffect
        delay(MISS_PAUSE_MS)
        if (session.serial == token) advance()
    }

    // 倒數。答完（state 唔再係 Typing）就停 —— 睇緊答案嗰陣唔應該仲喺度扣時間。
    // 扣嘅係真正過咗幾耐，唔係假設每次 delay 都準時：平價機忙嗰陣 delay(100) 可以遲成倍，
    // 舊做法等於靜靜雞俾多咗時間。一次最多扣 [MAX_TICK_MS]，部機瞓咗一陣（GC、拖窗）唔會即刻爆。
    LaunchedEffect(phase) {
        var last = System.nanoTime()
        while (phase == Phase.Playing) {
            delay(TICK_MS)
            val t = System.nanoTime()
            val elapsed = ((t - last) / 1_000_000L).coerceIn(0L, MAX_TICK_MS)
            last = t
            if (game.over || prefs.generation != gen) break
            if (game.loadingQuestions || session.state != CodeState.Typing || session.current == null) continue
            if (game.tick(elapsed)) {
                // 爆咗時間：當答錯，順手攤開答案
                val cp = session.current?.cp ?: 0
                session.reveal()
                vm.record(
                    cp, gen, false, session.elapsedOnItem(), true, "survival",
                    hintLevel = 4, codeLen = session.suggestedCode(gen).length
                )
                onMiss(timeout = true)
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        when (phase) {
            Phase.Intro -> SurvivalIntro(best, onStart = { start() }, onBack = onBack)
            Phase.Over -> SurvivalResult(game, maxOf(best, game.score), beatBest, onAgain = { start() }, onBack = onBack)
            Phase.Playing -> {
                SurvivalHud(game)
                if (game.loadingQuestions) {
                    LoadingPane()
                } else {
                    TypingArea(
                        session = session,
                        prefs = prefs,
                        mode = prefs.gameJudgeMode,
                        // 放棄呢題會扣命，扣咗命就唔畀重試。
                        allowSkip = false,
                        allowRetry = false,
                        onAnswered = { ok, ms, hinted ->
                            vm.record(
                                session.current?.cp ?: 0, gen, ok, ms, hinted, "survival",
                                hintLevel = session.hintLevel,
                                codeLen = session.suggestedCode(gen).length
                            )
                            if (ok) game.onCorrect(hinted) else onMiss(timeout = false)
                        },
                        onAdvance = { advance() }
                    )
                }
            }
        }
    }
}

/**
 * 遊戲 HUD：命、分數、連擊、關卡同倒數條。
 *
 * 倒數條係 Expressive 嗰條波浪 —— 時間夠嘅時候慢慢郁，剩返三成就轉錯誤色，
 * 唔使睇數字都知有幾急。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SurvivalHud(game: SurvivalGame) {
    val cs = MaterialTheme.colorScheme
    val fraction = game.timeFraction
    val urgent = fraction < 0.3f
    val remaining = animateFloatAsState(
        targetValue = fraction,
        animationSpec = if (fraction == 1f || fraction == 0f) snap()
            else tween(TICK_MS.toInt(), easing = LinearEasing),
        label = "survivalTime"
    )
    val levelName = survivalLevelName(game.level)
    val barColor by animateColorAsState(
        if (urgent) cs.error else cs.primary,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "timerColor"
    )
    // 連擊升到就彈大少少，望得出有嘢發生
    val comboScale by animateFloatAsState(
        if (game.multiplier > 1) 1f + (game.multiplier - 1) * 0.06f else 1f,
        MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "comboScale"
    )

    Surface(color = cs.surfaceContainer) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 4.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(SurvivalGame.MAX_LIVES) { i ->
                        Icon(
                            if (i < game.lives) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (i == 0) {
                                tr("剩返 ${game.lives} 條命", "剩餘 ${game.lives} 條命")
                            } else null,
                            tint = if (i < game.lives) cs.error else cs.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    "${game.score}",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = cs.primary,
                    maxLines = 1
                )
                if (game.multiplier > 1) {
                    Box(Modifier.graphicsLayer { scaleX = comboScale; scaleY = comboScale }) {
                        MetaPill("連擊 ×${game.multiplier}", cs.tertiaryContainer, cs.onTertiaryContainer)
                    }
                }
                MetaPill("第 ${game.level} 關・$levelName")
            }
            Spacer(Modifier.height(4.dp))
            LinearWavyProgressIndicator(
                progress = { remaining.value },
                color = barColor,
                modifier = Modifier.fillMaxWidth()
            )
            // 上一題嘅結果：得分、升關、爆時間，全部喺同一行講，唔會撞位
            val note = when {
                game.lastGain > 0 -> "+${game.lastGain}"
                game.lastWasTimeout -> tr("夠鐘，扣一條命", "時間到，扣一條命")
                else -> ""
            }
            AnimatedVisibility(note.isNotEmpty()) {
                Text(
                    note,
                    Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (game.lastGain > 0 || game.justLeveledUp) cs.tertiary else cs.error
                )
            }
        }
    }
}

@Composable
private fun survivalLevelName(level: Int): String = when (level) {
    1 -> tr("小學常用字", "國小常用字")
    2 -> "日常常用字"
    3 -> "次常用字"
    4 -> "較少用字"
    5, 6 -> "Big5 字集"
    7, 8 -> "進階字集"
    9, 10 -> "基本區"
    11 -> tr("擴展 A 區", "擴充 A 區")
    else -> "罕用字"
}

@Composable
private fun SurvivalIntro(best: Int, onStart: () -> Unit, onBack: () -> Unit) {
    CenteredPane(Modifier.submitOnEnter(Unit, onStart)) {
        RuleLine(tr(
            "三條命。答錯或者超時就扣一條，每過三關補返一條。",
            "三條命。答錯或超時扣一條，每通過三關補回一條。"
        ))
        RuleLine(tr(
            "每答啱五題升一關。第一關每題 9 秒，之後逐關減到最短 3.5 秒。",
            "每答對五題升一關。第一關每題 9 秒，時間逐關縮短至最少 3.5 秒。"
        ))
        RuleLine(tr(
            "每連續答啱五題，得分倍數加 1，最多 5 倍。用提示嗰題唔計分，仲會斷連擊。",
            "每連續答對五題，得分倍率加 1，最高 5 倍。使用提示的題目不計分，並會中斷連擊。"
        ))
        Spacer(Modifier.height(18.dp))
        if (best > 0) {
            Text("最高分 $best", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.noFocus()) { Text(tr("換玩法", "返回挑戰")) }
            Button(onClick = onStart, modifier = Modifier.heightIn(min = 50.dp).noFocus()) {
                EnterLabel("開始", fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun RuleLine(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SurvivalResult(
    game: SurvivalGame,
    best: Int,
    isRecord: Boolean,
    onAgain: () -> Unit,
    onBack: () -> Unit
) {
    CenteredPane(Modifier.submitOnEnter(Unit, onAgain)) {
        Text(tr("玩完喇", "挑戰結束"), fontSize = 30.sp, fontWeight = FontWeight.Bold)
        if (isRecord) {
            Spacer(Modifier.height(6.dp))
            Text("新高分", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        StatRow(
            "${game.score}" to "分數",
            "${game.level}" to "關卡",
            "${game.bestCombo}" to "最長連擊",
            "${game.solved}" to tr("答啱", "答對")
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "最高分 $best・失誤 ${game.missed} 次",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.noFocus()) { Text(tr("換玩法", "返回挑戰")) }
            Button(onClick = onAgain, modifier = Modifier.noFocus()) { EnterLabel(tr("再嚟一鋪", "再挑戰")) }
        }
    }
}
