package com.cangjie.practice.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import com.cangjie.practice.ui.HanFace
import com.cangjie.practice.ui.LocalUiLanguage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.cangjie.practice.data.Prefs
import com.cangjie.practice.platform.ApplySystemBarAppearance
import com.cangjie.practice.platform.dynamicColorAvailable
import com.cangjie.practice.platform.systemContrastLevel
import com.cangjie.practice.platform.systemExpandedDark
import com.cangjie.practice.platform.wallpaperSeedColor

/** App 原本嗰隻主色：玉青。 */
val JADE = Color(0xFF0B6B62)

/** 自訂主色嘅預設色板。第一隻就係 App 原本嗰隻。 */
val SEED_PRESETS: List<Pair<Color, String>> = listOf(
    JADE to "玉青",
    Color(0xFF1B6AC9) to "靛藍",
    Color(0xFF6750A4) to "紫檀",
    Color(0xFFC0392B) to "朱紅",
    Color(0xFFB5651D) to "赭黃",
    Color(0xFF2E7D32) to "松綠",
    Color(0xFF00838F) to "湖水",
    Color(0xFFAD1457) to "胭脂",
    Color(0xFF455A64) to "石青",
    Color(0xFF5D4037) to "檀木"
)

/** 顏色來源，同 [Prefs.colorSource] 對應。 */
object ColorSource {
    /** 自訂主色：由 [Prefs.seedColor] 生成成套配色。 */
    const val SEED = 0

    /** Material You：跟系統桌布嗰隻色（Android 12 或以上先有；桌面版冇）。 */
    const val DYNAMIC = 1

    val available: Boolean get() = dynamicColorAvailable
}

/** 主題明暗，同 [Prefs.themeMode] 對應。 */
object ThemeMode {
    const val SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2

    val OPTIONS = listOf(
        SYSTEM to "跟隨系統",
        LIGHT to "淺色",
        DARK to "深色"
    )
}

internal data class Appearance(val dark: Boolean, val black: Boolean, val expanded: Boolean)

internal val LocalAppearance = staticCompositionLocalOf { Appearance(false, false, false) }

/** System changes never overwrite a preset or a saved manual choice. */
internal fun resolveAppearance(
    mode: Int, systemDark: Boolean, expanded: Boolean, preferBlack: Boolean
): Appearance {
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        else -> systemDark
    }
    val followExpanded = mode == ThemeMode.SYSTEM && systemDark && expanded
    return Appearance(dark, dark && (preferBlack || followExpanded), followExpanded)
}

/** 對比度三檔，同 [Prefs.contrastLevel] 對應。 */
object ContrastLevel {
    val OPTIONS = listOf(0 to "標準", 1 to "加強", 2 to "最高")

    fun toFloat(level: Int): Float = (level.coerceIn(0, 2)) / 2f
}

/**
 * 拆碼逐個部件嘅顏色。放喺 CompositionLocal，跟主題一齊變。
 * 見 [partPalette]。
 */
val LocalPartColors = staticCompositionLocalOf { partPalette(JADE, PaletteStyle.PAPER, false) }

