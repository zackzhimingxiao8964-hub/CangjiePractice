package com.cangjie.practice.ui

import com.cangjie.practice.engine.CodeState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.platform.hasHardwareKeyboard

/**
 * 字母、數字、Backspace、Enter／Space 以外，打字區同字根測驗認得嘅幾粒鍵。
 * 字母全部係倉頡碼，所以快捷鍵只可以用呢啲非字母鍵。[label] 係掣旁邊個鍵帽寫乜。
 */
enum class CommandKey(val label: String) {
    TAB("Tab"),
    ESCAPE("Esc"),
    /** 即係 `?` 嗰粒（撳唔撳 Shift 都得）。 */
    SLASH("/")
}

/**
 * 實體鍵盤（桌面、平板、Chromebook、接咗鍵盤嘅手機）：A–Z 打碼、Backspace／Delete 刪、
 * Enter／Space 當右下角個剔；[onDigit] 唔係 null 就連 1–9 都收（字根測驗揀字形用），
 * [onCommand] 收 Tab、Esc、/ 呢幾粒快捷鍵（回 true 即係食咗）。
 *
 * 打字區同字根測驗共用呢一個，兩個平台、兩個畫面嘅按鍵一模一樣。
 * Ctrl／Alt／⌘ 組合鍵一律放過 —— 嗰啲係桌面餐單捷徑（Ctrl+S 備份、Ctrl+1…5 跳版）。
 *
 * **畫面上嘅掣要配 [noFocus]。** 桌面撳一粒掣，焦點會跟住去嗰粒掣；嗰粒掣隨即消失
 * （例如「再試」一撳就收埋），焦點就冇咗著落，之後打乜都冇反應 —— 要用滑鼠撳一下
 * 畫面鍵盤先打得返。1.10 或之前撳完「再試」、揀完字形都會咁。
 *
 * @param focusKey 呢個值一變就重新攞 focus（例如換咗一題、換咗一節練習）。
 */
private fun FocusRequester.requestIfAttached() {
    try {
        requestFocus()
    } catch (_: IllegalStateException) {
        // A navigation or resize can detach this keyboard before the next frame.
    }
}

@Composable
fun Modifier.cangjieHardwareKeys(
    focusKey: Any?,
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    onDigit: ((Int) -> Unit)? = null,
    onCommand: ((CommandKey) -> Boolean)? = null
): Modifier {
    val focus = remember { FocusRequester() }
    val key by rememberUpdatedState(onKey)
    val back by rememberUpdatedState(onBackspace)
    val submit by rememberUpdatedState(onSubmit)
    val digit by rememberUpdatedState(onDigit)
    val command by rememberUpdatedState(onCommand)
    // 個窗攞返焦點（開 App 嗰陣個窗喺後面、Alt+Tab 返嚟、對話框閂咗）都要再要一次。
    // 實測：碼表解壓過之後 App 開得好快，打字區喺個窗未攞到系統焦點之前已經要咗焦點，
    // 之後個窗攞到焦點都唔會自動還返，字母全部冇反應
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focusKey, windowFocused) {
        if (!windowFocused) return@LaunchedEffect
        // 等多一 frame 先攞 focus：桌面版個窗啱啱開嗰陣，focus target 仲未 attach 好，
        // 即刻叫會靜靜雞失敗，變咗要撳一下畫面先打得字。Android 冇呢個問題，
        // 但等一 frame 對佢冇影響。
        withFrameNanos { }
        focus.requestIfAttached()
    }
    return this
        .focusRequester(focus)
        .focusable()
        // 喺呢個範圍入面撳任何位置（出題卡、畫面鍵盤、掣）都將焦點拎返嚟 ——
        // 萬一焦點走咗去第度，撳一下就打得返字。Initial pass、唔 consume，
        // 所以撳落去嗰粒掣照樣收到
        .pointerInput(focus) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    if (e.type == PointerEventType.Press) focus.requestIfAttached()
                }
            }
        }
        .onPreviewKeyEvent { ev ->
            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (ev.isCtrlPressed || ev.isAltPressed || ev.isMetaPressed) return@onPreviewKeyEvent false
            val ch = ev.utf16CodePoint.toChar().lowercaseChar()
            val onDigitNow = digit
            val cmd = when {
                ev.key == Key.Tab && !ev.isShiftPressed -> CommandKey.TAB
                ev.key == Key.Escape -> CommandKey.ESCAPE
                ch == '/' || ch == '?' -> CommandKey.SLASH
                else -> null
            }
            when {
                cmd != null -> command?.invoke(cmd) ?: false
                ev.key == Key.Backspace || ev.key == Key.Delete -> { back(); true }
                ev.key == Key.Enter || ev.key == Key.NumPadEnter || ev.key == Key.Spacebar -> { submit(); true }
                ch in 'a'..'z' -> { key(ch); true }
                onDigitNow != null && ch in '1'..'9' -> { onDigitNow(ch - '0'); true }
                else -> false
            }
        }
}

