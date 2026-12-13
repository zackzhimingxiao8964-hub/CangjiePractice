package com.cangjie.practice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.engine.QuizGlyph
import com.cangjie.practice.engine.RadicalQuiz
import com.cangjie.practice.engine.RadicalQuiz.Mode
import com.cangjie.practice.ui.AuxDesc
import com.cangjie.practice.ui.AuxGlyph
import com.cangjie.practice.ui.CangjieKeyboard
import com.cangjie.practice.ui.CommandKey
import com.cangjie.practice.ui.ExampleChars
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.KeyHint
import com.cangjie.practice.ui.ResponsiveKeyboardPane
import com.cangjie.practice.ui.cangjieHardwareKeys
import com.cangjie.practice.ui.fixedSp
import com.cangjie.practice.ui.noFocus
import com.cangjie.practice.ui.rememberTeachingCodes
import com.cangjie.practice.ui.showKeyHints
import com.cangjie.practice.ui.tr
import kotlinx.coroutines.delay

/**
 * 字根測驗。出題、判啱錯、計分全部喺 [RadicalQuiz]，呢度淨係畫同接鍵。
 *
 * 兩個玩法：睇字形揀字母（畫面鍵盤或者實體鍵盤 A–Z）、睇字母揀字形
 * （撳選項或者實體鍵盤 1–4）。答完之後 Enter／Space 落下一題。
 */
/**
 * @param quiz 用邊個測驗 state。課程有自己嗰個（淨係考教過嘅字形），見 `AppViewModel.lessonQuiz`。
 * @param goal 答夠幾多題就收工（0 = 冇限，即係字根表入面嗰個練到你唔想練為止）。
 * @param onAnswered 每答一題叫一次，第二個參數係用咗幾多毫秒 —— 自適應排程要知你答得幾快。
 * @param onDone 答夠 [goal] 題，用家撳「完成」嗰陣。
 */
