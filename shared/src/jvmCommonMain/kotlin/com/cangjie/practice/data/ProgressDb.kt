package com.cangjie.practice.data

import com.cangjie.practice.engine.SchedState
import com.cangjie.practice.engine.Scheduler
import com.cangjie.practice.platform.appDataDir
import com.cangjie.practice.platform.sqliteDriver
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class DayStat(val day: String, val total: Int, val correct: Int, val avgMs: Int)

/** 一次作答。備份／還原用（見 [Backup]）。 */
data class AttemptRow(
    val ts: Long, val day: String, val cp: Int, val gen: Int,
    val ok: Boolean, val ms: Int, val hint: Boolean, val mode: String
)

/** 錯字簿一行。 */
data class SrsRow(
    val cp: Int, val gen: Int, val box: Int, val due: Long,
    val wrong: Int, val right: Int, val last: Long
)

/**
 * 自適應排程一行 —— 一隻字，或者一個字根字形。
 *
 * [s]（穩定度）、[d]（難度）、[ivl]（上次排嘅間隔）都係 **×100 存整數**：
 * `Db.Row` 得 `int()`／`long()`／`str()`，`bindAll` 亦冇 `is Double` 分支
 * （見 [Db]），傳個 Double 落去會靜靜雞變咗存字串。
 */
data class SchedRow(
    /** [KIND_CHAR] 字、[KIND_GLYPH] 字根字形。 */
    val kind: Int,
    /** 字就係碼位嘅十進位；字形就係 `QuizGlyph.id`（"a0"、"b19"）。 */
    val key: String,
    /** 3 或者 5；字形唔分代，一律 0。 */
    val gen: Int,
    val s: Int, val d: Int,
    val due: Long, val last: Long,
    val reps: Int, val lapses: Int, val ivl: Int,
    /** 第一次見呢個項目嗰陣（毫秒）。用嚟數「今日學咗幾多隻新字」。 */
    val born: Long
) {
    val stability: Double get() = s / 100.0
    val intervalDays: Double get() = ivl / 100.0
}

/** 成份學習資料。 */
data class ProgressExport(
    val attempts: List<AttemptRow>,
    val srs: List<SrsRow>,
    val best: Map<String, Int>,
    /** 自適應排程。舊備份冇呢段，所以一定要有預設值。 */
    val sched: List<SchedRow> = emptyList(),
    /** 排程器校準出嚟嗰幾個純量（間隔倍數、反應時間基線…）。 */
    val schedMeta: Map<String, Int> = emptyMap()
)
data class MistakeRow(val cp: Int, val gen: Int, val wrong: Int, val right: Int, val box: Int, val due: Long)
data class Summary(
    val total: Int, val correct: Int, val streak: Int, val days: Int,
    val avgMs: Int, val bestCpm: Int, val dueCount: Int, val learned: Int
)

/**
 * 自適應排程嘅校準狀況，畀進度頁／設定頁顯示。
 *
 * 排程器唔應該係個黑箱：用家見到「目標九成、實測八成四、系統已經將間隔縮到 0.78 倍」
 * 先會信佢，我哋自己 debug 都靠呢幾個數。
 */
data class RetentionStat(val measured: Int, val samples: Int, val multiplier: Int)

/** 排程項目嘅種類。 */
const val KIND_CHAR = 0
const val KIND_GLYPH = 1

/** 使用者練習紀錄：每次作答、錯字簿，同埋自適應重溫嘅排程（見 [Scheduler]）。 */
class ProgressDb(private val db: Db = openProgressDb()) {

    /**
     * SimpleDateFormat 唔係 thread-safe：作答紀錄喺寫入線度用，進度頁同時喺 IO 線度用，
     * 撞埋一齊會格式化出一個亂嘅日子。所以一律經 [day] 攞住鎖先用。
     */
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun day(date: Any): String = synchronized(dayFmt) { dayFmt.format(date) }
    private fun today() = day(System.currentTimeMillis())

    /**
     * 目標保留率（0–1）。`Prefs` 係 Compose state，所以 `AppViewModel` 喺主執行緒讀咗個值，
     * 再喺寫入線度（寫入前）寫落嚟。
     */
    @Volatile
    var targetRetention: Double = 0.90

