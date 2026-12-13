package com.cangjie.practice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.Prefs
import com.cangjie.practice.engine.SplitQuiz
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.HantLocales
import com.cangjie.practice.ui.KeyHint
import com.cangjie.practice.ui.LocalUiLanguage
import com.cangjie.practice.ui.SplitBreakdown
import com.cangjie.practice.ui.StructureThumb
import com.cangjie.practice.ui.cangjieHardwareKeys
import com.cangjie.practice.ui.noFocus
import com.cangjie.practice.ui.part
import com.cangjie.practice.ui.partColors
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.ui.showKeyHints
import com.cangjie.practice.ui.splitCodeText
import com.cangjie.practice.ui.tr
import kotlinx.coroutines.delay

/**
 * 課程第三步「拆碼練習」：四揀一，練點拆、點取碼。規則喺 [SplitQuiz]，呢度淨係畫同接鍵。
 *
 * 實體鍵盤：1–4 揀答案，Enter／Space 落下一題（同字根測驗「睇字母揀字形」一樣）。
 * 答完個框會用返字卡嗰個拆解（[SplitBreakdown]）講點解，連拆字動畫都撳得 ——
 * 答錯嗰陣先至係最需要睇清楚點拆嘅時候。
 */
@Composable
fun SplitQuizScreen(
    quiz: SplitQuiz,
    prefs: Prefs,
    onAnswered: (SplitQuiz.Verdict) -> Unit,
    onDone: (right: Int, wrong: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val q = quiz.question ?: return
    val haptic = LocalHapticFeedback.current
    val keyHints = showKeyHints(prefs.showShortcutHints)

    fun pick(i: Int) {
        val v = quiz.answer(i) ?: return
        if (prefs.haptics) {
            haptic.performHapticFeedback(if (v.isRight) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
        }
        onAnswered(v)
    }

    /** 答完之後落下一題；最後一題就交返俾課程（跳去打字）。 */
    fun advance(serial: Int = q.serial) {
        if (!quiz.answered) return
        if (quiz.finished) onDone(quiz.right, quiz.wrong) else quiz.next(serial)
    }

    // 答啱又開咗自動跳題：唞一唞就落一題。答錯就唔跳，等人睇清楚個解釋
    val autoNext = prefs.autoAdvance && quiz.lastVerdict?.let { it.serial == q.serial && it.isRight } == true &&
        !quiz.finished
    LaunchedEffect(q.serial, autoNext) {
        if (autoNext) {
            delay(1100)
            quiz.next(q.serial)
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .readablePane()
            .cangjieHardwareKeys(
                focusKey = q.serial,
                onKey = { advance() },
                onBackspace = { advance() },
                onSubmit = { advance() },
                onDigit = { n -> if (!quiz.answered) pick(n - 1) else advance() }
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // 第幾題已經喺上面條進度欄度，呢度淨係講分數
        Text(
            tr("答啱 ${quiz.right}", "答對 ${quiz.right}") + "・答錯 ${quiz.wrong}",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        if (keyHints) {
            Text(
                tr("1–4 揀答案", "1–4 選答案") + "・Enter 下一題",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        Prompt(q)
        Spacer(Modifier.height(12.dp))
        Options(
            q, quiz.lastVerdict?.takeIf { it.serial == q.serial }?.picked,
            showNumbers = keyHints,
            onPick = ::pick
        )
        // 畫 lastVerdict，唔好用 q 即場砌：淡出嗰陣 q 已經係下一題（見 RadicalQuiz）
        AnimatedVisibility(quiz.answered) {
            quiz.lastVerdict?.let { v ->
                Explanation(v, label = if (quiz.finished) "完成" else "下一題", onNext = { advance(v.serial) })
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** 題目：個字（同結構縮圖）＋一句問題。 */
@Composable
private fun Prompt(q: SplitQuiz.Question) {
    val cs = MaterialTheme.colorScheme
    val colors = partColors()
    val language = LocalUiLanguage.current
    val item = q.item
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cs.surfaceVariant.copy(alpha = 0.45f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HanText(item.text, fontSize = 64.sp, color = cs.onSurface)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    if (q.kind == SplitQuiz.Kind.PART) {
                        val split = item.split
                        val p = split?.parts?.getOrNull(q.part)
                        append(language.text("「${item.text}」入面嘅", "「${item.text}」中的"))
                        if (p != null) {
                            withStyle(SpanStyle(color = colors.part(q.part), fontWeight = FontWeight.Bold)) {
                                append("「${p.comp}」")
                            }
                            append("（${split.roleOf(q.part)}，本身 ${Cangjie.toRadicals(q.own)}）")
                        }
                        append(language.text("喺呢度點取碼？", "應如何取碼？"))
                    } else {
                        append(language.text("「${item.text}」嘅倉頡碼係咩？", "「${item.text}」的倉頡碼是什麼？"))
                    }
                },
                style = MaterialTheme.typography.bodyLarge.copy(localeList = HantLocales)
            )
            if (q.kind == SplitQuiz.Kind.PART) {
                Text(
                    tr(
                        "字首通常取首尾，字身取首次尾。部件碼數少就可能全取。",
                        "字首通常取首尾碼，字身取首、次、尾碼。部件碼數較少時可能全取。"
                    ),
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
        if (item.split != null) {
            Spacer(Modifier.width(8.dp))
            StructureThumb(item.text, item.split.parts.size)
        }
    }
}

/** 四個選項，兩個一行。答咗之後啱嗰個框主色、揀錯嗰個框錯誤色。 */
@Composable
private fun Options(
    q: SplitQuiz.Question,
    picked: String?,
    showNumbers: Boolean,
    onPick: (Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        q.options.chunked(2).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { c, opt ->
                    val i = r * 2 + c
                    val border = when {
                        picked == null -> Color.Transparent
                        opt == q.answer -> cs.primary
                        opt == picked -> cs.error
                        else -> Color.Transparent
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceVariant.copy(alpha = 0.4f))
                            .border(2.dp, border, RoundedCornerShape(14.dp))
                            // 唔好攞焦點：撳完會 disable，焦點跟住冇咗，1–4 就撳唔到（見 noFocus）
                            .noFocus()
                            .clickable(enabled = picked == null) { onPick(i) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            HanText(
                                Cangjie.toRadicals(opt),
                                fontSize = 26.sp,
                                color = cs.onSurface,
                                style = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(opt.uppercase(), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        if (showNumbers) {
                            KeyHint("${i + 1}", Modifier.align(Alignment.TopStart).padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}

/** 答完之後嘅解釋：啱定錯、正確答案點嚟，再加成個字嘅拆解（撳得睇動畫）。 */
@Composable
private fun Explanation(v: SplitQuiz.Verdict, label: String, onNext: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val colors = partColors()
    val language = LocalUiLanguage.current
    val q = v.question
    val item = q.item
    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (v.isRight) cs.primaryContainer.copy(alpha = 0.5f) else cs.errorContainer.copy(alpha = 0.5f))
            .padding(14.dp)
    ) {
        Text(
            if (v.isRight) tr("答啱", "答對") else "答錯",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (v.isRight) cs.onPrimaryContainer else cs.onErrorContainer
        )
        Spacer(Modifier.height(4.dp))
        val why = buildAnnotatedString {
            val split = item.split
            val p = split?.parts?.getOrNull(q.part)
            if (q.kind == SplitQuiz.Kind.PART && p != null) {
                val own = Cangjie.toRadicals(q.own)
                val role = split.roleOf(q.part)
                append(language.text(
                    "「${p.comp}」原碼 $own，做$role${p.takeLabel} → ",
                    "「${p.comp}」的原碼為 $own，作為$role 時${p.takeLabel} → "
                ))
                withStyle(SpanStyle(color = colors.part(q.part), fontWeight = FontWeight.Bold)) {
                    append(Cangjie.toRadicals(q.answer))
                }
            } else {
                append("「${item.text}」＝ ")
                append(splitCodeText(split?.takeIf { it.code == item.code }, item.code, colors))
                append("（${item.code.uppercase()}）")
            }
        }
        Text(why, style = MaterialTheme.typography.bodyMedium.copy(localeList = HantLocales), color = cs.onSurface)
        Spacer(Modifier.height(8.dp))
        SplitBreakdown(item.info, item.split, item.gen, item.ownCodes)
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(onClick = onNext, modifier = Modifier.noFocus()) { EnterLabel(label) }
    }
}