/**
 * 淨係收 Enter／Space 嘅版本：結果頁、遊戲介紹頁嗰粒大掣（「再嚟一組」、「開始」）。
 * 打完一組用鍵盤就可以即刻再嚟，唔使伸手摸滑鼠。
 */
@Composable
fun Modifier.submitOnEnter(focusKey: Any?, onSubmit: () -> Unit): Modifier =
    cangjieHardwareKeys(focusKey, onKey = {}, onBackspace = {}, onSubmit = onSubmit)

/**
 * 撳落去唔好搶走鍵盤焦點。打字區同字根測驗入面嘅掣一律加：焦點要留喺
 * [cangjieHardwareKeys] 嗰度，實體鍵盤先會一路打得字（見佢嘅說明）。
 */
fun Modifier.noFocus(): Modifier = focusProperties { canFocus = false }

/** 掣旁邊嗰粒細鍵帽，話你知實體鍵盤撳邊粒（Tab、Esc、/、1–4…）。 */
@Composable
fun KeyHint(label: String, modifier: Modifier = Modifier) {
    Text(
        label,
        modifier
            .border(1.dp, LocalContentColor.current.copy(alpha = 0.48f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp),
        style = MaterialTheme.typography.labelSmall,
        color = LocalContentColor.current,
        maxLines = 1
    )
}

/** 應唔應該出快捷鍵提示：接咗實體鍵盤、而且設定冇閂（「顯示快捷鍵提示」）。 */
@Composable
fun showKeyHints(enabled: Boolean): Boolean = enabled && hasHardwareKeyboard()

/**
 * 鍵盤高度嘅上下限。矮螢幕縮到 38dp 都仲撳得中；太高就浪費咗出題區嗰啲位。
 * [scale] 係設定入面嘅「鍵盤大小」（`Prefs.keyboardFactor`），上下限一齊跟住放大縮細。
 */
fun keyHeightRange(scale: Float = 1f): ClosedRange<Dp> = (38.dp * scale)..(56.dp * scale)

/** 練習同字根測驗共用嘅出題／鍵盤版面，按真正分到嘅空間排位。 */
@Composable
fun ResponsiveKeyboardPane(
    scale: Float,
    modifier: Modifier = Modifier,
    scrollQuestion: Boolean = true,
    questionKey: Any = Unit,
    question: @Composable (Modifier, Dp, Boolean) -> Unit,
    keyboard: @Composable (Modifier, Dp) -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val availableHeight = maxHeight
        val sideBySide = maxWidth >= TwoPaneMinWidth ||
            (availableHeight < 360.dp && maxWidth >= 560.dp)
        val range = keyHeightRange(scale)
        val minimumKey = minOf(34.dp, range.start)
        // 矮視窗先留夠位睇題目。再矮就成版捲，鍵盤同題目都有完整嘅空間。
        val stackedScroll = !sideBySide && availableHeight < 140.dp + keyboardHeight(minimumKey)
        val keyboardBudget = when {
            sideBySide -> availableHeight * 0.85f
            stackedScroll -> keyboardHeight(range.start)
            else -> minOf(availableHeight * 0.42f * scale, availableHeight - 140.dp)
        }
        val minimum = if (sideBySide || stackedScroll) range.start else minimumKey
        val keyHeight = ((keyboardBudget - KeyboardChrome) / 3).coerceIn(minimum, range.endInclusive)
        val keyboardWidth = TypingMaxWidth * scale
        val scroll = if (scrollQuestion) Modifier.verticalScroll(rememberScrollState()) else Modifier
        if (sideBySide) {
            Row(Modifier.align(Alignment.Center).widthIn(max = 1216.dp * maxOf(1f, scale)).fillMaxSize()) {
                question(
                    Modifier.weight(1f).fillMaxHeight().then(scroll),
                    availableHeight,
                    true
                )
                Box(
                    Modifier.weight(scale).fillMaxHeight().verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    keyboard(Modifier.widthIn(max = keyboardWidth), keyHeight)
                }
            }
        } else if (stackedScroll) {
            // After answering at the bottom of a small split window, bring the new glyph into view.
            val position = key(questionKey) { rememberScrollState() }
            Column(
                Modifier.fillMaxSize().verticalScroll(position),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                question(Modifier.fillMaxWidth(), availableHeight, false)
                keyboard(Modifier.widthIn(max = keyboardWidth), keyHeight)
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                question(
                    Modifier.weight(1f).fillMaxWidth().then(scroll),
                    availableHeight - keyboardHeight(keyHeight),
                    false
                )
                keyboard(Modifier.widthIn(max = keyboardWidth), keyHeight)
            }
        }
    }
}

