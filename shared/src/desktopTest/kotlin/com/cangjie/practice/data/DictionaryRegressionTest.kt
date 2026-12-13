package com.cangjie.practice.data

import com.cangjie.practice.AppInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull
import kotlin.test.assertNotNull

class DictionaryRegressionTest {
    private val db by lazy { CangjieDb.get() }

    @Test
    fun completeAssignedHanCoverageInBothGenerations() {
        val assigned = (0..0x3347F).filter(UnicodeBlocks::isHan)
        assertEquals(102999, assigned.size)
        assertEquals(AppInfo.DICTIONARY_VERSION, db.allMeta()["version"])
        for (gen in listOf(3, 5)) {
            assertEquals(assigned.toSet(), db.pool(Scope.ALL, gen).toSet())
            assertEquals(4298, db.countIn(Scope.B_EXT_J, gen))
            assertEquals("ano", db.lookup("U+2B81E", gen).single().code)
            assertEquals(0x33479, db.lookup("0x33479", gen).single().info.cp)
            for (hole in listOf(0xFA6E, 0x2B81F, 0x2CEAE, 0x2EBE1, 0x2EE5E, 0x3134B, 0x3347A)) {
                assertFalse(UnicodeBlocks.isHan(hole))
                assertNull(db.info(hole))
            }
        }
    }

    @Test
    fun exactCompatibilityFormsAndCorrectedAssignments() {
        assertTrue(db.lookup("xvop", 5).any { it.info.text == "㤀" && it.code == "xvop" })
        assertFalse(db.lookup("xvop", 5).any { it.info.text == "𡛐" })
        for (gen in listOf(3, 5)) {
            for (cp in listOf(0xF900, 0xFA70, 0x2F800, 0x2FA1D)) {
                val row = db.lookup(String(Character.toChars(cp)), gen).single()
                assertEquals(cp, row.info.cp)
                assertTrue(row.code.isNotBlank())
                assertTrue(db.byCode(gen, row.code, prefix = false).any { it.info.cp == cp })
            }
        }
        assertEquals("mwyl", db.lookup("面", 3).single().code)
        assertEquals("mwsl", db.lookup("面", 5).single().code)
        assertTrue(db.lookup("qhxm", 3).any { it.info.text == "捏" })
        assertTrue(db.lookup("qfbq", 3).any { it.info.text == "撐" })
    }

    @Test
    fun mixedCodeInputSupportAndSafeLiteralParsing() {
        for (query in listOf("倉", "OIAR", "ＯＩＡＲ", "人戈日口", "人 Ｉ 日 口", "人？日口", "U+5009", "0x5009")) {
            assertTrue(db.lookup(query, 5).any { it.info.text == "倉" }, query)
        }
        assertEquals("日", db.lookup("日", 5).single().info.text)
        assertEquals(listOf("𠀀", "倉", "𠮷"), db.lookup("𠀀倉𠮷倉", 3).map { it.info.text })
        for (query in listOf("U+D800", "U+110000", "0x3347A", "abcdefg", "[a-z]", "x%")) {
            assertTrue(db.lookup(query, 5).isEmpty(), query)
        }
        assertEquals("a*b?*", codePattern("A ** B ?", true))
        assertEquals("*", codePattern("*".repeat(2048), true))
        assertNull(codePattern("*******???????", false))
    }

    @Test
    fun inputBoundariesPreserveSurrogatePairsAndRepeatedCharacters() {
        val text = "倉𠀀𠀀𰀀"
        assertEquals("倉𠀀", text.takeCodePoints(2))
        assertEquals("", text.takeCodePoints(0))
        assertEquals(text, text.takeCodePoints(4))
        assertEquals(listOf(0x5009, 0x20000, 0x20000, 0x30000), ("⓪$text！\uFE00").practiceCharacters())
        assertEquals(40000, "𠀀".repeat(20001).takeCodePoints(20000).length)
    }

    @Test
    fun decompositionParserRejectsPartialAndMalformedData() {
        assertEquals(listOf("𠀀", "月"), CharSplit.unpack("𠀀1L月1F", "ab").map { it.comp })
        assertEquals("ab", assertNotNull(db.split('明'.code, 5)).code)
        for (bad in listOf("日1F", "日1F月", "日2F月1F", "日1F月1Q", "日1F月0L", "日1F月1F木", "\uD8001F月1F")) {
            assertTrue(CharSplit.unpack(bad, "ab").isEmpty(), bad)
        }
        assertTrue(CharSplit.unpack("日1F月1F", "abc").isEmpty())
    }

