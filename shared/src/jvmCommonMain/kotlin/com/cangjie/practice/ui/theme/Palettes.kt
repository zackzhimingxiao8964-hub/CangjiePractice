package com.cangjie.practice.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.max

/**
 * 由一隻主色生成成套 Material 配色（Material You 嗰套做法）。
 *
 * 五條色階：主色、次色、第三色、中性色、中性變化色，另加一條固定嘅錯誤色。
 * 每個角色（primary、surfaceContainerHigh…）都係喺對應色階抽一格明度出嚟。
 * [contrast] 0 標準、0.5 加強、1 最高：由標準明度線性推向高對比明度。
 */

// ---------------------------------------------------------------- 色彩風格

enum class PaletteStyle(val label: String, val note: String) {
    PAPER("紙感", "暖紙色底、主色配對面色 —— App 原本嗰套"),
    TONAL_SPOT("柔和", "Material 預設。主色柔和，整體最平衡"),
    VIBRANT("鮮明", "主色開到最盡，最搶眼"),
    EXPRESSIVE("活潑", "配色跳出主色以外，變化最多"),
    NEUTRAL("淡雅", "近乎灰調，主色只係輕輕帶過"),
    FIDELITY("忠於原色", "盡量貼近你揀嗰隻色本身"),
    MONOCHROME("單色", "淨係黑白灰，唔要顏色")
}

class Palettes(
    val primary: TonalPalette,
    val secondary: TonalPalette,
    val tertiary: TonalPalette,
    val neutral: TonalPalette,
    val neutralVariant: TonalPalette,
    val error: TonalPalette = TonalPalette(25.0, 84.0)
)

fun palettesOf(seed: Color, style: PaletteStyle): Palettes {
    val h = hueOf(seed)
    val c = chromaOf(seed)
    fun tp(hue: Double, chroma: Double) = TonalPalette(hue % 360.0, chroma)
    return when (style) {
        // 紙感：中性色唔跟主色，係固定嗰隻暖紙色（HCT 色相 117、彩度 4，
        // 即係原本 #F7F4EC 嗰種米白）；第三色轉去主色對面，玉青就配返朱紅。
        PaletteStyle.PAPER -> Palettes(
            tp(h, 51.0), tp(h + 25, 25.0), tp(h + 205, 62.0),
            TonalPalette(117.0, 4.0), TonalPalette(130.0, 7.0)
        )
        PaletteStyle.TONAL_SPOT -> Palettes(
            tp(h, 36.0), tp(h, 16.0), tp(h + 60, 24.0), tp(h, 6.0), tp(h, 8.0)
        )
        PaletteStyle.VIBRANT -> Palettes(
            tp(h, 90.0), tp(h + 32, 42.0), tp(h + 150, 56.0), tp(h, 10.0), tp(h, 16.0)
        )
        PaletteStyle.EXPRESSIVE -> Palettes(
            tp(h + 240, 40.0), tp(h + 70, 24.0), tp(h + 140, 32.0), tp(h + 15, 8.0), tp(h + 15, 12.0)
        )
        PaletteStyle.NEUTRAL -> Palettes(
            tp(h, 12.0), tp(h, 8.0), tp(h, 16.0), tp(h, 2.0), tp(h, 2.0)
        )
        PaletteStyle.FIDELITY -> Palettes(
            tp(h, c), tp(h + 26, max(c - 32.0, c * 0.6)), tp(h + 138, c * 0.65 + 12.0),
            tp(h, c / 8.0), tp(h, c / 8.0 + 4.0)
        )
        PaletteStyle.MONOCHROME -> Palettes(
            tp(h, 0.0), tp(h, 0.0), tp(h, 0.0), tp(h, 0.0), tp(h, 0.0), TonalPalette(25.0, 0.0)
        )
    }
}

// ---------------------------------------------------------------- 組配色

