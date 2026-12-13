package com.cangjie.practice.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cangjie.practice.data.Cangjie
import com.cangjie.practice.data.CharInfo

/** 一題作答到邊：打緊、答啱、答錯。碼格、出題卡同狀態機都睇佢。 */
enum class CodeState { Typing, Correct, Wrong }

/**
 * 一節打字練習的狀態機。練習、挑戰、文章、錯字重溫都共用同一套判斷邏輯。
 */
class TypingSession(val mode: String, private val now: () -> Long = System::currentTimeMillis) {

    var queue by mutableStateOf<List<Int>>(emptyList())
        private set
    var infos by mutableStateOf<Map<Int, CharInfo>>(emptyMap())
        private set
    var index by mutableIntStateOf(0)
        private set
    var code by mutableStateOf("")
        private set
    var state by mutableStateOf(CodeState.Typing)
        private set
    var hintLevel by mutableIntStateOf(0)
        private set

    /** 呢一組入面邊啲字係「翻叮」返嚟嘅錯字。出題嗰陣會標返出嚟。 */
    var reviewCps by mutableStateOf<Set<Int>>(emptySet())
        private set

    var correct by mutableIntStateOf(0)
        private set
    var wrong by mutableIntStateOf(0)
        private set
    var hintedCount by mutableIntStateOf(0)
        private set

    /** 一眼都未試過就跳過嘅題數。唔當答錯，亦唔會入錯字簿。 */
    var skipped by mutableIntStateOf(0)
        private set

    var startedAt by mutableStateOf(0L)
        private set

    /**
     * 幾時停錶（做完最後一題，或者限時挑戰時間到）。0 = 仲行緊。
     * 冇呢個嘅話，結果頁每次 recompose（拉個窗、轉主題）都會用「而家」再計一次
     * 字／分鐘，個數會隨時間一路跌，同已經寫入嘅最佳紀錄對唔上。
     */
    private var endedAt = 0L
    private var itemStartedAt = 0L
    private var usedHintOnItem = false
    private var countedItem = false

    var finished by mutableStateOf(false)
        private set

    /**
     * 而家呢題嘅流水號，每出一題（[load]、[next]）加一。
     *
     * 延時跳題要靠佢認返自己過咗期未：答啱之後排咗隊「等一陣自動跳」，用家喺呢段時間
     * 自己撳咗 Enter／Space／下一題，到鐘嗰陣題目已經換咗，對唔上就唔好再跳多一題。
     */
    var serial by mutableIntStateOf(0)
        private set

    /** 呢題嘅結果交咗出去（記落進度）未。見 [takeFirstResult]。 */
    private var reportedItem = false

    val current: CharInfo? get() = queue.getOrNull(index)?.let { infos[it] }

    /** 而家出緊嗰題係唔係重溫字。 */
    val currentIsReview: Boolean get() = queue.getOrNull(index)?.let { it in reviewCps } == true

    /** 呢一組入面有幾多題係重溫字。 */
    val reviewCount: Int get() = queue.count { it in reviewCps }

    /**
     * 呢一題係咪乜都未做過：冇入過碼、冇撳過提示。
     *
     * 未動手就撳「下一題」係「跳過」，唔係「唔識」—— 當佢答錯會將成堆
     * 用家根本冇打算學嘅字塞入錯字簿，跟住每一組都撈返出嚟。
     */
    val untouched: Boolean
        get() = state == CodeState.Typing && code.isEmpty() && hintLevel == 0 && !countedItem
    val total: Int get() = queue.size
    val answered: Int get() = correct + wrong
    val unassistedCorrect: Int get() = correct - hintedCount
    val accuracy: Int get() = if (answered == 0) 0 else correct * 100 / answered
    val loaded: Boolean get() = queue.isNotEmpty()
    val progress: Float get() = when {
        total == 0 -> 0f
        finished -> 1f
        else -> index.toFloat() / total
    }

    /** 字／分鐘（只計答啱嘅字）。停咗錶就用停錶嗰刻計，唔會隨時間再跌。 */
    fun charsPerMinute(): Int {
        val end = if (endedAt > 0L) endedAt else now()
        val ms = end - startedAt
        if (startedAt == 0L || ms < 1000) return 0
        return (unassistedCorrect * 60000.0 / ms).toInt()
    }

