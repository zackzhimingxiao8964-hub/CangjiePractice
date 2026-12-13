package com.cangjie.practice.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 拆字動畫同拆碼練習演「部件本身成串碼入面取邊幾個」嗰一步，係由取碼方式反推返出嚟嘅。
 * 推錯就會當住人面圈錯位，所以每次都要對返碼表；對唔上寧願唔演。
 * 呢度守住嗰條底線：邊啲情況推得出、邊啲要收手。
 */
class SplitTakeTest {

    @Test
    fun `取首尾同首次尾`() {
        // 謝＝言＋射：言本身卜一一口（ymmr）只出頭尾兩碼，射本身竹竹木戈（hhdi）出首次尾
        assertEquals(listOf(0, 3), takenOf("ymmr", "yr", 'H'))
        assertEquals(listOf(0, 1, 3), takenOf("hhdi", "hhi", 'T'))
    }

    @Test
    fun `淨係取首或者取尾`() {
        // 聽＝耳＋壬＋𢛳：耳（sj）只出 s，壬（hg）只出尾嗰個 g
        assertEquals(listOf(0), takenOf("sj", "s", 'S'))
        assertEquals(listOf(1), takenOf("hg", "g", 'E'))
        assertEquals(listOf(0, 1), takenOf("hhdi", "hh", 'D'))
    }

    @Test
    fun `全取同字形碼冇嘢好演`() {
        assertNull(takenOf("irm", "irm", 'F'))       // 或：成串照出，冇碼被淘汰
        assertNull(takenOf("w", "w", 'L'))           // 囗當田計：本身碼同出嘅碼冇位置對應
        assertNull(takenOf("", "yr", 'H'))           // 查唔到部件本身嘅碼
    }

    @Test
    fun `推唔返碼表就唔好亂圈`() {
        assertNull(takenOf("ymmr", "ym", 'H'))       // 首尾應該係 yr，對唔上
        assertNull(takenOf("sj", "s", 'T'))          // 兩個碼出唔到首次尾
        assertNull(takenOf("ymmrmmr", "yr", 'H'))    // 長到唔似部件碼，唔演
    }
}
