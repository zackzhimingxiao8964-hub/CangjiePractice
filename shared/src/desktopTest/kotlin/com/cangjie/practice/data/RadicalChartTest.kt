package com.cangjie.practice.data

import com.cangjie.practice.ui.TEACHING_EXAMPLES
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RadicalChartTest {
    @Test
    fun componentRootsAreShownOnlyForMatchingCodes() {
        for (gen in listOf(3, 5)) {
            val river = requireNotNull(CangjieDb.get().split('江'.code, gen))
            assertEquals(listOf("氵", "工"), river.parts.map { it.comp })
            assertEquals("em", river.code)
            assertTrue(river.parts.all { it.isAuxiliary && it.takeLabel == "輔助字形" })
        }
        assertEquals("推定字形碼", SplitPart("氵", "ym", 'L').takeLabel)
        assertEquals("取首尾", SplitPart("言", "yr", 'H').takeLabel)
    }

    @Test
    fun componentsAndNamesFindTheRightShapeWithoutMatchingImageMarkup() {
        val queries = mapOf(
            "氵" to "e2", "三點水" to "e2", "又" to "e3", "灬" to "f2", "士" to "g2",
            "亻" to "o7", "企人邊" to "o7", "扌" to "q1", "忄" to "p1", "宀" to "j2",
            "艹" to "t3", "辶" to "y7", "囗" to "w1", "口" to "r0", "衤" to "l6",
            "冂" to "b9", "冖" to "b11", "广" to "i2", "厂" to "m2"
        )
        for (gen in listOf(3, 5)) {
            fun find(q: String) = findRadicalGroups(q, auxiliaryShapes(gen), emptyMap())
            for ((query, glyph) in queries) {
                assertEquals(glyph, find(query).single().shape?.glyphs?.first(), query)
            }
            assertEquals(listOf('I', 'M'), find("冫").map { it.key })
            assertEquals(listOf('R', 'W'), find("回").map { it.key })
            assertTrue(find("a0").isEmpty())
            assertTrue(find(" ").isEmpty())
            assertEquals(find("水"), find(" Ｅ "))
            assertEquals(find("水"), find("e"))
            assertEquals(if (gen == 3) 4 else 5, find("水").size)
            assertEquals(if (gen == 3) 0 else 2, find("五代新增").size)
        }
    }

    @Test
    fun allKeysAndEveryDisplayedExampleAreSearchableInTheSelectedGeneration() {
        val infos = CangjieDb.get().infos(TEACHING_EXAMPLES.map { it.codePointAt(0) })
        for (gen in listOf(3, 5)) {
            val codes = TEACHING_EXAMPLES.associateWith { infos.getValue(it.codePointAt(0)).primary(gen) }
            val shapes = auxiliaryShapes(gen)
            fun find(q: String) = findRadicalGroups(q, shapes, codes)
            for ((letter, root) in Cangjie.radicalOf) {
                val key = letter.uppercaseChar()
                val entries = find(letter.toString())
                assertEquals(key, find(root.toString()).first().key)
                assertEquals(shapes[key]?.size ?: 1, entries.size)
                for (entry in entries) {
                    assertEquals(key, entry.key)
                    val group = entry.shape
                    val examples = group?.examples ?: SPECIAL_KEY_EXAMPLES.getValue(key)
                    assertEquals(examples.distinct(), examples)
                    for (example in examples) {
                        assertTrue(letter in codes.getValue(example), "$gen $letter $example")
                        assertTrue(entry in find(example), "$gen $letter $example")
                    }
                }
            }
            assertEquals(setOf('X', 'Z'), SPECIAL_KEY_EXAMPLES.keys)
            assertTrue(SPECIAL_KEY_EXAMPLES.keys.none { it in shapes })
            assertEquals("jm", codes["士"] ?: CangjieDb.get().info('士'.code)?.primary(gen))
            assertEquals("og", codes["仕"])
            assertEquals("wr", codes["回"])
            assertEquals("im", CangjieDb.get().info('冫'.code)?.primary(gen))
        }
    }
}
