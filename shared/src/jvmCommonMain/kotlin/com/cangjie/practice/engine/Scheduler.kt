package com.cangjie.practice.engine

import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * 一個項目（一隻字，或者一個字根字形）嘅記憶狀態。
 *
 * [stability] 同 [interval] 嘅單位係**日**，可以係細數（0.4 日）；
 * [due]、[last] 係 epoch 毫秒。存落資料庫嗰陣日數會 ×100 變整數
 * （`Db` 只識 int／long／text，冇 double，見 `data/Sql.kt`）。
 */
data class SchedState(
    /** 穩定度：記憶跌到九成嗰陣嘅日數。越大 = 記得越實。 */
    val stability: Double,
    /** 難度 1–10。越大 = 呢隻字對你嚟講越難，每次複習得益越少。 */
    val difficulty: Double,
    val due: Long,
    val last: Long,
    /** 總共答過幾多次（同堂重做都計）。 */
    val reps: Int,
    /** 熟咗之後再失手幾多次。 */
    val lapses: Int,
    /** 上次排出嚟嗰個間隔（日）。算「過期咗幾多倍」要用，所以一定要存。 */
    val interval: Double
)

/**
 * 自適應重溫嘅排程器：FSRS 嘅簡化版（穩定度 S、難度 D、可提取度 R）。
 *
 * ## 點解唔繼續用 Leitner 五格
 *
 * 舊做法係固定間隔 0／1／3／7／21 日，答啱升一格、答錯跌返零格。三個死症：
 * 分辨率得五格（一隻你識到爛同一隻啱啱記得住嘅字，喺第五格係一樣嘅）；
 * **完全唔理你隔咗幾耐先答**（停咗兩個月返嚟答啱，同準時答啱一樣咁升一格，
 * 但前者其實證明咗你記得好實好多）；亦冇得按你自己嘅實際表現調校。
 *
 * ## 點解揀 FSRS 簡化版而唔係 SM-2 或者 half-life regression
 *
 * - **SM-2**：要用家自己評 0–5 分，我哋淨係有「啱／錯、幾耐、有冇睇提示」；
 *   而且個 ease 單向跌落去冇得返轉頭（ease hell），亦一樣唔食「隔咗幾耐」。
 * - **half-life regression**：要幾千條紀錄跑 SGD 先收斂，一個人練幾百隻字係噪音，
 *   而且離線跑梯度下降係額外複雜度，測試亦唔確定。
 * - **FSRS 簡化版**：全部係 closed form（冇矩陣、冇迭代）、有一組公開資料擬合好嘅預設參數
 *   （開箱即用，唔使訓練）、而且食正「隔咗幾耐」同「目標保留率」兩個輸入 ——
 *   正正係上面三個死症嘅解藥。
 *
 * 「預設參數唔係為倉頡打字擬合」呢個弱點，用 [calibrate] 補返：唔訓練十七個參數，
 * 淨係按你嘅實測保留率調一個全域倍數。
 *
 * ## 呢個 class 唔識資料庫、唔識畫嘢
 *
 * 全部係純函數，所以喺 `shared/src/desktopTest` 度直接測得（同 [RadicalQuiz]、
 * [TypingSession] 一樣）。時間一律由外面傳入（`now`），隨機數可以注入 seed。
 */
object Scheduler {

    const val DAY_MS: Long = 86_400_000L

    /**
     * 遺忘曲線嘅形狀。`R(t) = (1 + F·t/S)^(−C)`，[C] 同 [F] 嘅關係令 `R(S) = 0.9`
     * —— 即係「穩定度 S」嘅定義就係「記憶跌到九成嗰陣嘅日數」。
     */
    private const val C = 0.5
    private val F = 0.9.pow(-1.0 / C) - 1.0          // 0.2345679…

