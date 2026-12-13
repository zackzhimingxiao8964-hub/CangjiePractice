package com.cangjie.practice.engine

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 自適應排程器。呢度測嘅係「讀碼睇唔出啱唔啱」嗰啲嘢：遺忘曲線同間隔嘅關係、
 * 停咗一排返嚟會唔會蝕底、同一堂撞返同一隻字會唔會重複扣分、
 * 連錯廿次會唔會爆數，同埋自我校準嘅方向啱唔啱。
 */
class SchedulerTest {

    private val day = Scheduler.DAY_MS
    private val t0 = 1_700_000_000_000L      // 唔用 System.currentTimeMillis()：測試要行得出同一個結果

    private fun state(
        s: Double, d: Double = 5.0, last: Long = t0, due: Long = t0 + day,
        reps: Int = 1, lapses: Int = 0, ivl: Double = s
    ) = SchedState(s, d, due, last, reps, lapses, ivl)

    @Test
    fun `穩定度嘅定義：隔咗 S 日，記得嘅機會啱啱好九成`() {
        listOf(0.5, 1.0, 3.0, 21.0, 365.0).forEach { s ->
            assertTrue(
                abs(Scheduler.retrievability(s, s) - 0.90) < 1e-9,
                "S = $s 日之後應該係 0.9，而家係 ${Scheduler.retrievability(s, s)}"
            )
        }
        assertEquals(1.0, Scheduler.retrievability(10.0, 0.0), 1e-9)
        // 遺忘曲線係冪律唔係指數：尾巴好長（穩定度十日，擱埋三年之後仲有兩成），
        // 呢個係 FSRS 特登噉設計 —— 真人記憶就係噉，唔好「修正」佢
        assertTrue(Scheduler.retrievability(10.0, 1000.0) < 0.25, "隔好耐就應該記唔返")
        assertTrue(Scheduler.retrievability(10.0, 100_000.0) < 0.03)
    }

    @Test
    fun `目標保留率九成嗰陣，間隔就係穩定度本身`() {
        assertEquals(10.0, Scheduler.intervalOf(10.0, 0.90), 1e-6)
        // 要求記得少啲（85%）就等耐啲，要求記得實啲（95%）就練密啲
        assertTrue(Scheduler.intervalOf(10.0, 0.85) > 16.0)
        assertTrue(Scheduler.intervalOf(10.0, 0.95) < 5.0)
        // 倍數直接乘上去（自我校準用）
        assertEquals(
            Scheduler.intervalOf(10.0, 0.90) * 1.5,
            Scheduler.intervalOf(10.0, 0.90, 1.5),
            1e-6
        )
    }

    @Test
    fun `第一次見：評分越高，排得越遠`() {
        val again = Scheduler.next(null, Scheduler.AGAIN, t0)
        val good = Scheduler.next(null, Scheduler.GOOD, t0)
        val easy = Scheduler.next(null, Scheduler.EASY, t0)
        assertTrue(again.stability < good.stability)
        assertTrue(good.stability < easy.stability)
        assertEquals(1, again.reps)
        assertEquals(1, again.lapses, "第一次就答錯都要計低")
        assertEquals(0, good.lapses)
        // 答錯嘅字最遲三日之內一定要再見
        assertTrue(again.due - t0 <= 3 * day)
        assertTrue(again.due - t0 >= day)
    }

    @Test
    fun `答啱一定升穩定度，答錯一定跌但永遠大過零`() {
        val prev = state(s = 10.0, last = t0, due = t0 + 10 * day)
        val now = t0 + 10 * day
        val right = Scheduler.next(prev, Scheduler.GOOD, now)
        val wrong = Scheduler.next(prev, Scheduler.AGAIN, now)
        assertTrue(right.stability > prev.stability, "答啱應該記得實咗")
        assertTrue(wrong.stability < prev.stability, "答錯唔可以令佢升")
        assertTrue(wrong.stability > 0.0)
        assertEquals(1, wrong.lapses - prev.lapses)
    }

    @Test
    fun `停咗一排返嚟答啱，得益大過準時答啱`() {
        val prev = state(s = 10.0, last = t0, due = t0 + 10 * day)
        val onTime = Scheduler.next(prev, Scheduler.GOOD, t0 + 10 * day)
        val late = Scheduler.next(prev, Scheduler.GOOD, t0 + 60 * day)
        assertTrue(
            late.stability > onTime.stability,
            "差啲唔記得先答啱，證明記憶更穩 —— 舊嘅 Leitner 完全睇唔到呢樣嘢"
        )
    }

