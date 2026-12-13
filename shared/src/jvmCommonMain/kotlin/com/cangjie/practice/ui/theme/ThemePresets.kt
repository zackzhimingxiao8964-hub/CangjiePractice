package com.cangjie.practice.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.cangjie.practice.data.Prefs

/** Presets are combinations of existing settings, so a custom edit never leaves a stale selection. */
enum class ThemePreset(
    val label: String,
    val seed: Int,
    val style: PaletteStyle,
    val dark: Boolean = false,
    val black: Boolean = false
) {
    SEA("晴海", 0xFF056BB1.toInt(), PaletteStyle.VIBRANT),
    PAPER("杏紙", 0xFF995326.toInt(), PaletteStyle.PAPER),
    BLOSSOM("春櫻", 0xFFB32A64.toInt(), PaletteStyle.TONAL_SPOT),
    INDIGO("夜靛", 0xFF7254BA.toInt(), PaletteStyle.FIDELITY, dark = true),
    PINE("松煙", 0xFF32866A.toInt(), PaletteStyle.TONAL_SPOT, dark = true),
    INK("墨夜", 0xFF454545.toInt(), PaletteStyle.MONOCHROME, dark = true, black = true);

    private val mode get() = if (dark) ThemeMode.DARK else ThemeMode.LIGHT

    fun applyTo(prefs: Prefs) {
        prefs.seedColor = seed
        prefs.paletteStyle = style.ordinal
        prefs.themeMode = mode
        prefs.pureBlack = black
        prefs.colorSource = ColorSource.SEED
    }

    fun isSelected(prefs: Prefs) = prefs.colorSource == ColorSource.SEED &&
        prefs.seedColor == seed && prefs.paletteStyle == style.ordinal &&
        prefs.themeMode == mode && prefs.pureBlack == black

    fun preview(contrast: Float): ColorScheme =
        buildColorScheme(palettesOf(Color(seed), style), dark, contrast, black)
}