    /**
     * 記低一次作答。一次過寫 attempts、srs 同 sched 三張表，所以包埋喺同一個 transaction
     * —— 唔係嘅話每答一個字就 fsync 幾次，打得快嗰陣會頂住。
     *
     * @param hinted 有冇用過提示（錯字簿嘅舊定義：用過提示就當未識）。
     * @param hintLevel 用到第幾級提示；-1 就由 [hinted] 推（挑戰、小遊戲嗰啲冇分級）。
     * @param codeLen 個碼幾多位，用嚟將答題時間換算做「每碼幾多毫秒」；0 = 唔知。
     * @param now 幾時答。淨係測試先會傳（要造一段跨日嘅歷史出嚟）。
     */
    fun record(
        cp: Int, gen: Int, ok: Boolean, ms: Int, hinted: Boolean, mode: String,
        hintLevel: Int = -1, codeLen: Int = 0,
        now: Long = System.currentTimeMillis()
    ) {
        db.transaction { recordLocked(cp, gen, ok, ms, hinted, mode, hintLevel, codeLen, now) }
    }

    private fun recordLocked(
        cp: Int, gen: Int, ok: Boolean, ms: Int, hinted: Boolean, mode: String,
        hintLevel: Int, codeLen: Int, now: Long
    ) {
        db.exec(
            "INSERT INTO attempts(ts,day,cp,gen,ok,ms,hint,mode) VALUES(?,?,?,?,?,?,?,?)",
            now, day(now), cp, gen, if (ok) 1 else 0, ms, if (hinted) 1 else 0, mode
        )

        val level = if (hintLevel >= 0) hintLevel else if (hinted) 2 else 0
        val state = schedLocked(
            kind = KIND_CHAR, key = cp.toString(), gen = gen, ok = ok, ms = ms,
            hintLevel = level, codeLen = codeLen, now = now
        )

        val cur = db.first("SELECT wrong,right FROM srs WHERE cp=? AND gen=?", cp, gen) {
            it.int(0) to it.int(1)
        }
        var wrong = cur?.first ?: 0
        var right = cur?.second ?: 0
        val exists = cur != null

        val success = ok && !hinted
        if (success) right++ else wrong++
        // 從未答錯過又一次答對的字，不必收進錯字簿
        if (!exists && success) return

        // 格數同到期時間一律由排程器嗰個間隔推返（見 [Scheduler.boxOf]）——
        // 錯字簿由「五格固定間隔」變成「穩定度五級」，畫面同啲數照舊對得住。
        db.exec(
            "INSERT OR REPLACE INTO srs(cp,gen,box,due,wrong,right,last) VALUES(?,?,?,?,?,?,?)",
            cp, gen, Scheduler.boxOf(state.interval), state.due, wrong, right, now
        )
    }

    /**
     * 字根測驗答完一題。字形唔分三代五代，所以 `gen` 一律 0。
     *
     * 字根測驗以前完全冇寫落資料庫（淨係記個最佳連勝），所以「由字根開始」嘅課程
     * 要翻叮你記唔實嘅字形，就要由呢度開始收料。
     */
    fun recordGlyph(id: String, ok: Boolean, ms: Int, now: Long = System.currentTimeMillis()) {
        db.transaction {
            schedLocked(KIND_GLYPH, id, 0, ok, ms, hintLevel = 0, codeLen = 1, now = now)
        }
    }

    // ---------------------------------------------------------------- 自適應排程