    /**
     * FSRS 嘅預設權重（4.5 嗰組嘅數量級）。
     *
     * w0–w3：第一次作答之後嘅初始穩定度，按評分 1–4。
     * w4–w5：初始難度。w6–w7：難度升降幅度同均值回歸。
     * w8–w10：答啱之後嘅穩定度增益。w11–w12：「慢／勉強」罰同「秒答」獎。
     * w13–w16：失手之後嘅穩定度。
     */
    private val W = doubleArrayOf(
        0.40, 1.18, 3.17, 15.69,
        7.00, 0.55,
        1.4604, 0.05,
        1.54, 0.34, 1.26,
        0.60, 1.35,
        2.00, 0.18, 0.28, 2.20
    )

    /** 難度嘅「均值」：一隻秒答嘅新字嗰個難度，均值回歸就係向佢拉。 */
    private val D_EASY = (W[4] - exp(W[5] * 3.0) + 1.0).coerceIn(1.0, 10.0)   // 2.79

    /** 一次複習最多令穩定度升幾多倍。冇呢個上限，停咗半年返嚟答啱一次就變成十年後再見。 */
    private const val MAX_GAIN = 10.0

    private const val MIN_S = 0.1
    private const val MAX_S = 36_500.0

    /** 答啱之後嘅間隔上下限（日）。 */
    private const val MIN_IVL = 1.0
    private const val MAX_IVL = 365.0

    /**
     * 答錯之後最遲幾時再見（日）。純 FSRS 計出嚟可以係幾個鐘，但係呢個 app
     * 冇「今日再出多次」嘅概念（一組練習出完就完），所以夾喺一至三日。
     */
    private const val MAX_LAPSE_IVL = 3.0

    /**
     * 同一堂內再答同一個項目嘅時限。
     *
     * 一組練習入面撞返同一隻字（到期重溫池同新字池都有佢），或者答錯咗喺尾段重做，
     * 第二次嘅結果**唔應該**當一次獨立複習：答錯完即刻重做答啱，唔代表你記得住;
     * 同一堂連錯三次亦唔應該將穩定度炸到零。呢個同 `TypingSession.takeFirstResult()`
     * 守緊嘅係同一條原則。
     */
    const val MIN_GAP_MS: Long = 4 * 60 * 60 * 1000L

    // ---------------------------------------------------------------- 評分

    /** 答錯／睇咗答案。 */
    const val AGAIN = 1

    /** 答啱，但係勉強（用過提示，或者慢過平時好多）。 */
    const val HARD = 2

    /** 正常答啱。 */
    const val GOOD = 3

    /** 秒答。 */
    const val EASY = 4

    /**
     * 由一次作答推個評分出嚟。冇 Again／Hard／Good／Easy 四粒掣俾人撳，
     * 所以靠三樣自己有嘅嘢：啱唔啱、用咗第幾級提示、同埋打得幾快。
     *
     * @param hintLevel 0 冇提示、1 淨係顯示咗碼長、2 以上就係露咗碼首或者成個答案。
     * @param perMs 每個碼用咗幾多毫秒（字根測驗就係成題嘅毫秒）。
     * @param baseMs 你自己嘅平均每碼毫秒（見 `ProgressDb` 嘅基線），0 = 未有基線。
     */
    fun grade(ok: Boolean, hintLevel: Int, perMs: Int, baseMs: Int): Int {
        if (!ok || hintLevel >= 2) return AGAIN
        val base = if (baseMs > 0) baseMs else DEFAULT_BASE_MS
        if (hintLevel > 0 || perMs >= base * 2) return HARD
        if (perMs <= base * 7 / 10) return EASY
        return GOOD
    }

    /** 未有反應時間基線之前用嘅預設值（每個碼幾多毫秒）。 */
    const val DEFAULT_BASE_MS = 1200

