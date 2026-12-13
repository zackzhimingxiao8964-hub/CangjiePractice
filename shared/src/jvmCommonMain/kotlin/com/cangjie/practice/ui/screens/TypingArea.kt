package com.cangjie.practice.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.CangjieDb
import com.cangjie.practice.data.CharInfo
import com.cangjie.practice.data.MeaningMode
import com.cangjie.practice.data.Prefs
import com.cangjie.practice.data.Region
import com.cangjie.practice.data.RegionalForms
import com.cangjie.practice.data.Word
import com.cangjie.practice.data.chinesePreview
import com.cangjie.practice.engine.JudgeMode
import com.cangjie.practice.engine.TypingSession
import com.cangjie.practice.ui.CangjieKeyboard
import com.cangjie.practice.engine.CodeState
import com.cangjie.practice.ui.CodeStrip
import com.cangjie.practice.ui.CommandKey
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.HantLocales
import com.cangjie.practice.ui.tr
import com.cangjie.practice.ui.KeyHint
import com.cangjie.practice.ui.ResponsiveKeyboardPane
import com.cangjie.practice.ui.cangjieHardwareKeys
import com.cangjie.practice.ui.noFocus
import com.cangjie.practice.ui.showKeyHints
import com.cangjie.practice.ui.fixedSp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 練習／挑戰／文章／重溫共用的出題與作答區。
 *
 * 版面跟實際攞到嘅空間變（呢度就係「某啲型號介面變形」嘅修正）：
 *  - 夠闊（平板、摺機打開、橫向）就左邊出題、右邊鍵盤，唔會成個鍵盤扯到一米闊；
 *  - 窄機照舊上下擺，鍵盤高度按剩返幾多位計，唔會迫到出題卡冇位；
 *  - 出題個大字同鍵帽用 dp 換算字級，唔跟系統字型倍數（見 `ui/Adaptive.kt`）；
 *  - 出題區永遠可以捲，就算細到極都唔會有嘢俾人切走。
 *
 * @param mode 判斷模式。練習類跟設定（`prefs.judgeMode`），
 *   挑戰同小遊戲跟 `prefs.gameJudgeMode`。
 * @param allowSkip 一個碼都未打就撳「下一題」算唔算「跳過」（唔計啱錯）。生存挑戰唔畀 ——
 *   嗰度跳過唔扣命又會重新計時，揀晒容易嘅字嚟打就冇難度可言。
 * @param allowRetry 判咗錯之後出唔出「再試」。生存挑戰唔畀：嗰條命已經扣咗，
 *   再試返啱唔應該又有分、又會喺自動跳題之前重新開錶。
 * @param onAnswered 每題只會叫一次（第一次有結果嗰陣），再試返啱唔會再叫。
 */
