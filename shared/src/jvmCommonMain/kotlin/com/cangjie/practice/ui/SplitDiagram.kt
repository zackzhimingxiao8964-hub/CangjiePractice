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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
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
import androidx.compose.ui.unit.lerp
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

/**
 * 拆解圖：喺字框入面畫返每個部件擺喺邊、標明佢出邊幾個碼，
 * 再由「成個字」拆做「部件＋碼」嘅動畫。
 *
 * 部件位置由 IDS 嘅結構運算子（⿰⿱⿴…）推返出嚟，用向量畫，唔靠字型
 * ——好多系統字型根本冇 ⿰ 呢啲描述符，直接寫出嚟會變豆腐格。
 * 拆解資料有時比運算子拆得深（例如標住 ⿰ 但拆到三件），咁就順住讀序排落去，
 * 位置只求睇得出結構，唔係要同真字形一模一樣。
 */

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

// ---------------------------------------------------------------- 結構位置

/** 部件喺字框入面嘅位置，數值係字框嘅比例。 */
private data class FRect(val x: Float, val y: Float, val w: Float, val h: Float)

private val FULL = FRect(0f, 0f, 1f, 1f)

private fun rowOf(n: Int, r: FRect) = List(n) { FRect(r.x + r.w * it / n, r.y, r.w / n, r.h) }

private fun colOf(n: Int, r: FRect) = List(n) { FRect(r.x, r.y + r.h * it / n, r.w, r.h / n) }

/** 包圍結構：第一件係外框（佔成個字框），其餘擺入面。 */
private fun wrapOf(inner: FRect, n: Int, stack: Boolean) =
    listOf(FULL) + if (stack) colOf(n - 1, inner) else rowOf(n - 1, inner)

private fun structureBoxes(op: Char, n: Int): List<FRect> = when {
    n <= 1 -> listOf(FULL)
    op == '⿱' || op == '⿳' -> colOf(n, FULL)
    op == '⿴' -> wrapOf(FRect(0.26f, 0.26f, 0.48f, 0.48f), n, false)
    op == '⿵' -> wrapOf(FRect(0.20f, 0.32f, 0.60f, 0.62f), n, true)
    op == '⿶' -> wrapOf(FRect(0.20f, 0.06f, 0.60f, 0.62f), n, true)
    op == '⿷' -> wrapOf(FRect(0.30f, 0.14f, 0.66f, 0.72f), n, false)
    op == '⿸' -> wrapOf(FRect(0.30f, 0.30f, 0.68f, 0.68f), n, false)
    op == '⿹' -> wrapOf(FRect(0.04f, 0.32f, 0.66f, 0.66f), n, false)
    op == '⿺' -> wrapOf(FRect(0.32f, 0.04f, 0.66f, 0.66f), n, false)
    op == '⿻' -> List(n) { FRect(0.05f * it, 0.05f * it, 0.9f, 0.9f) }   // 疊合，畫成疊住
    else -> rowOf(n, FULL)                                               // ⿰ ⿲ 同認唔到嘅運算子
}

/**
 * 拆解圖入面一件嘢：部件（或者字根）、佢喺呢個字度出嘅碼、點取、喺字框邊個位。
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
    val start: FRect,
    val own: String = "",
    val taken: List<Int>? = null,
    /** 字首／字身；連體字冇。 */
    val role: String = "",
    /** 講解字幕用嘅完整取法（「取首尾」）。 */
    val takeLong: String = ""
)

private fun piecesOf(split: CharSplit, ownCodes: List<String>): List<Piece> {
    val boxes = structureBoxes(split.op, split.parts.size)
    return split.parts.mapIndexed { i, p ->
        val own = ownCodes.getOrElse(i) { "" }
        Piece(
            p.comp, p.code, p.takeShort, boxes.getOrElse(i) { FULL },
            own, takenOf(own, p.code, p.take), split.roleOf(i), p.takeLabel
        )
    }
}

/**
 * 連體字冇部件可言：每個字根由字入面**順住書寫次序**嘅位置浮出嚟 ——
 * 首喺左上、尾喺右下，中間順住斜線排。位置唔係真筆畫（冇筆順資料），
 * 但係一眼睇得出「由頭到尾、一個跟一個」，唔會好似以前咁全部由正中間彈出嚟。
 */