/** 三行掣以外仲要嘅位：兩條行罅（5dp × 2）同上下 padding（8dp × 2）。 */
private val KeyboardChrome: Dp = 26.dp

private fun keyboardHeight(keyHeight: Dp): Dp = keyHeight * 3 + KeyboardChrome

/**
 * 倉頡鍵盤。跟一般實體鍵盤的字根排位一致，方便將來過渡到實體鍵盤盲打。
 *
 * 掣嘅反應跟 Material 3 Expressive：撳落去個角會即刻圓起、成粒縮細少少，
 * 用嘅係主題嗰個 motion scheme 嘅彈簧，同全 app 一致。
 *
 * 尺寸全部跟實際攞到嘅位算（[keyHeight] 由 caller 按剩返幾多高度計，字級跟鍵闊度），
 * 字級用 [fixedSp] 由 dp 換算 —— 唔係嘅話，系統字型開到 2 倍嗰啲機，
 * 21sp 嘅字根會變 42dp 闊，喺得 28dp 嘅鍵帽度直接爆格，成個鍵盤就變形。
 *
 * @param keyHeight 每粒掣幾高，由 [ResponsiveKeyboardPane] 按位計。
 * @param scale 設定入面嘅「鍵盤大小」。字根、字母同圖示嘅上限跟住佢放大縮細，
 *   唔係掣大咗入面啲字仲係咁細粒。
 * @param submitPending 打咗碼但係仲未有結果（寬鬆模式等緊撳剔）。個剔會突出啲。
 */
