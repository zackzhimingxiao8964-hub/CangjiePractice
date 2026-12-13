package com.cangjie.practice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.data.auxiliaryShapes
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.CharInfo
import com.cangjie.practice.data.Curriculum
import com.cangjie.practice.data.Lesson
import com.cangjie.practice.engine.QuizGlyph
import com.cangjie.practice.engine.RadicalQuiz
import com.cangjie.practice.engine.SplitQuiz
import com.cangjie.practice.engine.TypingSession
import com.cangjie.practice.ui.CenteredPane
import com.cangjie.practice.ui.ExampleChars
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.LoadingPane
import com.cangjie.practice.ui.RuleCard
import com.cangjie.practice.ui.SplitBreakdown
import com.cangjie.practice.ui.noFocus
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.ui.rememberTeachingCodes
import com.cangjie.practice.ui.submitOnEnter
import com.cangjie.practice.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 字根課程：由日月金木行起，一課教一兩個字母，之後淨係用學過嘅字母砌得出嘅字嚟練。
 * 每學完一類字母（哲理、筆畫、人體、字形）就有一個「階段溫習」，成類一齊考。
 *
 * 課表本身喺 [Curriculum]（純資料，測得到），出字喺 `CangjieDb.lessonPool`，
 * 間隔重溫喺 `Scheduler`，拆碼練習出題喺 [SplitQuiz]。呢度淨係畫同接掣。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CurriculumScreen(
    vm: AppViewModel,
    onLesson: (Int) -> Unit,
    onCheckpoint: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = vm.prefs
    val cs = MaterialTheme.colorScheme
    val gen = prefs.generation
    val done = prefs.lessonDone.coerceIn(0, Curriculum.COUNT)
    val current = Curriculum.currentLesson(done)
    var showJump by remember { mutableStateOf(false) }

    // 可練字數同到期數要撞資料庫，所以喺背景攞；未攞到就唔顯示住（唔好畫個 0 呃人）。
    // 一定要 key 埋 dataVersion —— 喺設定度清完學習資料，返到嚟要重新查（StatsScreen 踩過呢個坑）。
    val stats by produceState<Pair<Int, Int>?>(null, gen, done, vm.ready, vm.dataVersion) {
        if (!vm.ready) return@produceState
        value = withContext(Dispatchers.IO) {
            // 用「連埋做緊嗰課」嘅字母算 —— 一課都未做嗰陣，`lettersUpTo(0)` 係空，
            // 個數就會係 0，一開波見到「0 字可以練」好似個 app 壞咗噉
            val letters = Curriculum.currentLesson(done).learned
            val pool = vm.db.lessonPool(letters, letters, gen, limit = 20_000).size
            pool to vm.progress.summary(gen).dueCount
        }
    }

    Column(modifier.fillMaxSize().readablePane()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        tr(
                            "由字根開始學，每課用學過嘅字根練拆碼同打字。",
                            "從字根開始，每課使用已學的字根練習拆碼和打字。"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatCard("$done / ${Curriculum.COUNT}", "課", Modifier.weight(1f))
                        StatCard("${Curriculum.lettersUpTo(done).length}", "已學字根", Modifier.weight(1f))
                        StatCard(stats?.first?.toString() ?: "…", "可練字數", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearWavyProgressIndicator(
                        progress = { done.toFloat() / Curriculum.COUNT },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    val due = stats?.second ?: 0
                    Button(
                        onClick = { onLesson(current.n) },
                        modifier = Modifier.fillMaxWidth().noFocus()
                    ) {
                        Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                Curriculum.allDone(done) ->
                                    tr("重溫第 ${current.n} 課", "複習第 ${current.n} 課")
                                done == 0 -> "開始第 1 課・${current.newRadicals}"
                                else -> "繼續第 ${current.n} 課・${current.newRadicals}"
                            }
                        )
                    }
                    if (due > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("今日有 $due 個字要重溫", "今天有 $due 個字待複習"),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { showJump = true }, modifier = Modifier.noFocus()) {
                        Text(tr("跳去其他課", "跳至指定課程"))
                    }
                }
            }
            Curriculum.LESSONS.forEach { lesson ->
                item(key = lesson.id) {
                    LessonRow(
                        lesson = lesson,
                        state = when {
                            lesson.n <= done -> LessonState.DONE
                            lesson.n == done + 1 -> LessonState.CURRENT
                            else -> LessonState.LOCKED
                        },
                        onClick = { onLesson(lesson.n) }
                    )
                }
                val ci = Curriculum.checkpointIndex(lesson.n)
                if (ci >= 0) {
                    val cp = Curriculum.CHECKPOINTS[ci]
                    item(key = cp.id) {
                        LessonRow(
                            lesson = cp,
                            state = when {
                                prefs.checkpointsDone and (1 shl ci) != 0 -> LessonState.DONE
                                cp.n <= done -> LessonState.CURRENT
                                else -> LessonState.LOCKED
                            },
                            onClick = { onCheckpoint(cp.n) }
                        )
                    }
                }
            }
        }
    }

    if (showJump) {
        JumpDialog(
            done = done,
            onPick = { prefs.lessonDone = it; showJump = false },
            onDismiss = { showJump = false }
        )
    }
}

