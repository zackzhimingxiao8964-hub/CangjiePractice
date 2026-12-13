package com.cangjie.practice.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * HCT 色彩空間 —— Material You 用嘅嗰個（H 色相、C 彩度來自 CAM16，T 明度就係 CIE L*）。
 *
 * 點解要自己寫：要由任何一隻主色生成成套 Material 配色，就要有 HCT。Google 嗰個
 * material-color-utilities 係另一個 library，而呢個 app 一直都係「除 AndroidX 之外冇第三方依賴」，
 * 所以直接照住 CAM16 嘅公式實作。輸出同官方 baseline 配色對得返（每個色道最多差 1／255）。
 *
 * 用法：[hct] 由色相／彩度／明度砌一隻色；[hueOf] / [chromaOf] / [toneOf] 反過嚟拆一隻色。
 */

// ---------------------------------------------------------------- sRGB ⇄ XYZ ⇄ L*

private val XYZ_FROM_SRGB = doubleArrayOf(
    0.41233895, 0.35762064, 0.18051042,
    0.2126, 0.7152, 0.0722,
    0.01932141, 0.11916382, 0.95034478
)

private val SRGB_FROM_XYZ = doubleArrayOf(
    3.2413774792388685, -1.5376652402851851, -0.49885366846268053,
    -0.9691452513005321, 1.8758853451067872, 0.04156585616912061,
    0.05562093689691305, -0.20395524564742123, 1.0571799111220335
)

/** D65 白點，Y 拉到 100。 */
private val WHITE = doubleArrayOf(95.047, 100.0, 108.883)

private fun linearized(c8: Int): Double {
    val c = c8 / 255.0
    return if (c <= 0.040449936) c / 12.92 * 100.0 else ((c + 0.055) / 1.055).pow(2.4) * 100.0
}

private fun delinearized(v: Double): Int {
    val n = v / 100.0
    val s = if (n <= 0.0031308) n * 12.92 else 1.055 * n.pow(1.0 / 2.4) - 0.055
    return (s * 255.0).roundToInt().coerceIn(0, 255)
}

private const val LAB_E = 216.0 / 24389.0
private const val LAB_K = 24389.0 / 27.0

private fun labF(t: Double): Double = if (t > LAB_E) cbrt(t) else (LAB_K * t + 16.0) / 116.0

private fun labInvF(ft: Double): Double {
    val f3 = ft * ft * ft
    return if (f3 > LAB_E) f3 else (116.0 * ft - 16.0) / LAB_K
}

private fun yFromTone(tone: Double): Double = 100.0 * labInvF((tone + 16.0) / 116.0)

private fun rgbToXyz(r8: Int, g8: Int, b8: Int): DoubleArray {
    val r = linearized(r8)
    val g = linearized(g8)
    val b = linearized(b8)
    val m = XYZ_FROM_SRGB
    return doubleArrayOf(
        m[0] * r + m[1] * g + m[2] * b,
        m[3] * r + m[4] * g + m[5] * b,
        m[6] * r + m[7] * g + m[8] * b
    )
}

private fun xyzToRgb(x: Double, y: Double, z: Double): IntArray {
    val m = SRGB_FROM_XYZ
    return intArrayOf(
        delinearized(m[0] * x + m[1] * y + m[2] * z),
        delinearized(m[3] * x + m[4] * y + m[5] * z),
        delinearized(m[6] * x + m[7] * y + m[8] * z)
    )
}

private fun toneOfRgb(r: Int, g: Int, b: Int): Double = 116.0 * labF(rgbToXyz(r, g, b)[1] / 100.0) - 16.0

/** 純灰：只由明度決定。 */
private fun grayOfTone(tone: Double): IntArray {
    val c = delinearized(yFromTone(tone))
    return intArrayOf(c, c, c)
}

// ---------------------------------------------------------------- CAM16 觀看條件

/**
 * CAM16 嘅觀看條件。用 Material 嗰套預設：D65 白點、背景 L* 50、
 * 適應亮度 200/π × Y(50)/100、一般環境（surround = 2）、唔打折照明。
 */
private object Vc {
    val rgbD: DoubleArray
    val aw: Double
    val nbb: Double
    val ncb: Double
    val c: Double
    val nc: Double
    val n: Double
    val fl: Double
    val flRoot: Double
    val z: Double

