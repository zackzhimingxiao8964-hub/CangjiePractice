package com.cangjie.practice.data

import com.cangjie.practice.engine.RadicalQuiz
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 課表本身：字母唔重唔漏、次序同口訣一致、每課都夠料出題、過關條件收得住。
 *
 * 呢啲全部係純函數（唔使開資料庫、唔使畫嘢），所以喺度一次過守住 ——
 * 課表改壞咗（例如漏咗個字母、或者第一課淨係得一個字母）要即刻紅。
 */
class CurriculumTest {

    @Test
    fun `字母唔重唔漏，加埋就係二十四個字母`() {
        val all = Curriculum.LESSONS.joinToString("") { it.newKeys }
        assertEquals("abcdefghijklmnopqrstuvwy", all, "次序要同口訣（Cangjie.categories）一樣")
        assertEquals(all.length, all.toSet().size, "有字母教咗兩次")
        assertFalse('z' in all, "「重」三代起已經唔用作字根，唔應該教")
        assertFalse('x' in all, "「難」唔係字形，唔開課")
    }

    @Test
    fun `每一課嘅累計字母 = 前一課 + 今課新教嗰啲`() {
        var acc = ""
        Curriculum.LESSONS.forEach { lesson ->
            acc += lesson.newKeys
            assertEquals(acc, lesson.learned, "第 ${lesson.n} 課嘅累計字母唔啱")
            assertEquals(lesson.n, Curriculum.lesson(lesson.n)?.n)
        }
        assertEquals(acc, Curriculum.lettersUpTo(Curriculum.COUNT))
        assertEquals("", Curriculum.lettersUpTo(0), "一課都未做就一個字母都未學")
        assertEquals("", Curriculum.lettersUpTo(-5), "負數都要夾得返")
        assertEquals(acc, Curriculum.lettersUpTo(999))
    }

    @Test
    fun `第一課一次過教四個字母 —— 唔係嘅話得幾隻字練`() {
        val first = Curriculum.LESSONS.first()
        assertEquals("abcd", first.newKeys)
        assertEquals("日月金木", first.newRadicals)
        // 實測（tier 1–5、五代）：a 得 5 隻字、ab 9 隻、abc 17 隻、abcd 34 隻
        assertTrue(first.learned.length >= 4, "第一課要夠字母先夠字練")
    }

    @Test
    fun `做緊邊一課`() {
        assertEquals(1, Curriculum.currentLesson(0).n)
        assertEquals(2, Curriculum.currentLesson(1).n)
        assertEquals(Curriculum.COUNT, Curriculum.currentLesson(Curriculum.COUNT).n, "做完晒就停喺最後一課")
        assertFalse(Curriculum.allDone(Curriculum.COUNT - 1))
        assertTrue(Curriculum.allDone(Curriculum.COUNT))
    }

    @Test
    fun `每課都有字形出題，唔會撞到空 list（RadicalQuiz 會爆）`() {
        Curriculum.LESSONS.forEach { lesson ->
            val pool = RadicalQuiz.ALL_GLYPHS.filter { it.key.lowercaseChar() in lesson.learned }
            assertTrue(pool.isNotEmpty(), "第 ${lesson.n} 課冇字形考")
            lesson.newShapeKeys.forEach { key ->
                assertTrue(key.isUpperCase(), "攞 AUX_SHAPES 要用大楷")
                assertTrue(
                    AUX_SHAPES[key].orEmpty().any { it.glyphs.isNotEmpty() },
                    "$key 冇字形本體，認字根嗰版會得個吉"
                )
            }
        }
    }

    @Test
    fun `八條拆碼規則全部有課教到，而且冇指去一條唔存在嘅規則`() {
        val used = Curriculum.LESSONS.mapNotNull { it.rule }
        assertEquals(SPLIT_RULES.size, used.size, "八條規則應該逐條出一次")
        assertEquals(SPLIT_RULES.toSet(), used.toSet())
        Curriculum.LESSONS.forEach { lesson ->
            val i = lesson.ruleIndex
            assertTrue(i == -1 || i in SPLIT_RULES.indices, "第 ${lesson.n} 課指住一條唔存在嘅規則")
        }
    }

    @Test
    fun `每一類最後嗰課會標示「一類完」`() {
        val ends = Curriculum.LESSONS.filter { it.endsCategory }.map { it.newKeys }
        assertEquals(listOf("g", "n", "r", "y"), ends, "哲理、筆畫、人體、字形四類各一次")
        assertEquals("哲理類", Curriculum.LESSONS.first().category)
        assertEquals("字形類", Curriculum.LESSONS.last().category)
    }

    @Test
    fun `過關：三部分都要夠，用咗提示唔算答啱`() {
        fun pass(qr: Int, qw: Int, sr: Int, sw: Int, c: Int, h: Int, t: Int) =
            Curriculum.passed(qr, qw, sr, sw, c, h, t)
        // 測驗 7／8 = 87%、拆碼 5／6 = 83%、打字 10／12 冇用提示 = 83%
        assertTrue(pass(7, 1, 5, 1, 10, 0, 12))
        // 打字同拆碼夠，但係測驗得五成
        assertFalse(pass(4, 4, 6, 0, 12, 0, 12))
        // 測驗同打字夠，但係拆碼得一半 —— 識打唔識拆，唔算學識
        assertFalse(pass(8, 0, 3, 3, 12, 0, 12))
        // 測驗夠，但係十二題有五題係撳住提示打出嚟
        assertFalse(pass(8, 0, 6, 0, 12, 5, 12))
        // 一題都未做過唔算過關（唔好一入去就解鎖）
        assertFalse(pass(0, 0, 0, 0, 0, 0, 0))
        assertFalse(pass(8, 0, 6, 0, 0, 0, 0))
        // 一路撳跳過：答啱數唔升，分母照計，所以過唔到關
        assertFalse(pass(8, 0, 6, 0, 2, 0, 12))
    }

    @Test
    fun `拆碼練習出唔到題就唔計嗰部分，唔會卡死人`() {
        // 頭一兩課字母太少，砌唔出四個唔同選項 —— 拆碼 0／0 唔可以當零分
        assertTrue(Curriculum.passed(7, 1, 0, 0, 10, 0, 12))
    }

    @Test
    fun `每一類學完都有一個階段溫習，跟喺嗰類最後一課後面`() {
        val cps = Curriculum.CHECKPOINTS
        assertEquals(listOf(4, 11, 15, 21), cps.map { it.n })
        assertEquals(listOf("abcdefg", "hijklmn", "opqr", "stuvwy"), cps.map { it.newKeys })
        cps.forEach { cp ->
            assertTrue(cp.checkpoint)
            // 溫習嘅字母就係嗰課做完之後識嘅字母，唔會考未教過嘅
            assertEquals(Curriculum.lesson(cp.n)?.learned, cp.learned)
            assertTrue(cp.newKeys.all { it in cp.learned })
            // 題目比一課多
            assertTrue(cp.quizSize > Curriculum.QUIZ_SIZE && cp.typeSize > Curriculum.TYPE_SIZE)
            // 同一課唔可以撞 id —— 測驗 state 同 back stack 都靠佢分
            assertTrue(cp.id != Curriculum.lesson(cp.n)?.id)
            assertEquals(cp, Curriculum.checkpoint(cp.n))
        }
        assertEquals("階段溫習・筆畫類", Curriculum.checkpoint(11)?.title)
        assertEquals(-1, Curriculum.checkpointIndex(5))
        assertEquals(1, Curriculum.checkpointIndex(11))
    }
}