    /**
     * 反應時間基線嘅滾動更新（EWMA，α = 0.2）。只應該收「答啱又冇用提示」嘅樣本，
     * 而且夾住上下限 —— 唔係一次去咗沖涼返嚟嗰題就會將基線搞到幾萬毫秒。
     */
    fun updateBase(baseMs: Int, perMs: Int): Int {
        val sample = perMs.coerceIn(MIN_BASE_MS, MAX_BASE_MS)
        if (baseMs <= 0) return sample
        return ((baseMs * 4 + sample) / 5).coerceIn(MIN_BASE_MS, MAX_BASE_MS)
    }

    private const val MIN_BASE_MS = 200
    private const val MAX_BASE_MS = 8000

    // ---------------------------------------------------------------- 記憶模型

    /** 隔咗 [elapsedDays] 日之後，仲記得嘅機會（0–1）。 */
    fun retrievability(stability: Double, elapsedDays: Double): Double {
        val s = stability.coerceAtLeast(MIN_S)
        val t = elapsedDays.coerceAtLeast(0.0)
        return (1.0 + F * t / s).pow(-C)
    }

    /**
     * 由穩定度反推「幾時再見」：等到記憶啱啱跌到 [targetRetention] 為止。
     *
     * 目標保留率 90% 嗰陣，間隔啱啱好等於穩定度（呢個係 S 嘅定義）；
     * 揀 85% 就係 1.64 倍（練少啲、忘多啲），95% 就係 0.46 倍（練密啲、記實啲）。
     */
    fun intervalOf(stability: Double, targetRetention: Double, multiplier: Double = 1.0): Double {
        val r = targetRetention.coerceIn(0.70, 0.98)
        return stability / F * (r.pow(-1.0 / C) - 1.0) * multiplier
    }

    /**
     * 答完一題之後嘅新狀態。[prev] 係 null 就係第一次見呢個項目。
     *
     * @param prior 新項目嘅難度加成（例如碼長：五碼字難過兩碼字）。只喺第一次用。
     * @param fuzz 間隔打散用。一日教十隻新字，冇打散嗰十隻字之後就永遠同一日到期，
     *   一年之後變成「有啲日零題、有啲日三百題」。
     */
    fun next(
        prev: SchedState?,
        grade: Int,
        now: Long,
        targetRetention: Double = 0.90,
        multiplier: Double = 1.0,
        prior: Double = 0.0,
        fuzz: Random = Random.Default
    ): SchedState {
        val g = grade.coerceIn(AGAIN, EASY)
        if (prev == null) return first(g, now, targetRetention, multiplier, prior, fuzz)

        // 同一堂之內再答：唔當一次獨立複習（見 MIN_GAP_MS）
        val gap = now - prev.last
        if (gap < MIN_GAP_MS) {
            /*
             * 三種情況唔郁記憶狀態，只係記低「又見過一次」：
             *  - 同一堂再答啱（重溫池同新字池都有佢、或者答錯咗喺尾段重做）；
             *  - 同一堂再答錯，而且已經扣過一次（到期時間已經推咗去將來）；
             *  - `gap` 係負數，即係上次作答嘅時間喺「將來」—— 部機時鐘校過，
             *    或者還原咗一份喺快咗嘅機整嘅備份。呢種時候 `elapsed` 會變 0、
             *    `R` 變 1，答啱嘅增益啱啱好係零但答錯照斬，個排程器會變成單向只跌唔升。
             *    當佢同堂重做就順手將 `last` 拉返落現時鐘，下次就正返。
             */
            if (g > AGAIN || prev.due > now || gap < 0) {
                return prev.copy(last = now, reps = prev.reps + 1)
            }
        }

        val elapsed = (gap.coerceAtLeast(0L)).toDouble() / DAY_MS
        val r = retrievability(prev.stability, elapsed)
        val d = nextDifficulty(prev.difficulty, g)
        val s = if (g == AGAIN) lapseStability(prev.stability, prev.difficulty, r)
        else gainStability(prev.stability, prev.difficulty, r, g)

        val ivl = clampInterval(intervalOf(s, targetRetention, multiplier), g)
        // 打散完再夾多次：答錯嗰條路夾嘅係 [1, 3] 日，但 fuzzInterval 自己嗰個
        // coerceIn 用嘅係 [1, 365]，唔補呢一夾就會出到 3.15 日
        val fuzzed = clampInterval(fuzzInterval(ivl, fuzz), g)
        return SchedState(
            stability = s,
            difficulty = d,
            due = now + (fuzzed * DAY_MS).toLong(),
            last = now,
            reps = prev.reps + 1,
            lapses = prev.lapses + if (g == AGAIN) 1 else 0,
            interval = fuzzed
        )
    }

