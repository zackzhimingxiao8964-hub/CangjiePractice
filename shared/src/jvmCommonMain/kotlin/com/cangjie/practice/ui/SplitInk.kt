package com.cangjie.practice.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as BitmapCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import com.cangjie.practice.data.CharSplit
import kotlin.math.abs

// Work in the bundled font's design coordinates. Masks only tint ink already present
// in the regional glyph. A vertical crossing can thus belong to several successive roots.
private const val EM = 1000f
private const val BASE = 880f
private fun rect(l: Int, b: Int, r: Int, t: Int) =
    Path().apply { addRect(Rect(l.toFloat(), BASE - t, r.toFloat(), BASE - b)) }

private fun band(b: Int, t: Int) = rect(0, b, 1000, t)
private fun above(y: Int) = band(y, 880)
private fun below(y: Int) = band(-120, y)
private fun left(x: Int) = rect(0, -120, x, 880)
private fun right(x: Int) = rect(x, -120, 1000, 880)
private fun polygon(vararg xy: Int) = Path().apply {
    moveTo(xy[0].toFloat(), BASE - xy[1])
    for (i in 2 until xy.size step 2) lineTo(xy[i].toFloat(), BASE - xy[i + 1])
    close()
}

private fun except(vararg holes: Path) = above(-120).apply {
    fillType = PathFillType.EvenOdd
    holes.forEach { addPath(it) }
}

private fun pair(first: Path) = listOf(first, except(first))
private fun inside(inner: Path) = listOf(except(inner), inner)
private fun stack(a: Int, b: Int) = listOf(above(a), band(b, a), below(b))
private fun slant() = polygon(0, 880, 360, 880, 160, 385, 0, 385)

/** Only use a hand-marked guide if its key sequence matches this generation. */
internal fun rootMasks(text: String, code: String): List<Path>? = when {
    code.length == 1 -> listOf(above(-120))
    else -> when (text + code) {
        "車jwj" -> stack(606, 216)
        "重hjwg" -> {
            val top = polygon(0,880, 1000,880, 1000,760, 500,738, 0,705)
            listOf(top, except(top, below(540)), band(229,540), below(229))
        }
        "申lwl" -> {
            val tail = rect(400,-120,600,195)
            listOf(above(708), except(above(708), tail), tail)
        }
        "由lw" -> pair(above(646))
        "甲wl" -> inside(rect(400,-120,600,233))
        "東dw" -> inside(band(222, 590))
        "果wd" -> pair(above(394))
        "本dm" -> inside(rect(200, 100, 800, 190))
        "未jd" -> pair(above(510))
        "工mlm" -> stack(650, 72)
        "川lll" -> listOf(left(340), rect(340, -120, 665, 880), right(665))
        "倉oiar" -> {
            val dash = rect(350,555,652,633)
            val mouth = rect(270,-120,850,215)
            listOf(above(555).apply { fillType = PathFillType.EvenOdd; addPath(dash) },
                dash, except(above(555), mouth), mouth)
        }
        "入oh" -> inside(polygon(0,-120, 0,615, 441,615, 506,482, 460,220, 120,-120))
        "用bq" -> inside(polygon(227,698, 813,698, 813,227, 575,227, 575,-120, 450,-120, 450,227, 216,227))
        "巴au" -> inside(rect(0,-120,1000,300).apply { addPath(rect(0,300,250,357)) })
        "單rrwj" -> listOf(rect(0,580,500,880), rect(500,580,1000,880), band(204,580), below(204))
        "不mf" -> pair(above(693))
        "七ju" -> pair(above(360))
        "八ho" -> pair(left(500))
        "九kn" -> pair(left(515))
        "小nc" -> pair(polygon(400,880, 610,880, 610,-120, 225,-120, 225,90, 400,90))
        "子nd" -> pair(above(520))
        "白ha" -> pair(above(680))
        "目bu" -> pair(above(233))
        "自hbu" -> stack(703, 194)
        "且bm" -> pair(above(37))
        "言ymmr" -> listOf(above(585), band(435,585), band(280,435), below(280))
        "事jlln" -> {
            val tail = rect(0,-120,600,72)
            listOf(above(639), band(425,639), except(above(425), tail), tail)
        }
        "耳sj" -> inside(below(130).apply { addPath(rect(697,130,775,707)) })
        "力ks" -> pair(left(520))
        "永ine" -> listOf(above(637), band(562,637), below(562))
        "年oq" -> pair(polygon(0,880, 1000,880, 1000,647, 268,647, 140,410, 0,410))
        "毛hqu" -> {
            val top = polygon(0,880, 1000,880, 1000,670, 480,678, 0,600)
            val bottom = polygon(0,-120, 1000,-120, 1000,211, 400,211, 0,140)
            listOf(top, except(top, bottom), bottom)
        }
        "朱hjd" -> {
            val slant = polygon(0,880, 367,880, 180,450, 0,450)
            val bottom = below(440)
            listOf(slant, except(slant, bottom), bottom)
        }
        "牛hq" -> pair(slant())
        "生hqm" -> listOf(slant(), except(slant(), below(25)), below(25))
        "立yt" -> pair(above(550))
        "羊tq" -> pair(above(595))
        "夫qo" -> pair(above(329))
        "米fd" -> pair(rect(0, 480, 395, 880).apply { addPath(rect(590, 480, 1000, 880)) })
        "平mfj" -> {
            val dots = rect(0, 375, 400, 680).apply { addPath(rect(600, 375, 1000, 680)) }
            listOf(above(698), dots, except(above(698), dots))
        }
        "我hqi" -> {
            val top = polygon(0,880, 540,880, 540,745, 0,650)
            val hook = polygon(550,880, 1000,880, 1000,-120, 365,-120, 365,70, 550,215)
            listOf(top, except(top, hook), hook)
        }
        "馬sqsf" -> {
            val first = polygon(0,880, 1000,880, 1000,725, 240,725, 240,306, 0,306)
            val middle = rect(240,306,1000,725)
            val dots = polygon(0,220, 795,220, 795,10, 630,10, 630,-120, 0,-120)
            listOf(first, middle, except(first, middle, dots), dots)
        }
        // 鳥 has five shapes. Leave the horizontal hook (尸) neutral when skipping it.
        "鳥hayf" -> listOf(above(760), band(447,760), band(254,447),
            polygon(0,185, 780,185, 780,10, 600,10, 600,-120, 0,-120))
        "飛nohto" -> {
            val top = polygon(0,880, 1000,880, 1000,375, 755,375, 565,705, 0,705)
            val wing = polygon(719,705, 920,820, 962,596, 898,531, 731,616)
            val slant = rect(0,520,420,700)
            val lowerWing = polygon(730,273, 927,390, 965,160, 902,99, 741,193)
            val hook = Path().apply {
                fillType = PathFillType.EvenOdd
                addPath(top)
                addPath(wing)
            }
            listOf(hook, wing, slant, except(top, slant, lowerWing), lowerWing)
        }
        else -> null
    }
}

