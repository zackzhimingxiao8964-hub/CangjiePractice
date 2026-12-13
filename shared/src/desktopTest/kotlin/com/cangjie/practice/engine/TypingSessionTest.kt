package com.cangjie.practice.engine

import com.cangjie.practice.data.CharInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 打字狀態機。淨係測嗰幾樣靠讀碼唔夠放心嘅：停錶、跳過、三個判斷模式。
 */
class TypingSessionTest {

    private fun info(cp: Int, vararg cj5: String) = CharInfo(
        cp = cp, cj3 = cj5.toList(), cj5 = cj5.toList(), strokes = 0, radical = 0,
        jyutping = "", pinyin = "", definition = "", tier = 1, block = "URO"
    )

    private val 千 = info(0x5343, "hj")
    private val 倉 = info(0x5009, "oiar")

    private fun session(vararg infos: CharInfo) = TypingSession("test").apply {
        load(infos.map { it.cp }, infos.associateBy { it.cp })
    }

    private fun TypingSession.type(code: String, mode: JudgeMode = JudgeMode.NORMAL): Boolean {
        var settled = false
        code.forEach { settled = onKey(it, 5, mode) }
        return settled
    }

    @Test
    fun `停咗錶之後字／分唔會隨時間再跌`() {
        val s = session(千, 倉)
        Thread.sleep(1100)          // ms < 1000 會當 0，要行過一秒先有數
        assertTrue(s.type("hj"))
        s.stopClock()
        val frozen = s.charsPerMinute()
        assertTrue(frozen > 0, "停錶嗰刻應該有數：$frozen")
        Thread.sleep(1200)
        // 以前每次 recompose 都用「而家」再計，過一秒幾就會跌一截
        assertEquals(frozen, s.charsPerMinute())
    }

    @Test
    fun `限時挑戰停錶喺夠鐘嗰刻，唔係返到嚟嗰刻`() {
        val s = session(千, 倉)
        Thread.sleep(1100)
        s.type("hj")
        // 用家喺第個 tab 過咗鐘先返嚟：停錶時間要用「夠鐘」嗰刻，唔好連走開嗰段都計入分母
        val deadline = System.currentTimeMillis()
        Thread.sleep(1200)
        s.stopClock(at = deadline)
        val atDeadline = s.charsPerMinute()
        val s2 = session(千, 倉)
        Thread.sleep(1100)
        s2.type("hj")
        Thread.sleep(1200)
        s2.stopClock()
        assertTrue(atDeadline > s2.charsPerMinute(), "夠鐘嗰刻停：$atDeadline，返到嚟先停：${s2.charsPerMinute()}")
        // 停錶時間早過開始（部機校過時鐘）都唔可以計出負數或者爆數
        val s3 = session(千)
        s3.stopClock(at = 0L)
        assertEquals(0, s3.charsPerMinute())
    }

    @Test
    fun `做完最後一題會自己停錶，補題之後錶照行`() {
        val s = session(千)
        Thread.sleep(1100)
        s.type("hj")
        assertFalse(s.next())
        assertTrue(s.finished)
        val atEnd = s.charsPerMinute()
        Thread.sleep(1200)
        assertEquals(atEnd, s.charsPerMinute(), "做完之後結果頁嘅數唔應該郁")

        // 限時挑戰出完一批會 append 再行落去：錶要重新開
        s.append(listOf(倉.cp), mapOf(倉.cp to 倉))
        assertTrue(s.next())
        Thread.sleep(1200)
        assertTrue(s.charsPerMinute() < atEnd, "補題之後應該照計時間")
    }

    @Test
    fun `未郁過就跳過唔計啱錯，打過先當錯`() {
        val s = session(千, 倉)
        assertTrue(s.untouched)
        s.skipItem()
        assertEquals(1, s.skipped)
        assertEquals(0, s.wrong)
        s.next()

        s.type("o")
        assertFalse(s.untouched)
        s.reveal()
        assertEquals(1, s.wrong)
        assertEquals(CodeState.Wrong, s.state)
    }