    /**
     * 停錶。限時挑戰時間到嗰陣用；做完最後一題 [next] 會自己停。
     *
     * @param at 喺幾時停。限時挑戰傳「啱啱夠鐘」嗰刻 —— 用家可能喺第個 tab 過咗鐘先返嚟，
     *   用「而家」停嘅話，字／分鐘個分母會連埋佢走開咗嗰段時間。
     */
    fun stopClock(at: Long = now()) {
        if (endedAt == 0L) endedAt = at.coerceAtLeast(startedAt)
    }

    /** 練習組態（版本＋範圍）；轉咗就要重新出題。 */
    var configKey: String = ""

    fun load(cps: List<Int>, charInfos: Map<Int, CharInfo>, review: Set<Int> = emptySet()) {
        queue = cps
        infos = charInfos
        reviewCps = review
        index = 0
        code = ""
        state = CodeState.Typing
        hintLevel = 0
        correct = 0
        wrong = 0
        hintedCount = 0
        skipped = 0
        finished = cps.isEmpty()
        startedAt = now()
        endedAt = 0L
        itemStartedAt = startedAt
        usedHintOnItem = false
        countedItem = false
        reportedItem = false
        serial++
    }

    /** 挑戰模式用：把新題目續加到隊尾。 */
    fun append(cps: List<Int>, charInfos: Map<Int, CharInfo>) {
        if (cps.isEmpty()) return
        infos = infos + charInfos
        queue = queue + cps
        finished = false
        // 限時挑戰出完一批再補：個錶要照行落去
        endedAt = 0L
    }

    fun validCodes(gen: Int): List<String> = current?.codes(gen) ?: emptyList()

    /** 有長短兩個收錄碼共用開頭時，短碼可以交卷，長碼可以繼續打。 */
    fun suggestedCode(gen: Int): String {
        val valid = validCodes(gen)
        return valid.firstOrNull { it == code }
            ?: valid.firstOrNull { it.startsWith(code) }
            ?: valid.firstOrNull().orEmpty()
    }

    fun nextKeys(gen: Int): Set<Char> {
        if (finished || state != CodeState.Typing || hintLevel < 2) return emptySet()
        return validCodes(gen).asSequence().filter { it.startsWith(code) }
            .mapNotNull { it.getOrNull(code.length) }.toSet()
    }

    fun awaitingSubmit(gen: Int, mode: JudgeMode): Boolean =
        !finished && state == CodeState.Typing && code.isNotEmpty() &&
            (mode == JudgeMode.LENIENT || validCodes(gen).let { code in it && hasLongerMatch(it) })

    private fun hasLongerMatch(valid: List<String>): Boolean =
        valid.any { it.length > code.length && it.startsWith(code) }

    /** 回傳 true 代表呢一下已經有結果（啱或錯）。 */
    fun onKey(c: Char, gen: Int, mode: JudgeMode): Boolean {
        if (state != CodeState.Typing || finished) return false
        val letter = c.lowercaseChar()
        if (letter !in 'a'..'z' || code.length >= Cangjie.MAX_CODE_LEN) return false
        code += letter
        return evaluate(gen, mode, submitted = false)
    }

    fun backspace() {
        if (finished || state != CodeState.Typing) return
        if (code.isNotEmpty()) code = code.dropLast(1)
    }

    /** 撳鍵盤右下嗰個剔（或者實體鍵盤 Enter／Space）。 */
    fun submit(gen: Int, mode: JudgeMode): Boolean {
        if (state != CodeState.Typing || finished) return false
        if (code.isEmpty()) return false
        return evaluate(gen, mode, submitted = true)
    }