    /**
     * 更新一個項目嘅排程。**一定要喺 transaction 入面叫**（見 [record]）。
     *
     * `INSERT OR REPLACE` 係「刪咗舊行再插新行」，所以每次都要寫齊全部欄 ——
     * 漏一個欄就會靜靜雞跌返 DEFAULT，成個記憶狀態冇咗。
     * （亦唔可以用 UPSERT：minSdk 24 即係 Android 7 嘅 SQLite 3.9，冇 `ON CONFLICT DO UPDATE`。）
     */
    private fun schedLocked(
        kind: Int, key: String, gen: Int, ok: Boolean, ms: Int,
        hintLevel: Int, codeLen: Int, now: Long
    ): SchedState {
        val prev = loadSchedLocked(kind, key, gen)
        val per = if (codeLen > 0) ms / codeLen else ms
        val base = metaInt(baseKey(kind, codeLen), 0)
        val grade = Scheduler.grade(ok, hintLevel, per, base)

        // 只有「隔咗一日以上」嗰啲先計得上係複習，先至用嚟校準（見 [Scheduler.calibrate]）
        if (prev != null && now - prev.last >= Scheduler.DAY_MS) {
            tallyLocked(kind, grade)
        }

        val state = Scheduler.next(
            prev = prev?.toState(),
            grade = grade,
            now = now,
            targetRetention = targetRetention,
            multiplier = multiplierOf(kind),
            prior = if (codeLen > 0) (codeLen - 3) * 0.2 else 0.0
        )

        db.exec(
            "INSERT OR REPLACE INTO sched(kind,key,gen,s,d,due,last,reps,lapses,ivl,born) " +
                "VALUES(?,?,?,?,?,?,?,?,?,?,?)",
            kind, key, gen,
            (state.stability * 100).toInt(), (state.difficulty * 100).toInt(),
            state.due, state.last, state.reps, state.lapses,
            (state.interval * 100).toInt(), prev?.born ?: now
        )

        // 反應時間基線：淨係收「冇睇提示又答啱」嗰啲，唔係一去沖個涼返嚟就搞爛個基線
        if (ok && hintLevel == 0) db.exec(
            "INSERT OR REPLACE INTO sched_meta(k,v) VALUES(?,?)",
            baseKey(kind, codeLen), Scheduler.updateBase(base, per)
        )
        return state
    }

    private fun loadSchedLocked(kind: Int, key: String, gen: Int): SchedRow? = db.first(
        "SELECT kind,key,gen,s,d,due,last,reps,lapses,ivl,born FROM sched WHERE kind=? AND key=? AND gen=?",
        kind, key, gen
    ) { rowToSched(it) }

    private fun rowToSched(r: Db.Row) = SchedRow(
        r.int(0), r.str(1), r.int(2), r.int(3), r.int(4),
        r.long(5), r.long(6), r.int(7), r.int(8), r.int(9), r.long(10)
    )

    private fun SchedRow.toState() = SchedState(
        stability = s / 100.0, difficulty = d / 100.0, due = due, last = last,
        reps = reps, lapses = lapses, interval = ivl / 100.0
    )

    /**
     * 校準用嘅計數。每儲夠 [Scheduler.CALIBRATE_MIN] 次複習就調一次全域間隔倍數，
     * 然後計數歸零 —— 所以個倍數永遠跟緊你**最近**嘅表現，唔會俾半年前嘅數據拖住。
     */
    private fun tallyLocked(kind: Int, grade: Int) {
        val n = metaInt(calN(kind), 0) + 1
        // 「記得返」＝ 唔係答錯。用咗提示或者慢咗（HARD）都係答啱嘅一種 ——
        // 當佢失手嘅話，量緊嘅嘢就同排程器追緊嗰個保留率唔同一件事，
        // 個倍數會一路沉到落限 0.5 卡死，而畫面永遠寫住「實測 85%，追唔到 90%」。
        val ok = metaInt(calOk(kind), 0) + if (grade > Scheduler.AGAIN) 1 else 0
        if (n >= Scheduler.CALIBRATE_MIN) {
            val m = Scheduler.calibrate(multiplierOf(kind), ok, n, targetRetention)
            putMetaLocked(multKey(kind), (m * 1000).toInt())
            putMetaLocked(measuredKey(kind), if (n == 0) 0 else ok * 100 / n)
            putMetaLocked(calN(kind), 0)
            putMetaLocked(calOk(kind), 0)
        } else {
            putMetaLocked(calN(kind), n)
            putMetaLocked(calOk(kind), ok)
        }
    }

    private fun multiplierOf(kind: Int): Double =
        (metaInt(multKey(kind), 1000) / 1000.0)
            .coerceIn(Scheduler.MIN_MULTIPLIER, Scheduler.MAX_MULTIPLIER)

