package com.cangjie.practice.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 拆字動畫嘅時間表。動畫本身要用眼睇，但係「上一步／下一步」跳去邊、
 * 每段字幕對唔對得上、原字會唔會淡走曬，呢啲係計數，測得到。
 */
class SplitTimelineTest {

    private val cases = listOf(
        SplitTimeline(2, solid = false, takes = listOf(true, true)),     // 謝：兩件都演取碼
        SplitTimeline(3, solid = false, takes = listOf(false, true, false)),
        SplitTimeline(1, solid = false, takes = listOf(false)),
        SplitTimeline(4, solid = true, takes = List(4) { false }),        // 連體字四碼
        SplitTimeline(1, solid = true, takes = listOf(false))
    )

    @Test
    fun `逐步嘅停留點一定遞增，最後一個係播完`() {
        cases.forEach { tl ->
            assertTrue(tl.stops.zipWithNext().all { (a, b) -> b > a }, "停留點要遞增：${tl.stops}")
            assertEquals(tl.total, tl.stops.last())
            assertTrue(tl.stops.first() > 0f)
        }
    }

    @Test
    fun `段落由頭行到尾，每件部件都有自己一段`() {
        cases.forEach { tl ->
            assertEquals(-2, tl.segment(0f))
            assertEquals(tl.n, tl.segment(tl.total))
            val seen = (0..tl.total.toInt() step 10).map { tl.segment(it.toFloat()) }.toSet()
            (0 until tl.n).forEach { assertTrue(it in seen, "第 $it 件冇自己一段") }
            // 段落只會向前行，唔會跳返轉頭
            val order = (0..tl.total.toInt() step 10).map { tl.segment(it.toFloat()) }
            assertTrue(order.zipWithNext().all { (a, b) -> b >= a })
        }
    }

    @Test
    fun `每到一個停留點，嗰段要做嘅嘢已經做完`() {
        cases.forEach { tl ->
            (0 until tl.n).forEach { i ->
                val end = if (i + 1 < tl.n) tl.starts[i + 1] else tl.assembleStart
                assertEquals(1f, tl.flight(end, i), "第 $i 件未飛到位")
                assertEquals(1f, tl.piece(end, i))
            }
            (0 until tl.n).forEach { assertEquals(1f, tl.assemble(tl.total, it)) }
        }
    }

    @Test
    fun `原字由頭留到尾做參照，唔會淡走曬`() {
        cases.forEach { tl ->
            (0..tl.total.toInt() step 5).forEach { t ->
                assertTrue(tl.charAlpha(t.toFloat()) >= 0.4f, "t=$t 原字淡到睇唔到")
            }
            assertEquals(1f, tl.charAlpha(0f))
            assertEquals(1f, tl.charAlpha(tl.total))
        }
    }

    @Test
    fun `落地彈一彈但最後一定停喺位`() {
        assertEquals(0f, settle(0f))
        assertEquals(1f, settle(1f))
        assertTrue((1..99).any { settle(it / 100f) > 1f }, "要有衝過頭嗰下")
        assertTrue((1..99).all { settle(it / 100f) < 1.1f }, "衝過頭唔好太誇")
    }

    @Test
    fun `逐步停低時字幕同已顯示嘅字根要對應`() {
        cases.forEach { tl ->
            val stops = tl.stops.dropLast(1).takeLast(tl.n)
            stops.forEachIndexed { i, t ->
                assertEquals(i, tl.segment(t))
                assertEquals(1f, tl.flight(t, i))
                assertTrue(tl.ink(t, i) > 0f)
                if (i + 1 < tl.n) assertEquals(0f, tl.ink(t, i + 1))
            }
            repeat(tl.n) { assertEquals(1f, tl.ink(tl.total, it)) }
        }
    }

    @Test
    fun `分體字先有部件標籤`() {
        val solid = cases[3]
        val split = cases[0]
        assertEquals(0f, solid.box(solid.total, 0))
        assertEquals(1f, split.box(split.boxesEnd, 0))
    }
}