/**
 * App 主題：Material 3 Expressive（expressive 嘅動效同形狀）＋ Material You 色彩。
 *
 * 配色由設定砌返出嚟，唔再寫死：
 *  - [Prefs.colorSource]：自訂主色，或者跟系統桌布（Material You）
 *  - [Prefs.paletteStyle]：色彩風格，見 [PaletteStyle]
 *  - [Prefs.contrastLevel]：對比度。揀「跟隨系統」嗰陣，系統開咗「加強對比度」
 *    （Android 14 或以上）就當最低都有嗰個對比度
 *  - [Prefs.pureBlack]：深色主題用真・#000000 做底
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CangjieTheme(prefs: Prefs, fontsReady: Boolean = true, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val appearance = resolveAppearance(
        prefs.themeMode, systemDark,
        expanded = prefs.themeMode == ThemeMode.SYSTEM && systemDark && systemExpandedDark(),
        preferBlack = prefs.pureBlack
    )
    val dark = appearance.dark
    val style = paletteStyleOf(prefs.paletteStyle)

    // 跟隨系統嗰陣，系統本身要求嘅對比度做下限，唔會低過佢
    val contrast = ContrastLevel.toFloat(prefs.contrastLevel)
        .coerceAtLeast(if (prefs.themeMode == ThemeMode.SYSTEM) systemContrastLevel() else 0f)

    val dynamic = prefs.colorSource == ColorSource.DYNAMIC && ColorSource.available
    val seed = if (dynamic) (wallpaperSeedColor(dark) ?: JADE) else Color(prefs.seedColor)

    val palettes = remember(seed, style) { palettesOf(seed, style) }
    val scheme = remember(palettes, dark, contrast, appearance.black) {
        buildColorScheme(palettes, dark, contrast, appearance.black)
    }
    val partColors = remember(seed, style, dark, contrast) { partPalette(seed, style, dark, contrast) }

    // Edge-to-edge：狀態列同導覽列嘅圖示要跟主題轉深淺，唔可以只靠系統設定。
    // （桌面版冇系統列，嗰邊係 no-op。）
    ApplySystemBarAppearance(scheme.surface.luminance() > 0.5f)

    androidx.compose.runtime.CompositionLocalProvider(
        LocalPartColors provides partColors,
        LocalAppearance provides appearance
    ) {
        val language = LocalUiLanguage.current
        val type = remember(language, fontsReady) {
            if (fontsReady) traditionalTypography(language.textLocales) else null
        }
        MaterialExpressiveTheme(
            typography = type,
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            content = content
        )
    }
}

fun paletteStyleOf(ordinal: Int): PaletteStyle =
    PaletteStyle.entries.getOrElse(ordinal) { PaletteStyle.PAPER }

/** Supply a Traditional Chinese UI even on a desktop without installed CJK fonts. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun traditionalTypography(locales: LocaleList): Typography = with(Typography()) {
    fun TextStyle.hant() = copy(fontFamily = HanFace.HANT.family, localeList = locales)
    copy(
        displayLarge = displayLarge.hant(),
        displayMedium = displayMedium.hant(),
        displaySmall = displaySmall.hant(),
        headlineLarge = headlineLarge.hant(),
        headlineMedium = headlineMedium.hant(),
        headlineSmall = headlineSmall.hant(),
        titleLarge = titleLarge.hant(),
        titleMedium = titleMedium.hant(),
        titleSmall = titleSmall.hant(),
        bodyLarge = bodyLarge.hant(),
        bodyMedium = bodyMedium.hant(),
        bodySmall = bodySmall.hant(),
        labelLarge = labelLarge.hant(),
        labelMedium = labelMedium.hant(),
        labelSmall = labelSmall.hant(),
        displayLargeEmphasized = displayLargeEmphasized.hant(),
        displayMediumEmphasized = displayMediumEmphasized.hant(),
        displaySmallEmphasized = displaySmallEmphasized.hant(),
        headlineLargeEmphasized = headlineLargeEmphasized.hant(),
        headlineMediumEmphasized = headlineMediumEmphasized.hant(),
        headlineSmallEmphasized = headlineSmallEmphasized.hant(),
        titleLargeEmphasized = titleLargeEmphasized.hant(),
        titleMediumEmphasized = titleMediumEmphasized.hant(),
        titleSmallEmphasized = titleSmallEmphasized.hant(),
        bodyLargeEmphasized = bodyLargeEmphasized.hant(),
        bodyMediumEmphasized = bodyMediumEmphasized.hant(),
        bodySmallEmphasized = bodySmallEmphasized.hant(),
        labelLargeEmphasized = labelLargeEmphasized.hant(),
        labelMediumEmphasized = labelMediumEmphasized.hant(),
        labelSmallEmphasized = labelSmallEmphasized.hant()
    )
}