/** 標準明度 [base] 同最高對比明度 [high] 之間取值。 */
private fun TonalPalette.at(base: Double, high: Double, contrast: Float): Color =
    tone(base + (high - base) * contrast.toDouble().coerceIn(0.0, 1.0))

/**
 * @param pureBlack 深色主題用真・#000000 做底（OLED 熄燈慳電）。淺色主題唔理。
 */
fun buildColorScheme(
    p: Palettes,
    dark: Boolean,
    contrast: Float,
    pureBlack: Boolean
): ColorScheme = if (dark) darkScheme(p, contrast, pureBlack) else lightScheme(p, contrast)

private fun lightScheme(p: Palettes, ct: Float): ColorScheme = lightColorScheme(
    primary = p.primary.at(40.0, 25.0, ct),
    onPrimary = p.primary.tone(100),
    primaryContainer = p.primary.at(90.0, 82.0, ct),
    onPrimaryContainer = p.primary.at(10.0, 0.0, ct),
    inversePrimary = p.primary.tone(80),
    secondary = p.secondary.at(40.0, 25.0, ct),
    onSecondary = p.secondary.tone(100),
    secondaryContainer = p.secondary.at(90.0, 82.0, ct),
    onSecondaryContainer = p.secondary.at(10.0, 0.0, ct),
    tertiary = p.tertiary.at(40.0, 25.0, ct),
    onTertiary = p.tertiary.tone(100),
    tertiaryContainer = p.tertiary.at(90.0, 82.0, ct),
    onTertiaryContainer = p.tertiary.at(10.0, 0.0, ct),
    background = p.neutral.at(98.0, 100.0, ct),
    onBackground = p.neutral.at(10.0, 0.0, ct),
    surface = p.neutral.at(98.0, 100.0, ct),
    onSurface = p.neutral.at(10.0, 0.0, ct),
    surfaceVariant = p.neutralVariant.tone(90),
    onSurfaceVariant = p.neutralVariant.at(30.0, 10.0, ct),
    surfaceDim = p.neutral.at(87.0, 82.0, ct),
    surfaceBright = p.neutral.at(98.0, 100.0, ct),
    surfaceContainerLowest = p.neutral.tone(100),
    surfaceContainerLow = p.neutral.at(96.0, 98.0, ct),
    surfaceContainer = p.neutral.at(94.0, 96.0, ct),
    surfaceContainerHigh = p.neutral.at(92.0, 94.0, ct),
    surfaceContainerHighest = p.neutral.at(90.0, 92.0, ct),
    surfaceTint = p.primary.at(40.0, 25.0, ct),
    inverseSurface = p.neutral.at(20.0, 10.0, ct),
    inverseOnSurface = p.neutral.at(95.0, 100.0, ct),
    outline = p.neutralVariant.at(50.0, 25.0, ct),
    outlineVariant = p.neutralVariant.at(80.0, 45.0, ct),
    scrim = Color.Black,
    error = p.error.at(40.0, 25.0, ct),
    onError = p.error.tone(100),
    errorContainer = p.error.at(90.0, 82.0, ct),
    onErrorContainer = p.error.at(10.0, 0.0, ct),
    primaryFixed = p.primary.tone(90),
    primaryFixedDim = p.primary.tone(80),
    onPrimaryFixed = p.primary.tone(10),
    onPrimaryFixedVariant = p.primary.tone(30),
    secondaryFixed = p.secondary.tone(90),
    secondaryFixedDim = p.secondary.tone(80),
    onSecondaryFixed = p.secondary.tone(10),
    onSecondaryFixedVariant = p.secondary.tone(30),
    tertiaryFixed = p.tertiary.tone(90),
    tertiaryFixedDim = p.tertiary.tone(80),
    onTertiaryFixed = p.tertiary.tone(10),
    onTertiaryFixedVariant = p.tertiary.tone(30)
)