    /**
     * 反應時間基線嘅 key。**逐個碼長分開存**：作答時間包住「諗個碼」嗰段固定開銷，
     * 除以碼長只係部分修正 —— 一碼字（日、月）除完仲係成秒，五碼字除完得四百幾毫秒。
     * 共用一個基線嘅話，短碼字每次都判 HARD、長碼字每次都判 EASY，
     * 同「五碼難過兩碼」嗰個難度先驗啱啱相反。
     */
    private fun baseKey(kind: Int, codeLen: Int) = "base$kind-${codeLen.coerceIn(0, 9)}"
    private fun multKey(kind: Int) = "mult$kind"
    private fun calN(kind: Int) = "caln$kind"
    private fun calOk(kind: Int) = "calok$kind"
    private fun measuredKey(kind: Int) = "meas$kind"

    private fun metaInt(key: String, def: Int): Int =
        db.first("SELECT v FROM sched_meta WHERE k=?", key) { it.int(0) } ?: def

    private fun putMetaLocked(key: String, value: Int) {
        db.exec("INSERT OR REPLACE INTO sched_meta(k,v) VALUES(?,?)", key, value)
    }

    /** 排程器校準到邊。[RetentionStat.measured] 未夠樣本就係 0。 */
    fun retentionStat(kind: Int = KIND_CHAR): RetentionStat = RetentionStat(
        measured = metaInt(measuredKey(kind), 0),
        samples = metaInt(calN(kind), 0),
        multiplier = metaInt(multKey(kind), 1000) / 10
    )

    /**
     * 今日應該重溫邊啲字。
     *
     * 攞多幾倍到期嘅返嚟，再交俾 [Scheduler.pickDue] 分「啱啱到期」同「積壓」兩桶揀 ——
     * 就咁 `ORDER BY due` 嘅話，停練一個月返嚟就會由最舊（即係最難、最脆弱）嗰批
     * 一次過撞埋嚟，一開波連環答錯。
     */
    fun dueChars(gen: Int, cap: Int, now: Long = System.currentTimeMillis()): List<Int> =
        pickDueRows(KIND_CHAR, gen, cap, now).mapNotNull { it.key.toIntOrNull() }

    /** 今日應該重溫邊啲字根字形（課程嘅字根測驗用）。 */
    fun dueGlyphs(cap: Int, now: Long = System.currentTimeMillis()): List<String> =
        pickDueRows(KIND_GLYPH, 0, cap, now).map { it.key }

    private fun pickDueRows(kind: Int, gen: Int, cap: Int, now: Long): List<SchedRow> {
        if (cap <= 0) return emptyList()
        val take = (cap * 4).coerceIn(20, 400)
        val cols = "kind,key,gen,s,d,due,last,reps,lapses,ivl,born"
        /*
         * 兩頭都要攞。淨係 `ORDER BY due LIMIT n` 嘅話，積壓幾千個嗰陣攞返嚟嗰批
         * 全部都係過期最耐（即係最難、最脆弱）嗰啲，[Scheduler.pickDue] 個
         * 「啱啱到期」桶永遠係空 —— 分桶就白做咗，一開波照樣連環答錯。
         */
        val oldest = db.rows(
            "SELECT $cols FROM sched WHERE kind=? AND gen=? AND due<=? ORDER BY due LIMIT ?",
            kind, gen, now, take
        ) { rowToSched(it) }
        val newest = db.rows(
            "SELECT $cols FROM sched WHERE kind=? AND gen=? AND due<=? ORDER BY due DESC LIMIT ?",
            kind, gen, now, take
        ) { rowToSched(it) }
        return Scheduler.pickDue(
            (oldest + newest).distinctBy { it.key }, cap,
            overdueOf = { overdueOf(it, now) },
            stabilityOf = { it.stability }
        )
    }

    /** 過期咗幾多倍（隔咗幾耐 ÷ 上次排嘅間隔）。未排過間隔就當啱啱到期。 */
    private fun overdueOf(row: SchedRow, now: Long): Double {
        if (row.ivl <= 0) return 1.0
        val elapsed = (now - row.last).coerceAtLeast(0L).toDouble() / Scheduler.DAY_MS
        return elapsed / row.intervalDays
    }