    @Test
    fun useVerifiedLongFormsAndMarkInferredSegments() {
        for (gen in listOf(3, 5)) {
            assertEquals("hxdi", assertNotNull(db.split(0x21B2F, gen)).code)
            assertEquals("vfdwf", assertNotNull(db.split('練'.code, gen)).code)
            assertEquals("mrmnr", assertNotNull(db.split('哥'.code, gen)).code)
            val wide = assertNotNull(db.split('寬'.code, gen))
            assertEquals("jtbi", wide.code)
            assertEquals(listOf("宀", "艹", "見", "丶"), wide.parts.map { it.comp })
            // Both segments have L in the original data. 宀 → 十 also matches the chart.
            assertEquals(listOf('L', 'L'), wide.parts.take(2).map { it.take })
            assertEquals("輔助字形", wide.parts.first().takeLabel)
            assertEquals("輔形", wide.parts.first().takeShort)
            assertEquals("推定字形碼", wide.parts[1].takeLabel)
            assertEquals("推定", wide.parts[1].takeShort)
        }
        assertEquals("sm", assertNotNull(db.split('刁'.code, 3)).code)
    }

    @Test
    fun keyboardRadicalsAndSpecialKeysAreConsistent() {
        val letters = ('a'..'z').joinToString("")
        val labels = "日月金木水火土竹戈十大中一弓人心手口尸廿山女田難卜重"
        assertEquals(labels, Cangjie.toRadicals(letters))
        assertEquals(labels, Cangjie.toRadicals(letters.uppercase()))
        assertEquals(letters.toList(), labels.map { Cangjie.keyOf(it) })
        assertEquals(letters.toList(), Cangjie.keyboardRows.joinToString("").toList().sorted())
        assertEquals(letters.toList(), Cangjie.categories.joinToString("") { it.second }.toList().sorted())
        val normal = letters.filterNot { it in "xz" }
        assertEquals(Cangjie.toRadicals(normal), Cangjie.mnemonic.filter { it.isLetter() })
        assertEquals(normal.uppercase().toSet(), AUX_SHAPES.keys)
    }

    @Test
    fun everyAuxiliaryGroupAndInlineShapeHasAnOwnedVector() {
        val refs = Regex("""\{([a-z]+\d+)\}""")
        for (gen in listOf(3, 5)) {
            val groups = auxiliaryShapes(gen)
            assertEquals(if (gen == 3) 99 else 101, groups.values.sumOf { it.size })
            for ((key, shapes) in groups) for (shape in shapes) {
                assertTrue(shape.glyphs.isNotEmpty(), "$gen $key ${shape.desc}")
                for (glyph in shape.glyphs) {
                    assertEquals(key, glyph.first().uppercaseChar())
                    assertTrue(CJ_GLYPH_PATHS.getValue(glyph).startsWith('M'), glyph)
                }
                for (match in refs.findAll(shape.desc)) {
                    assertTrue(match.groupValues[1] in CJ_GLYPH_PATHS, shape.desc)
                }
            }
        }
        val third = auxiliaryShapes(3).values.flatten().flatMap { it.glyphs }.toSet()
        val fifth = auxiliaryShapes(5).values.flatten().flatMap { it.glyphs }.toSet()
        assertEquals(setOf("e9", "s11"), fifth - third)
        assertTrue(fifth.containsAll(third))
        assertEquals(fifth, CJ_GLYPH_PATHS.keys)
    }

    @Test
    fun examplesShowTheKeyActuallyUsedInThisGeneration() {
        val glyphs = AUX_SHAPES.values.flatten().flatMap { it.glyphs }.toSet()
        assertEquals(217, glyphs.size)
        assertTrue(glyphs.all { !CJ_GLYPH_PATHS[it].isNullOrBlank() })
        val examples = AUX_SHAPES.values.flatten().flatMap { it.examples }.distinct()
        val infos = db.infos(examples.map { it.codePointAt(0) })
        for (gen in listOf(3, 5)) {
            val codes = examples.associateWith { infos.getValue(it.codePointAt(0)).primary(gen) }
            for ((key, groups) in auxiliaryShapes(gen)) for (group in groups) {
                val shown = group.examplesFor(key, codes)
                assertTrue(shown.isNotEmpty(), "$gen $key ${group.desc}")
                assertTrue(shown.all { key.lowercaseChar() in codes.getValue(it) })
                if (gen == 5) assertEquals(group.examples, shown, "$key ${group.desc}")
            }
            val s = auxiliaryShapes(gen).getValue('S').flatMap { it.examplesFor('S', codes) }
            assertEquals(gen == 5, "非" in s)
            assertFalse("高" in s)
        }
    }
}