@Composable
fun QuizScreen(
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    quiz: RadicalQuiz = vm.quiz,
    goal: Int = 0,
    onAnswered: ((RadicalQuiz.Verdict, Int) -> Unit)? = null,
    onDone: ((right: Int, wrong: Int) -> Unit)? = null
) {
    val prefs = vm.prefs
    val cs = MaterialTheme.colorScheme

    // 新開呢版先清分。rememberSaveable 嘅初始值淨係喺呢個 back stack entry 第一次
    // 出現嗰陣計 —— 轉咗去第個 tab 再返嚟會攞返存住嗰個，唔會再行，所以題目同分數保得住；
    // 撳返回再入過就係新 entry，當重新開始。
    rememberSaveable(quiz) { quiz.restart(); true }

    val codes = rememberTeachingCodes(vm)
    val q = quiz.question
    val answered = quiz.answered

    /** 呢一題幾時出嘅。每換一題重新計，答完就知用咗幾多毫秒。 */
    val askedAt = remember(q.serial) { System.currentTimeMillis() }

    /** 答夠數未。夠數就唔好再自動跳題，改為出粒「完成」。 */
    val reachedGoal = goal > 0 && quiz.right + quiz.wrong >= goal

    val haptic = LocalHapticFeedback.current

    fun keepBest(v: RadicalQuiz.Verdict?) {
        if (v == null) return
        if (prefs.haptics) {
            haptic.performHapticFeedback(if (v.isRight) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
        }
        if (quiz.streak > prefs.quizBest) prefs.quizBest = quiz.streak
        onAnswered?.invoke(v, (System.currentTimeMillis() - askedAt).toInt().coerceAtLeast(0))
    }

    fun pickKey(c: Char) = keepBest(quiz.answerKey(c))
    fun pickGlyph(id: String) = keepBest(quiz.answerGlyph(id))

    // 答啱又開咗自動跳題：唞一唞就落一題。next() 要對返題號先跳 ——
    // 用家喺呢段時間自己撳咗「下一題」／Enter，就唔會一下跳兩題。
    val autoNext = prefs.autoAdvance && quiz.currentVerdict?.isRight == true && !reachedGoal
    LaunchedEffect(q.serial, autoNext) {
        if (autoNext) {
            delay(900)
            quiz.next(q.serial)
        }
    }

    val keyHints = showKeyHints(prefs.showShortcutHints)

    /** 答完一題之後落下一題；答夠數就交返俾上面（課程會跳去下一節）。 */
    fun advance(serial: Int = quiz.question.serial) {
        if (reachedGoal && quiz.answered) onDone?.invoke(quiz.right, quiz.wrong) else quiz.next(serial)
    }

    Column(
        modifier
            .fillMaxSize()
            .cangjieHardwareKeys(
                // 每換一題、每轉一次玩法都重新攞焦點。以前得開頁嗰一次：用滑鼠揀咗一個字形，
                // 焦點跟咗去嗰格，嗰格隨即 disable（答咗唔畀再揀），焦點冇咗著落，
                // 之後撳 1–4 就冇晒反應 —— 「揀字形淨係用得滑鼠」就係咁嚟
                focusKey = quiz.mode to q.serial,
                // 答咗之後隨便撳一粒都當「下一題」，同畫面鍵盤一樣
                onKey = { c -> if (quiz.mode == Mode.GLYPH_TO_KEY && !quiz.answered) pickKey(c) else advance() },
                onBackspace = { advance() },
                onSubmit = { advance() },
                onDigit = { n ->
                    val opts = quiz.question.options
                    if (quiz.mode == Mode.KEY_TO_GLYPH && !quiz.answered) {
                        opts.getOrNull(n - 1)?.let { pickGlyph(it.id) }
                    } else advance()
                },
                // Tab 轉玩法
                onCommand = { k ->
                    if (k == CommandKey.TAB) {
                        quiz.switchMode(if (quiz.mode == Mode.GLYPH_TO_KEY) Mode.KEY_TO_GLYPH else Mode.GLYPH_TO_KEY)
                        true
                    } else false
                }
            )
    ) {
        PrimaryTabRow(selectedTabIndex = quiz.mode.ordinal) {
            Tab(
                quiz.mode == Mode.GLYPH_TO_KEY, { quiz.switchMode(Mode.GLYPH_TO_KEY) },
                text = { Text(tr("睇字形，揀字母", "依字形選字母")) }, modifier = Modifier.noFocus()
            )
            Tab(
                quiz.mode == Mode.KEY_TO_GLYPH, { quiz.switchMode(Mode.KEY_TO_GLYPH) },
                text = { Text(tr("睇字母，揀字形", "依字母選字形")) }, modifier = Modifier.noFocus()
            )
        }

        val question: @Composable (Modifier, Dp) -> Unit = { paneModifier, paneHeight ->
            Column(
                paneModifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        (if (goal > 0) "${(quiz.right + quiz.wrong).coerceAtMost(goal)} / $goal・" else "") +
                            tr("答啱 ${quiz.right}", "答對 ${quiz.right}") + "・答錯 ${quiz.wrong}" +
                            if (quiz.right + quiz.wrong > 0) "・準確率 ${quiz.accuracy}%" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        "連勝 ${quiz.streak}（最佳 ${prefs.quizBest}）",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (quiz.streak > 0) cs.primary else cs.onSurfaceVariant
                    )
                }
                if (quiz.mode == Mode.GLYPH_TO_KEY) {
                    GlyphPrompt(q.entry.id, (paneHeight * 0.48f).coerceIn(76.dp, 140.dp))
                } else {
                    KeyPrompt(q.entry.key)
                    GlyphOptions(
                        options = q.options,
                        answerId = q.entry.id,
                        picked = quiz.currentVerdict?.pickedGlyph,
                        showNumbers = keyHints,
                        onPick = ::pickGlyph
                    )
                }
                if (keyHints) {
                    val answerKeys = if (quiz.mode == Mode.GLYPH_TO_KEY) {
                        tr("A–Z 揀字母", "A–Z 選字母")
                    } else {
                        tr("1–4 揀字形", "1–4 選字形")
                    }
                    Text(
                        "$answerKeys・Enter 下一題・" + tr("Tab 轉玩法", "Tab 切換題型"),
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // 淡出時用上一題嘅結果；撳「下一題」對返題號。
                AnimatedVisibility(answered) {
                    quiz.lastVerdict?.let { v ->
                        Answer(
                            entry = v.entry,
                            isRight = v.isRight,
                            codes = codes,
                            label = if (reachedGoal) "完成" else "下一題",
                            onNext = { advance(v.serial) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        if (quiz.mode == Mode.GLYPH_TO_KEY) {
            ResponsiveKeyboardPane(
                scale = prefs.keyboardFactor,
                questionKey = q.serial,
                question = { paneModifier, height, _ -> question(paneModifier, height) }
            ) { paneModifier, keyHeight ->
                CangjieKeyboard(
                    onKey = { c -> if (!quiz.answered) pickKey(c) else advance() },
                    onBackspace = { advance() },
                    onSubmit = { advance() },
                    showLetters = prefs.showKeyLetters,
                    haptics = prefs.haptics,
                    highlight = if (answered) setOf(q.entry.key.lowercaseChar()) else emptySet(),
                    keyHeight = keyHeight,
                    scale = prefs.keyboardFactor,
                    modifier = paneModifier
                )
            }
        } else {
            question(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), 0.dp)
        }
    }
}

@Composable
private fun GlyphPrompt(id: String, size: Dp) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            tr("呢個字形對應邊個字母？", "這個字形對應哪個字母？"),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .size(size)
                .clip(RoundedCornerShape(18.dp))
                .background(cs.surfaceVariant.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            AuxGlyph(
                id, Modifier.semantics { contentDescription = "題目字形" },
                size = size * 0.74f, color = cs.onSurface
            )
        }
    }
}

@Composable
private fun KeyPrompt(key: Char) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            tr("揀返呢個鍵嘅字形。", "請選出對應此鍵的字形。"),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // 固定大細嘅盒入面嘅字用 fixedSp，唔跟系統字型倍數（開到兩倍會爆出個框）；
                // 字根係漢字，一樣行 HanText 標明繁體字形
                HanText(
                    Cangjie.radicalOf[key.lowercaseChar()]?.toString() ?: "",
                    fontSize = fixedSp(44.dp),
                    lineHeight = fixedSp(50.dp),
                    color = cs.onPrimaryContainer,
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium)
                )
                Text(
                    key.uppercase(),
                    fontSize = fixedSp(12.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onPrimaryContainer.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun GlyphOptions(
    options: List<QuizGlyph>,
    answerId: String,
    picked: String?,
    showNumbers: Boolean,
    onPick: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        options.chunked(2).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { c, o ->
                    val border = when {
                        picked == null -> Color.Transparent
                        o.id == answerId -> cs.primary
                        o.id == picked -> cs.error
                        else -> Color.Transparent
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(96.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceVariant.copy(alpha = 0.4f))
                            .border(2.dp, border, RoundedCornerShape(14.dp))
                            // 唔好攞焦點：撳完呢格會 disable，焦點跟住冇咗，1–4 就撳唔到
                            .noFocus()
                            .semantics { contentDescription = "字形選項 ${r * 2 + c + 1}" }
                            .clickable(enabled = picked == null) { onPick(o.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        AuxGlyph(o.id, size = 64.dp, color = cs.onSurface)
                        if (showNumbers) {
                            // 左上角個號碼 = 實體鍵盤撳邊個數字
                            KeyHint(
                                "${r * 2 + c + 1}",
                                Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Answer(
    entry: QuizGlyph,
    isRight: Boolean,
    codes: Map<String, String>,
    label: String = "下一題",
    onNext: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isRight) cs.primaryContainer.copy(alpha = 0.5f) else cs.errorContainer.copy(alpha = 0.5f))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (isRight) tr("答啱", "答對") else "答錯",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isRight) cs.onPrimaryContainer else cs.onErrorContainer
            )
            Spacer(Modifier.width(10.dp))
            AuxGlyph(entry.id, size = 26.dp, color = cs.onSurface)
            Spacer(Modifier.width(8.dp))
            Text(
                "屬「${Cangjie.radicalOf[entry.key.lowercaseChar()]}」${entry.key.uppercase()} 鍵",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface
            )
        }
        Spacer(Modifier.height(8.dp))
        AuxDesc(entry.shape.desc, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
        Spacer(Modifier.height(8.dp))
        ExampleChars(entry.shape.examplesFor(entry.key, codes), codes, spacing = 12.dp, highlightKey = entry.key)
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(onClick = onNext, modifier = Modifier.noFocus()) { EnterLabel(label) }
    }
}