    /** 呢批字嘅排程狀態（課程要知邊幾隻已經練到識）。 */
    fun schedOf(cps: List<Int>, gen: Int): Map<Int, SchedRow> {
        if (cps.isEmpty()) return emptyMap()
        val out = HashMap<Int, SchedRow>(cps.size)
        cps.chunked(400).forEach { chunk ->
            db.rows(
                "SELECT kind,key,gen,s,d,due,last,reps,lapses,ivl,born FROM sched " +
                    "WHERE kind=$KIND_CHAR AND gen=? AND key IN (${chunk.joinToString(",") { "'$it'" }})",
                gen
            ) { rowToSched(it) }.forEach { row -> row.key.toIntOrNull()?.let { out[it] = row } }
        }
        return out
    }

    /**
     * 今日課程教咗幾多隻新字（每日新字上限要用）。
     *
     * **只計課程嗰邊出嘅字**：`born` 係「第一次見呢隻字」嘅時間，而六個模式（練習、挑戰、
     * 生存、文章、重溫、課程）全部行同一個 [record]。唔篩模式嘅話，開 app 先玩一局生存挑戰
     * 撞到十隻未見過嘅字，跟住入課程就會「今日配額用晒」，一隻新字都唔教。
     */
    fun newTodayCount(gen: Int, mode: String = "lesson"): Int = db.int(
        // `a.ts = s.born` ＝「第一次見呢隻字，就係課程呢一次作答」。冇呢句嘅話，
        // 今日喺練習頁撞過嘅字，之後俾課程攞去做填充題都會計入配額（課程嗰邊
        // 補位係用「以前見過」嚟揀字），第二節開始就會提早冇新字教。
        "SELECT COUNT(DISTINCT a.cp) FROM attempts a JOIN sched s " +
            "ON s.kind=? AND s.gen=a.gen AND s.key=CAST(a.cp AS TEXT) " +
            "WHERE a.day=? AND a.gen=? AND a.mode=? AND a.ts=s.born AND s.born>=?",
        KIND_CHAR, today(), gen, mode, startOfToday()
    )

    private fun startOfToday(): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    // ---------------------------------------------------------------- 錯字簿

    fun allMistakes(gen: Int, limit: Int = 500): List<MistakeRow> = db.rows(
        "SELECT cp,gen,wrong,right,box,due FROM srs WHERE gen=? AND wrong>0 ORDER BY wrong DESC, box LIMIT ?",
        gen, limit
    ) { MistakeRow(it.int(0), it.int(1), it.int(2), it.int(3), it.int(4), it.long(5)) }

    /** 由錯字簿剔走一隻字：連佢嘅排程一齊清，唔係重溫度仲會撞返佢出嚟。 */
    fun forget(cp: Int, gen: Int) {
        db.transaction {
            db.exec("DELETE FROM srs WHERE cp=? AND gen=?", cp, gen)
            db.exec("DELETE FROM sched WHERE kind=? AND key=? AND gen=?", KIND_CHAR, cp.toString(), gen)
        }
    }

    fun dailyStats(limit: Int = 30): List<DayStat> = db.rows(
        "SELECT day, COUNT(*), SUM(ok), AVG(ms) FROM attempts GROUP BY day ORDER BY day DESC LIMIT ?",
        limit
    ) { DayStat(it.str(0), it.int(1), it.int(2), it.int(3)) }.reversed()

    fun recordBest(key: String, value: Int) {
        if (value <= 0) return
        // Compare and update in one SQLite statement. Separate SELECT/INSERT calls
        // let another window write a higher score between the two operations.
        db.exec(
            "INSERT OR REPLACE INTO best(k,v) VALUES(?,MAX(?,COALESCE((SELECT v FROM best WHERE k=?),0)))",
            key, value, key
        )
    }

    fun best(key: String): Int = db.int("SELECT v FROM best WHERE k=?", key)

    /** 一次過攞曬所有最佳紀錄（挑戰頁要幾個，逐個查即係幾次查詢）。 */
    fun allBests(): Map<String, Int> =
        db.rows("SELECT k,v FROM best") { it.str(0) to it.int(1) }.toMap()

