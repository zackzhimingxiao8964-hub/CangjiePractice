package com.cangjie.practice.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TaiwanReadingTest {
    private val db by lazy { CangjieDb.get() }

    private fun char(text: String) = assertNotNull(db.info(text.codePointAt(0)))

    @Test
    fun taiwanDictionaryAndMainlandPinyinAreIndependent() {
        val danger = char("危")
        assertEquals("wēi", danger.pinyin)
        assertEquals("ㄨㄟˊ", danger.bopomofo)
        assertEquals(ReadingSource.DICT, danger.bopomofoSource)
        assertFalse(danger.bopomofoFromPinyin)
        assertTrue(danger.taiwanDiffers)
        val readings = char("和").bopomofo.split(' ')
        assertEquals(6, readings.size)
        assertTrue("ㄏㄢˋ" in readings)
        assertEquals("˙ㄓㄜ", char("著").bopomofo.substringBefore(' '))
        assertEquals("ㄉㄧˋ ˙ㄉㄜ", char("地").bopomofo)
        assertEquals("ㄊㄞˊ", char("台").bopomofo.substringBefore(' '))
    }

    @Test
    fun directVariantAndPinyinFallbackAreDistinguishedEvenWithoutMainPinyin() {
        val rare = char("𢙈")
        assertEquals("", rare.pinyin)
        assertEquals("ㄑㄧㄣˋ", rare.bopomofo)
        assertFalse(rare.bopomofoFromPinyin)
        assertEquals(ReadingSource.DICT, rare.bopomofoSource)
        val variant = char("㕘")
        assertTrue("ㄘㄢ" in variant.bopomofo.split(' '))
        assertEquals(ReadingSource.VARIANT, variant.bopomofoSource)
        assertFalse(variant.bopomofoFromPinyin)
        val cedict = char("兙")
        assertEquals("ㄕˊㄎㄜˋ", cedict.bopomofo)
        assertTrue(cedict.bopomofoFromPinyin)
        assertEquals(ReadingSource.DICT, cedict.bopomofoSource)
        assertTrue(char("㗎").bopomofoSource.isInferred)
        assertTrue(char("㗎").bopomofoFromPinyin)
        assertEquals("", char("𠮷").bopomofo)
    }

    @Test
    fun reverseLookupsAndBatchReadsKeepBothCodeAndReading() {
        val expected = char("危")
        assertEquals(expected, db.infos(listOf(expected.cp))[expected.cp])
        for (gen in listOf(3, 5)) {
            val code = expected.primary(gen)
            val found = db.byCode(gen, code, prefix = false).single { it.info.cp == expected.cp }
            assertEquals(code, found.code)
            assertEquals(expected, found.info)
        }
        val meta = db.allMeta()
        assertEquals("61272", meta["bpmf_chars"])
        assertEquals("61200", meta["py_chars"])
    }

    @Test
    fun wordReadingsComeFromWholeWordsAndRetainToneMarks() {
        fun word(text: String) = db.words(text[0].code).single { it.text == text }
        assertEquals("ㄨㄟˊ ㄒㄧㄢˇ", word("危險").bopomofo)
        assertEquals("ㄓㄜˋ ˙ㄍㄜ", word("這個").bopomofo)
        val bank = word("銀行")
        assertEquals("ㄧㄣˊ ㄏㄤˊ", bank.bopomofo)
        assertFalse(bank.bopomofoFromPinyin)
        val banker = word("銀行家")
        assertEquals("ㄧㄣˊ ㄏㄤˊ ㄐㄧㄚ", banker.bopomofo)
        assertTrue(banker.bopomofoFromPinyin)
        assertTrue(banker.fromCedict)
    }
}