/**
 * Hand-mark crossings, nested layouts and enclosures where there is no straight
 * dividing line. Check the actual component sequence before using a template.
 */
private fun componentMasks(text: String, split: CharSplit): List<Path>? {
    val parts = split.parts.joinToString("") { it.comp }
    if (split.parts.size == 2) {
        if (split.op == '⿴' && parts.startsWith("囗")) return inside(rect(175, 50, 825, 719))
        if (split.op == '⿵' && parts.startsWith("門")) return inside(
            polygon(185,426, 815,426, 815,0, 684,0, 684,-46, 185,-46)
        )
    }
    return when (text + parts) {
        "字宀子" -> inside(rect(180,315,820,600).apply { addPath(below(315)) })
        "古十口" -> pair(above(370))
        "早日十" -> pair(above(378))
        "丁一亅" -> pair(above(671))
        "王一土" -> pair(above(699))
        "正一止" -> pair(above(693))
        "天一大" -> pair(above(687))
        "三一二" -> pair(above(540))
        "上⺊一" -> pair(above(43))
        "下一卜" -> pair(above(691))
        "丙一内" -> pair(above(699))
        "練糹柬" -> pair(polygon(0,880, 395,880, 395,510, 418,248, 398,45, 350,-120, 0,-120))
        "習羽白" -> inside(polygon(0,-120, 1000,-120, 1000,360, 562,360, 560,430, 458,430, 410,360, 0,360))
        "港氵巷" -> pair(polygon(0,880, 305,880, 305,650, 260,575, 260,330, 274,265, 274,222, 155,-120, 0,-120))
        "出屮凵" -> pair(above(404))
        "去土厶" -> pair(above(344))
        "可丁口" -> inside(rect(100,40,650,600))
        "左𠂇工" -> inside(polygon(336,395, 1000,395, 1000,-120, 215,-120, 215,46, 336,323))
        "右𠂇口" -> inside(polygon(323,386, 1000,386, 1000,-120, 268,-120, 268,303))
        "同𠔼口" -> inside(rect(185, 12, 800, 490))
        "香禾日" -> inside(rect(183,-120,825,320))
        "近辶斤" -> inside(polygon(353,880, 1000,880, 1000,40, 407,40, 300,90, 357,420))
        "見目丿乚" -> listOf(above(234), rect(0,-120,480,234), rect(480,-120,1000,234))
        "聽耳壬𢛳" -> {
            val ear = polygon(0,880,443,880,443,680,395,680,395,-120,310,-120,310,310,0,310)
            val lower = rect(0,-120,310,310)
            listOf(ear, lower, except(ear, lower))
        }
        "必心丿" -> inside(polygon(0,60, 295,220, 543,426, 755,820, 902,755, 700,430, 470,225, 75,-50))
        else -> null
    }
}

/**
 * Find a continuous blank seam close to the expected divider. For example the
 * foot of 月 in 明 extends left of 日. A 50% crop would cut through both.
 * Only use simple IDS layouts with one child per band. Never force a cut through ink.
 */
