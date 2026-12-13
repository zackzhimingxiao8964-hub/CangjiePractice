package com.cangjie.practice.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.CharInfo
import com.cangjie.practice.data.CharSplit
import com.cangjie.practice.data.positionLabels
import com.cangjie.practice.data.takenOf
import com.cangjie.practice.ui.theme.LocalPartColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------- 配色

/**
 * 每個部件一隻色，字根碼、拆解圖、拆解表都用返同一隻，望到就知邊個碼邊個部件出。
 *
 * 唔用 colorScheme 嘅 tertiary／error：嗰兩隻色喺呢個 app 有語意（新紀錄、警示），
 * 攞嚟做部件色會撈亂。呢五隻色係由主題主色嘅色相**推開三十度**再平均攤開嚟
 * （見 [com.cangjie.practice.ui.theme.partPalette]），所以換咗主色都跟住變。
 * 「推開」唔係裝飾：由主色本身起跳嗰陣，出嚟嘅色會同 primary／error 撞到肉眼分唔開，
 * 等於避開咗個名但避唔開隻色。
 */
@Composable
fun partColors(): List<Color> = LocalPartColors.current

fun List<Color>.part(i: Int): Color = this[i % size]

/**
 * 段與段之間嘅幼空隙。純粹畀眼睇邊度斷開 —— 色弱、單色主題（見 partPalette）
 * 之下顏色分唔開，就靠呢個空隙分。用幼空格唔用真空格：唔會闊到似兩個詞。
 */
private const val THIN = " "    // THIN SPACE

/**
 * 成個字嘅碼，逐段染返對應部件嘅顏色。[radicals] 為真出字根（卜口竹竹戈），
 * 否則出字母（YRHHI）。連體字（[split] 係 null）就逐個字根一隻色，同拆解圖對得返。
 */
fun splitCodeText(
    split: CharSplit?,
    code: String,
    colors: List<Color>,
    radicals: Boolean = true
): AnnotatedString = buildAnnotatedString {
    fun seg(s: String) = if (radicals) Cangjie.toRadicals(s) else s.uppercase()
    val segs = split?.parts?.map { it.code } ?: code.map { it.toString() }
    segs.forEachIndexed { i, c ->
        if (i > 0) append(THIN)
        withStyle(SpanStyle(color = colors.part(i))) { append(seg(c)) }
    }
}

/**
 * 拆解圖入面一件嘢：部件（或者字根）、佢喺呢個字度出嘅碼、點取。
 *
 * [own] 係呢個部件**自己**嘅倉頡碼，[taken] 就係 [own] 入面邊幾個位被取用。
 * 兩樣齊備先演到「言本身係卜一一口，喺呢度只取頭尾兩個」——倉頡最核心嗰步。
 * 攞唔到（部件查唔到碼、或者係字形碼）就係 null，動畫直接出最終碼。
 */
private class Piece(
    val glyph: String,
    val code: String,
    /** 格底細字：取碼方式（首尾、首次尾…）或者連體字嘅位置（首、次、三、尾）。 */
    val label: String,
    val own: String = "",
    val taken: List<Int>? = null,
    /** 字首／字身；連體字冇。 */
    val role: String = "",
    /** 講解字幕用嘅完整取法（「取首尾」）。 */
    val takeLong: String = ""
)

private fun piecesOf(split: CharSplit, ownCodes: List<String>): List<Piece> {
    return split.parts.mapIndexed { i, p ->
        val own = if (p.isAuxiliary) "" else ownCodes.getOrElse(i) { "" }
        Piece(
            p.comp, p.code, p.takeShort,
            own, takenOf(own, p.code, p.take), split.roleOf(i), p.takeLabel
        )
    }
}

/** 部件資料不足時只按實際倉頡碼示範次序。 */
private fun solidPieces(code: String): List<Piece> {
    val labels = positionLabels(code.length)
    return code.mapIndexed { i, c ->
        Piece(Cangjie.toRadicals(c.toString()), c.toString(), labels[i])
    }
}