    /**
     * 進度頁嗰幾個數。[gen] 係「待重溫」同「已掌握」嗰代 —— 排程係逐代分開記嘅，
     * 進度頁嘅數同「重溫 N 個」都只係計而家嗰代；以前呢兩個數兩代一齊計，
     * 掣上面寫住要重溫幾個，撳入去出嘅數對唔上。
     *
     * 「待重溫」而家係**所有到期嘅字**（唔淨係答錯過嗰啲），「已掌握」係間隔行到 21 日以上。
     */
    fun summary(gen: Int): Summary {
        val agg = db.first("SELECT COUNT(*), COALESCE(SUM(ok),0), COALESCE(AVG(ms),0) FROM attempts") {
            Triple(it.int(0), it.int(1), it.int(2))
        } ?: Triple(0, 0, 0)
        val days = db.rows("SELECT DISTINCT day FROM attempts ORDER BY day DESC") { it.str(0) }
        val due = db.int(
            "SELECT COUNT(*) FROM sched WHERE kind=? AND gen=? AND due<=?",
            KIND_CHAR, gen, System.currentTimeMillis()
        )
        val learned = db.int(
            "SELECT COUNT(*) FROM sched WHERE kind=? AND gen=? AND ivl>=2100", KIND_CHAR, gen
        )
        return Summary(
            agg.first, agg.second, streakOf(days), days.size, agg.third,
            best("cpm"), due, learned
        )
    }