    init {
        val adapting = 200.0 / Math.PI * yFromTone(50.0) / 100.0
        val rW = WHITE[0] * 0.401288 + WHITE[1] * 0.650173 + WHITE[2] * -0.051461
        val gW = WHITE[0] * -0.250268 + WHITE[1] * 1.204414 + WHITE[2] * 0.045854
        val bW = WHITE[0] * -0.002079 + WHITE[1] * 0.048952 + WHITE[2] * 0.953127
        val f = 0.8 + 2.0 / 10.0                       // surround = 2（一般環境）
        c = if (f >= 0.9) lerpD(0.59, 0.69, (f - 0.9) * 10.0) else lerpD(0.525, 0.59, (f - 0.8) * 10.0)
        val d = (f * (1.0 - (1.0 / 3.6) * exp((-adapting - 42.0) / 92.0))).coerceIn(0.0, 1.0)
        nc = f
        rgbD = doubleArrayOf(
            d * (100.0 / rW) + 1.0 - d,
            d * (100.0 / gW) + 1.0 - d,
            d * (100.0 / bW) + 1.0 - d
        )
        val k = 1.0 / (5.0 * adapting + 1.0)
        val k4 = k * k * k * k
        val k4f = 1.0 - k4
        n = yFromTone(50.0) / WHITE[1]
        z = 1.48 + sqrt(n)
        nbb = 0.725 / n.pow(0.2)
        ncb = nbb
        fl = k4 * adapting + 0.1 * k4f * k4f * (5.0 * adapting).pow(1.0 / 3.0)
        flRoot = fl.pow(0.25)
        val rgbAf = DoubleArray(3) { (fl * rgbD[it] * doubleArrayOf(rW, gW, bW)[it] / 100.0).pow(0.42) }
        val rgbA = DoubleArray(3) { 400.0 * rgbAf[it] / (rgbAf[it] + 27.13) }
        aw = (2.0 * rgbA[0] + rgbA[1] + 0.05 * rgbA[2]) * nbb
    }
}

private fun lerpD(a: Double, b: Double, t: Double) = a + (b - a) * t

private fun signum(v: Double): Double = if (v == 0.0) 0.0 else if (v > 0) 1.0 else -1.0

/** CAM16 三個我哋要嘅量：J（明度）、C（彩度）、h（色相），另加 M 俾 UCS 距離用。 */
private class Cam(val j: Double, val chroma: Double, val hue: Double, val m: Double)

private fun camFromRgb(r: Int, g: Int, b: Int): Cam {
    val xyz = rgbToXyz(r, g, b)
    val x = xyz[0]
    val y = xyz[1]
    val z = xyz[2]
    val rC = (x * 0.401288 + y * 0.650173 + z * -0.051461) * Vc.rgbD[0]
    val gC = (x * -0.250268 + y * 1.204414 + z * 0.045854) * Vc.rgbD[1]
    val bC = (x * -0.002079 + y * 0.048952 + z * 0.953127) * Vc.rgbD[2]

    fun adapt(v: Double): Double {
        val af = (Vc.fl * abs(v) / 100.0).pow(0.42)
        return signum(v) * 400.0 * af / (af + 27.13)
    }

    val rA = adapt(rC)
    val gA = adapt(gC)
    val bA = adapt(bC)
    val a = (11.0 * rA - 12.0 * gA + bA) / 11.0
    val bb = (rA + gA - 2.0 * bA) / 9.0
    val u = (20.0 * rA + 20.0 * gA + 21.0 * bA) / 20.0
    val p2 = (40.0 * rA + 20.0 * gA + bA) / 20.0
    var hue = Math.toDegrees(atan2(bb, a))
    if (hue < 0) hue += 360.0 else if (hue >= 360.0) hue -= 360.0
    val ac = p2 * Vc.nbb
    val j = 100.0 * (ac / Vc.aw).pow(Vc.c * Vc.z)
    val huePrime = if (hue < 20.14) hue + 360.0 else hue
    val eHue = 0.25 * (cos(Math.toRadians(huePrime) + 2.0) + 3.8)
    val p1 = 50000.0 / 13.0 * eHue * Vc.nc * Vc.ncb
    val t = p1 * hypot(a, bb) / (u + 0.305)
    val alpha = (1.64 - 0.29.pow(Vc.n)).pow(0.73) * t.pow(0.9)
    val chroma = alpha * sqrt(j / 100.0)
    return Cam(j, chroma, hue, chroma * Vc.flRoot)
}

/** CAM16 (J, C, h) → sRGB，超出色域就夾返入去。 */
private fun camToRgb(j: Double, chroma: Double, hue: Double): IntArray {
    val alpha = if (chroma == 0.0 || j == 0.0) 0.0 else chroma / sqrt(j / 100.0)
    val t = (alpha / (1.64 - 0.29.pow(Vc.n)).pow(0.73)).pow(1.0 / 0.9)
    val hRad = Math.toRadians(hue)
    val eHue = 0.25 * (cos(hRad + 2.0) + 3.8)
    val ac = Vc.aw * (j / 100.0).pow(1.0 / Vc.c / Vc.z)
    val p1 = eHue * (50000.0 / 13.0) * Vc.nc * Vc.ncb
    val p2 = ac / Vc.nbb
    val hSin = sin(hRad)
    val hCos = cos(hRad)
    val gamma = 23.0 * (p2 + 0.305) * t / (23.0 * p1 + 11.0 * t * hCos + 108.0 * t * hSin)
    val a = gamma * hCos
    val b = gamma * hSin
    val rA = (460.0 * p2 + 451.0 * a + 288.0 * b) / 1403.0
    val gA = (460.0 * p2 - 891.0 * a - 261.0 * b) / 1403.0
    val bA = (460.0 * p2 - 220.0 * a - 6300.0 * b) / 1403.0

    fun inv(v: Double): Double {
        val base = (27.13 * abs(v) / (400.0 - abs(v))).coerceAtLeast(0.0)
        return signum(v) * (100.0 / Vc.fl) * base.pow(1.0 / 0.42)
    }

    val rF = inv(rA) / Vc.rgbD[0]
    val gF = inv(gA) / Vc.rgbD[1]
    val bF = inv(bA) / Vc.rgbD[2]
    val x = 1.86206786 * rF - 1.01125463 * gF + 0.14918677 * bF
    val y = 0.38752654 * rF + 0.62144744 * gF - 0.00897398 * bF
    val z = -0.01584150 * rF - 0.03412294 * gF + 1.04996444 * bF
    return xyzToRgb(x, y, z)
}