internal fun blankSeam(pixels: IntArray, side: Int, vertical: Boolean, target: Float): IntArray? {
    val mid = (side * target).toInt()
    val radius = side / 8
    val lo = mid - radius
    val hi = mid + radius
    val back = IntArray(side * side)
    val blocked = Int.MAX_VALUE / 2
    var cost = IntArray(side)
    var next = IntArray(side)
    for (i in 0 until side) {
        var best = blocked
        for (j in lo..hi) {
            val p = if (vertical) i * side + j else j * side + i
            if (pixels[p] ushr 24 > 12) {
                next[j] = blocked
                continue
            }
            var k = j
            if (j > lo && cost[j - 1] + 2 < cost[k]) k = j - 1
            if (j < hi && cost[j + 1] + 2 < cost[k]) k = j + 1
            next[j] = minOf(blocked, cost[k] + abs(mid - j) + abs(k - j) * 2)
            back[i * side + j] = k
            best = minOf(best, next[j])
        }
        if (best == blocked) return null
        val swap = cost
        cost = next
        next = swap
    }
    var end = (lo..hi).minBy { cost[it] }
    val seam = IntArray(side)
    for (i in side - 1 downTo 0) {
        seam[i] = end
        end = back[i * side + end]
    }
    return seam
}

private fun ImageBitmap.separate(split: CharSplit): List<Path>? {
    val triple = split.op in "⿲⿳"
    if (split.op !in "⿰⿱⿲⿳" || split.parts.size != (if (triple) 3 else 2)) return null
    val vertical = split.op in "⿰⿲"
    val pixels = IntArray(width * height)
    readPixels(pixels)
    fun before(target: Float): Path? {
        val seam = blankSeam(pixels, width, vertical, target) ?: return null
        val unit = EM / width
        return Path().apply {
            moveTo(0f, 0f)
            seam.forEachIndexed { i, j ->
                val a = unit * (j + .5f)
                val b = unit * (i + .5f)
                if (vertical) lineTo(a, b) else lineTo(b, a)
            }
            if (vertical) lineTo(0f, EM) else lineTo(EM, 0f)
            close()
        }
    }
    if (triple) {
        val first = before(1f / 3) ?: return null
        val both = before(2f / 3) ?: return null
        val middle = Path().apply {
            fillType = PathFillType.EvenOdd
            addPath(both)
            addPath(first)
        }
        return listOf(first, middle, except(both))
    }
    val first = split.parts.first().comp
    val second = split.parts.last().comp
    val target = when {
        vertical && first in listOf("亻", "氵", "忄", "扌", "礻", "衤", "阝", "犭", "纟", "冫", "彳") -> .32f
        vertical && second in listOf("刂", "阝", "彡") -> .71f
        vertical && first in listOf("言", "口", "木", "日", "糹", "女", "土", "金") -> .40f
        !vertical && first in listOf("艹", "竹", "宀", "亠", "一", "冖") -> .30f
        !vertical && second in listOf("心", "灬", "一", "皿") -> .69f
        else -> .50f
    }
    return before(target)?.let(::pair)
}

/** Measure and rasterise once per expanded character. All frames share the same
 * regional typeface, ink and masks. No component text is drawn across the original. */
@Composable
internal fun SplitInk(
    text: String,
    code: String,
    split: CharSplit?,
    colors: List<Color>,
    base: Color,
    modifier: Modifier,
    dim: () -> Float,
    reveal: (Int) -> Float
) {
    val density = LocalDensity.current
    val locales = HantLocales
    val measurer = rememberTextMeasurer()
    val (glyph, masks) = remember(text, code, split, locales, density, measurer) {
        val side = (104f * density.density).toInt().coerceIn(160, 480)
        val font = hanFontFamily(text.codePointAt(0))
        val style = TextStyle(fontFamily = font, localeList = locales, color = Color.White,
            fontSize = with(density) { side.toFloat().toSp() })
        val result = measurer.measure(text, style, softWrap = false, maxLines = 1)
        val bitmap = ImageBitmap(side, side)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, BitmapCanvas(bitmap), Size(side.toFloat(), side.toFloat())) {
            drawText(result, topLeft = Offset((side - result.size.width) / 2f, side * BASE / EM - result.firstBaseline))
        }
        val guides = if (split == null) rootMasks(text, code)
            else componentMasks(text, split) ?: bitmap.separate(split)
        bitmap to guides.orEmpty()
    }
    val tints = remember(colors) { colors.map { ColorFilter.tint(it) } }
    val neutral = remember(base) { ColorFilter.tint(base) }
    Canvas(modifier.semantics { contentDescription = text }) {
        scale(size.minDimension / EM, Offset.Zero) {
            fun paint(tint: ColorFilter, alpha: Float) {
                scale(EM / glyph.width, Offset.Zero) {
                    drawImage(glyph, alpha = alpha, colorFilter = tint)
                }
            }
            paint(neutral, if (masks.isEmpty()) 1f else dim())
            masks.forEachIndexed { i, path ->
                val a = reveal(i)
                if (a > 0f) clipPath(path) { paint(tints[i % tints.size], a) }
            }
        }
    }
}