@Composable
fun TypingArea(
    session: TypingSession,
    prefs: Prefs,
    onAnswered: (correct: Boolean, ms: Int, hinted: Boolean) -> Unit,
    onAdvance: () -> Unit,
    modifier: Modifier = Modifier,
    mode: JudgeMode = prefs.judgeMode,
    allowSkip: Boolean = true,
    allowRetry: Boolean = true,
    header: @Composable () -> Unit = {}
) {
    val gen = prefs.generation
    val info = session.current
    val haptic = LocalHapticFeedback.current
    // 排咗隊等自動跳嘅題號（null = 冇嘢等緊），見 [TypingSession.serial]
    val advance by rememberUpdatedState(onAdvance)
    // 嚴格模式判咗錯就唔畀改；生存挑戰扣咗命亦唔畀
    val canRetry = mode != JudgeMode.STRICT && allowRetry

    fun settle() {
        val correct = session.state == CodeState.Correct
        // 啱錯用唔同嘅震（Confirm／Reject）：唔使望住個畫面都知結果，打得快嗰陣特別有用
        if (prefs.haptics) {
            haptic.performHapticFeedback(if (correct) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
        }
        // 一題只記一次紀錄：答錯撳「再試」再打返啱，唔當多一次作答（見 takeFirstResult）
        if (session.takeFirstResult()) {
            onAnswered(correct, session.elapsedOnItem(), session.wasHinted())
        }
    }

    /** 右下角個剔（實體鍵盤就係 Enter／Space）：未有結果就交，有咗就落下一題。 */
    fun submitOrAdvance() {
        if (session.state == CodeState.Typing) {
            if (session.submit(gen, mode)) settle()
        } else onAdvance()
    }

    /**
     * 打一個碼。實體鍵盤同畫面鍵盤行同一條路：
     *  - 答錯咗（而且准再試）：直接打就係再試，由呢個碼開始打過，唔使先撳「再試」；
     *  - 答啱咗：當你已經打緊下一個字，即刻落下一題再入呢個碼 —— 打得快嘅人唔使等自動跳。
     */
    fun type(c: Char) {
        when (session.state) {
            CodeState.Wrong -> if (canRetry) session.retry() else return
            CodeState.Correct -> {
                val before = session.serial
                onAdvance()
                // 挑戰出完一批要喺背景補字，嗰陣題目未換到，呢個碼就唔入住
                if (session.serial == before) return
            }
            CodeState.Typing -> Unit
        }
        if (session.onKey(c, gen, mode)) settle()
    }

    /** Backspace：答錯咗（准再試）就刪最後一個碼、接住改；平時就係刪一個碼。 */
    fun erase() {
        if (session.state == CodeState.Wrong) {
            if (canRetry) session.retryEditing()
        } else session.backspace()
    }

    /** 「跳過／下一題」嗰粒掣（實體鍵盤 Tab）。一個碼都未打過先算跳過，打錯咗先撳就當答錯。 */
    fun skipOrNext() {
        if (session.state == CodeState.Typing) {
            if (session.untouched && allowSkip) session.skipItem() else { session.reveal(); settle() }
        }
        onAdvance()
    }

    fun command(k: CommandKey): Boolean {
        if (info == null) return false
        when (k) {
            CommandKey.SLASH -> if (session.state == CodeState.Typing) session.hint()
            CommandKey.ESCAPE -> if (session.state == CodeState.Typing) { session.reveal(); settle() }
            CommandKey.TAB -> skipOrNext()
        }
        return true
    }

    LaunchedEffect(session, session.serial, session.state, prefs.autoAdvance) {
        if (!prefs.autoAdvance || session.state != CodeState.Correct || session.finished) return@LaunchedEffect
        val due = session.serial
        delay(600)
        if (session.serial == due && !session.finished && session.state == CodeState.Correct) advance()
    }

    ResponsiveKeyboardPane(
        scale = prefs.keyboardFactor,
        questionKey = session.serial,
        scrollQuestion = false,
        modifier = modifier
            // 支援實體鍵盤（桌面、平板、Chromebook、接咗鍵盤嘅手機），同真實打字習慣一致
            .cangjieHardwareKeys(
                // 每換一題重新攞一次焦點 —— 萬一之前撳咗頂欄啲掣，打字都唔會冇反應
                focusKey = session to session.serial,
                onKey = ::type,
                onBackspace = ::erase,
                onSubmit = ::submitOrAdvance,
                onCommand = ::command
            ),
        question = { paneModifier, paneHeight, sideBySide ->
            QuestionPane(
                session = session,
                prefs = prefs,
                info = info,
                gen = gen,
                mode = mode,
                paneHeight = paneHeight,
                twoPane = sideBySide,
                onReveal = { command(CommandKey.ESCAPE) },
                onSkipOrNext = ::skipOrNext,
                allowSkip = allowSkip,
                canRetry = canRetry,
                header = header,
                modifier = paneModifier
            )
        },
        keyboard = { paneModifier, keyHeight ->
            CangjieKeyboard(
                onKey = ::type,
                onBackspace = ::erase,
                onSubmit = ::submitOrAdvance,
                showLetters = prefs.showKeyLetters,
                haptics = prefs.haptics,
                enabled = info != null,
                highlight = session.nextKeys(gen),
                lastKey = session.code.lastOrNull(),
                keyHeight = keyHeight,
                scale = prefs.keyboardFactor,
                submitPending = session.awaitingSubmit(gen, mode),
                modifier = paneModifier
            )
        }
    )
}

/** 出題卡、碼格、回饋同幾個掣。字卡按分到嘅高度同寬度縮放。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionPane(
    session: TypingSession,
    prefs: Prefs,
    info: CharInfo?,
    gen: Int,
    mode: JudgeMode,
    paneHeight: Dp,
    twoPane: Boolean,
    onReveal: () -> Unit,
    onSkipOrNext: () -> Unit,
    allowSkip: Boolean,
    canRetry: Boolean,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier
) = BoxWithConstraints(modifier) {
    val fontScale = LocalDensity.current.fontScale
    val keyHints = showKeyHints(prefs.showShortcutHints) && maxWidth >= 512.dp && fontScale <= 1.25f
    val compact = paneHeight < 325.dp || fontScale > 1.25f
    // Keep the three actions visible in a short landscape window. Share one
    // line for codes and hints, leaving the rest to the scrollable question.
    val inlineFeedback = constraints.hasBoundedHeight && paneHeight < 222.dp && maxWidth >= 260.dp
    val charSize = minOf(
        prefs.charSize.dp,
        if (inlineFeedback) (paneHeight - 106.dp) / 1.34f else Dp.Infinity,
        maxWidth * if (twoPane) 0.38f else 0.5f,
        paneHeight * when {
            twoPane -> 0.32f
            compact && maxWidth >= 355.dp && fontScale <= 1.2f && paneHeight >= 245.dp -> 0.30f
            compact -> 0.24f
            else -> 0.29f
        }
    ).coerceAtLeast(32.dp)
    val spacious = twoPane && paneHeight >= 400.dp && maxWidth >= 320.dp && fontScale <= 1.25f
    val gap = (paneHeight * 0.024f).coerceIn(3.dp, 16.dp)
    val pinActions = constraints.hasBoundedHeight &&
        (paneHeight >= 202.dp || (inlineFeedback && paneHeight >= 138.dp))
    val scroll = key(session.serial) { Modifier.verticalScroll(rememberScrollState()) }
    val showIcons = maxWidth >= 342.dp && fontScale <= 1.15f
    val shortLabels = fontScale > 1.25f || maxWidth < 320.dp
    if (info == null) {
        Text("未有題目", Modifier.align(Alignment.Center), style = MaterialTheme.typography.bodyLarge)
        return@BoxWithConstraints
    }

    // The stacked keyboard owns scrolling in a very short window. Its child has no height bound.
    val paneScroll = if (pinActions || !constraints.hasBoundedHeight) Modifier else scroll
    Column(
        Modifier.fillMaxSize().then(paneScroll)
            .padding(horizontal = if (maxWidth < 360.dp) 8.dp else 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            // Reserve space for answers first. Only use the height the card actually needs.
            Modifier.fillMaxWidth().then(if (pinActions) Modifier.weight(1f, fill = false).then(scroll) else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            header()
            QuestionCard(info, prefs, session, charSize, gap, compact)
            Spacer(Modifier.height(gap))
        }
        val slots = if (session.hintShowsLength()) session.suggestedCode(gen).length else 0
        if (inlineFeedback && session.state == CodeState.Wrong) {
            // Keep the complete answer visible, even for five-letter codes at large font scales.
            FeedbackRow(session, info, gen, mode, keyHints, compactFeedback = true)
        } else if (inlineFeedback) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 42.dp, max = 64.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CodeStrip(session.code, slots, session.state, Modifier.weight(1f), compact = true)
                if (session.hintLevel > 0 || session.state != CodeState.Typing || session.awaitingSubmit(gen, mode)) {
                    Box(Modifier.weight(1f)) {
                        FeedbackRow(session, info, gen, mode, keyHints, compactFeedback = true)
                    }
                }
            }
        } else {
            val answer = session.suggestedCode(gen)
            val revealed = session.state == CodeState.Wrong && session.code.isEmpty()
            CodeStrip(
                if (revealed) answer else session.code, slots, session.state,
                spacious = spacious, showLetters = prefs.showKeyLetters,
                answer = if (session.state == CodeState.Wrong) answer else null
            )
            FeedbackRow(session, info, gen, mode, keyHints, spacious = spacious)
        }
        Row(
            Modifier.widthIn(max = 492.dp).fillMaxWidth().padding(top = if (spacious) 6.dp else 2.dp),
            horizontalArrangement = Arrangement.spacedBy(if (spacious) 10.dp else 6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val typing = session.state == CodeState.Typing
            val retry = session.state == CodeState.Wrong && canRetry
            val width = if (typing || retry) Modifier.weight(1f) else Modifier.widthIn(min = 136.dp)
            if (typing) {
                PracticeAction(
                    if (session.hintLevel == 0 || shortLabels) "提示" else "再提示",
                    Icons.Default.Lightbulb, CommandKey.SLASH.label, showIcons, keyHints, width,
                    enabled = session.hintLevel < 4, primary = true
                ) { session.hint() }
                PracticeAction(
                    if (shortLabels) "答案" else tr("睇答案", "查看答案"),
                    Icons.Default.Visibility, CommandKey.ESCAPE.label, showIcons, keyHints, width,
                    onClick = onReveal
                )
            } else if (retry) {
                PracticeAction(tr("再試", "重試"), Icons.Default.Replay, "⌫", showIcons, keyHints, width) {
                    session.retry()
                }
            }
            PracticeAction(
                if (session.untouched && allowSkip) tr("跳過", "略過") else "下一題",
                Icons.Default.SkipNext, if (typing) CommandKey.TAB.label else "↵",
                showIcons, keyHints, width, primary = !typing, onClick = onSkipOrNext
            )
        }
    }
}

@Composable
private fun PracticeAction(
    label: String,
    icon: ImageVector,
    key: String,
    showIcon: Boolean,
    showKey: Boolean,
    modifier: Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick, modifier = modifier.noFocus().heightIn(min = 44.dp), enabled = enabled,
        colors = when {
            primary -> ButtonDefaults.buttonColors()
            icon == Icons.Default.Visibility -> ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            )
            else -> ButtonDefaults.filledTonalButtonColors()
        },
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
    ) {
        if (showIcon) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, textAlign = TextAlign.Center)
        if (showKey) {
            Spacer(Modifier.width(6.dp))
            KeyHint(key)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun QuestionCard(
    info: CharInfo,
    prefs: Prefs,
    session: TypingSession,
    charSize: Dp,
    gap: Dp,
    /** 出題區矮到冇位（分屏、桌面拉到最細）：字義收返做一行，讓位俾碼格同啲掣。 */
    compact: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    // 答完個框會變形變色 —— 唔使睇字都知啱定錯（Expressive 嘅做法：
    // 用形狀同動效講嘢，唔淨係靠顏色）
    val motion = MaterialTheme.motionScheme
    val corner by animateDpAsState(
        when (session.state) {
            CodeState.Correct -> 32.dp
            CodeState.Wrong -> 10.dp
            else -> 22.dp
        },
        motion.defaultSpatialSpec(),
        label = "cardCorner"
    )
    // 個框只係「染」啱錯色，唔係成塊填滿：呢度擺住個要記嘅字，
    // 尤其係擴展區嗰啲二十幾劃嘅罕用字，底色太搶會睇唔清筆畫。
    // container 同 surfaceContainerHighest 明度相近，所以撈完文字對比度照樣夠。
    val accent = when (session.state) {
        CodeState.Correct -> cs.primary
        CodeState.Wrong -> cs.error
        else -> lerp(cs.outlineVariant, cs.primary, 0.52f)
    }
    val cardColor by animateColorAsState(
        when (session.state) {
            CodeState.Correct -> lerp(cs.surfaceContainerHighest, cs.primaryContainer, 0.45f)
            CodeState.Wrong -> lerp(cs.surfaceContainerHighest, cs.errorContainer, 0.45f)
            else -> lerp(cs.surfaceContainerLow, cs.primaryContainer, 0.36f)
        },
        motion.defaultEffectsSpec(),
        label = "cardColor"
    )
    val borderColor by animateColorAsState(accent, motion.defaultEffectsSpec(), label = "cardBorder")
    val shape = RoundedCornerShape(corner)
    val glyph: @Composable () -> Unit = {
        Box(
            Modifier
                .size(charSize * 1.34f)
                .clip(shape)
                .background(cardColor)
                .border(if (session.state == CodeState.Typing) 1.dp else 2.dp, borderColor, shape)
                .drawWithCache {
                    val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                    val guide = cs.primary.copy(alpha = 0.29f)
                    onDrawBehind {
                        drawLine(guide, Offset(center.x, 0f), Offset(center.x, size.height), pathEffect = dashes)
                        drawLine(guide, Offset(0f, center.y), Offset(size.width, center.y), pathEffect = dashes)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            HanText(
                info.text,
                modifier = Modifier.offset(y = -(charSize * 0.085f)),
                fontSize = fixedSp(charSize),
                lineHeight = fixedSp(charSize * 1.16f),
                color = cs.onSurface
            )
        }
    }
    val details: @Composable () -> Unit = {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // 讀音提示。推返嚟嘅音（字典冇收）加個「?」，唔好當係字典音咁信
            if (prefs.showReadingHint && info.jyutping.isNotEmpty()) {
                MetaPill("粵 " + info.jyutping.split(' ').first() +
                    if (info.jyutpingSource.isInferred) "?" else "", cs.primaryContainer, cs.onPrimaryContainer)
            }
            if (prefs.showReadingHint && info.pinyin.isNotEmpty()) {
                MetaPill("普 " + info.pinyin.split(' ').first() +
                    if (info.pinyinSource.isInferred) "?" else "", cs.tertiaryContainer, cs.onTertiaryContainer)
            }
            if (prefs.showBopomofoHint && info.bopomofo.isNotEmpty()) {
                // 台灣審定音同大陸普通話唔同嗰啲，注音跟台灣音，同上面個「普」唔一樣，標返「台」
                MetaPill("注 " + info.bopomofo.split(' ').first() +
                    (if (info.pinyinSource.isInferred) "?" else "") +
                    if (info.taiwanDiffers) "（台）" else "", cs.secondaryContainer, cs.onSecondaryContainer)
            }
            if (info.strokes > 0) MetaPill("${info.strokes} 畫")
            MetaPill(info.unicodeLabel)
            RegionalForms.hint(info.cp, prefs.region)?.let { hint ->
                MetaPill(
                    hint,
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            // 呢個字唔係隨機抽返嚟，係之前答錯咗、今日到期要翻叮嘅
            if (session.currentIsReview) {
                MetaPill(
                    tr("重溫", "複習"),
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            if (prefs.showDiffBadge && info.gensDiffer) {
                MetaPill(
                    "三、五代異碼",
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
        MeaningHint(info, prefs.meaningMode, prefs.region, compact, Modifier.padding(top = gap * 0.4f))
        if (prefs.showWordHint && !compact) WordHint(info.cp, Modifier.padding(top = gap * 0.3f))
    }
    if (compact) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            glyph()
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) { details() }
        }
    } else {
        glyph()
        Spacer(Modifier.height(gap * 0.5f))
        details()
    }

}

@Composable
private fun FeedbackRow(
    session: TypingSession,
    info: CharInfo,
    gen: Int,
    mode: JudgeMode,
    keyHints: Boolean,
    compactFeedback: Boolean = false,
    spacious: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    val ans = session.suggestedCode(gen)
    val main = when {
        session.state == CodeState.Correct -> "✓ 正確"
        session.state == CodeState.Wrong && session.code.isEmpty() && spacious -> "答案"
        session.state == CodeState.Wrong -> "答案  ${Cangjie.toRadicals(ans)}  ${ans.uppercase()}"
        session.awaitingSubmit(gen, mode) -> when {
            mode != JudgeMode.LENIENT && compactFeedback -> tr("✓ 交短碼\n或繼續打", "✓ 送出短碼\n或繼續輸入")
            mode != JudgeMode.LENIENT -> tr("✓ 確認短碼，或繼續打長碼", "✓ 確認短碼，或繼續輸入長碼")
            keyHints -> "✓ 或 Enter 確認"
            else -> tr("撳 ✓ 確認", "按 ✓ 確認")
        }
        session.hintLevel > 0 -> {
            val shown = session.hintPrefix(gen)
            val separator = if (compactFeedback) "\n" else "　"
            val rest = if (shown.isEmpty()) "" else "$separator${Cangjie.toRadicals(shown)}${"·".repeat(ans.length - shown.length)}"
            "共 ${ans.length} 碼$rest"
        }
        else -> ""
    }
    val color = when (session.state) {
        CodeState.Correct -> cs.primary
        CodeState.Wrong -> cs.error
        CodeState.Typing -> cs.tertiary
    }
    val scroll = key(session.serial, session.state, session.hintLevel) { rememberScrollState() }
    Column(
        Modifier.fillMaxWidth().heightIn(min = if (spacious) 52.dp else if (compactFeedback) 42.dp else 24.dp, max = 64.dp)
            .verticalScroll(scroll).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        if (main.isNotEmpty()) Text(
            main, style = if (spacious) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            color = color, textAlign = TextAlign.Center
        )
        if (session.state == CodeState.Wrong) {
            val alt = info.codes(gen).filterNot { it == ans }
            val other = if (gen == 3) info.cj5.firstOrNull() else info.cj3.firstOrNull()
            val details = buildList {
                if (compactFeedback && session.code.isNotEmpty()) {
                    add("輸入 ${Cangjie.toRadicals(session.code)}  ${session.code.uppercase()}")
                }
                if (alt.isNotEmpty()) add("其他 " + alt.joinToString("、") { Cangjie.toRadicals(it) })
                if (other != null && other != ans) add("${if (gen == 3) "五" else "三"}代 ${Cangjie.toRadicals(other)}")
            }
            if (details.isNotEmpty()) Text(
                details.joinToString("　"), style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant, textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MetaPill(
    text: String,
    bg: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    fg: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        HanText(text, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

/**
 * 出題卡下面嗰兩行字義。
 *
 * 中文有兩本：粵典（香港粵語）同教育部《重編國語辭典修訂本》，邊本行先跟 [region]
 * （見 [chinesePreview]）。教育部嗰份原文照搬（授權禁止改作），位唔夠就淨係喺畫面度
 * 截住尾 —— 完整原文喺字典嘅字卡度睇得返曬。兩本都冇收（多數係擴展區罕用字）
 * 就跌返落英文，唔會出一片空白。
 */
@Composable
fun MeaningHint(
    info: CharInfo,
    mode: MeaningMode,
    region: Region,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (mode == MeaningMode.OFF) return
    val zh = if (mode.showsChinese) info.chinesePreview(region) else ""
    val en = if (mode.showsEnglish || (mode.showsChinese && zh.isEmpty())) info.englishGloss else ""
    if (zh.isEmpty() && en.isEmpty()) return

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (zh.isNotEmpty()) {
            HanText(
                zh,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (en.isNotEmpty()) {
            Text(
                en,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = if (zh.isEmpty() && !compact) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 出題卡下面嗰行詞語例子：「銀行 bank・旅行 to travel」。
 * 只出最常用嗰兩個；成份清單喺字典嘅字卡度。字料喺背景查，查唔到就乜都唔出。
 */
@Composable
private fun WordHint(cp: Int, modifier: Modifier = Modifier) {
    val words by produceState(emptyList<Word>(), cp) {
        value = withContext(Dispatchers.IO) { runCatching { CangjieDb.get().words(cp, 2) }.getOrDefault(emptyList()) }
    }
    if (words.isEmpty()) return
    HanText(
        words.joinToString("・") { w -> if (w.gloss.isEmpty()) w.text else "${w.text} ${w.gloss.substringBefore(';')}" },
        modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelSmall.copy(localeList = HantLocales),
        color = MaterialTheme.colorScheme.tertiary,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