    /**
     * 判斷呢一下打完之後有冇結果。三個模式嘅分別全部喺呢度：
     *
     * - [JudgeMode.STRICT]：打到個碼冇可能啱（唔再係任何一個正確碼嘅開頭）即刻當錯；
     *   打啱就即刻過。短碼同時係另一個收錄碼嘅開頭時，撳剔交短碼，或者繼續打長碼。
     * - [JudgeMode.NORMAL]：打到最後一個碼即刻出結果 —— 啱就自動過，打夠一個完整碼
     *   咁長而又冇可能再啱就即刻當錯。碼位未滿之前打錯咗，仲可以 backspace 改。
     * - [JudgeMode.LENIENT]：啱錯都唔會自動出結果，一定要撳剔。打完最後一個碼
     *   個畫面唔會即刻話你知，就同真係打字一樣。
     */
    private fun evaluate(gen: Int, mode: JudgeMode, submitted: Boolean): Boolean {
        val valid = validCodes(gen)
        if (valid.isEmpty()) return false
        if (code in valid) {
            if (!submitted && (mode == JudgeMode.LENIENT || hasLongerMatch(valid))) return false
            state = CodeState.Correct
            if (!countedItem) {
                correct++
                if (usedHintOnItem) hintedCount++
                countedItem = true
            }
            return true
        }
        // 冇可能再啱：個碼唔再係任何一個正確碼嘅開頭。
        val impossible = valid.none { it.startsWith(code) }
        // 打夠一個完整碼咁長。要用最短嗰個正確碼 —— 差唔多每個字都有條「難」（X）
        // 開頭嘅重碼，用最長嘅話普通模式就要打多一個碼先出到結果。
        val fullLength = code.length >= valid.minOf { it.length }
        val autoWrong = when (mode) {
            JudgeMode.STRICT -> impossible
            JudgeMode.NORMAL -> impossible && fullLength
            JudgeMode.LENIENT -> false
        }
        if (submitted || autoWrong) {
            state = CodeState.Wrong
            if (!countedItem) { wrong++; countedItem = true }
            return true
        }
        return false
    }

    fun elapsedOnItem(): Int = (now() - itemStartedAt).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    fun wasHinted(): Boolean = usedHintOnItem

    fun hint(maxLevel: Int = 4) {
        if (finished || state != CodeState.Typing) return
        if (hintLevel < maxLevel) {
            hintLevel++
            usedHintOnItem = true
        }
    }

    fun reveal() {
        if (!finished && state == CodeState.Typing) {
            usedHintOnItem = true
            hintLevel = 4
            state = CodeState.Wrong
            if (!countedItem) { wrong++; countedItem = true }
        }
    }

    /** 判錯之後再試過。嚴格模式唔畀改，所以 UI 唔會出呢個掣。 */
    fun retry() {
        if (!finished && state == CodeState.Wrong) {
            code = ""
            state = CodeState.Typing
        }
    }

    /**
     * 判錯之後用實體鍵盤撳 Backspace：刪走最後一個碼，前面啲碼留返，接住打。
     * 打錯多數係錯最後一兩個碼，清曬由頭打過反而慢。同 [retry] 一樣唔會當多一次作答。
     */
    fun retryEditing() {
        if (!finished && state == CodeState.Wrong) {
            code = code.dropLast(1)
            state = CodeState.Typing
        }
    }

    fun next(): Boolean {
        if (index + 1 >= queue.size) {
            stopClock()
            finished = true
            return false
        }
        index++
        code = ""
        state = CodeState.Typing
        hintLevel = 0
        usedHintOnItem = false
        countedItem = false
        reportedItem = false
        itemStartedAt = now()
        serial++
        return true
    }

    /**
     * 呢題嘅結果係咪第一次交出去。一題只記一次紀錄：答錯咗撳「再試」再打返啱，
     * 分數本身已經唔計（見 [countedItem]），進度庫亦唔應該當多咗一次作答 ——
     * 唔係錯字簿會即刻當你識咗（升一格、聽日先再出），練習量亦會多計一次。
     */
    fun takeFirstResult(): Boolean {
        if (reportedItem) return false
        reportedItem = true
        return true
    }

    /** 未動手就跳過：唔計啱錯，唔記錄，唔入錯字簿。 */
    fun skipItem() {
        if (!finished && untouched) { skipped++; countedItem = true }
    }

    /** 依提示程度回傳要顯示嘅碼首。 */
    fun hintPrefix(gen: Int): String {
        val ans = suggestedCode(gen)
        return when (hintLevel) {
            0, 1 -> ""
            2 -> ans.take(1)
            3 -> ans.take(maxOf(1, ans.length - 1))
            else -> ans
        }
    }

    fun hintShowsLength(): Boolean = hintLevel >= 1
}

/**
 * 打完個碼之後幾時判啱錯。喺設定入面揀，練習、文章、錯字重溫都跟；
 * 挑戰同小遊戲見 [com.cangjie.practice.data.Prefs.gameJudgeMode]。
 */
enum class JudgeMode(val label: String, val note: String) {
    STRICT("嚴格", "輸入錯碼即判錯。"),
    NORMAL("普通", "打齊碼即判分，可以退格修改。"),
    LENIENT("寬鬆", "撳確認先判分。");

    companion object {
        fun of(ordinal: Int): JudgeMode = entries.getOrElse(ordinal) { NORMAL }
    }
}
