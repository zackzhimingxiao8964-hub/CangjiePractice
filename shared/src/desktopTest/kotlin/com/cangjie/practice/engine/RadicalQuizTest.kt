package com.cangjie.practice.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * 字根測驗。重點係「答啱之後閃一下答錯」嗰個 bug：答案框淡出嗰陣畫嘅資料，
 * 落咗下一題之後都一定要仲係上一題、仲係「答啱」。
 */
class RadicalQuizTest {

    private val alwaysFirst = object : Random() {
        override fun nextBits(bitCount: Int): Int = 0
    }

    private fun quiz(mode: RadicalQuiz.Mode = RadicalQuiz.Mode.GLYPH_TO_KEY, seed: Int = 1) =
        RadicalQuiz(random = Random(seed)).apply { switchMode(mode) }

    @Test
    fun `答啱落下一題之後，答案框嗰份仲係上一題嘅「答啱」`() {
        val q = quiz()
        val first = q.question
        val v = assertNotNull(q.answerKey(first.entry.key))
        assertTrue(v.isRight)
        assertTrue(q.answered)

        assertTrue(q.next())
        // 題目換咗、呢題未答 —— 但淡出緊嗰個框攞到嘅照舊係上一題嘅結果
        assertNotEquals(first.serial, q.question.serial)
        assertFalse(q.answered)
        assertNull(q.currentVerdict)
        val shown = assertNotNull(q.lastVerdict)
        assertSame(first.entry, shown.entry)
        assertTrue(shown.isRight, "淡出嗰陣唔可以變咗「答錯」")
    }

    @Test
    fun `鍵盤俾細楷都當啱`() {
        val q = quiz()
        assertTrue(q.answerKey(q.question.entry.key.lowercaseChar())!!.isRight)
        assertEquals(1, q.right)
    }

    @Test
    fun `同一題連撳兩下只計一次`() {
        val q = quiz()
        val wrongKey = if (q.question.entry.key == 'A') 'B' else 'A'
        assertNotNull(q.answerKey(wrongKey))
        assertNull(q.answerKey(q.question.entry.key), "答咗就唔可以改答案")
        assertEquals(0, q.right)
        assertEquals(1, q.wrong)
        assertFalse(q.lastVerdict!!.isRight)
    }

    @Test
    fun `自動跳題同手動撳下一題撞埋一齊唔會跳兩題`() {
        val q = quiz()
        assertFalse(q.next(), "未答唔跳")
        q.answerKey(q.question.entry.key)
        val stale = q.question.serial
        assertTrue(q.next(stale))       // 用家撳咗「下一題」
        val now = q.question.serial
        assertFalse(q.next(stale))      // 延時跳題到鐘，但題目已經換咗
        assertEquals(now, q.question.serial)
    }

    @Test
    fun `連勝同準確率`() {
        val q = quiz()
        repeat(3) {
            q.answerKey(q.question.entry.key)
            q.next()
        }
        assertEquals(3, q.streak)
        val wrongKey = if (q.question.entry.key == 'A') 'B' else 'A'
        q.answerKey(wrongKey)
        assertEquals(0, q.streak)
        assertEquals(75, q.accuracy)
        q.restart()
        assertEquals(0, q.right + q.wrong + q.streak)
        assertNull(q.lastVerdict)
    }

    @Test
    fun `揀字形：四個選項、四個唔同字母、包埋答案`() {
        val q = quiz(RadicalQuiz.Mode.KEY_TO_GLYPH)
        repeat(200) {
            val opts = q.question.options
            assertEquals(4, opts.size)
            assertEquals(4, opts.map { it.key }.distinct().size)
            assertTrue(q.question.entry in opts)
            assertNull(q.answerKey(q.question.entry.key), "呢個玩法唔收字母")
            assertNull(q.answerGlyph("zz"), "唔喺選項入面嘅字形唔收")
            assertTrue(q.answerGlyph(q.question.entry.id)!!.isRight)
            q.next()
        }
        assertEquals(200, q.right)
    }

    @Test
    fun `唔會連續出同一個字形`() {
        val q = quiz(seed = 7)
        repeat(500) {
            val before = q.question.entry
            q.answerKey(before.key)
            q.next()
            assertNotEquals(before.id, q.question.entry.id)
        }
    }

    @Test
    fun `轉玩法照計分，換過一題`() {
        val q = quiz()
        q.answerKey(q.question.entry.key)
        val before = q.question.serial
        q.switchMode(RadicalQuiz.Mode.KEY_TO_GLYPH)
        assertNotEquals(before, q.question.serial)
        assertFalse(q.answered)
        assertEquals(1, q.right)
    }

    @Test
    fun `字形表齊晒 24 個字母，三代 215 個字形、五代 217 個字形`() {
        assertEquals(215, RadicalQuiz.glyphsFor(3).size)
        assertEquals(217, RadicalQuiz.glyphsFor(5).size)
        val third = RadicalQuiz.glyphsFor(3)
        val fifth = RadicalQuiz.glyphsFor(5)
        assertTrue(third.none { it.shape.fifthOnly })
        assertEquals(setOf("e9" to 'E', "s11" to 'S'), fifth.filter { it.shape.fifthOnly }.map { it.id to it.key }.toSet())
        assertEquals(217, RadicalQuiz.ALL_GLYPHS.size)
        assertEquals(217, RadicalQuiz.ALL_GLYPHS.map { it.id }.distinct().size)
        assertEquals(24, RadicalQuiz.ALL_GLYPHS.map { it.key }.distinct().size)
        assertTrue(RadicalQuiz.ALL_GLYPHS.all { it.key.isUpperCase() })
    }

    @Test
    fun `出題池得一個字形（重複幾次加權）都唔會死循環`() {
        // 課程將到期嘅字形重複放三次做加權；池入面淨係得佢一個嗰陣，
        // 「唔好連續出同一個」嗰個 while 以前會一路揀返佢，永遠出唔到下一題
        val g = RadicalQuiz.ALL_GLYPHS.first()
        val q = RadicalQuiz(glyphs = List(3) { g }, random = kotlin.random.Random(1))
        repeat(5) {
            q.answerKey(g.key)
            assertTrue(q.next())
            assertEquals(g.id, q.question.entry.id)
        }
    }

    @Test
    fun `skewed weighted pool always advances without retry sampling`() {
        val first = RadicalQuiz.ALL_GLYPHS.first()
        val second = RadicalQuiz.ALL_GLYPHS.first { it.id != first.id }
        val q = RadicalQuiz(List(1000) { first } + second, random = alwaysFirst)
        assertEquals(first.id, q.question.entry.id)
        q.answerKey(first.key)
        assertTrue(q.next())
        assertEquals(second.id, q.question.entry.id)
    }

    @Test
    fun `four distinct options are guaranteed when four key groups exist`() {
        val choices = RadicalQuiz.ALL_GLYPHS.distinctBy { it.key }.take(4)
        val q = RadicalQuiz(
            glyphs = listOf(choices.first()), random = alwaysFirst,
            distractors = List(1000) { choices.first() } + choices.drop(1)
        )
        q.switchMode(RadicalQuiz.Mode.KEY_TO_GLYPH)
        assertEquals(4, q.question.options.size)
        assertEquals(4, q.question.options.map { it.key }.distinct().size)
    }

    @Test
    fun `empty question pools fail with a useful contract error`() {
        assertFailsWith<IllegalArgumentException> { RadicalQuiz(emptyList()) }
    }
}