@Composable
fun CangjieKeyboard(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    showLetters: Boolean,
    haptics: Boolean,
    enabled: Boolean = true,
    highlight: Set<Char> = emptySet(),
    lastKey: Char? = null,
    keyHeight: Dp = 52.dp,
    scale: Float = 1f,
    submitPending: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hf = LocalHapticFeedback.current
    fun tap(block: () -> Unit) {
        if (!enabled) return
        // KeyboardTap 係系統專為「撳鍵盤」而設嗰種震（Android 會跟系統鍵盤嘅震感設定）
        if (haptics) hf.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        block()
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(lerp(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.primaryContainer, 0.32f))
    ) {
        // 最長嗰行有 10 粒掣、9 個罅。窄分屏減少鍵帽之間嘅罅，留返啲位俾字根。
        val gap = (maxWidth / 86).coerceIn(2.dp, 4.dp)
        val keyWidth = ((maxWidth - HPad * 2 - gap * 9) / 10).coerceAtLeast(1.dp)
        val metrics = KeyMetrics(
            height = keyHeight,
            radical = minOf(23.dp * scale, keyWidth * 0.72f, keyHeight * 0.42f),
            letter = minOf(12.dp * scale, keyWidth * 0.38f, keyHeight * 0.22f),
            lastKey = lastKey
        )
        Column(
            Modifier.padding(horizontal = HPad, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            KeyRow(Cangjie.keyboardRows[0], showLetters, enabled, highlight, metrics, gap) { tap { onKey(it) } }
            // 行頭尾嘅縮排唔使用 weighted Spacer，免得額外嘅行罅令中行每個掣變窄。
            Row(
                Modifier.fillMaxWidth().padding(horizontal = (keyWidth + gap) / 2),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                Cangjie.keyboardRows[1].forEach { c ->
                    KeyCap(c, showLetters, enabled, c in highlight, metrics, Modifier.weight(1f)) {
                        tap { onKey(c) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                ActionKey(Modifier.weight(1.5f), enabled, metrics) { tap { onBackspace() } }
                Cangjie.keyboardRows[2].forEach { c ->
                    KeyCap(c, showLetters, enabled, c in highlight, metrics, Modifier.weight(1f)) {
                        tap { onKey(c) }
                    }
                }
                SubmitKey(Modifier.weight(1.5f), enabled, metrics, submitPending) { tap { onSubmit() } }
            }
        }
    }
}

private val HPad = 4.dp
private val KEY_CORNER = 9.dp
private val KEY_CORNER_PRESSED = 22.dp

/** 一副鍵盤入面共用嘅尺寸，由實際闊高算出嚟。 */
private data class KeyMetrics(val height: Dp, val radical: Dp, val letter: Dp, val lastKey: Char?)

@Composable
private fun KeyRow(
    keys: String,
    showLetters: Boolean,
    enabled: Boolean,
    highlight: Set<Char>,
    metrics: KeyMetrics,
    gap: Dp,
    onKey: (Char) -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
        keys.forEach { c ->
            KeyCap(c, showLetters, enabled, c in highlight, metrics, Modifier.weight(1f)) { onKey(c) }
        }
    }
}

/**
 * 撳落去個掣會變形嘅共用底。回傳嗰個 Modifier 已經包咗形狀、底色同點撳。
 */
@Composable
private fun pressableKey(
    enabled: Boolean,
    container: Color,
    pressedContainer: Color,
    height: Dp,
    weight: Modifier,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme
    val corner by animateDpAsState(
        if (pressed) KEY_CORNER_PRESSED else KEY_CORNER,
        motion.fastSpatialSpec(),
        label = "keyCorner"
    )
    val scale by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        motion.fastSpatialSpec(),
        label = "keyScale"
    )
    val bg by animateColorAsState(
        if (pressed) pressedContainer else container,
        motion.fastEffectsSpec(),
        label = "keyColor"
    )
    return weight
        .height(height)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(RoundedCornerShape(corner))
        .background(if (enabled) bg else bg.copy(alpha = 0.4f))
        // 撳畫面鍵盤唔好搶焦點，實體鍵盤同畫面鍵盤可以夾住用
        .noFocus()
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
private fun KeyCap(
    key: Char,
    showLetters: Boolean,
    enabled: Boolean,
    highlighted: Boolean,
    metrics: KeyMetrics,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val active = key == metrics.lastKey
    val container = when {
        highlighted -> cs.tertiary
        active -> cs.primary
        else -> lerp(cs.surfaceContainerHighest, cs.primaryContainer, 0.16f)
    }
    val fg = when {
        highlighted -> cs.onTertiary
        active -> cs.onPrimary
        else -> cs.onSurface
    }
    Box(
        pressableKey(enabled, container, cs.primaryContainer, metrics.height, modifier, onClick),
        contentAlignment = Alignment.Center
    ) {
        if ((key == 'f' || key == 'j') && metrics.height >= 46.dp) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                .width(12.dp).height(2.dp).background(fg.copy(alpha = 0.62f), RoundedCornerShape(1.dp)))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                Cangjie.radicalOf[key]?.toString() ?: key.uppercase(),
                fontSize = fixedSp(metrics.radical),
                lineHeight = fixedSp(metrics.radical * 1.1f),
                fontWeight = FontWeight.Medium,
                color = fg,
                maxLines = 1,
                // 字根都係漢字，一樣要標明繁體，見 HanText
                style = LocalTextStyle.current.copy(localeList = HantLocales)
            )
            if (showLetters) {
                Text(
                    key.uppercase(),
                    fontSize = fixedSp(metrics.letter),
                    lineHeight = fixedSp(metrics.letter * 1.2f),
                    fontWeight = FontWeight.SemiBold,
                    color = if (active || highlighted) fg else cs.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ActionKey(modifier: Modifier, enabled: Boolean, metrics: KeyMetrics, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        pressableKey(
            enabled, cs.secondaryContainer, cs.secondary.copy(alpha = 0.35f),
            metrics.height, modifier, onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.AutoMirrored.Filled.Backspace,
            contentDescription = "刪除",
            tint = cs.onSecondaryContainer,
            modifier = Modifier.size(metrics.radical)
        )
    }
}

/**
 * 右下角個剔。普通模式之下佢就係「出結果」嗰粒掣，所以打咗碼未判嗰陣
 * 會加個外圈突出返佢，唔好等人企喺度等個畫面自己話你聽啱定錯。
 */
@Composable
private fun SubmitKey(
    modifier: Modifier,
    enabled: Boolean,
    metrics: KeyMetrics,
    pending: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val ring by animateDpAsState(
        if (pending) 3.dp else 0.dp,
        motion.defaultSpatialSpec(),
        label = "submitRing"
    )
    Box(
        pressableKey(
            enabled, cs.primary, cs.primary.copy(alpha = 0.75f),
            metrics.height, modifier, onClick
        ).then(
            if (ring > 0.dp) {
                Modifier
                    .border(ring, cs.tertiary, RoundedCornerShape(KEY_CORNER))
                    // 個外圈畫喺掣入面，唔會頂到隔籬粒掣
                    .padding(ring)
            } else Modifier
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = "確認",
            tint = cs.onPrimary,
            modifier = Modifier.size(metrics.radical)
        )
    }
}

/**
 * 已輸入的碼，以字根顯示。
 *
 * Keep one height as the code grows. Wider windows can show the physical key under each root.
 */
@Composable
fun CodeStrip(
    code: String,
    slots: Int,
    state: CodeState,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    spacious: Boolean = false,
    showLetters: Boolean = false,
    answer: String? = null
) {
    val cs = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val n = maxOf(slots, code.length, 1)
        val gap = minOf(6.dp, maxWidth / (n * 5))
        val preferred = if (compact) 34.dp else if (spacious) 68.dp else 42.dp
        val slotW = minOf(preferred, (maxWidth - gap * n) / n)
        val slotH = (if (spacious) preferred else slotW) * 46f / 42f
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(n) { i ->
                val c = code.getOrNull(i)
                val mismatch = c != null && answer != null && answer.getOrNull(i) != c
                val last = i == code.lastIndex && state == CodeState.Typing
                val tint = when {
                    mismatch -> cs.onErrorContainer
                    last || state == CodeState.Correct -> cs.onPrimary
                    else -> cs.onPrimaryContainer
                }
                // 一填到就由方變圓，望住個碼一格格「實」落去
                val corner: Dp by animateDpAsState(
                    if (c != null) slotW * 0.26f else slotW * 0.19f,
                    MaterialTheme.motionScheme.defaultSpatialSpec(),
                    label = "slotCorner"
                )
                val bg by animateColorAsState(
                    when {
                        mismatch -> cs.errorContainer
                        last || state == CodeState.Correct -> cs.primary
                        c != null -> cs.primaryContainer
                        i == code.length && state == CodeState.Typing -> cs.primaryContainer
                        else -> cs.surfaceContainerHigh
                    },
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "slotColor"
                )
                Box(
                    Modifier
                        .padding(horizontal = gap / 2)
                        .size(width = slotW, height = slotH)
                        .clip(RoundedCornerShape(corner))
                        .background(bg),
                    contentAlignment = Alignment.Center
                ) {
                    if (c == null && i == code.length && state == CodeState.Typing) {
                        Box(Modifier.width(slotW * 0.45f).height(2.dp)
                            .align(Alignment.BottomCenter).offset(y = (-8).dp)
                            .background(cs.onPrimaryContainer, RoundedCornerShape(1.dp)))
                    } else if (c != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                Cangjie.radicalOf[c]?.toString() ?: c.toString(),
                                fontSize = fixedSp(slotW * 0.59f),
                                lineHeight = fixedSp(slotW * 0.66f),
                                fontWeight = FontWeight.SemiBold,
                                color = tint,
                                maxLines = 1,
                                style = LocalTextStyle.current.copy(localeList = HantLocales)
                            )
                            if (spacious && showLetters) {
                                Text(c.uppercase(), color = tint, fontSize = fixedSp(14.dp),
                                    lineHeight = fixedSp(17.dp), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

