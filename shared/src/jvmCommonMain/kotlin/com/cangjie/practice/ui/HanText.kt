package com.cangjie.practice.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import com.cangjie.practice.data.endOfCodePoints
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import com.cangjie.practice.data.Region
import com.cangjie.practice.platform.bundledFont

/** The writing standard is independent of the language of the controls. */
internal val LocalHanRegion = compositionLocalOf { Region.HK }

val HantLocales: LocaleList
    @Composable get() = when (LocalHanRegion.current) {
        Region.HK -> UiLanguage.HONG_KONG.textLocales
        Region.TW -> UiLanguage.TAIWAN.textLocales
    }

internal enum class HanFace(val file: String) {
    HANT("NotoSansCJKhk-Regular.otf"),
    P1("plangothic_p1.ttf"),
    P2("plangothic_p2.ttf");

    val family: FontFamily by lazy { bundledFont(file) }

    companion object {
        // Checked against the fonts' cmaps and the complete v11 dictionary.
        fun forCodePoint(cp: Int): HanFace = when (cp) {
            in 0x4DB6..0x4DBF, in 0x9FF0..0x9FFF, in 0xFA70..0xFAD9,
            in 0x2FFC..0x2FFF, 0x31E4, 0x31E5, 0x31EF, in 0x20000..0x2FA1D -> P1
            in 0x30000..0x33479, in 0x1D372..0x1D376 -> P2
            else -> HANT
        }
    }
}

internal fun prepareHanFonts() {
    // The first desktop extraction and hash checks run on the loader's I/O dispatcher.
    HanFace.entries.forEach { it.family }
}

fun hanFontFamily(cp: Int): FontFamily = HanFace.forCodePoint(cp).family

/** Compose span offsets are UTF-16 indices. Keep a variation selector with its base. */
internal inline fun forEachFontRun(text: String, visit: (HanFace, Int, Int) -> Unit) {
    if (text.isEmpty()) return
    var start = 0
    var index = 0
    var current = HanFace.forCodePoint(text.codePointAt(0))
    while (index < text.length) {
        val cp = text.codePointAt(index)
        val face = if (cp in 0xFE00..0xFE0F || cp in 0xE0100..0xE01EF) current else HanFace.forCodePoint(cp)
        if (face != current) {
            visit(current, start, index)
            current = face
            start = index
        }
        index += Character.charCount(cp)
    }
    visit(current, start, text.length)
}

internal fun AnnotatedString.withHanFonts(locales: LocaleList): AnnotatedString {
    if (isEmpty()) return this
    val out = AnnotatedString.Builder(this)
    forEachFontRun(text) { face, start, end ->
        out.addStyle(SpanStyle(fontFamily = face.family, localeList = locales), start, end)
    }
    return out.toAnnotatedString()
}

@Composable
internal fun hanInputTransformation(): OutputTransformation {
    val locales = HantLocales
    return remember(locales) {
        OutputTransformation {
            forEachFontRun(asCharSequence().toString()) { face, start, end ->
                addStyle(SpanStyle(fontFamily = face.family, localeList = locales), start, end)
            }
        }
    }
}

internal fun limitCodePoints(max: Int) = InputTransformation {
    if (length > max) {
        val end = asCharSequence().endOfCodePoints(max)
        if (end < length) replace(end, length, "")
    }
}

@Composable
fun HanText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = LocalTextStyle.current.fontSize,
    lineHeight: TextUnit = TextUnit.Unspecified,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: androidx.compose.ui.text.style.TextOverflow = androidx.compose.ui.text.style.TextOverflow.Clip,
    style: TextStyle = LocalTextStyle.current
) {
    val locales = HantLocales
    val styled = remember(text, locales) { AnnotatedString(text).withHanFonts(locales) }
    Text(
        text = styled, modifier = modifier, fontSize = fontSize, lineHeight = lineHeight,
        color = color, textAlign = textAlign, maxLines = maxLines, overflow = overflow, style = style
    )
}