private fun darkScheme(p: Palettes, ct: Float, pureBlack: Boolean): ColorScheme {
    // 純黑：底同最低層貼實 0，其餘一層層照樣拉開，唔係成塊烏卒卒睇唔到分層。
    val bg = if (pureBlack) 0.0 else 6.0
    val bgHi = if (pureBlack) 0.0 else 4.0
    return darkColorScheme(
        primary = p.primary.at(80.0, 92.0, ct),
        onPrimary = p.primary.at(20.0, 8.0, ct),
        primaryContainer = p.primary.at(30.0, 24.0, ct),
        onPrimaryContainer = p.primary.at(90.0, 100.0, ct),
        inversePrimary = p.primary.tone(40),
        secondary = p.secondary.at(80.0, 92.0, ct),
        onSecondary = p.secondary.at(20.0, 8.0, ct),
        secondaryContainer = p.secondary.at(30.0, 24.0, ct),
        onSecondaryContainer = p.secondary.at(90.0, 100.0, ct),
        tertiary = p.tertiary.at(80.0, 92.0, ct),
        onTertiary = p.tertiary.at(20.0, 8.0, ct),
        tertiaryContainer = p.tertiary.at(30.0, 24.0, ct),
        onTertiaryContainer = p.tertiary.at(90.0, 100.0, ct),
        background = p.neutral.at(bg, bgHi, ct),
        onBackground = p.neutral.at(90.0, 100.0, ct),
        surface = p.neutral.at(bg, bgHi, ct),
        onSurface = p.neutral.at(90.0, 100.0, ct),
        surfaceVariant = p.neutralVariant.tone(30),
        onSurfaceVariant = p.neutralVariant.at(80.0, 96.0, ct),
        surfaceDim = p.neutral.at(bg, bgHi, ct),
        surfaceBright = p.neutral.at(if (pureBlack) 20.0 else 24.0, 28.0, ct),
        surfaceContainerLowest = p.neutral.at(if (pureBlack) 0.0 else 4.0, 0.0, ct),
        surfaceContainerLow = p.neutral.at(if (pureBlack) 6.0 else 10.0, 8.0, ct),
        surfaceContainer = p.neutral.at(if (pureBlack) 9.0 else 12.0, 11.0, ct),
        surfaceContainerHigh = p.neutral.at(if (pureBlack) 13.0 else 17.0, 16.0, ct),
        surfaceContainerHighest = p.neutral.at(if (pureBlack) 18.0 else 22.0, 21.0, ct),
        surfaceTint = p.primary.at(80.0, 92.0, ct),
        inverseSurface = p.neutral.at(90.0, 96.0, ct),
        inverseOnSurface = p.neutral.at(20.0, 10.0, ct),
        outline = p.neutralVariant.at(60.0, 82.0, ct),
        outlineVariant = p.neutralVariant.at(30.0, 60.0, ct),
        scrim = Color.Black,
        error = p.error.at(80.0, 92.0, ct),
        onError = p.error.at(20.0, 8.0, ct),
        errorContainer = p.error.at(30.0, 24.0, ct),
        onErrorContainer = p.error.at(90.0, 100.0, ct),
        primaryFixed = p.primary.tone(90),
        primaryFixedDim = p.primary.tone(80),
        onPrimaryFixed = p.primary.tone(10),
        onPrimaryFixedVariant = p.primary.tone(30),
        secondaryFixed = p.secondary.tone(90),
        secondaryFixedDim = p.secondary.tone(80),
        onSecondaryFixed = p.secondary.tone(10),
        onSecondaryFixedVariant = p.secondary.tone(30),
        tertiaryFixed = p.tertiary.tone(90),
        tertiaryFixedDim = p.tertiary.tone(80),
        onTertiaryFixed = p.tertiary.tone(10),
        onTertiaryFixedVariant = p.tertiary.tone(30)
    )
}

