package com.cangjie.practice.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 生存挑戰嘅規則。
 *
 * 唔同限時挑戰嗰種「一分鐘打得幾多得幾多」—— 呢個係**逐題倒數、扣命、越打越難**：
 *
 *  - 三條命。答錯，或者一題嘅時間用完，都係扣一條。扣曬就玩完。
 *  - 每題有自己嘅倒數。第一關 9 秒，之後每過一關少半秒，最少 3.5 秒。
 *  - 答啱嘅分數 ＝（底分 ＋ 剩返幾多秒）× 連擊倍數。連擊每五題升一倍，最多五倍，
 *    一錯歸零 —— 所以夠膽連住打落去先有分。
 *  - 每答啱 [LEVEL_STEP] 題升一關。升關會換更罕用嘅字（見 [tierBand]），
 *    而每三關回一條命，唔會一路淨係蝕。
 *
 * 局數同出題進度一齊保留，轉方向之後照返啱啱嗰題。個別題目同判啱錯喺 [TypingSession] 度。
 */
class SurvivalGame {

    /** 0 係未開局。成局用返開局嗰代。 */
    var generation by mutableIntStateOf(0)
        private set
    var loadedLevel by mutableIntStateOf(0)
        private set
    var loadingQuestions by mutableStateOf(false)
        private set

    var lives by mutableIntStateOf(MAX_LIVES)
        private set
    var score by mutableIntStateOf(0)
        private set
    var combo by mutableIntStateOf(0)
        private set
    var bestCombo by mutableIntStateOf(0)
        private set
    var level by mutableIntStateOf(1)
        private set
    var solved by mutableIntStateOf(0)
        private set
    var missed by mutableIntStateOf(0)
        private set

    /** 呢一關已經答啱咗幾多題。 */
    var clearedInLevel by mutableIntStateOf(0)
        private set

    /** 呢一題仲剩幾多毫秒。 */
    var timeLeftMs by mutableLongStateOf(0L)
        private set

    var over by mutableStateOf(false)
        private set

    /** 上一題攞咗幾多分（0 即係上一題答錯／爆時間）。畫面用嚟彈個「+320」出嚟。 */
    var lastGain by mutableIntStateOf(0)
        private set

    /** 上一題之後係咪啱啱升咗關。畫面用嚟報一報。 */
    var justLeveledUp by mutableStateOf(false)
        private set

    /** 上一題係咪因為時間到而輸咗（同答錯分開報）。 */
    var lastWasTimeout by mutableStateOf(false)
        private set

    /** 呢一關每題有幾多時間。 */
    val budgetMs: Long
        get() = (START_BUDGET_MS - (level - 1) * BUDGET_STEP_MS).coerceAtLeast(MIN_BUDGET_MS)

    /** 倒數條用：1f 係滿，0f 係爆。 */
    val timeFraction: Float
        get() = (timeLeftMs.toFloat() / budgetMs.toFloat()).coerceIn(0f, 1f)

    /** 而家嘅連擊倍數。 */
    val multiplier: Int
        get() = (1 + combo / COMBO_STEP).coerceAtMost(MAX_MULTIPLIER)

    fun start(gen: Int) {
        generation = gen
        loadedLevel = 0
        requestQuestions()
        lives = MAX_LIVES
        score = 0
        combo = 0
        bestCombo = 0
        level = 1
        solved = 0
        missed = 0
        clearedInLevel = 0
        timeLeftMs = budgetMs
        over = false
        lastGain = 0
        justLeveledUp = false
        lastWasTimeout = false
    }

    fun requestQuestions() {
        loadingQuestions = true
    }

    fun questionsLoaded() {
        loadedLevel = level
        beginQuestion()
        loadingQuestions = false
    }

    /** 新一題：倒數重新計。 */
    fun beginQuestion() {
        timeLeftMs = budgetMs
        justLeveledUp = false
    }

    /** 每 [ms] 毫秒行一次。回 true 代表啱啱爆咗時間。 */
    fun tick(ms: Long): Boolean {
        if (over || loadingQuestions || timeLeftMs <= 0L) return false
        timeLeftMs = (timeLeftMs - ms).coerceAtLeast(0L)
        return timeLeftMs == 0L
    }

    /**
     * 答啱。用過提示（[hinted]）唔會扣命，但係唔計分亦斷咗連擊 ——
     * 唔係嘅話一路撳提示都可以爆分。
     */
    fun onCorrect(hinted: Boolean = false) {
        if (over) return
        if (hinted) {
            combo = 0
            lastGain = 0
        } else {
            combo++
            if (combo > bestCombo) bestCombo = combo
            val base = BASE_SCORE + (level - 1) * LEVEL_BONUS
            // 剩得幾多時間就係幾多獎勵分：9 秒滿分 90，慢慢打就冇
            val timeBonus = (timeLeftMs / 100L).toInt()
            lastGain = (base + timeBonus) * multiplier
            score += lastGain
        }
        lastWasTimeout = false
        solved++
        clearedInLevel++
        if (clearedInLevel >= LEVEL_STEP) {
            clearedInLevel = 0
            level++
            justLeveledUp = true
            // 每三關回一條命（第 4、7、10… 關），唔會一路淨係蝕
            if (level % LIFE_EVERY == 1 && lives < MAX_LIVES) lives++
        }
    }

    fun onMiss(timeout: Boolean) {
        if (over) return
        combo = 0
        lastGain = 0
        missed++
        lastWasTimeout = timeout
        lives--
        if (lives <= 0) {
            lives = 0
            over = true
        }
    }

    companion object {
        const val MAX_LIVES = 3
        const val LEVEL_STEP = 5
        const val COMBO_STEP = 5
        const val MAX_MULTIPLIER = 5
        const val LIFE_EVERY = 3
        const val BASE_SCORE = 100
        const val LEVEL_BONUS = 20
        const val START_BUDGET_MS = 9_000L
        const val BUDGET_STEP_MS = 500L
        const val MIN_BUDGET_MS = 3_500L

        /** progress.db `best` 表入面嘅欄名。 */
        const val BEST_KEY = "survivalScore"

        /**
         * 第幾關抽邊個常用度層嘅字。tier 嘅意思見 `data/Cangjie.kt`：
         * 1–3 小學、4–5 Big5 常用／次常用、6 HKSCS、7 基本區其餘、
         * 8 擴展 A 同相容區、9 擴展 B 區以上。
         *
         * 頭幾關喺小學字度熱身，之後一層層行到罕用字 —— 十二關之後就係
         * 「擴展區大混戰」，識唔識拆碼即刻見真章。
         */
        fun tierBand(level: Int): IntRange = when (level) {
            1 -> 1..1
            2 -> 1..2
            3 -> 2..3
            4 -> 3..4
            5 -> 4..4
            6 -> 4..5
            7 -> 5..5
            8 -> 5..6
            9 -> 6..7
            10 -> 7..7
            11 -> 7..8
            else -> 8..9
        }

    }
}