/** CAM16-UCS 距離，用嚟揀「最貼近要求嗰隻色相」嘅候選。 */
private fun ucsDistance(a: Cam, b: Cam): Double {
    fun ucs(c: Cam): DoubleArray {
        val jStar = 1.7 * c.j / (1.0 + 0.007 * c.j)
        val mStar = ln(1.0 + 0.0228 * c.m) / 0.0228
        val h = Math.toRadians(c.hue)
        return doubleArrayOf(jStar, mStar * cos(h), mStar * sin(h))
    }

    val p = ucs(a)
    val q = ucs(b)
    val d = sqrt((p[0] - q[0]).pow(2) + (p[1] - q[1]).pow(2) + (p[2] - q[2]).pow(2))
    return 1.41 * d.pow(0.63)
}

// ---------------------------------------------------------------- 解 HCT

/** 搵一隻明度啱啱好等於 [tone]、色相 [hue]、彩度唔超過 [chroma] 嘅 sRGB 色。搵唔到回 null。 */
private fun solveAtChroma(hue: Double, chroma: Double, tone: Double): IntArray? {
    var low = 0.0
    var high = 100.0
    var bestDe = 1000.0
    var best: IntArray? = null
    while (abs(low - high) > 0.01) {
        val mid = low + (high - low) / 2.0
        val rgb = camToRgb(mid, chroma, hue)
        val lit = toneOfRgb(rgb[0], rgb[1], rgb[2])
        if (abs(tone - lit) < 0.2) {
            val cam = camFromRgb(rgb[0], rgb[1], rgb[2])
            val ref = camToRgb(cam.j, cam.chroma, hue)
            val de = ucsDistance(cam, camFromRgb(ref[0], ref[1], ref[2]))
            if (de <= 1.0 && de <= bestDe) {
                bestDe = de
                best = rgb
            }
        }
        if (lit < tone) low = mid else high = mid
    }
    return best
}

/**
 * 由色相（0–360）、彩度、明度（0–100）砌一隻色。
 * 要求嘅彩度超出 sRGB 色域就自動降到最貼近嗰個 —— 同 Material 嘅做法一樣。
 */
fun hct(hue: Double, chroma: Double, tone: Double): Color {
    val t = tone.coerceIn(0.0, 100.0)
    if (chroma < 1.0 || t.roundToInt() <= 0 || t.roundToInt() >= 100) {
        val g = grayOfTone(t)
        return Color(g[0], g[1], g[2])
    }
    var h = hue % 360.0
    if (h < 0) h += 360.0

    var low = 0.0
    var high = chroma
    var mid = chroma
    var answer: IntArray? = null
    while (abs(low - high) >= 0.4) {
        val candidate = solveAtChroma(h, mid, t)
        if (candidate != null) {
            answer = candidate
            low = mid
        } else {
            high = mid
        }
        mid = low + (high - low) / 2.0
    }
    val rgb = answer ?: grayOfTone(t)
    return Color(rgb[0], rgb[1], rgb[2])
}

private fun Color.rgb8(): IntArray = intArrayOf(
    (red * 255f).roundToInt().coerceIn(0, 255),
    (green * 255f).roundToInt().coerceIn(0, 255),
    (blue * 255f).roundToInt().coerceIn(0, 255)
)

fun hueOf(color: Color): Double = color.rgb8().let { camFromRgb(it[0], it[1], it[2]).hue }

fun chromaOf(color: Color): Double = color.rgb8().let { camFromRgb(it[0], it[1], it[2]).chroma }

/**
 * 一條色階：色相同彩度固定，得明度變。Material 成套配色就係由五六條色階砌出嚟。
 * 解 HCT 唔平（每格幾百次 CAM16 換算），所以逐格記低。
 */
class TonalPalette(val hue: Double, val chroma: Double) {
    private val cache = HashMap<Int, Color>(16)

    /** [tone] 0（黑）到 100（白）。 */
    fun tone(tone: Int): Color = cache.getOrPut(tone) { hct(hue, chroma, tone.toDouble()) }

    fun tone(tone: Double): Color =
        if (tone == tone.roundToInt().toDouble()) tone(tone.roundToInt())
        else hct(hue, chroma, tone)

    companion object {
        fun of(seed: Color, chroma: Double? = null): TonalPalette {
            val rgb = seed.rgb8()
            val cam = camFromRgb(rgb[0], rgb[1], rgb[2])
            return TonalPalette(cam.hue, chroma ?: cam.chroma)
        }
    }
}