    private fun first(
        g: Int, now: Long, targetRetention: Double, multiplier: Double,
        prior: Double, fuzz: Random
    ): SchedState {
        val s = W[g - 1].coerceIn(MIN_S, MAX_S)
        val d = (W[4] - exp(W[5] * (g - 1.0)) + 1.0 + prior).coerceIn(1.0, 10.0)
        val ivl = clampInterval(
            fuzzInterval(clampInterval(intervalOf(s, targetRetention, multiplier), g), fuzz), g
        )
        return SchedState(
            stability = s,
            difficulty = d,
            due = now + (ivl * DAY_MS).toLong(),
            last = now,
            reps = 1,
            lapses = if (g == AGAIN) 1 else 0,
            interval = ivl
        )
    }

    /** 難度：答錯升、秒答跌，再向「容易」嗰個均值拉少少（免得一路單向跌落去冇得返轉頭）。 */
    private fun nextDifficulty(d: Double, g: Int): Double {
        val moved = d - W[6] * (g - 3.0) * (10.0 - d) / 9.0
        return (W[7] * D_EASY + (1.0 - W[7]) * moved).coerceIn(1.0, 10.0)
    }

    /**
     * 答啱之後嘅新穩定度。三個因素：越難嘅字升得越少、本身越穩越難再升、
     * **越接近忘記（R 越低）先答啱，升得越多** —— 最後嗰項就係「停咗一排返嚟」
     * 唔會蝕底嘅原因。
     */
    private fun gainStability(s: Double, d: Double, r: Double, g: Int): Double {
        val h = when (g) {
            HARD -> W[11]
            EASY -> W[12]
            else -> 1.0
        }
        val factor = 1.0 + exp(W[8]) * (11.0 - d) * s.pow(-W[9]) * (exp(W[10] * (1.0 - r)) - 1.0) * h
        return (s * min(factor, MAX_GAIN)).coerceIn(MIN_S, MAX_S)
    }

    /** 失手之後嘅穩定度。一定唔會升（答錯冇可能令你記得實咗）。 */
    private fun lapseStability(s: Double, d: Double, r: Double): Double {
        val lapsed = W[13] * d.pow(-W[14]) * ((s + 1.0).pow(W[15]) - 1.0) * exp(W[16] * (1.0 - r))
        return min(lapsed, s).coerceIn(MIN_S, MAX_S)
    }

    private fun clampInterval(ivl: Double, g: Int): Double =
        if (g == AGAIN) ivl.coerceIn(MIN_IVL, MAX_LAPSE_IVL) else ivl.coerceIn(MIN_IVL, MAX_IVL)

    /** 三日以上先打散（±5%）；一兩日嘅嘢散嚟冇意思。 */
    private fun fuzzInterval(ivl: Double, random: Random): Double {
        if (ivl < 3.0) return ivl
        val delta = ivl * 0.05
        return (ivl - delta + random.nextDouble() * 2 * delta).coerceIn(MIN_IVL, MAX_IVL)
    }

    // ---------------------------------------------------------------- 自我校準

    /** 最少收咁多個樣本先校準一次。 */
    const val CALIBRATE_MIN = 50

    /** 全域間隔倍數嘅上下限。 */
    const val MIN_MULTIPLIER = 0.5
    const val MAX_MULTIPLIER = 2.0