    @Test
    fun `難度永遠夾喺 1 同 10 之間，連錯廿次都唔會爆`() {
        var st = Scheduler.next(null, Scheduler.AGAIN, t0)
        var now = t0
        repeat(20) {
            now += 2 * day
            st = Scheduler.next(st, Scheduler.AGAIN, now)
            assertTrue(st.difficulty in 1.0..10.0, "難度飛咗：${st.difficulty}")
            assertTrue(st.stability > 0.0 && st.stability.isFinite(), "穩定度爛咗：${st.stability}")
            assertTrue(st.interval >= 1.0, "間隔唔可以短過一日")
        }
        // 唔可以淨係斷言 1..10 —— `nextDifficulty` 最後一句本身就 coerceIn，
        // 嗰種寫法連 W[6] 設做 0 都照樣綠。要驗真係推得上去最難嗰邊。
        // 均值回歸令佢停喺 8.99（唔會真係去到 10），但一定要遠離舊參數嗰個 6.09 天花板
        assertTrue(st.difficulty > 8.5, "連錯廿次應該去到最難嗰邊，而家得 ${st.difficulty}")
        var up = st
        repeat(20) {
            now += (up.interval * day).toLong()
            up = Scheduler.next(up, Scheduler.EASY, now)
            assertTrue(up.difficulty in 1.0..10.0)
            assertTrue(up.interval <= 365.0, "間隔唔可以超過一年：${up.interval}")
        }
        assertTrue(up.difficulty < 4.0, "之後一路秒答，難度要跌返落嚟，而家係 ${up.difficulty}")
    }

    @Test
    fun `同一堂之內再答啱，唔會當多一次複習`() {
        val prev = state(s = 10.0, last = t0, due = t0 + 10 * day)
        val again = Scheduler.next(prev, Scheduler.GOOD, t0 + 60_000L)   // 一分鐘之後
        assertEquals(prev.stability, again.stability, 1e-9)
        assertEquals(prev.due, again.due)
        assertEquals(prev.reps + 1, again.reps, "次數照計，但係唔會當你記得實咗")
    }

    @Test
    fun `同一堂之內連錯兩次，淨係扣一次`() {
        val prev = state(s = 10.0, last = t0 - 10 * day, due = t0 - day)
        val first = Scheduler.next(prev, Scheduler.AGAIN, t0)
        assertEquals(prev.lapses + 1, first.lapses)
        // 答錯完即刻重做又錯：due 已經俾人推咗去將來，唔應該再扣多次
        val second = Scheduler.next(first, Scheduler.AGAIN, t0 + 30_000L)
        assertEquals(first.lapses, second.lapses)
        assertEquals(first.stability, second.stability, 1e-9)
        assertEquals(first.due, second.due)
    }

    @Test
    fun `部機時鐘校過（上次作答喺將來）唔會令排程變成只跌唔升`() {
        // 喺一部快咗嘅機整份備份、還原落正常時鐘嘅機：每一行嘅 last 都喺將來
        val future = state(s = 10.0, last = t0 + 30 * day, due = t0 + 40 * day)
        val ok = Scheduler.next(future, Scheduler.GOOD, t0)
        assertEquals(t0, ok.last, "順手將 last 拉返落現時鐘，下次就正返")
        assertEquals(future.stability, ok.stability, 1e-9)
        val wrong = Scheduler.next(future, Scheduler.AGAIN, t0)
        assertEquals(future.stability, wrong.stability, 1e-9, "時鐘唔對就唔好扣人穩定度")
        assertEquals(future.lapses, wrong.lapses)
    }

    @Test
    fun `答錯之後最遲三日再見 —— 打散都唔可以衝穿`() {
        val prev = state(s = 60.0, last = t0, due = t0 + 60 * day)
        repeat(20) { i ->
            val st = Scheduler.next(
                prev, Scheduler.AGAIN, t0 + 60 * day,
                targetRetention = 0.70, fuzz = Random(i)
            )
            assertTrue(st.interval <= 3.0, "答錯咗排到 ${st.interval} 日之後先見")
            assertTrue(st.interval >= 1.0)
        }
    }

    @Test
    fun `評分：答錯、露答案、慢、秒答`() {
        val base = 1000
        assertEquals(Scheduler.AGAIN, Scheduler.grade(ok = false, hintLevel = 0, perMs = 500, baseMs = base))
        assertEquals(Scheduler.AGAIN, Scheduler.grade(ok = true, hintLevel = 2, perMs = 500, baseMs = base))
        assertEquals(Scheduler.HARD, Scheduler.grade(ok = true, hintLevel = 1, perMs = 500, baseMs = base))
        assertEquals(Scheduler.HARD, Scheduler.grade(ok = true, hintLevel = 0, perMs = 2500, baseMs = base))
        assertEquals(Scheduler.EASY, Scheduler.grade(ok = true, hintLevel = 0, perMs = 600, baseMs = base))
        assertEquals(Scheduler.GOOD, Scheduler.grade(ok = true, hintLevel = 0, perMs = 1200, baseMs = base))
        // 未有基線就用預設值，唔會除到零
        assertEquals(
            Scheduler.GOOD,
            Scheduler.grade(ok = true, hintLevel = 0, perMs = Scheduler.DEFAULT_BASE_MS, baseMs = 0)
        )
    }

