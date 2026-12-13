package com.cangjie.practice.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RegionalFrequencyTest {
    @Test
    fun regionalRankIsOneBasedAndPreservesSupplementaryCharacters() {
        for (region in Region.entries) {
            val order = RegionalFrequency.ranked(region)
            assertEquals(3000, order.size)
            assertEquals(3000, order.toSet().size)
            order.forEachIndexed { i, cp ->
                assertEquals(i + 1, RegionalFrequency.rank(region, cp))
            }
            assertNull(RegionalFrequency.rank(region, '?'.code))
            assertTrue(order.containsAll("云雲台臺".practiceCharacters()))
            assertTrue("屌撚鳩閪学国风发".none { it.code in order })
        }
        assertEquals(2512, RegionalFrequency.rank(Region.HK, "𨋢".codePointAt(0)))
    }

    @Test
    fun everydayExamplesAreCoveredWithoutConflatingTheTwoCorpora() {
        val hk = RegionalFrequency.ranked(Region.HK).take(1000).toSet()
        val tw = RegionalFrequency.ranked(Region.TW).take(1000).toSet()
        assertEquals(830, hk.intersect(tw).size)
        assertTrue(hk.containsAll("我而家喺車站等你。你食咗飯未？佢哋仲未嚟。".practiceCharacters()))
        assertTrue(tw.containsAll("我剛到車站了，你在哪裡？現在方便講電話嗎？".practiceCharacters()))
        assertTrue("唔嘅佢咗啲喺嚟冇".all { it.code in hk && it.code !in tw })
        assertTrue("嗎哪妳剛給喔".all { it.code in tw && it.code !in hk })
        assertFalse('龘'.code in hk || '龘'.code in tw)
    }

    @Test
    fun schoolSelectionIsDistinctFromAdultOrderAndAllListsAreTypeable() {
        val school = RegionalFrequency.taiwanPrimary
        assertEquals(2700, school.size)
        assertEquals(2700, school.toSet().size)
        assertTrue(school.take(1000).containsAll("學校老師同學朋友孩子".practiceCharacters()))
        assertTrue(school != RegionalFrequency.ranked(Region.TW).take(2700))
        val all = (school + Region.entries.flatMap { RegionalFrequency.ranked(it) }).toSet()
        val rows = CangjieDb.get().infos(all.toList())
        assertEquals(all, rows.keys)
        assertTrue(rows.values.all { it.tier > 0 && it.cj3.isNotEmpty() && it.cj5.isNotEmpty() })
    }
}
