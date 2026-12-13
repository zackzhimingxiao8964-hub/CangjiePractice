package com.cangjie.practice.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.cangjie.practice.data.CJ_GLYPH_PATHS
import com.cangjie.practice.data.GLYPH_VIEW

/**
 * 畫一個輔助字形（字形本體）。好多字形根本冇對應嘅 Unicode 字，
 * 所以唔靠字型，直接畫維基共享資源嗰啲向量路徑。[id] 例如 "a0"、"b12"。
 */
@Composable
fun AuxGlyph(
    id: String,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = LocalContentColor.current
) = GlyphCanvas(id, modifier.size(size), color)

/** 同 [AuxGlyph]，不過大細跟父容器（例如夾喺文字入面嗰陣）。 */
@Composable
fun AuxGlyphFill(
    id: String,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current
) = GlyphCanvas(id, modifier.fillMaxSize(), color)

/** 同一個字形喺總表、測驗度會出現好多次，路徑解析一次就夠。 */
private val pathCache = HashMap<String, Path>(256)

private fun glyphPath(id: String, d: String): Path =
    pathCache.getOrPut(id) { PathParser().parsePathString(d).toPath() }

@Composable
private fun GlyphCanvas(id: String, modifier: Modifier, color: Color) {
    val d = CJ_GLYPH_PATHS[id]
    if (d == null) {
        Spacer(modifier)
        return
    }
    val path = remember(id) { glyphPath(id, d) }
    Canvas(modifier) {
        val scale = this.size.minDimension / GLYPH_VIEW[2]
        withTransform({
            scale(scale, scale, pivot = Offset.Zero)
            translate(-GLYPH_VIEW[0], -GLYPH_VIEW[1])
        }) {
            drawPath(path, color)
        }
    }
}

// 個 } 一定要轉義：Android 用 ICU 嗰個 regex 引擎，見到冇對頭嘅 } 會當語法錯誤
// 直接掟 PatternSyntaxException（桌面 JDK 就唔會，所以喺 IDE 度試唔出）。
private val GLYPH_REF = Regex("""\{([a-z]+\d+)\}""")

/**
 * 畫一段輔助字形說明。維基原文係用圖片講緊邊個字形（例如「灬」減一點），
 * 純文字寫唔出，所以說明入面用 `{f2}` 咁嘅參照，喺呢度換返個字形出嚟。
 */
@Composable
fun AuxDesc(
    desc: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified
) {
    val glyphColor = color.takeOrElse { LocalContentColor.current }
    val parsed = remember(desc) {
        val ids = ArrayList<String>()
        val text = buildAnnotatedString {
            var last = 0
            GLYPH_REF.findAll(desc).forEach { m ->
                append(desc.substring(last, m.range.first))
                val id = m.groupValues[1]
                appendInlineContent(id, "〔字形〕")
                ids += id
                last = m.range.last + 1
            }
            append(desc.substring(last))
        }
        text to ids.distinct()
    }
    val inline = parsed.second.associateWith { id ->
        InlineTextContent(Placeholder(1.15.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)) {
            AuxGlyphFill(id, color = glyphColor)
        }
    }
    Text(parsed.first, modifier, style = style, color = color, inlineContent = inline)
}