private fun solidPieces(code: String): List<Piece> {
    val labels = positionLabels(code.length)
    val m = code.length
    return code.mapIndexed { i, c ->
        val f = if (m <= 1) 0.5f else i.toFloat() / (m - 1)
        val cx = 0.30f + 0.40f * f
        val cy = 0.24f + 0.52f * f
        Piece(
            Cangjie.radicalOf[c.lowercaseChar()]?.toString() ?: c.uppercase(),
            c.toString(),
            labels.getOrElse(i) { "" },
            FRect(cx - 0.17f, cy - 0.17f, 0.34f, 0.34f)
        )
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
 *  - 分體字：成個字 → 標出部件位置 → 逐件部件飛落去 → （有得演嘅話）本身成串碼浮出、
 *    唔要嗰啲劃走、剩返嘅定案 → 砌返埋。
 *  - 連體字：成個字 → 一條光帶順住書寫次序掃落去，掃到邊個字根就由嗰度浮出、
 *    彈落佢嘅格 → 砌返埋。
 *
 * 原字由頭到尾都留喺上面個框度（淡咗做參照）—— 以前會淡走曬，中間有一大段
 * 淨係見到幾嚿字飛嚟飛去，唔知佢哋由邊度嚟。
 *
 * @param takes 每件部件有冇「本身成串碼 → 淘汰」嗰段好演。
 */
internal class SplitTimeline(val n: Int, val solid: Boolean, takes: List<Boolean>) {

    /** 開頭淨係睇個字嗰段。 */
    val intro = 700f

    /** 部件框喺字入面標好嗰刻（連體字冇呢段）。 */
    val boxesEnd = if (solid) intro else intro + 380f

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
        add(intro)
        if (!solid) add(boxesEnd)
        for (i in 1 until n) add(starts[i])
        add(assembleStart)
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

    /** 連體字嗰條光帶去到邊（0 = 字頂、1 = 字底）；冇掃緊就 null。 */
    fun sweep(t: Float): Float? {
        if (!solid || n == 0) return null
        val from = intro - 120f
        val to = starts.last() + 360f
        if (t < from || t > to + 200f) return null
        return -0.15f + 1.3f * fade(t, from, to)
    }

    fun sweepAlpha(t: Float): Float {
        if (!solid || n == 0) return 0f
        val to = starts.last() + 360f
        return fade(t, intro - 120f, intro + 80f) * (1f - fade(t, to, to + 200f))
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
        if (take) fade(it, 1160f, 1320f) else fade(it, FLIGHT - 140f, FLIGHT + 60f)
    }

    fun assemble(t: Float, i: Int): Float =
        fade(t, assembleStart + 60f * i, assembleStart + 60f * i + 300f)

    companion object {
        /** 由字入面飛到格嗰段。 */
        const val FLIGHT = 560f
        private const val PART_TAKE = 1400f
        private const val PART_PLAIN = 760f
        private const val SOLID_STEP = 640f
    }
}

// ---------------------------------------------------------------- 縮圖

private const val THUMB_INSET = 1.5f

/**
 * 細細個嘅結構縮圖：淨係畫部件擺喺字框邊個位、用返部件色，撳落去先睇動畫。
 * [split] 係 null（連體字）就成個字框當一嚿。
 */
@Composable
fun StructureThumb(
    split: CharSplit?,
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val colors = partColors()
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val pieces = remember(split, text) {
        if (split != null) piecesOf(split, emptyList()) else listOf(Piece(text, "", "", FULL))
    }
    val glyphSp = with(LocalDensity.current) { (size * 0.60f).toSp() }
    val sidePx = with(LocalDensity.current) { size.toPx() }

    Box(modifier.size(size)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(
                color = outline.copy(alpha = 0.7f),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
            )
            pieces.forEachIndexed { i, p ->
                drawPieceBox(p.start.toPx(this.size), colors.part(i), 1f, THUMB_INSET, 3.dp.toPx())
            }
        }
        pieces.forEach { p ->
            Box(
                Modifier
                    .size(size)
                    .graphicsLayer {
                        val f = p.start
                        scaleX = minOf(f.w, f.h) * 1.2f
                        scaleY = scaleX
                        translationX = sidePx * (f.x + f.w / 2 - 0.5f)
                        translationY = sidePx * (f.y + f.h / 2 - 0.5f)
                    },
                contentAlignment = Alignment.Center
            ) {
                HanText(p.glyph, fontSize = glyphSp, color = onSurface, maxLines = 1)
            }
        }
    }
}

/** 比例位置換做像素（Canvas 入面用）。 */
private fun FRect.toPx(s: Size) = Rect(
    s.width * x, s.height * y, s.width * (x + w), s.height * (y + h)
)

private fun DrawScope.drawPieceBox(
    r: Rect,
    color: Color,
    alpha: Float,
    inset: Float,
    corner: Float
) {
    val topLeft = Offset(r.left + inset, r.top + inset)
    val size = Size((r.width - inset * 2).coerceAtLeast(0f), (r.height - inset * 2).coerceAtLeast(0f))
    drawRoundRect(color.copy(alpha = 0.10f * alpha), topLeft, size, CornerRadius(corner))
    drawRoundRect(
        color.copy(alpha = 0.85f * alpha), topLeft, size, CornerRadius(corner),
        style = Stroke(1.5.dp.toPx())
    )
}

// ---------------------------------------------------------------- 幾何

private data class DRect(val x: Dp, val y: Dp, val w: Dp, val h: Dp) {
    val cx: Dp get() = x + w / 2
    val cy: Dp get() = y + h / 2
    val short: Dp get() = if (w < h) w else h
}

/** [p] 可以大過 1（落地衝過頭），照樣外插，唔好夾住。 */
private fun lerpRect(a: DRect, b: DRect, p: Float) = DRect(
    lerp(a.x, b.x, p), lerp(a.y, b.y, p), lerp(a.w, b.w, p), lerp(a.h, b.h, p)
)

/**
 * 版面：原字個框喺上面正中，拆出嚟嗰行格喺下面。以前兩樣疊喺同一個位，
 * 所以原字一定要淡走曬先騰到位俾部件 —— 而家分開上下，原字可以由頭留到尾做參照。
 */
private class Board(
    val pieces: List<Piece>,
    val square: Dp,
    val squareX: Dp,
    val cell: Dp,
    val rowX: Dp,
    val rowY: Dp
) {
    private val starts = pieces.map { piece ->
        val f = piece.start
        DRect(squareX + square * f.x, square * f.y, square * f.w, square * f.h)
    }

    private val ends = List(pieces.size) { i -> DRect(rowX + cell * i, rowY, cell, cell) }

    fun startRect(i: Int): DRect = starts[i]
    fun endRect(i: Int): DRect = ends[i]

    fun rect(i: Int, p: Float): DRect =
        if (p <= 0f) startRect(i) else if (p == 1f) endRect(i) else lerpRect(startRect(i), endRect(i), p)
}

// ---------------------------------------------------------------- 動畫

private val SQUARE = 100.dp      // 原字個框
private val ROW_GAP = 16.dp      // 框同下面嗰行格之間
private val CELL = 74.dp         // 拆出嚟之後每格
private val GLYPH_BOX = 56.dp    // 部件字固定畫喺呢個大細嘅格入面，再用 scale 移位，唔使逐格重新排版
private val LABEL_H = 72.dp      // 格底：碼／字母／取碼方式三行，再留少少位唔好黐住字幕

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
        val density = LocalDensity.current
        val square = SQUARE.coerceAtMost((maxWidth * 0.42f).coerceAtLeast(64.dp))
        val cell = CELL.coerceAtMost(((maxWidth - 8.dp) / n).coerceAtLeast(34.dp))
        val rowY = square + ROW_GAP
        val board = remember(pieces, square, cell, maxWidth) {
            Board(pieces, square, (maxWidth - square) / 2, cell, (maxWidth - cell * n) / 2, rowY)
        }
        val boardH = rowY + cell + LABEL_H
        val charSp = with(density) { (square * 0.72f).toSp() }
        val glyphSp = with(density) { (GLYPH_BOX * 0.74f).toSp() }
        val primary = cs.primary
        val outline = remember(density) {
            with(density) {
                val dash = 5.dp.toPx()
                Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
            }
        }
        val sweep = remember(primary, square, density) {
            Brush.verticalGradient(
                listOf(primary.copy(alpha = 0f), primary.copy(alpha = 0.22f), primary.copy(alpha = 0f)),
                startY = 0f, endY = with(density) { square.toPx() * 0.30f }
            )
        }
        val starts = remember(board, density) {
            with(density) {
                List(n) { i ->
                    val r = board.startRect(i)
                    Rect(r.x.toPx(), r.y.toPx(), (r.x + r.w).toPx(), (r.y + r.h).toPx())
                }
            }
        }

        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(boardH)
                    .noFocus()
                    .clickable { togglePlay() }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val now = t.value
                    val sq = square.toPx()
                    val sx = board.squareX.toPx()
                    val fa = tl.frame(now)
                    if (fa > 0.01f) {
                        drawRoundRect(
                            color = cs.outlineVariant.copy(alpha = fa * 0.8f),
                            topLeft = Offset(sx, 0f),
                            size = Size(sq, sq),
                            cornerRadius = CornerRadius(6.dp.toPx()),
                            style = outline
                        )
                    }
                    // 連體字：一條光帶順住書寫次序由上掃落嚟
                    val sw = tl.sweep(now)
                    val swa = tl.sweepAlpha(now)
                    if (sw != null && swa > 0.01f) {
                        clipRect(sx, 0f, sx + sq, sq) {
                            val cy = sq * sw
                            val h = sq * 0.30f
                            translate(sx, cy - h / 2) {
                                drawRect(sweep, size = Size(sq, h), alpha = swa)
                            }
                        }
                    }
                    pieces.indices.forEach { i ->
                        // 分體字：部件喺原字入面嘅位置，標住就唔郁，做張「地圖」
                        val a = tl.box(now, i)
                        if (a > 0.01f) {
                            drawPieceBox(
                                starts[i],
                                colors.part(i), a, 2.dp.toPx(), 6.dp.toPx()
                            )
                        }
                        // 飛到之後，下面嗰格
                        val c = tl.cell(now, i)
                        if (c > 0.01f) {
                            val r = board.endRect(i)
                            drawPieceBox(
                                Rect(r.x.toPx(), r.y.toPx(), (r.x + r.w).toPx(), (r.y + r.h).toPx()),
                                colors.part(i), c, 3.dp.toPx(), 10.dp.toPx()
                            )
                        }
                    }
                }

                // 原字：由頭留到尾，拆緊嗰陣淡做參照
                Box(
                    Modifier
                        .size(square)
                        .graphicsLayer {
                            alpha = tl.charAlpha(t.value)
                            translationX = board.squareX.toPx()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    HanText(info.text, fontSize = charSp, color = cs.onSurface, maxLines = 1)
                }

                pieces.forEachIndexed { i, p ->
                    Box(
                        Modifier
                            .size(GLYPH_BOX)
                            .graphicsLayer {
                                val now = t.value
                                val r = board.rect(i, tl.flight(now, i))
                                val k = (r.short - 6.dp).coerceAtLeast(8.dp) / GLYPH_BOX
                                scaleX = k
                                scaleY = k
                                translationX = (r.cx - GLYPH_BOX / 2).toPx()
                                translationY = (r.cy - GLYPH_BOX / 2).toPx()
                                alpha = tl.piece(now, i)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        HanText(p.glyph, fontSize = glyphSp, color = colors.part(i), maxLines = 1)
                    }

                    // 格底兩層標籤疊喺同一個位：先演「本身成串碼點樣淘汰」，淘汰完交叉淡走，
                    // 換上定案嗰幾個碼。位置釘死喺格底（唔跟住飛），讀起上嚟唔會周圍走
                    val labelW = cell + 14.dp
                    val end = board.endRect(i)
                    fun Modifier.underCell() = this
                        .width(labelW)
                        .graphicsLayer {
                            translationX = (end.cx - labelW / 2).toPx()
                            translationY = (end.y + end.h + 2.dp).toPx()
                        }

                    if (p.taken != null) {
                        OwnCode(
                            p, colors.part(i), cell,
                            { tl.own(t.value, i) }, { tl.cull(t.value, i) },
                            cs.onSurfaceVariant, Modifier.underCell()
                        )
                    }
                    Column(
                        Modifier
                            .underCell()
                            .graphicsLayer { alpha = tl.code(t.value, i, p.taken != null) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HanText(
                            Cangjie.toRadicals(p.code),
                            fontSize = 15.sp,
                            color = colors.part(i),
                            maxLines = 1,
                            style = LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(p.code.uppercase(), fontSize = 10.sp, color = cs.onSurfaceVariant, maxLines = 1)
                        if (p.label.isNotEmpty()) {
                            Text(p.label, fontSize = 10.sp, color = cs.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }

            Caption(segment, info.text, pieces, solid, split, code, colors)
            Spacer(Modifier.height(4.dp))
            AssembledCode(info.text, pieces, colors, tl, { t.value }, cs.onSurfaceVariant)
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
                        else -> language.text("「$text」未有部件拆解，逐個字根睇", "「$text」尚無部件拆解，以下逐一顯示字根")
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
                        append("第 ${i + 1} 個字根")
                        if (p.label.isNotEmpty()) append("（${p.label}）")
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
                else -> {
                    append("「$text」＝ ")
                    pieces.forEachIndexed { i, p ->
                        if (i > 0) append(THIN)
                        colored(i, Cangjie.toRadicals(p.code))
                    }
                    append("（${code.uppercase()}）")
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
        ((cell - 4.dp) / p.own.length).coerceIn(7.dp, 14.dp).toSp()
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
    dim: Color
) {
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
            HanText(text, fontSize = 22.sp, maxLines = 1)
            Text("＝", fontSize = 15.sp, color = dim, maxLines = 1)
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
                    fontSize = 20.sp,
                    color = colors.part(i),
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.Bold)
                )
                Text(p.code.uppercase(), fontSize = 11.sp, color = dim, maxLines = 1)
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
