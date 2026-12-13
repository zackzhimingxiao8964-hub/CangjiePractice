package com.cangjie.practice.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RegionalFormsTest {
    private fun pool(
        input: String, region: Region = Region.HK, variants: Boolean = false,
        simplified: Boolean = false, historical: Boolean = false
    ) = RegionalForms.expand(input.practiceCharacters().toIntArray(), region, variants, simplified, historical)
        .joinToString("") { String(Character.toChars(it)) }

    @Test
    fun measuredSpellingIsNotSilentlyReplacedByAConverter() {
        for (region in Region.entries) {
            val input = RegionalFrequency.ranked(region)
            assertEquals(input, RegionalForms.expand(input.toIntArray(), region, false, false, false).toList())
        }
        val tw = RegionalFrequency.taiwanPrimary
        assertEquals(tw, RegionalForms.expand(tw.toIntArray(), Region.TW, false, false, false).toList())
        assertEquals("吓晒嘅佢喺咗", pool("吓晒嘅佢喺咗"))
        assertEquals("妳雲云後后里干采几面台臺", pool("妳雲云後后里干采几面台臺", Region.TW))
        assertEquals("參棄煙協蹤敍跡".practiceCharacters(),
            RegionalForms.hongKongSchool("参弃烟协踪叙迹棄".practiceCharacters().toIntArray()).toList())
    }

    @Test
    fun switchesAddDirectRelationsOnly() {
        assertEquals("書雲網", pool("書雲網书网"))
        assertEquals("書雲云網网", pool("書雲網", historical = true))
        assertEquals("書书", pool("書", simplified = true))
        assertEquals("發发", pool("發", simplified = true))
        assertEquals("衞衛裏裡温溫", pool("衞裏温", variants = true))
        assertEquals("裡裏線綫", pool("裡線", Region.TW, variants = true))
        assertEquals("衞衛卫", pool("衞", variants = true, simplified = true))
        assertEquals("開开線线", pool("開線", simplified = true))
        val cp = "𠃓".codePointAt(0)
        assertFalse(cp in RegionalForms.expand(intArrayOf('昜'.code), Region.HK, false, true, false))
        assertTrue(assertNotNull(RegionalForms.scriptNote(cp)).contains('昜'))
    }

    @Test
    fun ancientShapeAndCurrentMeaningsAreIndependent() {
        assertEquals(20, RegionalForms.historical.size)
        for (cp in RegionalForms.historical) {
            assertNotNull(RegionalForms.historyNote(cp))
            assertNotNull(RegionalForms.hint(cp, Region.TW))
            assertNotNull(RegionalForms.hint(cp, Region.HK))
            assertNotNull(RegionalForms.scriptNote(cp))
        }
        val cloud = assertNotNull(RegionalForms.historyNote('雲'.code))
        assertTrue("人云亦云" in cloud)
        assertEquals(cloud, RegionalForms.historyNote('云'.code))
        assertFalse(RegionalForms.isHistorical('发'.code))
        assertNull(RegionalForms.historyNote('发'.code))
        val fa = assertNotNull(RegionalForms.scriptNote('发'.code))
        assertTrue("發" in fa && "髮" in fa)
        assertNull(RegionalForms.scriptNote('井'.code))
    }

    @Test
    fun commonTableEvidenceTakesPrecedenceOverLegacyInferences() {
        val db = CangjieDb.get()
        for (pair in listOf("衞衛", "温溫", "裏裡", "説說", "户戶", "彝彞", "麪麵")) {
            for (ch in pair) {
                val info = assertNotNull(db.info(ch.code))
                assertTrue("「${pair[0]}」" in assertNotNull(RegionalForms.regionNote(info, Region.HK)))
                assertTrue("「${pair[1]}」" in assertNotNull(RegionalForms.regionNote(info, Region.TW)))
            }
        }
        val info = assertNotNull(db.info('綫'.code))
        assertTrue("同號" in assertNotNull(RegionalForms.regionNote(info, Region.HK)))
        assertTrue("異體" in assertNotNull(RegionalForms.regionNote(info, Region.TW)))
        for (cp in RegionalForms.historical) {
            val entry = assertNotNull(db.info(cp))
            assertTrue(entry.hasGen(3) && entry.hasGen(5))
        }
    }
}