// ---------------------------------------------------------------- 時間表（毫秒）

private fun fade(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

/**
 * 落地嗰下衝過少少再彈返（easeOutBack，彈力調細咗）。比起淨係減速，
 * 「啪」一聲擺返入位嘅感覺清楚好多 —— 以前連體字成串字根同一條 FastOutSlowIn 曲線
 * 平移，望落好似幻燈片，生硬就係嚟自呢度。
 */
internal fun settle(x: Float): Float {
    if (x <= 0f) return 0f
    if (x >= 1f) return 1f
    val c1 = 1.2f
    val c3 = c1 + 1f
    val y = x - 1f
    return 1f + c3 * y * y * y + c1 * y * y
}

/**
 * 拆字動畫嘅時間表。純計數，唔識畫嘢，所以測得（見 `SplitTimelineTest`）。
 *
 * 一段一段咁行，每段有一句字幕，「上一步／下一步」就係喺段與段之間跳：
 *
 *  - 分體字先標部件，再分別示範選取邊幾個碼。
 *  - 有連體字定位資料就逐個字根上色，否則只演示碼序。
 *
 * @param takes 每件部件有冇「本身成串碼 → 淘汰」嗰段好演。
 */
internal class SplitTimeline(val n: Int, val solid: Boolean, takes: List<Boolean>) {

    /** 開頭淨係睇個字嗰段。 */
    val intro = 700f

    /** 部件框喺字入面標好嗰刻（連體字冇呢段）。 */
    val boxesEnd = if (solid) intro else intro + 560f

    private val durations: List<Float> = List(n) { i ->
        when {
            solid -> SOLID_STEP
            takes.getOrElse(i) { false } -> PART_TAKE
            else -> PART_PLAIN
        }
    }

    /** 每件嘢開始浮出嗰刻。 */
    val starts: List<Float> = durations.runningFold(boxesEnd) { acc, d -> acc + d }.take(n)

    val assembleStart: Float = boxesEnd + durations.sum() + if (solid) 160f else 0f
    val assembleEnd: Float = assembleStart + 420f

    /** 最後停一陣先叫完，唔係啱啱砌好就跳返轉頭。 */
    val total: Float = assembleEnd + 600f

    /**
     * 每段完結嗰刻，即係「下一步」會停喺邊。最後一個係 [total]。
     * 一定係遞增嘅（測試守住），唔係「上一步」會原地踏步。
     */
    val stops: List<Float> = buildList {
        // 停喺本段完成、下一段未開始嘅位置，字幕同畫面先會屬於同一件。
        if (!solid) add(boxesEnd - 1f)
        for (i in 0 until n) add(starts[i] + durations[i] - 1f)
        add(total)
    }

    /** 而家行緊邊段：-2 開頭、-1 標部件、0…n-1 第幾件、n 砌返埋。 */
    fun segment(t: Float): Int = when {
        t < intro -> -2
        !solid && t < boxesEnd -> -1
        t >= assembleStart -> n
        else -> (n - 1 downTo 0).first { t >= starts[it] }
    }

    /** 原字：開頭全黑，拆緊嗰陣淡做參照，砌返埋再實返。 */
    fun charAlpha(t: Float): Float {
        val dimFrom = if (solid) intro else intro + 120f
        val dim = fade(t, dimFrom, dimFrom + 300f)
        val back = fade(t, assembleStart, assembleStart + 300f)
        return 1f - 0.58f * dim * (1f - back)
    }

    fun frame(t: Float): Float = fade(t, 0f, 260f)

    /** 分體字：部件喺字入面嘅框。 */
    fun box(t: Float, i: Int): Float =
        if (solid) 0f else fade(t, intro + 70f * i, intro + 70f * i + 260f)

    /** 字形上嘅顏色會留低。輪到下一個部件時稍為調低之前嗰個嘅亮度。 */
    fun ink(t: Float, i: Int): Float {
        val a = fade(t, starts[i], starts[i] + 220f)
        val focus = (1f - fade(t, starts[i] + durations[i] - 140f, starts[i] + durations[i]))
        return a * (.64f + .36f * maxOf(focus, assemble(t, i)))
    }

    private fun local(t: Float, i: Int) = t - starts[i]

    /** 由字入面飛落格嘅進度，會衝過少少（見 [settle]）。 */
    fun flight(t: Float, i: Int): Float = settle(fade(local(t, i), 0f, FLIGHT))

    fun piece(t: Float, i: Int): Float = fade(local(t, i), 0f, 160f)

    /** 飛到之後格底嗰個框。 */
    fun cell(t: Float, i: Int): Float = fade(local(t, i), FLIGHT - 160f, FLIGHT + 40f)

    /** 部件本身成串碼：浮出、畀人睇住淘汰，跟住喺定案出場之前收乾淨。 */
    fun own(t: Float, i: Int): Float = local(t, i).let {
        fade(it, 460f, 640f) * (1f - fade(it, 1080f, 1200f))
    }

    /** 淘汰進度：0 = 成串都喺度，1 = 唔要嗰啲劃走曬。 */
    fun cull(t: Float, i: Int): Float = fade(local(t, i), 700f, 1000f)

    fun code(t: Float, i: Int, take: Boolean): Float = local(t, i).let {
        if (take) fade(it, 1200f, 1340f) else fade(it, FLIGHT - 140f, FLIGHT + 60f)
    }

    fun assemble(t: Float, i: Int): Float =
        fade(t, assembleStart + 60f * i, assembleStart + 60f * i + 300f)

    companion object {
        /** 由字入面飛到格嗰段。 */
        const val FLIGHT = 560f
        private const val PART_TAKE = 1400f
        private const val PART_PLAIN = 760f
        private const val SOLID_STEP = 900f
    }
}

/** 縮圖畫真字。包圍、疊合同多層 IDS 都唔會有幾隻獨立字蓋住對方。 */
@Composable
internal fun StructureThumb(text: String, n: Int, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = partColors()
    val cs = MaterialTheme.colorScheme
    val sp = with(LocalDensity.current) { (size * .60f).toSp() }
    Box(
        modifier.size(size).clip(RoundedCornerShape(8.dp)).background(cs.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        HanText(text, fontSize = sp, lineHeight = sp, maxLines = 1)
        Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth(.75f).height(4.dp)) {
            val step = this.size.width / n
            for (i in 0 until n) {
                drawLine(colors.part(i), Offset(step * i + 1.dp.toPx(), 0f),
                    Offset(step * (i + 1) - 1.dp.toPx(), 0f), 2.dp.toPx())
            }
        }
    }
}

/**
 * 拆字動畫係教材，唔係裝飾。
 *
 * Android「無障礙 → 顏色及動作 → 移除動畫」會將 Compose 嘅 [MotionDurationScale] 設做 0，
 * 所有 `animateTo` 即刻跳去終點 —— 以前開咗呢個設定，撳「睇拆解動畫」就淨係見到最後嗰格，
 * 成個拆字過程冇咗。呢個動畫係用家自己撳先播、隨時暫停得、仲有「逐步」掣，
 * 所以喺呢度照用正常速度；其他純裝飾嘅過渡（卡片變色、展開收埋）照跟系統設定。
 */
internal object TeachingMotion : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

/**
 * 拆解動畫。[split] 係 null（拆唔到部件）就當連體字，逐個字根順住出。
 * [ownCodes] 係每個部件**自己**嘅碼（次序同 `split.parts` 一樣），有嘅話會加演
 * 「本身成串碼 → 淘汰 → 剩返呢幾個」，冇就直接出碼。
 *
 * 一打開就自動播。撳畫面：播緊就暫停，停咗就繼續（播完就重播）；
 * 下面有「上一步／下一步」逐段睇，同埋慢速。
 */
@Composable
fun SplitAnimation(
    info: CharInfo,
    split: CharSplit?,
    gen: Int,
    ownCodes: List<String> = emptyList(),
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val colors = partColors()
    val code = split?.code ?: info.primary(gen)
    if (code.isEmpty()) return
    val solid = split == null
    val pieces = remember(info.cp, split, code, ownCodes) {
        if (split != null) piecesOf(split, ownCodes) else solidPieces(code)
    }
    if (pieces.isEmpty()) return
    val n = pieces.size
    val tl = remember(pieces, solid) { SplitTimeline(n, solid, pieces.map { it.taken != null }) }

    val t = remember(info.cp, code, gen, tl) { Animatable(0f) }
    var playing by remember(t) { mutableStateOf(true) }
    var slow by remember { mutableStateOf(false) }
    val speed = if (slow) 1.9f else 1f
    val scope = rememberCoroutineScope()

    LaunchedEffect(t, playing, slow, tl) {
        if (!playing) return@LaunchedEffect
        if (t.value >= tl.total) t.snapTo(0f)
        if (t.value == 0f) delay(150)                 // 等展開嘅動畫行完先開波
        withContext(TeachingMotion) {
            t.animateTo(tl.total, tween(((tl.total - t.value) * speed).toInt(), easing = LinearEasing))
        }
        playing = false
    }
    // 揀 derivedStateOf 唔直接讀 t.value：直接讀嘅話成個動畫每一格都會重組一次，
    // 而呢度真係要知嘅淨係「播完未」同「行緊邊段」
    val done by remember(t, tl) { derivedStateOf { t.value >= tl.total } }
    val segment by remember(t, tl) { derivedStateOf { tl.segment(t.value) } }

    /** 逐步：停低，再行去下一個／上一個段落。上一步直接跳，唔倒帶 —— 倒住播睇唔明。 */
    fun step(forward: Boolean) {
        playing = false
        val now = t.value
        scope.launch {
            if (forward) {
                val target = tl.stops.firstOrNull { it > now + 1f } ?: tl.total
                withContext(TeachingMotion) {
                    t.animateTo(target, tween(((target - now) * speed).toInt().coerceIn(120, 1600), easing = LinearEasing))
                }
            } else {
                t.snapTo(tl.stops.lastOrNull { it < now - 1f } ?: 0f)
            }
        }
    }

    fun togglePlay() {
        playing = !playing
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val square = minOf(116.dp, maxWidth)
        val cell = minOf(96.dp, maxWidth / n)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.fillMaxWidth().noFocus().clickable { togglePlay() },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(square).clip(RoundedCornerShape(16.dp))
                        .background(cs.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    SplitInk(info.text, code, split, colors, cs.onSurface,
                        Modifier.size(square * .86f), { tl.charAlpha(t.value) }, { tl.ink(t.value, it) })
                }
                // Animated connectors stay in the gap. No glyph has to cross another one.
                Canvas(Modifier.width(cell * n).height(26.dp)) {
                    val now = t.value
                    for (i in pieces.indices) {
                        val fraction = tl.flight(now, i).coerceIn(0f, 1f)
                        val a = if (solid) tl.piece(now, i) else tl.box(now, i)
                        if (a <= 0f) continue
                        val x = size.width * (i + .5f) / n
                        val start = center.x + (x - center.x) * .18f
                        val path = Path().apply {
                            moveTo(start, 0f)
                            cubicTo(start, center.y, x, center.y, x, size.height)
                        }
                        drawPath(path, colors.part(i), .34f * a, style = Stroke(1.6.dp.toPx()))
                        if (fraction > 0f && fraction < 1f) {
                            val f = fraction * fraction * (3 - 2 * fraction)
                            val u = 1f - fraction
                            val y = size.height * (fraction * fraction * fraction + 1.5f * u * fraction)
                            drawCircle(colors.part(i), 2.6.dp.toPx(), Offset(start + (x - start) * f, y))
                        }
                    }
                }
                Row(Modifier.width(cell * n)) {
                    pieces.forEachIndexed { i, p ->
                        PieceCell(p, i, cell, solid, colors.part(i), tl, { t.value }, Modifier.weight(1f))
                    }
                }
            }

            // The final equation replaces the narration in the same slot.
            Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                if (segment < n) Caption(segment, info.text, pieces, solid, split, code, colors)
                AssembledCode(info.text, pieces, colors, tl, { t.value }, cs.onSurfaceVariant, this@BoxWithConstraints.maxWidth)
            }
            Spacer(Modifier.height(6.dp))
            Controls(
                playing = playing,
                done = done,
                slow = slow,
                atStart = segment == -2 && !playing,
                onPlay = ::togglePlay,
                onPrev = { step(false) },
                onNext = { step(true) },
                onReplay = {
                    scope.launch { t.snapTo(0f) }
                    playing = true
                },
                onSlow = { slow = !slow }
            )
        }
    }
}