    /**
     * 按實測保留率調校全域間隔倍數。
     *
     * [ok] 係最近 [total] 次**隔咗一日以上**嘅複習入面，一次過答啱（冇提示）嘅次數。
     * 記得太好（實測高過目標）＝ 間隔排得太密 → 倍數升；記唔住就縮。
     *
     * 呢個係「FSRS 預設參數唔係為倉頡打字擬合」嘅解藥：唔使訓練十七個參數，
     * 淨係調一個標量，但係佢直接對準用家最關心嗰個量。一次最多郁 ±15%，
     * 由 1.0 行到 0.5 要大約五次校準（≈ 1000 次作答），唔會震盪。
     */
    fun calibrate(multiplier: Double, ok: Int, total: Int, targetRetention: Double): Double {
        if (total < CALIBRATE_MIN) return multiplier
        val measured = ok.toDouble() / total
        val delta = (2.0 * (measured - targetRetention)).coerceIn(-0.15, 0.15)
        return (multiplier * exp(delta)).coerceIn(MIN_MULTIPLIER, MAX_MULTIPLIER)
    }

    // ---------------------------------------------------------------- 錯字簿對照

    /**
     * 間隔換返做舊嗰個 Leitner 格數（0–4）。
     *
     * 門檻 1／3／7／21 日**完全等於**舊嘅 `boxDays`，所以進度頁嗰五粒點、
     * 「第 N 格」、「已掌握」（box ≥ 4）同「待重溫」（box < 4）全部唔使改，
     * 升級嗰日啲數同升級之前一模一樣，只係之後啲間隔開始跟住表現行。
     */
    fun boxOf(intervalDays: Double): Int = when {
        intervalDays < 1.0 -> 0
        intervalDays < 3.0 -> 1
        intervalDays < 7.0 -> 2
        intervalDays < 21.0 -> 3
        else -> 4
    }

    // ---------------------------------------------------------------- 今日出邊啲

    /** 積壓（過期超過三倍間隔）最多佔今日配額幾多成。 */
    private const val BACKLOG_SHARE = 0.3

    /** 過期幾多倍之後當佢係積壓。 */
    const val BACKLOG_RATIO = 3.0

    /**
     * 今日重溫揀邊啲。
     *
     * **唔可以就咁 `ORDER BY due`** —— 停咗一個月返嚟，最舊嗰批一定係最難、最脆弱嗰啲，
     * 全部推到最前就會一開波連環答錯，好勸退。所以分兩桶：啱啱到期嗰啲（過期唔夠三倍）
     * 佔七成、按過期程度排；積壓嗰啲佔三成、按穩定度由細到大排（先救最快冧嗰批）。
     * 停練一個月返嚟，每日六十題入面四十二題係做得返嘅，兩三個星期自然消化完。
     *
     * @param overdueOf 過期咗幾多倍（隔咗嘅日數 ÷ 上次排嘅間隔）。
     * @param stabilityOf 穩定度（日）。
     */
    fun <T> pickDue(
        items: List<T>,
        cap: Int,
        overdueOf: (T) -> Double,
        stabilityOf: (T) -> Double
    ): List<T> {
        if (cap <= 0 || items.isEmpty()) return emptyList()
        val (backlog, normal) = items.partition { overdueOf(it) > BACKLOG_RATIO }
        val backlogCap = min((cap * BACKLOG_SHARE).toInt(), backlog.size)
        val picked = ArrayList<T>(cap)
        picked += normal.sortedByDescending(overdueOf).take(cap - backlogCap)
        // 正常桶唔夠數就由積壓補返（`cap - picked.size` 已經包咗呢個情況）；
        // 反過嚟，積壓唔夠數嗰陣 backlogCap 本身就細過三成，所以上面一行已經攞多咗
        picked += backlog.sortedBy(stabilityOf).take(cap - picked.size)
        return picked
    }
}