    @Test
    fun `每出一題流水號加一，延時跳題靠佢認返過咗期未`() {
        val s = session(千, 倉)
        val first = s.serial
        s.type("hj")
        assertTrue(s.next())
        assertEquals(first + 1, s.serial)
        // 做完最後一題：冇新題，流水號唔郁（唔會有延時跳題錯認成新一題）
        s.type("oiar")
        assertFalse(s.next())
        assertEquals(first + 1, s.serial)
        // 重新出題都算新一題
        s.load(listOf(千.cp), mapOf(千.cp to 千))
        assertEquals(first + 2, s.serial)
    }

    @Test
    fun `答錯再試返啱，一題只交一次結果`() {
        val s = session(倉, 千)
        assertTrue(s.type("oiaa"))              // 普通模式：打夠碼長而錯
        assertTrue(s.takeFirstResult())
        s.retry()
        assertTrue(s.type("oiar"))
        assertEquals(CodeState.Correct, s.state)
        assertFalse(s.takeFirstResult(), "再試返啱唔應該當多一次作答")
        assertEquals(0, s.correct)
        assertEquals(1, s.wrong)
        s.next()
        assertTrue(s.takeFirstResult(), "下一題重新計")
    }

    @Test
    fun `答錯之後撳 Backspace：刪最後一個碼、前面留返，改啱都唔當多一次作答`() {
        val s = session(倉)
        assertTrue(s.type("oiaa"))
        assertEquals(CodeState.Wrong, s.state)
        assertTrue(s.takeFirstResult())
        s.retryEditing()
        assertEquals(CodeState.Typing, s.state)
        assertEquals("oia", s.code, "實體鍵盤改碼：淨係刪最後嗰個")
        assertTrue(s.type("r"))
        assertEquals(CodeState.Correct, s.state)
        assertFalse(s.takeFirstResult())
        assertEquals(0, s.correct)
        assertEquals(1, s.wrong)
    }

    @Test
    fun `睇完答案再撳 Backspace，由空白開始，唔會爆`() {
        val s = session(倉)
        s.reveal()
        s.retryEditing()
        assertEquals("", s.code)
        assertEquals(CodeState.Typing, s.state)
        // 未答錯之前叫佢唔會亂郁
        s.type("oi")
        s.retryEditing()
        assertEquals("oi", s.code)
    }

    @Test
    fun `三個判斷模式`() {
        // 嚴格：一撳錯即刻判錯
        session(倉).run {
            assertTrue(type("x", JudgeMode.STRICT))
            assertEquals(CodeState.Wrong, state)
        }
        // 普通：未夠碼長打錯唔判，打夠先判
        session(倉).run {
            assertFalse(type("xyz", JudgeMode.NORMAL))
            assertEquals(CodeState.Typing, state)
            assertTrue(type("w", JudgeMode.NORMAL))
            assertEquals(CodeState.Wrong, state)
        }
        // 寬鬆：打啱都要撳剔
        session(倉).run {
            assertFalse(type("oiar", JudgeMode.LENIENT))
            assertTrue(awaitingSubmit(5, JudgeMode.LENIENT))
            assertTrue(submit(5, JudgeMode.LENIENT))
            assertEquals(CodeState.Correct, state)
        }
    }

    @Test
    fun `short and long answers that share a prefix can both be completed`() {
        val 練 = info('練'.code, "vfdw", "vfdwf")
        for (mode in listOf(JudgeMode.NORMAL, JudgeMode.STRICT)) {
            session(練).run {
                assertFalse(type("vfdw", mode))
                assertTrue(awaitingSubmit(5, mode))
                assertTrue(submit(5, mode))
                assertEquals(CodeState.Correct, state)
                assertEquals(1, correct)
            }
            session(練).run {
                assertTrue(type("vfdwf", mode))
                assertEquals(CodeState.Correct, state)
                assertEquals("vfdwf", code)
                assertEquals(1, correct)
            }
        }
    }