    private fun streakOf(daysDesc: List<String>): Int {
        if (daysDesc.isEmpty()) return 0
        val cal = Calendar.getInstance()
        val todayStr = day(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = day(cal.time)
        if (daysDesc[0] != todayStr && daysDesc[0] != yesterday) return 0
        var streak = 0
        val c = Calendar.getInstance()
        if (daysDesc[0] == yesterday) c.add(Calendar.DAY_OF_YEAR, -1)
        for (d in daysDesc) {
            if (d == day(c.time)) { streak++; c.add(Calendar.DAY_OF_YEAR, -1) } else break
        }
        return streak
    }

    fun todayCount(): Int = db.int("SELECT COUNT(*) FROM attempts WHERE day=?", today())

    fun clearAll() {
        db.transaction {
            db.exec("DELETE FROM attempts")
            db.exec("DELETE FROM srs")
            db.exec("DELETE FROM best")
            db.exec("DELETE FROM sched")
            db.exec("DELETE FROM sched_meta")
        }
    }

    /** 成份學習資料倒出嚟做備份。 */
    fun exportAll(): ProgressExport = db.transaction {
        ProgressExport(
            attempts = db.rows("SELECT ts,day,cp,gen,ok,ms,hint,mode FROM attempts ORDER BY ts") {
                AttemptRow(
                    it.long(0), it.str(1), it.int(2), it.int(3),
                    it.int(4) != 0, it.int(5), it.int(6) != 0, it.str(7)
                )
            },
            srs = db.rows("SELECT cp,gen,box,due,wrong,right,last FROM srs ORDER BY cp,gen") {
                SrsRow(it.int(0), it.int(1), it.int(2), it.long(3), it.int(4), it.int(5), it.long(6))
            },
            best = db.rows("SELECT k,v FROM best") { it.str(0) to it.int(1) }.toMap(),
            sched = db.rows(
                "SELECT kind,key,gen,s,d,due,last,reps,lapses,ivl,born FROM sched ORDER BY kind,key,gen"
            ) { rowToSched(it) },
            schedMeta = db.rows("SELECT k,v FROM sched_meta ORDER BY k") { it.str(0) to it.int(1) }.toMap()
        )
    }

    /**
     * 還原備份：成份學習資料一次過換走。
     *
     * 包晒喺同一個 transaction —— 中途出事（無位、熄機）就成個 rollback，
     * 唔會出現「舊嘢刪咗、新嘢又入唔到」嗰種爛咗一半嘅狀態。
     *
     * 還原一個舊版（1.11 或以前）嘅備份會冇 `#sched` 段，噉就由錯字簿重新砌返
     * 一份排程出嚟（[backfillLocked]），唔會變成「成本簿一次過到期」。
     */
    fun replaceAll(data: ProgressExport, beforeCommit: () -> Unit = {}) {
        db.transaction {
            db.exec("DELETE FROM attempts")
            db.exec("DELETE FROM srs")
            db.exec("DELETE FROM best")
            db.exec("DELETE FROM sched")
            // 校準狀態（間隔倍數、反應時間基線）一定要跟住換 —— 唔清嘅話，
            // 還原完就會用緊上一套資料校出嚟嘅倍數去排新（舊）嗰批字
            db.exec("DELETE FROM sched_meta")
            data.attempts.forEach {
                db.exec(
                    "INSERT INTO attempts(ts,day,cp,gen,ok,ms,hint,mode) VALUES(?,?,?,?,?,?,?,?)",
                    it.ts, it.day, it.cp, it.gen, if (it.ok) 1 else 0, it.ms,
                    if (it.hint) 1 else 0, it.mode
                )
            }
            data.srs.forEach {
                db.exec(
                    "INSERT OR REPLACE INTO srs(cp,gen,box,due,wrong,right,last) VALUES(?,?,?,?,?,?,?)",
                    it.cp, it.gen, it.box, it.due, it.wrong, it.right, it.last
                )
            }
            data.best.forEach { (k, v) ->
                db.exec("INSERT OR REPLACE INTO best(k,v) VALUES(?,?)", k, v)
            }
            data.sched.forEach { insertSchedLocked(it) }
            data.schedMeta.forEach { (k, v) -> putMetaLocked(k, v) }
            // 無論份備份有冇排程都補一次：[backfillLocked] 本身會跳過已經有排程嗰啲字，
            // 而「有錯字簿條目、但係冇排程」呢種組合真係出得到 —— 用 1.12 行過，
            // 裝返 1.11 答錯幾隻字（嗰個版本唔識寫 sched），再升返上嚟，
            // `migrateAsync` 見到版本號已經係 1 就唔會再做，嗰批字就永遠唔會排期。
            backfillLocked()
            // Settings live in a separate store. Let restore persist them only after all SQL
            // writes succeed; a settings failure must roll the SQL transaction back too.
            beforeCommit()
        }
    }

    private fun insertSchedLocked(r: SchedRow) {
        db.exec(
            "INSERT OR REPLACE INTO sched(kind,key,gen,s,d,due,last,reps,lapses,ivl,born) " +
                "VALUES(?,?,?,?,?,?,?,?,?,?,?)",
            r.kind, r.key, r.gen, r.s, r.d, r.due, r.last, r.reps, r.lapses, r.ivl, r.born
        )
    }

    // ---------------------------------------------------------------- 升級

    /**
     * 由舊版升級上嚟嗰次：將錯字簿轉做自適應排程。
     *
     * **唔可以喺 [openProgressDb] 度做** —— 開庫要快，掃成本錯字簿就另開呢個 method，
     * 由 `AppViewModel` 喺寫入線度叫一次。行完就寫 `PRAGMA user_version=1`，之後唔會再行。
     *
     * 版本號用 `user_version` 而唔係借 `best` 表做記號：`best` 會俾「清除所有學習資料」
     * 清走、亦會俾還原備份覆蓋，噉樣個 schema 版本就會倒退。
     */
    fun migrateAsync() {
        if (db.int("PRAGMA user_version") >= SCHEMA_VERSION) return
        db.transaction {
            backfillLocked()
            db.exec("PRAGMA user_version=$SCHEMA_VERSION")
        }
    }

    /**
     * 由 `srs` 每一行砌一行 `sched`。**到期時間原封不動照搬**，所以升級嗰日
     * 「待重溫」同升級之前一樣，唔會突然彈一大堆嘢出嚟；要到答完第一次先行新公式。
     *
     * 只由錯字簿砌，唔掃 `attempts`：練過幾萬隻字嘅人，一次過將全部字當成「要排程」
     * 就會變成幾千個到期項目。冇入錯字簿嗰啲字係「一次就答啱、未錯過」嗰批，
     * 下次練到佢自然會入表。
     */
    private fun backfillLocked() {
        val rows = db.rows("SELECT cp,gen,box,due,wrong,right,last FROM srs") {
            SrsRow(it.int(0), it.int(1), it.int(2), it.long(3), it.int(4), it.int(5), it.long(6))
        }
        rows.forEach { r ->
            if (loadSchedLocked(KIND_CHAR, r.cp.toString(), r.gen) != null) return@forEach
            val days = BOX_DAYS.getOrElse(r.box) { 0.4 }
            val d = (4.0 + 6.0 * r.wrong / (r.wrong + r.right + 1)).coerceIn(1.0, 10.0)
            insertSchedLocked(
                SchedRow(
                    kind = KIND_CHAR, key = r.cp.toString(), gen = r.gen,
                    s = (days * 100).toInt(), d = (d * 100).toInt(),
                    due = r.due, last = r.last,
                    reps = r.wrong + r.right, lapses = r.wrong,
                    ivl = (days * 100).toInt(), born = r.last
                )
            )
        }
    }

    companion object {
        /** 改咗 schema 或者要再做一次 backfill 就加呢個數。 */
        const val SCHEMA_VERSION = 1

        /**
         * 舊嘅 Leitner 五格間隔（日）。而家淨係用嚟將舊錯字簿換算做穩定度，
         * 唔再係出題嘅間隔 —— 間隔交咗俾 [Scheduler]。box 0 當半日都唔夠。
         */
        private val BOX_DAYS = doubleArrayOf(0.4, 1.0, 3.0, 7.0, 21.0)
    }
}

/**
 * 開（或者第一次建）進度資料庫。[file] 淨係測試先會傳，正常就係 App 資料夾嗰個。
 *
 * WAL：寫緊嘅時候讀唔使等。每答一個字都會寫一行，而進度頁同時喺度讀，
 * 冇 WAL 就會互相鎖。
 *
 * 呢個函數會開檔同建表，**唔好喺主執行緒叫** —— `AppViewModel` 係 lazy 開，第一次用到
 * （開 App 嗰陣寫入線做 migrate）先至開。
 *
 * 全部係 `CREATE … IF NOT EXISTS`：舊版本嘅 app 永遠唔會 reference 新表，
 * 新版本開舊檔就補建返，所以升級同降級都唔會整爛人哋部機。真正要搬資料嗰啲
 * 就喺 [ProgressDb.migrateAsync] 度做，唔會塞喺主執行緒。
 */
internal fun openProgressDb(file: File = File(appDataDir(), "progress.db")): Db {
    val conn = sqliteDriver().open(file.absolutePath)
    val db = Db(conn)
    db.exec("PRAGMA journal_mode=WAL")
    // WAL 之下 NORMAL 已經唔會整爛資料庫（官方建議嘅配搭），只係熄機嗰刻最後一筆可能未落地；
    // 預設嘅 FULL 每答一題 commit 都要 fsync 一次，平價手機打得快嗰陣會頂住寫入線。
    db.exec("PRAGMA synchronous=NORMAL")
    db.exec(
        "CREATE TABLE IF NOT EXISTS attempts(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, day TEXT, " +
            "cp INTEGER, gen INTEGER, ok INTEGER, ms INTEGER, hint INTEGER, mode TEXT)"
    )
    db.exec("CREATE INDEX IF NOT EXISTS ix_day ON attempts(day)")
    db.exec(
        "CREATE TABLE IF NOT EXISTS srs(cp INTEGER, gen INTEGER, box INTEGER, due INTEGER, " +
            "wrong INTEGER, right INTEGER, last INTEGER, PRIMARY KEY(cp,gen))"
    )
    db.exec("CREATE INDEX IF NOT EXISTS ix_due ON srs(due)")
    db.exec("CREATE TABLE IF NOT EXISTS best(k TEXT PRIMARY KEY, v INTEGER)")
    // 自適應排程：字（kind 0）同字根字形（kind 1）共用一張表
    db.exec(
        "CREATE TABLE IF NOT EXISTS sched(kind INTEGER NOT NULL, key TEXT NOT NULL, gen INTEGER NOT NULL, " +
            "s INTEGER NOT NULL DEFAULT 0, d INTEGER NOT NULL DEFAULT 500, due INTEGER NOT NULL DEFAULT 0, " +
            "last INTEGER NOT NULL DEFAULT 0, reps INTEGER NOT NULL DEFAULT 0, " +
            "lapses INTEGER NOT NULL DEFAULT 0, ivl INTEGER NOT NULL DEFAULT 0, " +
            "born INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(kind,key,gen))"
    )
    db.exec("CREATE INDEX IF NOT EXISTS ix_sched_due ON sched(kind,gen,due)")
    db.exec("CREATE INDEX IF NOT EXISTS ix_sched_born ON sched(kind,gen,born)")
    db.exec("CREATE TABLE IF NOT EXISTS sched_meta(k TEXT PRIMARY KEY, v INTEGER)")
    return db
}
