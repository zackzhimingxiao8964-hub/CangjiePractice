package com.cangjie.practice.ui

import androidx.compose.ui.ImageComposeScene
import com.cangjie.practice.data.CangjieDb
import com.cangjie.practice.data.positionLabels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SplitInkTest {
    @Test
    fun guidesAreBoundToAnActualCodeInBothGenerations() {
        // Initialise the same desktop graphics backend that creates the masks in the app.
        ImageComposeScene(1, 1) {}.close()
        val db = CangjieDb.get()
        for (gen in listOf(3, 5)) {
            for (ch in "一日車重申由甲東果本未工川不七八九小子白牛生立羊夫米平我馬鳥目自且言事耳力永年毛朱飛倉入用巴單") {
                val code = assertNotNull(db.info(ch.code)).primary(gen)
                val masks = assertNotNull(rootMasks(ch.toString(), code), "$ch / $code")
                assertEquals(code.length, masks.size)
                assertTrue(masks.all { !it.isEmpty })
            }
        }
        assertNull(rootMasks("車", "jj"))
        assertNull(rootMasks("飛", "noht"))
        assertEquals(listOf("單碼"), positionLabels(1))
        assertEquals("第5碼", positionLabels(5).last())
    }

    @Test
    fun theDividerFollowsTheInkAndRejectsCrossingsInEitherOrientation() {
        val n = 80
        for (vertical in listOf(false, true)) {
            val pixels = IntArray(n * n) { -1 }
            fun gap(i: Int) = 46 - i / 6
            fun index(i: Int) = if (vertical) i * n + gap(i) else gap(i) * n + i
            repeat(n) { pixels[index(it)] = 0 }
            val seam = assertNotNull(blankSeam(pixels, n, vertical, .5f))
            repeat(n) { assertEquals(gap(it), seam[it]) }
            pixels[index(n / 2)] = -1
            assertNull(blankSeam(pixels, n, vertical, .5f))
        }
    }
}