    @Test
    fun `hint assisted answers cannot increase challenge speed or best score`() {
        var clock = 1000L
        val s = TypingSession("challenge") { clock }
        s.load(listOf(千.cp, 倉.cp), mapOf(千.cp to 千, 倉.cp to 倉))
        s.hint()
        assertTrue(s.type("hj"))
        clock += 1000L
        assertEquals(1, s.correct)
        assertEquals(1, s.hintedCount)
        assertEquals(0, s.charsPerMinute())
        s.next()
        assertTrue(s.type("oiar"))
        clock += 1000L
        assertEquals(1, s.unassistedCorrect)
        assertEquals(30, s.charsPerMinute())
    }

    @Test
    fun `hinted retry after a wrong answer does not subtract a previous clean answer`() {
        val s = session(千, 倉)
        assertTrue(s.type("hj"))
        s.next()
        assertTrue(s.type("oiaa"))
        s.retry()
        s.hint()
        assertTrue(s.type("oiar"))
        assertEquals(1, s.correct)
        assertEquals(1, s.wrong)
        assertEquals(0, s.hintedCount)
        assertEquals(1, s.unassistedCorrect)
    }

    @Test
    fun `long suspended questions saturate elapsed milliseconds before converting to Int`() {
        var clock = 1000L
        val s = TypingSession("test") { clock }
        s.load(listOf(千.cp), mapOf(千.cp to 千))
        clock += Int.MAX_VALUE.toLong() + 5000L
        assertEquals(Int.MAX_VALUE, s.elapsedOnItem())
        clock = 500L
        assertEquals(0, s.elapsedOnItem())
    }

    @Test
    fun alternateInputDrivesHintsAndScoringLength() {
        val s = session(info('捏'.code, "qag", "qhxm"))
        s.hint()
        assertTrue(s.nextKeys(5).isEmpty())
        s.hint()
        assertEquals(setOf('q'), s.nextKeys(5))
        assertFalse(s.onKey('Q', 5, JudgeMode.NORMAL))
        assertEquals(setOf('a', 'h'), s.nextKeys(5))
        assertFalse(s.type("h"))
        assertEquals(setOf('x'), s.nextKeys(5))
        s.hint()
        assertEquals("qhx", s.hintPrefix(5))
        assertTrue(s.type("xm"))
        assertEquals(4, s.suggestedCode(5).length)
        assertTrue(s.nextKeys(5).isEmpty())
        assertEquals(1, s.hintedCount)
        assertEquals(0, s.unassistedCorrect)
    }

    @Test
    fun oneKeyHintNeverDisappearsAndFinishedRoundsIgnoreLateActions() {
        val s = session(info('日'.code, "a"))
        assertFalse(s.type("!"))
        assertEquals("", s.code)
        repeat(3) { s.hint() }
        assertEquals("a", s.hintPrefix(5))
        s.skipItem()
        assertEquals(0, s.skipped)
        assertTrue(s.type("a"))
        assertFalse(s.next())
        assertEquals(1f, s.progress)
        s.append(emptyList(), emptyMap())
        assertTrue(s.finished)
        assertFalse(s.submit(5, JudgeMode.NORMAL))
        s.reveal()
        s.retry()
        s.hint()
        s.skipItem()
        assertEquals(CodeState.Correct, s.state)
        assertEquals(1, s.correct)
        assertEquals(0, s.wrong + s.skipped)
    }

    @Test
    fun validShortCodeKeepsBothConfirmAndContinueAvailable() {
        val s = session(info('練'.code, "vfdwf", "vfdw"))
        assertFalse(s.type("vfdw"))
        repeat(2) { s.hint() }
        assertEquals("vfdw", s.suggestedCode(5))
        assertEquals(setOf('f'), s.nextKeys(5))
        assertTrue(s.awaitingSubmit(5, JudgeMode.NORMAL))
        assertTrue(s.submit(5, JudgeMode.NORMAL))
        assertEquals(4, s.suggestedCode(5).length)
    }
}