private enum class LessonState { DONE, CURRENT, LOCKED }

@Composable
private fun Lesson.heading(): String =
    if (checkpoint) tr(title, "階段複習・$category") else title

@Composable
private fun LessonRow(lesson: Lesson, state: LessonState, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val locked = state == LessonState.LOCKED
    // 階段溫習縮入少少、用另一隻底色，一眼分得出唔係新一課
    val review = lesson.checkpoint
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = if (review) 28.dp else 12.dp, end = 12.dp, top = 3.dp, bottom = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    state == LessonState.CURRENT && !review -> cs.primaryContainer
                    review && !locked -> cs.tertiaryContainer.copy(alpha = 0.55f)
                    else -> cs.surfaceVariant.copy(alpha = 0.3f)
                }
            )
            // 唔好攞焦點：撳完就跳版，焦點跟咗去一個唔存在嘅掣就打唔到字（見 noFocus）
            .noFocus()
            .let { if (locked) it else it.clickable(onClick = onClick) }
            .padding(horizontal = 12.dp, vertical = if (review) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(if (review) 38.dp else 46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (locked) cs.surfaceVariant.copy(alpha = 0.5f) else cs.primary.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            if (review) {
                Icon(Icons.Default.Replay, null, tint = if (locked) cs.onSurfaceVariant else cs.primary)
            } else {
                HanText(
                    lesson.newRadicals.take(2),
                    fontSize = if (lesson.newRadicals.length > 1) 15.sp else 24.sp,
                    color = if (locked) cs.onSurfaceVariant else cs.primary
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                lesson.heading(),
                style = MaterialTheme.typography.titleSmall,
                color = if (locked) cs.onSurfaceVariant else cs.onSurface
            )
            Text(
                if (review) "${lesson.newRadicals}・選做"
                else "${lesson.newKeys.uppercase()} 鍵・${lesson.category}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
        when (state) {
            LessonState.DONE -> Icon(Icons.Default.CheckCircle, "已完成", tint = cs.primary)
            LessonState.CURRENT -> Icon(
                Icons.Default.PlayArrow,
                if (review) tr("可以做", "可開始") else tr("做到呢課", "目前課程"),
                tint = cs.primary
            )
            LessonState.LOCKED -> Icon(Icons.Default.Lock, "未解鎖", tint = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun JumpDialog(done: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableIntStateOf(done) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("跳去其他課", "跳至指定課程")) },
        text = {
            Column {
                Text(
                    tr("跳過嘅課會當做完咗。", "跳過的課程會標為已完成。"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                val lesson = Curriculum.lesson(value + 1)
                Text(
                    if (value == 0) tr("由頭開始", "從頭開始") else "完成第 $value 課",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (lesson != null) {
                    Text(
                        "下一課・${lesson.heading()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                com.cangjie.practice.ui.SettingSlider(
                    value = value.toFloat(),
                    onValueChange = { value = it.roundToIntSafe() },
                    valueRange = 0f..Curriculum.COUNT.toFloat(),
                    steps = Curriculum.COUNT - 1
                )
            }
        },
        confirmButton = { TextButton(onClick = { onPick(value) }) { Text("確定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 拉桿嘅值一定要 round，唔好 `toInt()` —— 直接截係會少一格（見 `SliderStepTest`）。 */
private fun Float.roundToIntSafe(): Int = kotlin.math.round(this).toInt()

// ---------------------------------------------------------------- 一課

/** 一課嘅幾步。存喺 rememberSaveable，所以用 Int。 */
private object Step {
    const val INTRO = 0
    const val GLYPH = 1
    const val SPLIT = 2
    const val TYPE = 3
    const val RESULT = 4

    /** 「第 k 步／共 4 步」。 */
    fun label(step: Int) = "第 ${step + 1} 步／共 4 步"
}

/**
 * 一課（或者一個階段溫習）四步：認字根 → 字根測驗 → 拆碼練習 → 打字，最後出成績。
 *
 * `rememberSaveable` 喺 Nav3 一個 entry 入面嘅語義：轉咗去第個 tab 再返嚟**唔會**重行
 * （做到一半嗰課接得返落去），撳返回再入過就係新 entry，由第一步開始。
 * 課程進度本身（做完幾多課）唔可以靠佢，一定要落 `Prefs`（跨 process、跟得住備份）。
 *
 * @param onNext 落下一課（[Lesson.n] + 1）。
 * @param onCheckpoint 一類最後一課做完，去嗰類嘅階段溫習。
 */
@Composable
fun LessonScreen(
    vm: AppViewModel,
    lesson: Lesson,
    onBack: () -> Unit,
    onNext: (Int) -> Unit,
    onCheckpoint: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = vm.prefs
    val gen = prefs.generation
    val session = vm.lesson

    var step by rememberSaveable(lesson.id) { mutableIntStateOf(Step.INTRO) }
    var quizRight by rememberSaveable(lesson.id) { mutableIntStateOf(0) }
    var quizWrong by rememberSaveable(lesson.id) { mutableIntStateOf(0) }
    var splitRight by rememberSaveable(lesson.id) { mutableIntStateOf(0) }
    var splitWrong by rememberSaveable(lesson.id) { mutableIntStateOf(0) }
    var newToday by remember { mutableIntStateOf(0) }

    val configKey = "${lesson.id}/$gen"

    /**
     * 呢一課嘅打字題出好咗未（出好嗰個 configKey）。
     *
     * **一定要係 Compose state**：`session.finished` 淨係 `TypingSession.load()` 先會 reset，
     * 而 `load()` 喺查完資料庫先行到。冇呢個閘嘅話，一入打字嗰步，下面個 effect 即刻讀到
     * **上一課留低嘅 `finished = true`** → 跳去成績頁 → step 一變又 cancel 咗出緊題嗰個
     * coroutine，`load()` 永遠行唔到，`finished` 永遠係 true。後果係打完第一課之後，
     * 成個課程就淨係剩返頭兩步，而且會攞住上一課嘅打字分數自動解鎖落去。
     * （`session.configKey` 係普通 `var`，唔係 Compose state，做唔到 effect key。）
     */
    var roundKey by remember { mutableStateOf("") }

    /** 拆碼練習出好咗未（同 [roundKey] 一樣嘅道理）。 */
    var splitKey by remember { mutableStateOf("") }

    suspend fun loadRound() {
        roundKey = ""
        val round = withContext(Dispatchers.IO) { buildLessonRound(vm, lesson, gen) }
        session.load(round.cps, round.infos, round.review)
        session.configKey = configKey
        newToday = round.newToday
        roundKey = configKey
    }

    // 第二步：開個淨係考呢幾課教過嘅字形嘅測驗（到期嗰啲會出多啲，見 lessonGlyphs）
    LaunchedEffect(lesson.id, gen, vm.ready, vm.dataVersion) {
        if (!vm.ready) return@LaunchedEffect
        if (vm.lessonQuizAt != configKey || vm.lessonQuiz == null) {
            val pool = lessonGlyphs(vm, lesson, gen)
            vm.startLessonQuiz(configKey, pool, gen)
            // 清分要跟「開始呢一步」走，唔可以跟「重建測驗」走：Android 喺後面幾步俾人
            // 回收咗 process、或者中途改咗倉頡版本，都會行到呢度 —— 順手清走已經答完
            // 嗰幾題嘅成績，跟住打字打到一百分都會話你「未夠喉」，而且永遠解鎖唔到。
            if (step <= Step.GLYPH) {
                quizRight = 0
                quizWrong = 0
            }
        }
    }

    // 第三步：拆碼練習。轉 tab 返嚟接得返；由第二步入嚟（或者再做一次）之前已經清咗舊嗰份
    LaunchedEffect(step, configKey, vm.ready) {
        if (step != Step.SPLIT || !vm.ready) return@LaunchedEffect
        val resumable = vm.lessonSplitAt == configKey && vm.lessonSplit != null
        if (!resumable) {
            splitKey = ""
            val quiz = withContext(Dispatchers.IO) { buildSplitQuiz(vm, lesson, gen) }
            vm.startLessonSplit(configKey, quiz)
        }
        splitKey = configKey
        // 學過嘅字母太少、砌唔出四揀一（頭一兩課有機會），呢步就跳過，唔計分
        if (vm.lessonSplit?.total == 0) {
            splitRight = 0
            splitWrong = 0
            step = Step.TYPE
        }
    }

    LaunchedEffect(step, configKey, vm.ready) {
        if (step != Step.TYPE || !vm.ready) return@LaunchedEffect
        // 未做完就接返落去（轉 tab 走咗再返嚟）；做完咗就一定要重新出題 ——
        // 唔係嘅話撳返回、再入返同一課，就會攞住上一輪嗰個 finished = true 直接彈去成績
        val resumable = session.configKey == configKey && session.loaded && !session.finished
        if (resumable) roundKey = configKey else loadRound()
    }

    // 打字做完就跳去成績；過到關就記低（Prefs 係 Compose state，一定要喺主執行緒寫）。
    // 一定要等 roundKey 對得返呢一課先睇 finished —— 見上面 roundKey 嗰段。
    LaunchedEffect(session.finished, step, roundKey) {
        if (step == Step.TYPE && roundKey == configKey && session.finished) step = Step.RESULT
    }
    LaunchedEffect(step) {
        if (step != Step.RESULT) return@LaunchedEffect
        val passed = Curriculum.passed(
            quizRight, quizWrong, splitRight, splitWrong,
            session.correct, session.hintedCount, session.total
        )
        if (!passed) return@LaunchedEffect
        if (lesson.checkpoint) {
            val bit = 1 shl Curriculum.checkpointIndex(lesson.n).coerceAtLeast(0)
            prefs.checkpointsDone = prefs.checkpointsDone or bit
        } else if (prefs.lessonDone == lesson.n - 1) {
            prefs.lessonDone = lesson.n
        }
    }

    Column(modifier.fillMaxSize()) {
        when (step) {
            Step.INTRO -> LessonIntro(
                vm = vm,
                lesson = lesson,
                onStart = { step = Step.GLYPH },
                onBack = onBack
            )
            Step.GLYPH -> {
                val quiz = vm.lessonQuiz.takeIf { vm.lessonQuizAt == configKey }
                if (quiz == null) {
                    LoadingPane()
                } else {
                    Column(Modifier.fillMaxSize()) {
                        SessionBar(
                            left = "${lesson.heading()}・認字形",
                            middle = "",
                            right = Step.label(step),
                            progress = (quiz.right + quiz.wrong).toFloat() / lesson.quizSize,
                            // 唔傳 onRestart：練習頁嗰粒 Refresh 係「再出一組」，
                            // 喺課程度接去 onBack 就變成「撳一下成節嘢冇晒」，同一粒圖示兩個意思。
                            // 要離開有頂欄個返回箭嘴。
                            onRestart = null
                        )
                        QuizScreen(
                            vm = vm,
                            quiz = quiz,
                            goal = lesson.quizSize,
                            onAnswered = { v, ms -> vm.recordGlyph(v.entry.id, v.isRight, ms) },
                            onDone = { right, wrong ->
                                quizRight = right
                                quizWrong = wrong
                                vm.resetLessonSplit()
                                step = Step.SPLIT
                            }
                        )
                    }
                }
            }
            Step.SPLIT -> Column(Modifier.fillMaxSize()) {
                val quiz = vm.lessonSplit
                SessionBar(
                    left = "${lesson.heading()}・拆碼",
                    middle = if (quiz != null && quiz.total > 0) "${quiz.index + 1} / ${quiz.total}" else "",
                    right = Step.label(step),
                    progress = if (quiz != null && quiz.total > 0) (quiz.right + quiz.wrong).toFloat() / quiz.total else 0f,
                    onRestart = null
                )
                if (quiz == null || splitKey != configKey || quiz.total == 0) {
                    LoadingPane()
                } else {
                    SplitQuizScreen(
                        quiz = quiz,
                        prefs = prefs,
                        onAnswered = {},
                        onDone = { right, wrong ->
                            splitRight = right
                            splitWrong = wrong
                            step = Step.TYPE
                        }
                    )
                }
            }
            Step.TYPE -> Column(Modifier.fillMaxSize()) {
                SessionBar(
                    left = "${lesson.heading()}・打字",
                    middle = if (session.total > 0) "${session.index + 1} / ${session.total}" else "",
                    right = if (session.answered > 0) "準確率 ${session.accuracy}%" else Step.label(step),
                    progress = session.progress,
                    onRestart = null
                )
                if (roundKey != configKey) {
                    LoadingPane()
                } else {
                    TypingArea(
                        session = session,
                        prefs = prefs,
                        onAnswered = { ok, ms, hinted ->
                            vm.record(
                                session.current?.cp ?: 0, gen, ok, ms, hinted, "lesson",
                                hintLevel = session.hintLevel,
                                codeLen = session.suggestedCode(gen).length
                            )
                        },
                        onAdvance = { session.next() },
                        header = { LessonBanner(session, newToday) }
                    )
                }
            }
            else -> LessonResult(
                lesson = lesson,
                session = session,
                quizRight = quizRight,
                quizWrong = quizWrong,
                splitRight = splitRight,
                splitWrong = splitWrong,
                onRetry = {
                    // 測驗嘅 state 住喺 view model 度，唔清就會帶住上一次嗰幾題分數返去，
                    // 一入去就已經「答夠數」
                    vm.lessonQuiz?.restart()
                    vm.resetLessonSplit()
                    quizRight = 0
                    quizWrong = 0
                    splitRight = 0
                    splitWrong = 0
                    session.configKey = ""
                    step = Step.INTRO
                },
                onNext = {
                    val next = lesson.n + 1
                    if (next <= Curriculum.COUNT) onNext(next) else onBack()
                },
                onCheckpoint = { onCheckpoint(lesson.n) },
                onBack = onBack
            )
        }
    }
}

/** 打字練習的複習字數和當日新字進度。 */
@Composable
private fun LessonBanner(session: TypingSession, newToday: Int) {
    val cs = MaterialTheme.colorScheme
    val reviewCount = session.reviewCount
    val progress = listOfNotNull(
        if (reviewCount > 0) tr("重溫 $reviewCount 個字", "複習 $reviewCount 個字") else null,
        if (newToday > 0) tr("今日學咗 $newToday 個新字", "今天已學 $newToday 個新字") else null
    )
    if (progress.isEmpty()) return
    Box(
        Modifier.fillMaxWidth().padding(bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            progress.joinToString("・"),
            style = MaterialTheme.typography.labelMedium,
            color = cs.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------- 第一步：認字根

@Composable
private fun LessonIntro(vm: AppViewModel, lesson: Lesson, onStart: () -> Unit, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val codes = rememberTeachingCodes(vm)
    val gen = vm.prefs.generation

    // 本課字例：呢課打字會出嘅字（最常用嗰批），連拆解，撳一隻睇佢點拆
    val examples by produceState<List<SplitQuiz.Item>?>(null, lesson.id, gen, vm.ready) {
        if (!vm.ready) return@produceState
        value = withContext(Dispatchers.IO) { splitItems(vm, lesson, gen, EXAMPLE_COUNT, shuffle = false) }
    }
    var picked by rememberSaveable(lesson.id) { mutableStateOf<Int?>(null) }

    // 掣要釘實喺底 —— 第 1 課一次過教四個字母，成版字形同字例碌好耐先到底，
    // 唔應該逼人碌到尾先撳得到「開始測驗」
    Column(Modifier.fillMaxSize().readablePane().submitOnEnter(lesson.id, onStart)) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text(lesson.heading(), style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        if (lesson.checkpoint) Step.label(Step.INTRO)
                        else "${lesson.newKeys.uppercase()} 鍵・${lesson.category}・${Step.label(Step.INTRO)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant
                    )
                    if (lesson.checkpoint) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "字形 ${lesson.quizSize} 題・拆碼 ${lesson.splitSize} 題・打字 ${lesson.typeSize} 題",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
            if (lesson.checkpoint) {
                item { CategoryRecap(lesson.newKeys) }
            } else {
                items(lesson.newShapeKeys.size, key = { "k${lesson.newShapeKeys[it]}" }) { i ->
                    KeyIntro(lesson.newShapeKeys[i], codes, gen)
                }
                lesson.rule?.let { rule ->
                    item {
                        RuleCard(
                            rule, codes,
                            container = cs.tertiaryContainer.copy(alpha = 0.45f),
                            titleColor = cs.onTertiaryContainer,
                            label = "拆碼規則・"
                        )
                    }
                }
            }
            item {
                ExampleSection(examples, picked, onPick = { picked = if (picked == it) null else it })
            }
        }
        HorizontalDivider(color = cs.surfaceVariant.copy(alpha = 0.5f))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).noFocus()) {
                Text(tr("返課程", "返回課程"))
            }
            Button(onClick = onStart, modifier = Modifier.weight(1f).noFocus()) {
                EnterLabel("開始測驗")
            }
        }
    }
}

/** 「本課字例」要幾多隻。 */
private const val EXAMPLE_COUNT = 8

/**
 * 本課字例：呢課打字最常出嗰幾隻字，撳一隻就喺下面展開佢嘅拆解（同字典字卡同一個，
 * 連拆字動畫）。以前「認字根」淨係睇字形同字根表嗰幾個固定字例，
 * 未見過呢課真係會考嘅字點拆就要開始打。
 */
@Composable
private fun ExampleSection(items: List<SplitQuiz.Item>?, picked: Int?, onPick: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    if (items != null && items.isEmpty()) return
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cs.secondaryContainer.copy(alpha = 0.35f))
            .padding(14.dp)
    ) {
        Text("本課字例", style = MaterialTheme.typography.titleSmall, color = cs.onSecondaryContainer)
        Text(
            tr("撳個字睇點拆碼。", "點選例字可查看拆碼。"),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        if (items == null) {
            Text("…", color = cs.onSurfaceVariant)
            return@Column
        }
        val codes = remember(items) { items.associate { it.text to it.code } }
        ExampleChars(
            items.map { it.text }, codes,
            fontSize = 28.sp,
            spacing = 12.dp,
            codeColor = cs.primary,
            onPick = { ch -> onPick(ch.codePointAt(0)) }
        )
        val item = items.firstOrNull { it.info.cp == picked }
        AnimatedVisibility(item != null) {
            // 收埋嗰陣 item 已經係 null，淡出嗰下畫返最後嗰個（同 FeedbackRow 一樣道理）
            var last by remember { mutableStateOf(item) }
            if (item != null) last = item
            last?.let { shown ->
                SplitBreakdown(
                    shown.info, shown.split, shown.gen, shown.ownCodes,
                    Modifier.padding(top = 10.dp),
                    showChar = true
                )
            }
        }
    }
}

/** 階段溫習開頭：成類字母同佢哋嘅字根，一眼溫返。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryRecap(keys: String) {
    val cs = MaterialTheme.colorScheme
    FlowRow(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        keys.forEach { k ->
            Column(
                Modifier
                    .size(54.dp, 60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(cs.primaryContainer),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                HanText(Cangjie.radicalOf[k]?.toString().orEmpty(), fontSize = 26.sp, color = cs.onPrimaryContainer)
                Text(k.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.onPrimaryContainer)
            }
        }
    }
}

/** 一個字母：本體字、佢嘅輔助字形同字例（同字根表「逐個字母」嗰格一樣，見 [ShapeRow]）。 */
@Composable
private fun KeyIntro(key: Char, codes: Map<String, String>, gen: Int) {
    val cs = MaterialTheme.colorScheme
    val radical = Cangjie.radicalOf[key.lowercaseChar()]?.toString().orEmpty()
    // 空 glyphs 嗰啲組（E、S 各有一組五代新增、得字例冇字形）要濾走，唔係會出一格白位
    val shapes = auxiliaryShapes(gen)[key].orEmpty()
    // 卡一律填滿：唔填嘅話每張跟內容闊度，同下面規則卡、字例卡參差
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceVariant.copy(alpha = 0.3f))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                HanText(radical, fontSize = 36.sp, color = cs.onPrimaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("「$radical」＝ ${key.uppercase()} 鍵", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${shapes.size} 組輔助字形・${shapes.sumOf { it.glyphs.size }} 個字形",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        shapes.forEachIndexed { i, s -> ShapeRow(key, i + 1, s, codes, maxExamples = 5) }
    }
}

// ---------------------------------------------------------------- 成績

@Composable
private fun LessonResult(
    lesson: Lesson,
    session: TypingSession,
    quizRight: Int,
    quizWrong: Int,
    splitRight: Int,
    splitWrong: Int,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onCheckpoint: () -> Unit,
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val passed = Curriculum.passed(
        quizRight, quizWrong, splitRight, splitWrong,
        session.correct, session.hintedCount, session.total
    )
    val quizTotal = quizRight + quizWrong
    val splitTotal = splitRight + splitWrong
    val hasNext = lesson.n < Curriculum.COUNT
    val backLabel = tr("返課程", "返回課程")
    CenteredPane(Modifier.submitOnEnter(lesson.id, if (passed && hasNext) onNext else if (passed) onBack else onRetry)) {
        val heading = if (lesson.checkpoint) lesson.heading() else "第 ${lesson.n} 課"
        Text(
            if (passed) "$heading・完成" else tr("$heading・未過關", "$heading・未通過"),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = if (passed) cs.primary else cs.onSurface
        )
        if (!passed) {
            Spacer(Modifier.height(6.dp))
            Text(
                tr(
                    "字形同拆碼要 ${Curriculum.QUIZ_PASS}%，打字要 ${Curriculum.TYPE_PASS}%（用咗提示唔計答啱）。",
                    "字形與拆碼須達 ${Curriculum.QUIZ_PASS}%，打字須達 ${Curriculum.TYPE_PASS}%（使用提示的題目不計入答對數）。"
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant
            )
        }
        // 一類字母（哲理類、筆畫類…）嘅最後一課：小結一下成類學咗啲乜，俾人知自己行到邊
        if (passed && lesson.endsCategory && !lesson.checkpoint) {
            val keys = Cangjie.categories.firstOrNull { it.first == lesson.category }?.second.orEmpty()
            Spacer(Modifier.height(14.dp))
            Surface(shape = RoundedCornerShape(16.dp), color = cs.tertiaryContainer) {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "${lesson.category}・已完成",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onTertiaryContainer
                    )
                    HanText(
                        Cangjie.toRadicals(keys),
                        fontSize = 22.sp,
                        color = cs.onTertiaryContainer
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        StatRow(
            *buildList {
                add("${if (quizTotal == 0) 0 else quizRight * 100 / quizTotal}%" to "認字形")
                if (splitTotal > 0) add("${splitRight * 100 / splitTotal}%" to "拆碼")
                add("${session.accuracy}%" to "打字準確率")
                add("${session.charsPerMinute()}" to "字／分")
            }.toTypedArray()
        )
        if (session.hintedCount > 0) {
            Spacer(Modifier.height(14.dp))
            Text(
                tr(
                    "${session.hintedCount} 個字用咗提示，會優先重溫。",
                    "${session.hintedCount} 個字使用了提示，會優先安排複習。"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Enter 撳落去邊粒，粒掣就要標住 ↵ —— 未過關嗰陣 Enter 係「再做一次」
            OutlinedButton(onClick = onRetry, modifier = Modifier.noFocus()) {
                if (passed) Text("再做一次") else EnterLabel("再做一次")
            }
            when {
                passed && hasNext -> Button(onClick = onNext, modifier = Modifier.noFocus()) { EnterLabel("下一課") }
                passed -> Button(onClick = onBack, modifier = Modifier.noFocus()) { EnterLabel(backLabel) }
                else -> Button(onClick = onBack, modifier = Modifier.noFocus()) { Text(backLabel) }
            }
        }
        if (passed && lesson.endsCategory && !lesson.checkpoint) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onCheckpoint, modifier = Modifier.noFocus()) {
                Text(tr("溫習${lesson.category}", "複習${lesson.category}"))
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

// ---------------------------------------------------------------- 出題

/** 一節最少要有咁多題，唔夠就唔理每日新字上限（見 [buildLessonRound]）。 */
private const val MIN_ROUND = 5

/** 一課打字練習嘅題目。[newToday] 係今日（呢一代）課程已經教咗幾多隻新字。 */
private class LessonRound(
    val cps: List<Int>,
    val infos: Map<Int, CharInfo>,
    val review: Set<Int>,
    val newToday: Int
)

/**
 * 砌一課嘅題目：**到期重溫行先，跟住新字，唔夠就用練過但未到期嘅字填**。
 *
 * 兩個位要小心：
 *  1. 重溫嗰啲字要篩返「個碼淨係用學過嘅字母」—— 唔係第 2 課就會彈返啲用緊
 *     未教過字母嘅字出嚟，課程就唔係「漸進」。
 *  2. 每日新字有上限（`Prefs.newPerDay`）。唔封頂嘅話，一日灌五十隻新字，
 *     三日之後每日到期二百幾，跟住就冇人再開個 app。
 */
private suspend fun buildLessonRound(
    vm: AppViewModel,
    lesson: Lesson,
    gen: Int,
    size: Int = lesson.typeSize
): LessonRound = withContext(Dispatchers.IO) {
    val pool = vm.db.lessonPool(lesson.learned, lesson.newKeys, gen, limit = 300)
    val sched = vm.progress.schedOf(pool, gen)

    // 到期重溫：全部到期嘅字入面，揀出碼淨係用學過字母嗰啲
    val dueAll = vm.progress.dueChars(gen, size * 4)
    val dueInfos = vm.db.infos(dueAll)
    val review = LinkedHashSet<Int>()
    val quota = (size / 3).coerceAtLeast(1)
    for (cp in dueAll) {
        if (review.size >= quota) break
        val info = dueInfos[cp] ?: continue
        if (!info.hasGen(gen)) continue
        if (info.primary(gen).any { it !in lesson.learned }) continue
        review.add(cp)
    }

    // 只計課程教過幾多隻新字 —— 唔係嘅話，開 app 先玩一局生存挑戰撞到十隻生字，
    // 入到課程就會「今日配額用晒」，一隻新字都唔教
    val newToday = vm.progress.newTodayCount(gen)
    val newCap = (vm.prefs.newPerDay - newToday).coerceAtLeast(0)

    val out = LinkedHashSet<Int>(review)
    // 未見過嘅字：呢一課嘅新字，受每日上限管
    pool.asSequence().filter { sched[it] == null }.take(newCap)
        .forEach { if (out.size < size) out.add(it) }
    // 仲差就用呢一課**練過**、但係未到期嘅字填。一定要先篩「練過」，
    // 唔係嘅話呢一行會照塞未見過嘅字入去，每日新字上限就形同虛設
    pool.forEach { if (out.size < size && sched[it] != null) out.add(it) }
    // 真係一隻練過嘅字都冇（例如啱啱開一課而配額又用晒）先至唔理上限 ——
    // 出一版得三題仲衰過超額少少
    if (out.size < MIN_ROUND) pool.forEach { if (out.size < MIN_ROUND) out.add(it) }

    val cps = out.toList().shuffled()
    LessonRound(cps, vm.db.infos(cps.distinct()), review.toSet(), newToday)
}

/**
 * 一課嘅字根測驗考邊啲字形：課程教過嘅字母嗰批（階段溫習就集中喺嗰一類）。
 *
 * 到期要重溫嗰啲會喺個池入面出現三次 —— [RadicalQuiz] 係喺個池度均勻抽，
 * 所以重覆就等於加權，唔使改 engine。
 */
private suspend fun lessonGlyphs(vm: AppViewModel, lesson: Lesson, gen: Int): List<QuizGlyph> =
    withContext(Dispatchers.IO) {
        val letters = if (lesson.checkpoint) lesson.newKeys else lesson.learned
        val available = RadicalQuiz.glyphsFor(gen)
        val learned = available.filter { it.key.lowercaseChar() in letters }
        if (learned.isEmpty()) return@withContext available
        val due = vm.progress.dueGlyphs(30).toSet()
        learned.flatMap { g -> if (g.id in due) List(3) { g } else listOf(g) }
    }

/**
 * 呢課嘅字，連拆解同部件本身嘅碼，畀「本課字例」同拆碼練習用。
 * [shuffle] 為假就照常用度排（字例要出最常用嗰幾隻）；為真就喺頭幾十隻入面隨機揀。
 */
private fun splitItems(vm: AppViewModel, lesson: Lesson, gen: Int, count: Int, shuffle: Boolean): List<SplitQuiz.Item> {
    val pool = vm.db.lessonPool(lesson.learned, lesson.newKeys, gen, limit = if (shuffle) count * 6 else count)
    val cps = if (shuffle) pool.shuffled().take(count * 3) else pool
    if (cps.isEmpty()) return emptyList()
    val infos = vm.db.infos(cps)
    val splits = vm.db.splits(cps, gen)
    val compInfos = vm.db.infos(splits.values.flatMap { sp -> sp.parts.map { it.comp.codePointAt(0) } }.distinct())
    return cps.mapNotNull { cp ->
        val info = infos[cp] ?: return@mapNotNull null
        if (!info.hasGen(gen)) return@mapNotNull null
        // 淨係用「拆解碼 = 主碼」嗰個拆解，唔係色同碼會對唔上
        val sp = splits[cp]?.takeIf { it.code == info.primary(gen) }
        SplitQuiz.Item(
            info, gen, sp,
            sp?.parts?.map { compInfos[it.comp.codePointAt(0)]?.primary(gen).orEmpty() }.orEmpty()
        )
    }
}

/** 砌一課嘅拆碼練習。 */
private fun buildSplitQuiz(vm: AppViewModel, lesson: Lesson, gen: Int): SplitQuiz =
    SplitQuiz.build(splitItems(vm, lesson, gen, lesson.splitSize * 2, shuffle = true), lesson.learned, lesson.splitSize)
