package com.cangjie.practice.data

import com.cangjie.practice.engine.Scheduler
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 進度庫入面同自適應排程有關嗰部分。
 *
 * 重點係幾樣「錯咗都唔會即刻見到」嘅嘢：`INSERT OR REPLACE` 會唔會靜靜雞抹走排程、
 * 錯字簿嗰個格數係咪真係由間隔推返、由舊版升級上嚟嗰次到期時間有冇郁過、
 * 同埋還原一個舊備份（冇排程嗰段）會唔會令成本簿一次過到期。
 */
class ProgressDbTest {

    @Test
    fun `failed external store callback rolls back all replacement SQL`() {
        progress.record(0x4E00, 5, false, 1000, false, "practice")
        val before = progress.exportAll()
        assertFailsWith<java.io.IOException> {
            progress.replaceAll(ProgressExport(emptyList(), emptyList(), emptyMap())) {
                throw java.io.IOException("settings persistence failed")
            }
        }
        assertEquals(before, progress.exportAll())
    }

    private lateinit var dir: File
    private lateinit var db: Db
    private lateinit var progress: ProgressDb

    @BeforeTest
    fun setUp() {
        dir = File.createTempFile("progress", "").let { it.delete(); it.mkdirs(); it }
        db = openProgressDb(File(dir, "progress.db"))
        progress = ProgressDb(db)
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun sched(cp: Int, gen: Int = 5): SchedRow? =
        progress.exportAll().sched.firstOrNull { it.kind == KIND_CHAR && it.key == cp.toString() && it.gen == gen }

    @Test
    fun `答一題就有排程，答啱嘅字唔會入錯字簿但係照樣排期`() {
        progress.record(cp = 0x65E5, gen = 5, ok = true, ms = 900, hinted = false, mode = "lesson", codeLen = 1)
        val row = assertNotNull(sched(0x65E5), "答完一題應該有排程")
        assertTrue(row.stability > 0)
        assertTrue(row.due > row.last, "到期時間要排喺將來")
        assertEquals(1, row.reps)
        assertEquals(0, row.lapses)
        // 一次就答啱、未錯過嘅字唔入錯字簿（同舊版行為一樣）
        assertTrue(progress.allMistakes(5).isEmpty())
    }

    @Test
    fun `答錯就入錯字簿，格數由間隔推返`() {
        progress.record(cp = 0x6708, gen = 5, ok = false, ms = 3000, hinted = false, mode = "practice", codeLen = 1)
        val row = assertNotNull(sched(0x6708))
        val mistake = progress.allMistakes(5).single()
        assertEquals(Scheduler.boxOf(row.intervalDays), mistake.box)
        assertEquals(row.due, mistake.due)
        assertEquals(1, mistake.wrong)
        assertEquals(1, row.lapses)
    }

    @Test
    fun `再答一次唔會抹走排程（INSERT OR REPLACE 要寫齊全部欄）`() {
        progress.record(cp = 0x91D1, gen = 5, ok = false, ms = 3000, hinted = false, mode = "practice", codeLen = 1)
        val first = assertNotNull(sched(0x91D1))
        progress.record(cp = 0x91D1, gen = 5, ok = true, ms = 700, hinted = false, mode = "practice", codeLen = 1)
        val second = assertNotNull(sched(0x91D1))
        assertEquals(first.born, second.born, "第一次見嗰個時間唔應該冧咗")
        assertEquals(2, second.reps)
        assertEquals(1, second.lapses, "失手次數要留得住")
        assertTrue(second.d > 0, "難度唔可以跌返做 0")
    }

    @Test
    fun `字根字形另外一條線，唔會同字撈亂`() {
        progress.recordGlyph("a0", ok = true, ms = 1500)
        val all = progress.exportAll().sched
        assertEquals(1, all.size)
        assertEquals(KIND_GLYPH, all.single().kind)
        assertEquals(0, all.single().gen, "字形唔分三代五代")
        assertTrue(progress.dueChars(5, 10).isEmpty(), "字形唔應該出喺字嘅重溫度")
    }

    @Test
    fun `到期先出，未到期唔出`() {
        val now = System.currentTimeMillis()
        insert(cp = 0x4E00, due = now - Scheduler.DAY_MS, ivlDays = 1.0)
        insert(cp = 0x4E8C, due = now + 5 * Scheduler.DAY_MS, ivlDays = 5.0)
        val due = progress.dueChars(5, 10, now)
        assertEquals(listOf(0x4E00), due)
    }

    @Test
    fun `積壓幾百個嗰陣，啱啱到期嗰啲一樣撈得返出嚟`() {
        val now = System.currentTimeMillis()
        // 兩年冇練：三百個過期好耐（過期十倍間隔以上）
        repeat(300) { i ->
            insert(cp = 0x4E00 + i, due = now - 200 * Scheduler.DAY_MS, ivlDays = 2.0)
        }
        // 加五個啱啱到期
        repeat(5) { i ->
            insert(cp = 0x9000 + i, due = now - 60_000L, ivlDays = 3.0)
        }
        val due = progress.dueChars(5, 10, now)
        assertEquals(10, due.size)
        val fresh = due.count { it >= 0x9000 }
        assertTrue(
            fresh >= 3,
            "積壓咁多個都要撈得返啱啱到期嗰啲出嚟，唔係一開波全部都係最難嗰批（而家得 $fresh 個）"
        )
    }

    @Test
    fun `由舊版升級：錯字簿轉做排程，到期時間一分鐘都唔郁`() {
        // 造一本舊錯字簿（1.11 或之前嘅樣：得 box／due，冇排程）
        val due = System.currentTimeMillis() + 3 * Scheduler.DAY_MS
        db.exec(
            "INSERT OR REPLACE INTO srs(cp,gen,box,due,wrong,right,last) VALUES(?,?,?,?,?,?,?)",
            0x6C34, 5, 2, due, 3, 1, System.currentTimeMillis()
        )
        progress.migrateAsync()
        val row = assertNotNull(sched(0x6C34), "升級之後應該有排程")
        assertEquals(due, row.due, "升級嗰日「待重溫」要同升級之前一樣")
        assertEquals(3.0, row.intervalDays, 0.001, "第三格 = 三日")
        assertEquals(4, row.reps)
        assertEquals(3, row.lapses)
        assertTrue(row.d > 500, "成日答錯嘅字，難度要高過預設")

        // 行第二次唔會再做一次（版本號守住）
        progress.migrateAsync()
        assertEquals(1, progress.exportAll().sched.size)
    }

    @Test
    fun `還原舊備份（冇排程嗰段）會由錯字簿砌返，唔會成本簿一次過到期`() {
        val due = System.currentTimeMillis() + 7 * Scheduler.DAY_MS
        val old = ProgressExport(
            attempts = emptyList(),
            srs = listOf(SrsRow(cp = 0x706B, gen = 5, box = 3, due = due, wrong = 1, right = 2, last = due - 7 * Scheduler.DAY_MS)),
            best = emptyMap()
            // sched 用預設值（空）—— 就係 1.11 或之前整嘅備份
        )
        progress.replaceAll(old)
        val row = assertNotNull(sched(0x706B))
        assertEquals(due, row.due)
        assertEquals(7.0, row.intervalDays, 0.001)
    }

    @Test
    fun `備份出到入返，排程一模一樣`() {
        progress.record(cp = 0x571F, gen = 5, ok = false, ms = 2000, hinted = false, mode = "practice", codeLen = 1)
        progress.record(cp = 0x571F, gen = 5, ok = true, ms = 600, hinted = false, mode = "practice", codeLen = 1)
        progress.recordGlyph("b19", ok = false, ms = 4000)
        val before = progress.exportAll()
        assertEquals(2, before.sched.size)

        progress.clearAll()
        assertTrue(progress.exportAll().sched.isEmpty())
        progress.replaceAll(before)
        assertEquals(before.sched, progress.exportAll().sched)
    }

    @Test
    fun `由錯字簿剔走一隻字，佢個排程都要清埋`() {
        progress.record(cp = 0x7AF9, gen = 5, ok = false, ms = 2000, hinted = false, mode = "practice", codeLen = 1)
        assertNotNull(sched(0x7AF9))
        progress.forget(0x7AF9, 5)
        assertNull(sched(0x7AF9), "唔清嘅話，剔走咗嘅字照樣會喺重溫度撞返出嚟")
        assertTrue(progress.allMistakes(5).isEmpty())
    }

    @Test
    fun `今日學咗幾多隻新字：只計課程，玩生存挑戰唔會食晒配額`() {
        assertEquals(0, progress.newTodayCount(5))
        progress.record(cp = 0x4EBA, gen = 5, ok = true, ms = 800, hinted = false, mode = "lesson", codeLen = 1)
        progress.record(cp = 0x5FC3, gen = 5, ok = true, ms = 800, hinted = false, mode = "lesson", codeLen = 1)
        assertEquals(2, progress.newTodayCount(5))
        // 同一隻字答多次唔會當多咗一隻新字
        progress.record(cp = 0x4EBA, gen = 5, ok = true, ms = 800, hinted = false, mode = "lesson", codeLen = 1)
        assertEquals(2, progress.newTodayCount(5))
        assertEquals(0, progress.newTodayCount(3), "三代同五代分開計")
        // 生存挑戰撞到十隻生字，唔應該令課程「今日配額用晒」
        repeat(10) { i ->
            progress.record(
                cp = 0x8000 + i, gen = 5, ok = true, ms = 900,
                hinted = false, mode = "survival", codeLen = 3
            )
        }
        assertEquals(2, progress.newTodayCount(5), "課程配額唔應該俾第啲模式食走")
    }

    @Test
    fun `校準：儲夠五十次隔日複習就調間隔倍數，計數器歸零`() {
        val start = System.currentTimeMillis() - 100L * Scheduler.DAY_MS
        // 六十隻字，每隻隔兩日答啱多一次（第一次唔算複習，所以有六十次複習）
        repeat(60) { i ->
            val cp = 0x5000 + i
            progress.record(cp, 5, true, 1200, false, "practice", hintLevel = 0, codeLen = 2, now = start)
            progress.record(
                cp, 5, true, 1200, false, "practice",
                hintLevel = 0, codeLen = 2, now = start + 2 * Scheduler.DAY_MS
            )
        }
        val stat = progress.retentionStat()
        assertEquals(100, stat.measured, "全部答啱，實測保留率就係一百")
        assertTrue(stat.multiplier > 100, "記得咁好就應該拉長間隔，而家係 ×${stat.multiplier / 100.0}")
        assertTrue(stat.samples < Scheduler.CALIBRATE_MIN, "校準完個計數器要歸零，而家仲有 ${stat.samples}")
    }

    @Test
    fun `校準：用咗提示但係答啱（HARD）唔算失手`() {
        val start = System.currentTimeMillis() - 100L * Scheduler.DAY_MS
        repeat(60) { i ->
            val cp = 0x5200 + i
            progress.record(cp, 5, true, 1200, false, "practice", hintLevel = 0, codeLen = 2, now = start)
            // hintLevel 1 = 淨係顯示咗碼長，評分 HARD —— 佢仍然係「記得返」
            progress.record(
                cp, 5, true, 1200, true, "practice",
                hintLevel = 1, codeLen = 2, now = start + 2 * Scheduler.DAY_MS
            )
        }
        val stat = progress.retentionStat()
        assertEquals(
            100, stat.measured,
            "HARD 當失手嘅話，個倍數會一路沉到落限 0.5，畫面永遠寫住「追唔到目標」"
        )
    }

    @Test
    fun `校準狀態入埋備份，還原之後換咗一套就要跟住換`() {
        progress.record(cp = 0x6C5F, gen = 5, ok = true, ms = 1000, hinted = false, mode = "practice", codeLen = 2)
        val before = progress.exportAll()
        assertTrue(before.schedMeta.isNotEmpty(), "反應時間基線要入得備份")
        progress.clearAll()
        assertTrue(progress.exportAll().schedMeta.isEmpty())
        progress.replaceAll(before)
        assertEquals(before.schedMeta, progress.exportAll().schedMeta)
    }

    @Test
    fun `反應時間基線逐個碼長分開 —— 一碼字唔會永遠判「慢」`() {
        // 五碼字（每碼快）同一碼字（每碼慢，因為要諗）各自建立基線
        repeat(6) { i ->
            progress.record(0x6A5F + i, 5, true, 2500, false, "practice", hintLevel = 0, codeLen = 5)
            progress.record(0x65E5 + i, 5, true, 1400, false, "practice", hintLevel = 0, codeLen = 1)
        }
        val meta = progress.exportAll().schedMeta
        val short0 = meta["base0-1"]
        val long0 = meta["base0-5"]
        assertNotNull(short0, "一碼字要有自己嘅基線")
        assertNotNull(long0, "五碼字要有自己嘅基線")
        assertTrue(short0 > long0, "一碼字每碼本來就慢過五碼字，兩條線唔可以撈埋一齊")
    }

    @Test
    fun `進度頁嗰兩個數：待重溫同已掌握`() {
        val now = System.currentTimeMillis()
        insert(cp = 0x5B57, due = now - 1000, ivlDays = 2.0)
        insert(cp = 0x6BCD, due = now + 30 * Scheduler.DAY_MS, ivlDays = 30.0)
        val s = progress.summary(5)
        assertEquals(1, s.dueCount)
        assertEquals(1, s.learned, "間隔行到廿一日以上先算掌握")
    }

    /** 直接塞一行排程入去（測試要指定到期時間，唔想靠真係答題）。 */
    private fun insert(cp: Int, due: Long, ivlDays: Double, gen: Int = 5) {
        db.exec(
            "INSERT OR REPLACE INTO sched(kind,key,gen,s,d,due,last,reps,lapses,ivl,born) " +
                "VALUES(?,?,?,?,?,?,?,?,?,?,?)",
            KIND_CHAR, cp.toString(), gen, (ivlDays * 100).toInt(), 500,
            due, due - (ivlDays * Scheduler.DAY_MS).toLong(), 1, 0, (ivlDays * 100).toInt(), 0L
        )
    }
}
