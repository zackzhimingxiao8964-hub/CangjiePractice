package com.cangjie.practice.engine

import com.cangjie.practice.data.CharInfo
import com.cangjie.practice.data.CharSplit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 拆碼練習（課程第三步）嘅出題同計分。
 *
 * 最緊要守住嘅係「答案一定喺選項入面、干擾項一定唔係另一個啱嘅碼」——
 * 四揀一揀咗個其實都啱嘅碼又話人錯，比冇呢個練習更衰。
 */
class SplitQuizTest {

    private fun info(cp: Int, vararg cj5: String) = CharInfo(
        cp = cp, cj3 = cj5.toList(), cj5 = cj5.toList(), strokes = 0, radical = 0,
        jyutping = "", pinyin = "", definition = "", tier = 1, block = "URO"
    )

    /** 謝 = 言（ymmr，字首取首尾 yr）＋ 射（hhdi，字身取首次尾 hhi）。 */
    private val xie = SplitQuiz.Item(
        info(0x8B1D, "yrhhi"), 5,
        CharSplit('⿰', "yrhhi", CharSplit.unpack("言2H射3T", "yrhhi")),
        listOf("ymmr", "hhdi")
    )

    /** 明 = 日 ＋ 月，兩件都係單一字根 —— 冇「取法」可以考，只會出成個碼嗰種題。 */
    private val ming = SplitQuiz.Item(
        info(0x660E, "ab"), 5,
        CharSplit('⿰', "ab", CharSplit.unpack("日1F月1F", "ab")),
        listOf("a", "b")
    )

    /** 車：連體字，冇拆解。另外收錄咗一個 X 碼，干擾項唔可以係佢。 */
    private val che = SplitQuiz.Item(info(0x8ECA, "jwj", "xjwj"), 5, null, emptyList())

    private val letters = "abcdefghijklmnopqrstuvwy"

    @Test
    fun `每題四個唔同選項，答案一定喺入面`() {
        repeat(50) { seed ->
            val quiz = SplitQuiz.build(listOf(xie, ming, che), letters, 3, Random(seed))
            assertTrue(quiz.total in 1..3)
            quiz.questions.forEach { q ->
                assertEquals(SplitQuiz.OPTIONS, q.options.size)
                assertEquals(q.options.size, q.options.toSet().size, "選項唔可以重複：${q.options}")
                assertTrue(q.answer in q.options)
            }
        }
    }

    @Test
    fun `成個碼嗰種題：干擾項唔可以係另一個收錄碼`() {
        repeat(80) { seed ->
            val q = SplitQuiz.build(listOf(che), letters, 1, Random(seed)).questions.single()
            assertEquals(SplitQuiz.Kind.CODE, q.kind)
            assertEquals("jwj", q.answer)
            // xjwj 都係「車」嘅碼，揀咗唔可以話人錯
            assertFalse("xjwj" in q.options)
            q.options.forEach { assertTrue(it.length in 1..5 && it.all { c -> c in 'a'..'y' }) }
        }
    }

    @Test
    fun `部件取碼題：問嘅係部件喺字入面出嘅碼，干擾項係同一件部件嘅其他取法`() {
        val q = SplitQuiz.build(listOf(xie), letters, 1, Random(7)).questions.single()
        assertEquals(SplitQuiz.Kind.PART, q.kind)
        val part = xie.split!!.parts[q.part]
        assertEquals(part.code, q.answer)
        val variants = SplitQuiz.takeVariants(q.own)
        q.options.forEach { assertTrue(it in variants, "「$it」唔係 ${q.own} 嘅一種取法") }
    }

    @Test
    fun `取法：全取、首尾、首次、尾二、首次尾、首、尾，唔會重複`() {
        assertEquals(listOf("ymmr", "yr", "ym", "mr", "ymr", "y", "r"), SplitQuiz.takeVariants("ymmr"))
        // 兩碼嘅部件：全取同首尾一樣，唔好出兩個一模一樣嘅選項
        assertEquals(listOf("sj", "s", "j"), SplitQuiz.takeVariants("sj"))
    }

    @Test
    fun `部件本身用咗未學嘅字母就唔考嗰件`() {
        // 淨係學咗 y、r、h、i：言（ymmr）有 m、射（hhdi）有 d —— 兩件都唔出取碼題
        val q = SplitQuiz.build(listOf(xie), "yrhi", 1, Random(1)).questions.singleOrNull()
        if (q != null) assertEquals(SplitQuiz.Kind.CODE, q.kind)
    }

    @Test
    fun `題庫唔夠就出少啲，唔會死循環亦唔會出二揀一`() {
        // 一個字母、一碼字：成個碼嗰種題砌唔出三個干擾項
        val tiny = SplitQuiz.Item(info(0x65E5, "a"), 5, null, emptyList())
        val quiz = SplitQuiz.build(listOf(tiny), "a", 5, Random(3))
        assertEquals(0, quiz.total)
        assertTrue(quiz.finished)
        assertNull(quiz.answer(0))
    }

    @Test
    fun `答完先跳得題，連撳兩下只計一次，最後一題做完就完`() {
        val quiz = SplitQuiz.build(listOf(xie, ming, che), letters, 2, Random(11))
        assertEquals(2, quiz.total)
        val first = quiz.question!!
        assertFalse(quiz.next(first.serial), "未答唔可以跳")
        val right = first.options.indexOf(first.answer)
        assertTrue(quiz.answer(right)!!.isRight)
        assertNull(quiz.answer(right), "同一題唔可以答兩次")
        assertEquals(1, quiz.right)
        assertTrue(quiz.next(first.serial))
        assertFalse(quiz.next(first.serial), "舊題號唔會再跳多一題")

        val second = quiz.question!!
        val wrong = second.options.indexOfFirst { it != second.answer }
        assertFalse(quiz.answer(wrong)!!.isRight)
        assertEquals(1, quiz.wrong)
        assertTrue(quiz.finished)
        assertFalse(quiz.next(second.serial), "最後一題之後冇得再跳")

        quiz.restart()
        assertEquals(0, quiz.right + quiz.wrong)
        assertFalse(quiz.finished)
    }
}