/**
 * Each column measures its own text. In particular, a 5-code entry can have
 * five small cells or two wide cells. No translated labels or fixed height footer.
 */
@Composable
private fun PieceCell(
    p: Piece, i: Int, cell: Dp, solid: Boolean, color: Color, tl: SplitTimeline,
    time: () -> Float, modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    val side = minOf(68.dp, cell * .84f)
    val density = LocalDensity.current
    val glyph = with(density) { (side * .68f).toSp() }
    val label = if (solid) p.label else p.role
    val labelSize = with(density) { minOf(12.sp.toDp(), cell * .27f).toSp() }
    val rootSize = with(density) { minOf(17.sp.toDp(), cell * .90f / p.code.length).toSp() }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(side)) {
                val a = maxOf(.16f * tl.frame(time()), tl.cell(time(), i))
                val corners = CornerRadius(10.dp.toPx())
                drawRoundRect(color, alpha = .11f * a, cornerRadius = corners)
                drawRoundRect(color, alpha = .68f * a, cornerRadius = corners, style = Stroke(1.2.dp.toPx()))
            }
            HanText(p.glyph, fontSize = glyph, lineHeight = glyph, color = color, maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    val f = tl.flight(time(), i)
                    alpha = tl.piece(time(), i)
                    scaleX = .60f + .40f * f
                    scaleY = scaleX
                    translationY = (f - 1f) * side.toPx() * .18f
                })
        }
        Text(label, Modifier.padding(top = 3.dp).graphicsLayer {
            alpha = if (solid) tl.piece(time(), i) else tl.box(time(), i)
        }, fontSize = labelSize, lineHeight = labelSize * 1.35f, color = cs.onSurfaceVariant)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (p.taken != null) {
                OwnCode(p, color, cell, { tl.own(time(), i) }, { tl.cull(time(), i) }, cs.onSurfaceVariant)
            }
            Column(
                Modifier.graphicsLayer { alpha = tl.code(time(), i, p.taken != null) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!solid) HanText(
                    Cangjie.toRadicals(p.code), fontSize = rootSize, lineHeight = rootSize * 1.35f,
                    color = color, maxLines = 1,
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(p.code.uppercase(), fontSize = labelSize, lineHeight = labelSize * 1.3f,
                    color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                if (!solid) Text(p.label, fontSize = labelSize, lineHeight = labelSize * 1.3f,
                    color = cs.onSurfaceVariant)
            }
        }
    }
}