/**
 * 拆碼（字卡、拆字動畫）逐個部件嘅顏色。唔用 tertiary／error（嗰兩隻喺呢個 app 有語意：新紀錄、警示），
 * 而係由主色色相平均攤開五隻，跟主題轉，望色就分得出邊個碼邊個部件出。
 */
fun partPalette(seed: Color, style: PaletteStyle, dark: Boolean, contrast: Float = 0f): List<Color> {
    // 用家（或者 Android 系統）撳「加強／最高對比」，呢啲色一樣要跟住行。
    // 唔跟嘅話最高對比之下 onSurface 去到純白，部件色仲釘喺原本嗰格，
    // 變成「染咗色嗰段」反而暗過周圍嘅普通字 —— 同染色本身嘅用意啱啱相反。
    val ct = contrast.coerceIn(0f, 1f).toDouble()
    fun lift(base: Int, high: Int) = base + (high - base) * ct
    if (style == PaletteStyle.MONOCHROME) {
        /*
         * 單色主題冇色相可用，分辨力全靠明暗差。所以唔順住一級級深到淺
         * （原本係 20、34、48…，相鄰只差 14 度，兩段碼排埋一齊根本分唔出），
         * 而係深淺相間噉跳。
         *
         * 但「分得開」同「睇得清」係兩件事：上一版淺色用到 tone 64，對住 surface
         * （tone 98）淨係 2.64:1 —— 連大字嗰 3:1 都過唔到，細字（碼字母行同其他碼行
         * 都係 12sp）要 4.5:1 就更加唔使講。單色風格本身就係畀唔靠色相嘅人用嘅，
         * 佢自己唔夠對比就最講唔通。
         *
         * 而家淺色最低 4.93:1、深色最低 4.76:1（對住各自嘅 surface），全部過 WCAG AA；
         * 相鄰兩隻亮度仍然爭 1.77:1 以上，排埋一齊分得返。改呢兩行之前要行返個數。
         */
        // 對比度愈高就推得愈埋兩極（深色推向白、淺色推向黑）
        val tones = if (dark) intArrayOf(94, 64, 84, 54, 76) else intArrayOf(12, 38, 22, 46, 30)
        val peak = if (dark) 100 else 0
        return tones.map { hct(0.0, 0.0, lift(it, (it + peak) / 2)) }
    }
    /*
     * 色相由主色**推開 30°** 先攤五隻，唔再由主色本身起跳。
     * 由主色起跳嗰陣，第一隻部件色同 colorScheme.primary 係同一個色相同一個明度，
     * 出嚟嘅顏色肉眼分唔開；擺到落深色主題仲要被色域夾埋，實測十隻預設主色 ×
     * 三種色彩風格 × 深淺，有 32 對部件色同語意色（primary／tertiary／error／onSurface）
     * 嘅 CIELAB ΔE 細過 5，當中「朱紅＋深色」嘅第一隻部件色同 error 完全一樣 ——
     * 即係「字首出嗰段碼」用咗警示色。推開 30° 之後呢類撞色歸零（最近 ΔE 5.22）。
     *
     * 明度亦都唔再五隻拉平，而係交錯咗少少（-8…+4）：拉平嘅話灰階、全色盲、
     * 或者開咗灰階螢幕嗰陣，五隻色嘅亮度比係 1.00:1，即係染色線索完全消失。
     * 交錯之後相鄰爭到 1.12:1，同時對住 surface 最低仍然有 4.90:1（過 WCAG AA）。
     * 改呢度之前要行返 PaletteDumpTest 嗰類掃描，唔好淨係覺得靚。
     */
    val h = hueOf(seed) + 30.0
    val base = if (dark) lift(80, 92) else lift(38, 25)
    val weave = intArrayOf(0, -8, -4, -8, 4)
    return List(5) {
        val tone = if (dark) base + weave[it] else base - weave[it]
        hct((h + 72.0 * it) % 360.0, 48.0, tone)
    }
}
