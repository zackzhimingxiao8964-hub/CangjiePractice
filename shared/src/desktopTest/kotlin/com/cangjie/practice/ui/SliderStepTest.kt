package com.cangjie.practice.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** 分格拉桿嘅值對返格：float 計出嚟嘅 39.999996 唔可以截尾變 35。 */
class SliderStepTest {

    /** 同 Material 3 個 Slider 一樣計每一格嘅值：lerp(起, 訖, 第幾格 / 格數)。 */
    private fun tickValues(range: IntRange, step: Int): List<Float> {
        val ticks = (range.last - range.first) / step
        return List(ticks + 1) { i ->
            val t = i.toFloat() / ticks
            (1 - t) * range.first + t * range.last
        }
    }

    @Test
    fun `設定頁每條拉桿每一格都對返自己嗰個數`() {
        // 每組題數、每日目標、出題字型大小、鍵盤大小
        for ((range, step) in listOf(5..60 to 5, 10..300 to 10, 72..200 to 8, 80..130 to 5)) {
            tickValues(range, step).forEachIndexed { i, v ->
                assertEquals(range.first + i * step, snapToStep(v, range, step), "$range 第 $i 格（$v）")
            }
        }
    }

    @Test
    fun `以前截尾截錯嗰幾格`() {
        assertEquals(40, snapToStep(39.999996f, 5..60, 5))
        assertEquals(120, snapToStep(119.99999f, 10..300, 10))
        assertEquals(230, snapToStep(229.99998f, 10..300, 10))
    }
}