/**
 * 每段一句字幕，講緊而家做緊乜。以前淨係得動畫，睇唔切就唔知發生咩事；
 * 而家每一步都有字講，用「逐步」慢慢睇都跟得上。
 */
@Composable
private fun Caption(
    segment: Int,
    text: String,
    pieces: List<Piece>,
    solid: Boolean,
    split: CharSplit?,
    code: String,
    colors: List<Color>
) {
    val cs = MaterialTheme.colorScheme
    val language = LocalUiLanguage.current
    val caption: AnnotatedString = remember(segment, text, pieces, colors, language) {
        buildAnnotatedString {
            fun colored(i: Int, s: String) = withStyle(SpanStyle(color = colors.part(i), fontWeight = FontWeight.SemiBold)) { append(s) }
            when {
                segment == -2 -> append(
                    when {
                        !solid -> language.text("「$text」係${split?.structure.orEmpty()}結構，拆做 ${pieces.size} 個部件", "「$text」是${split?.structure.orEmpty()}結構，可拆為 ${pieces.size} 個部件")
                        code.length == 1 -> "「$text」只取一碼"
                        else -> language.text("「$text」依次取 ${code.length} 碼", "「$text」依序取 ${code.length} 碼")
                    }
                )
                segment == -1 -> pieces.forEachIndexed { i, p ->
                    if (i > 0) append("＋")
                    append(p.role)
                    colored(i, "「${p.glyph}」")
                }
                segment in pieces.indices -> {
                    val i = segment
                    val p = pieces[i]
                    if (solid) {
                        if (text == "鳥" && code == "hayf" && i == 3) {
                            append(language.text("略過「尸」，取尾碼", "省略「尸」，取末碼"))
                        } else if (pieces.size == 1) {
                            append("直接取碼")
                        } else {
                            append("第 ${i + 1} 個字根")
                            if (pieces.size <= 4) append("（${p.label}）")
                        }
                        append("：")
                        colored(i, "${p.glyph} ${p.code.uppercase()}")
                    } else {
                        append(p.role)
                        colored(i, "「${p.glyph}」")
                        if (p.taken != null) {
                            append(language.text("本身 ", "原碼 "))
                            append("${Cangjie.toRadicals(p.own)}，${p.takeLong} → ")
                        } else {
                            append("${p.takeLong} → ")
                        }
                        colored(i, Cangjie.toRadicals(p.code))
                    }
                }
            }
        }
    }
    val locales = HantLocales
    Text(
        remember(caption, locales) { caption.withHanFonts(locales) },
        Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
        style = MaterialTheme.typography.bodyMedium.copy(localeList = HantLocales),
        color = cs.onSurface,
        textAlign = TextAlign.Center
    )
}