    @Test
    fun `反應時間基線：夾住上下限，一題超慢唔會搞爛佢`() {
        var base = Scheduler.updateBase(0, 900)
        assertEquals(900, base)
        base = Scheduler.updateBase(base, 900)
        assertEquals(900, base)
        val after = Scheduler.updateBase(base, 999_999)
        assertTrue(after < 3000, "一題去咗沖涼，個基線唔應該跟住飛：$after")
        assertTrue(Scheduler.updateBase(base, 1) >= 200)
    }

    @Test
    fun `自我校準：記得太好就拉長間隔，記唔住就縮短`() {
        val target = 0.90
        val n = Scheduler.CALIBRATE_MIN
        assertTrue(Scheduler.calibrate(1.0, (n * 0.95).toInt(), n, target) > 1.0)
        assertTrue(Scheduler.calibrate(1.0, (n * 0.80).toInt(), n, target) < 1.0)
        // 樣本唔夠就唔好郁
        assertEquals(1.0, Scheduler.calibrate(1.0, 10, n - 1, target))
        // 一次最多郁 ±15%，而且有上下限
        val jump = Scheduler.calibrate(1.0, n, n, target)
        assertTrue(jump <= 1.17, "一次唔可以跳咁多：$jump")
        assertEquals(Scheduler.MAX_MULTIPLIER, Scheduler.calibrate(2.0, n, n, target))
        assertEquals(Scheduler.MIN_MULTIPLIER, Scheduler.calibrate(0.5, 0, n, target))
    }

    @Test
    fun `間隔換返做錯字簿嗰五級，門檻同舊版一樣`() {
        assertEquals(0, Scheduler.boxOf(0.4))
        assertEquals(1, Scheduler.boxOf(1.0))
        assertEquals(1, Scheduler.boxOf(2.9))
        assertEquals(2, Scheduler.boxOf(3.0))
        assertEquals(3, Scheduler.boxOf(7.0))
        assertEquals(4, Scheduler.boxOf(21.0))
        assertEquals(4, Scheduler.boxOf(400.0))
    }

    private class Item(val name: String, val overdue: Double, val stability: Double)

    @Test
    fun `今日重溫：積壓最多佔三成，唔會一開波就撞埋最難嗰批`() {
        val normal = (1..20).map { Item("n$it", overdue = 1.0 + it * 0.1, stability = 10.0) }
        val backlog = (1..20).map { Item("b$it", overdue = 10.0 + it, stability = it.toDouble()) }
        val picked = Scheduler.pickDue(
            backlog + normal, cap = 10,
            overdueOf = { it.overdue }, stabilityOf = { it.stability }
        )
        assertEquals(10, picked.size)
        val fromBacklog = picked.count { it.name.startsWith("b") }
        assertEquals(3, fromBacklog, "積壓應該只佔三成")
        // 積壓桶入面先救最脆弱（穩定度最細）嗰啲
        assertEquals(listOf("b1", "b2", "b3"), picked.filter { it.name.startsWith("b") }.map { it.name })
        // 正常桶入面過期得最耐嗰啲行先
        assertEquals("n20", picked.first { it.name.startsWith("n") }.name)
    }

    @Test
    fun `今日重溫：正常嗰啲唔夠數就由積壓補返，反之亦然`() {
        val onlyBacklog = (1..5).map { Item("b$it", overdue = 20.0, stability = it.toDouble()) }
        assertEquals(5, Scheduler.pickDue(onlyBacklog, 10, { it.overdue }, { it.stability }).size)
        val onlyNormal = (1..5).map { Item("n$it", overdue = 1.5, stability = 3.0) }
        assertEquals(5, Scheduler.pickDue(onlyNormal, 10, { it.overdue }, { it.stability }).size)
        assertTrue(Scheduler.pickDue(emptyList<Item>(), 10, { it.overdue }, { it.stability }).isEmpty())
        assertTrue(Scheduler.pickDue(onlyNormal, 0, { it.overdue }, { it.stability }).isEmpty())
    }

    @Test
    fun `間隔打散：三日以上會散開，同一個 seed 出同一個結果`() {
        val prev = state(s = 30.0, last = t0, due = t0 + 30 * day)
        val a = Scheduler.next(prev, Scheduler.GOOD, t0 + 30 * day, fuzz = Random(7))
        val b = Scheduler.next(prev, Scheduler.GOOD, t0 + 30 * day, fuzz = Random(7))
        assertEquals(a.interval, b.interval, 1e-12)
        val c = Scheduler.next(prev, Scheduler.GOOD, t0 + 30 * day, fuzz = Random(9))
        assertFalse(a.interval == c.interval && a.interval > 3.0, "三日以上應該有得散")
    }

    @Test
    fun `碼長難啲：五碼字嘅起始難度高過兩碼字`() {
        val short = Scheduler.next(null, Scheduler.GOOD, t0, prior = (2 - 3) * 0.2)
        val long = Scheduler.next(null, Scheduler.GOOD, t0, prior = (5 - 3) * 0.2)
        assertTrue(long.difficulty > short.difficulty)
    }
}