/**
 * 部件本身成串碼，跟住逐個劃走唔取嘅。
 *
 * 唔取嗰啲留返個位唔郁（唔會收埋），噉樣「頭同尾先算數、中間唔要」呢件事
 * 先至睇得出係喺邊個位置發生。字大細跟住格寬同碼長縮，五個碼一樣塞得落。
 */
@Composable
private fun OwnCode(
    p: Piece,
    color: Color,
    cell: Dp,
    alpha: () -> Float,
    cull: () -> Float,
    dim: Color,
    modifier: Modifier = Modifier
) {
    val taken = p.taken ?: return
    val sp: TextUnit = with(LocalDensity.current) {
        ((cell - 6.dp) / p.own.length / 1.15f).coerceIn(2.dp, 16.dp).toSp()
    }
    Row(
        modifier.graphicsLayer { this.alpha = alpha() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Top
    ) {
        p.own.forEachIndexed { k, c ->
            val keep = k in taken
            Text(
                Cangjie.radicalOf[c.lowercaseChar()]?.toString() ?: c.uppercase(),
                Modifier.graphicsLayer {
                    // 唔要嗰啲：劃咗一劃，再縮埋淡走，畀眼睇得切係邊幾個被踢；
                    // 留低嗰啲同時撐大少少，對比之下一眼睇得出邊個入圍
                    val c2 = cull()
                    val s = if (keep) 1f + 0.14f * c2 else 1f - 0.32f * c2
                    scaleX = s
                    scaleY = s
                    this.alpha = if (keep) 1f else 1f - fade(c2, 0.45f, 1f)
                }.drawWithContent {
                    drawContent()
                    if (!keep) {
                        val fraction = fade(cull(), 0.08f, 0.4f)
                        if (fraction > 0f) drawLine(
                            dim, Offset(0f, center.y), Offset(size.width * fraction, center.y), 1.dp.toPx()
                        )
                    }
                },
                fontSize = sp,
                fontWeight = if (keep) FontWeight.Bold else FontWeight.Normal,
                color = if (keep) color else dim,
                style = MaterialTheme.typography.bodySmall.copy(localeList = HantLocales),
                maxLines = 1
            )
        }
    }
}

/** 底下砌返埋成個碼：原字 ＝ 一段段跟住動畫出嘅碼。 */
@Composable
private fun AssembledCode(
    text: String,
    pieces: List<Piece>,
    colors: List<Color>,
    tl: SplitTimeline,
    time: () -> Float,
    dim: Color,
    width: Dp
) {
    val count = pieces.sumOf { it.code.length } + 2
    val sp = with(LocalDensity.current) { minOf(20.sp.toDp(), (width - 24.dp) / count).coerceAtLeast(1.dp).toSp() }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 拆完唔好淨係剩低啲碼 —— 冇個字喺度就唔知講緊邊個字
        Row(
            Modifier.graphicsLayer { alpha = tl.assemble(time(), 0) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            HanText(text, fontSize = sp, maxLines = 1)
            Text("＝", fontSize = sp * .8f, color = dim, maxLines = 1)
        }
        pieces.forEachIndexed { i, p ->
            Column(
                Modifier.graphicsLayer {
                    val a = tl.assemble(time(), i)
                    alpha = a
                    // 落位嗰下由下面升少少上嚟，似「砌」埋，唔係憑空出現
                    translationY = (1f - settle(a)) * 6.dp.toPx()
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HanText(
                    Cangjie.toRadicals(p.code),
                    fontSize = sp,
                    color = colors.part(i),
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.Bold)
                )
                Text(p.code.uppercase(), fontSize = sp * .62f, color = dim, maxLines = 1)
            }
        }
    }
}

/**
 * 播放控制。撳成個動畫區一樣可以暫停／繼續，呢排掣係畀人知有得撳
 * ——淨係得一行「撳一下重播」嘅細字，實測係冇人會撳。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(
    playing: Boolean,
    done: Boolean,
    slow: Boolean,
    atStart: Boolean,
    onPlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplay: () -> Unit,
    onSlow: () -> Unit
) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MiniChip(Icons.Default.SkipPrevious, "上一步", false, enabled = !atStart, onClick = onPrev)
        when {
            done -> MiniChip(Icons.Default.Replay, "重播", false, onClick = onReplay)
            playing -> MiniChip(Icons.Default.Pause, "暫停", false, onClick = onPlay)
            else -> MiniChip(Icons.Default.PlayArrow, "播放", false, onClick = onPlay)
        }
        MiniChip(Icons.Default.SkipNext, "下一步", false, enabled = !done, onClick = onNext)
        MiniChip(Icons.Default.SlowMotionVideo, "慢速", slow, onClick = onSlow)
    }
}

/**
 * 細粒掣。用唔用得著 Material 個 Button？用唔著 ——
 * 佢最細都要 40dp 高，喺一張拆解卡入面搶晒位。
 *
 * [Modifier.noFocus]：桌面撳完粒掣，焦點會留喺粒掣度，
 * 跟住打字就打唔入去（見 [CangjieKeyboard] 嗰邊嘅解釋）。
 */
@Composable
private fun MiniChip(
    icon: ImageVector,
    text: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val fg = when {
        !enabled -> cs.onSurfaceVariant.copy(alpha = 0.38f)
        selected -> cs.onSecondaryContainer
        else -> cs.onSurfaceVariant
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) cs.secondaryContainer else cs.surfaceVariant.copy(alpha = 0.6f))
            // noFocus 一定要擺喺 clickable 之前：focusProperties 管嘅係佢後面嗰個焦點目標，
            // 擺喺後面等於冇寫（1.12 或之前就係咁，撳完粒掣焦點照樣跟咗過去）
            .noFocus()
            .clickable(enabled = enabled, onClick = onClick)
            // 掣細，但係撳嘅範圍要夠 —— 最矮 32dp
            .heightIn(min = 32.dp)
            .padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = fg)
        Spacer(Modifier.width(3.dp))
        Text(text, fontSize = 11.sp, color = fg, maxLines = 1)
    }
}
