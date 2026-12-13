package com.cangjie.practice.data

/**
 * 由字根開始嘅漸進課程：一課教一兩個字母，之後淨係用學過嘅字母砌得出嘅字嚟練。
 *
 * ## 點解跟口訣次序
 *
 * 字母次序照 [Cangjie.categories]（日月金木水火土／竹戈十大中一弓／人心手口／尸廿山女田卜），
 * 同 [Cangjie.mnemonic]、字根表、字根測驗完全一致。
 *
 * 試過用「貪心」次序（每次揀加咗之後解鎖最多字嗰個字母，出嚟係 `ubtdmrog…`）：
 * 中段的確多字練（第 12 課 1732 隻 vs 935 隻），但係頭三課一樣咁少（6／19／40 vs 5／9／17），
 * 而代價係打爛咗成本書都跟緊嘅口訣。換次序救唔到頭幾課，所以**唔換次序，改為合併頭幾課**。
 *
 * ## 點解第一課一次過教四個字母
 *
 * 「碼入面淨係用學過嘅字母」呢個條件之下，實測（tier 1–5、五代）可練字數係：
 * a 得 5 隻、ab 9 隻、abc 17 隻、abcd 34 隻。一課練十二題，單獨教一個 a
 * 就要日日對住「日晶昌曰昍」；合併做 `abcd` 就有 34 隻。
 * 由 e 起每課一個字母都夠字：+e 30、+f 52、+g 45、+h 130，之後全部過百。
 *
 * （「四揀一出唔到選項」**唔係**理由：課程嘅字根測驗傳同一代成套字形做干擾項，
 * 見 `AppViewModel.startLessonQuiz`，所以就算一課淨係教一個字母都出到四個選項。）
 *
 * ## 唔教嘅字母
 *
 * `z`（重）第三代起已經唔用作字根，tier≤5 只有「兀」「嗀」兩隻字，教嚟冇用。
 * `x`（難）唔係字形，係「拆唔到嗰陣頂替」嘅特殊鍵，所以唔開課，改為喺最後一課
 * 講第八條拆碼規則（見 [SPLIT_RULES]）。24 個字母覆蓋 tier≤5 嘅 12898／13100 = 98.5%。
 */
data class Lesson(
    /** 第幾課，由 1 起。階段溫習就係佢跟住嗰一課（第 4、11、15、21 課）。 */
    val n: Int,
    /**
     * 呢一課新教嘅字母（細楷）。階段溫習冇新字母，呢度係**成類**嘅字母（例如筆畫類 `hijklmn`）——
     * 出字要至少用到其中一個，溫習先會集中喺啱啱學完嗰類。
     */
    val newKeys: String,
    /** 做完呢一課識晒嘅字母（細楷，累計）。 */
    val learned: String,
    /** 呢一課順手講嘅拆碼規則，[SPLIT_RULES] 嘅索引；-1 即係冇。 */
    val ruleIndex: Int,
    /** 係咪「階段溫習」：學完一類字母之後，成類一齊考，題目多啲。唔使做都解鎖到下一課。 */
    val checkpoint: Boolean = false
) {
    /** 新教嗰幾個字母嘅字根，例如 "日月金木"。 */
    val newRadicals: String get() = Cangjie.toRadicals(newKeys)

    /** 呢一課屬邊一類（哲理類、筆畫類…），跟 [Cangjie.categories]。 */
    val category: String
        get() = Cangjie.categories.firstOrNull { (_, keys) -> newKeys.firstOrNull()?.let { it in keys } == true }
            ?.first ?: ""

    val title: String get() = if (checkpoint) "階段溫習・$category" else "第 $n 課・$newRadicals"

    /** 存 back stack、分辨測驗 state 用嘅穩定代號。 */
    val id: String get() = if (checkpoint) "checkpoint:$n" else "lesson:$n"

    /** 字根測驗幾多題。 */
    val quizSize: Int get() = if (checkpoint) Curriculum.CHECK_QUIZ_SIZE else Curriculum.QUIZ_SIZE

    /** 拆碼練習幾多題。 */
    val splitSize: Int get() = if (checkpoint) Curriculum.CHECK_SPLIT_SIZE else Curriculum.SPLIT_SIZE

    /** 打字幾多題。 */
    val typeSize: Int get() = if (checkpoint) Curriculum.CHECK_TYPE_SIZE else Curriculum.TYPE_SIZE

    /** 呢一課新教嗰幾個字母（大楷），攞 [AUX_SHAPES] 用。 */
    val newShapeKeys: List<Char> get() = newKeys.map { it.uppercaseChar() }

    /** 呢一課係咪一類嘅最後一課（做完會出「哲理類・完」嗰種小結）。 */
    val endsCategory: Boolean
        get() = Cangjie.categories.any { (_, keys) -> keys.isNotEmpty() && keys.last() == newKeys.last() }

    val rule: SplitRule? get() = SPLIT_RULES.getOrNull(ruleIndex)
}

object Curriculum {

    /**
     * 逐課新教嘅字母。頭四個合併（見上面），之後逐個字母一課，次序照 [Cangjie.categories]。
     * 改呢條就係改成個課表，`CurriculumTest` 會守住「唔重唔漏、加埋等於 24 個字母」。
     */
    private val STEPS = listOf(
        "abcd", "e", "f", "g",                     // 哲理類 日月金木水火土
        "h", "i", "j", "k", "l", "m", "n",         // 筆畫類 竹戈十大中一弓
        "o", "p", "q", "r",                        // 人體類 人心手口
        "s", "t", "u", "v", "w", "y"               // 字形類 尸廿山女田卜
    )

    /**
     * 邊一課講邊條拆碼規則（[SPLIT_RULES] 嘅索引）。
     *
     * 唔係一次過灌八條，而係等到用得着嗰陣先出：學完頭四個字母就講拆字次序，
     * 教「水」順手講偏旁還原（氵＝水），學到「廿」先講包圍結構（艹頭嘅字啱啱好夠）。
     */
    private val RULE_AT = mapOf(
        1 to 0,    // 一、拆字次序
        2 to 6,    // 七、偏旁要還原做本體（水 → 氵）
        5 to 1,    // 二、連體字最多四碼
        7 to 2,    // 三、分體字：字首 + 字身
        9 to 3,    // 四、字首得一個字根
        13 to 4,   // 五、三橛或以上
        17 to 5,   // 六、包圍結構外面行先
        21 to 7    // 八、拆唔到就用「難」X
    )

    val LESSONS: List<Lesson> = STEPS.runningFold("") { acc, step -> acc + step }
        .drop(1)
        .mapIndexed { i, learned ->
            Lesson(i + 1, STEPS[i], learned, RULE_AT[i + 1] ?: -1)
        }

    val COUNT: Int = LESSONS.size

    fun lesson(n: Int): Lesson? = LESSONS.getOrNull(n - 1)

    /**
     * 階段溫習：每學完一類字母（哲理、筆畫、人體、字形）就有一個，跟喺嗰類最後一課後面。
     *
     * 一課淨係考啱啱教嗰一兩個字母；但係真正打字嗰陣字母係撈埋一齊出嘅，
     * 所以學完一類就成類一齊溫：字形、拆碼、打字三樣都考多啲題，字要至少用到嗰類其中一個字母。
     * **唔會擋住下一課**（唔使做都解鎖到），做完就喺課表度剔咗佢。
     */
    val CHECKPOINTS: List<Lesson> = LESSONS.filter { it.endsCategory }.map { last ->
        val keys = Cangjie.categories.first { (_, k) -> last.newKeys.last() in k }.second
        Lesson(last.n, keys, last.learned, -1, checkpoint = true)
    }

    fun checkpoint(n: Int): Lesson? = CHECKPOINTS.firstOrNull { it.n == n }

    /** 第 [n] 課後面有冇階段溫習，有就係第幾個（[CHECKPOINTS] 嘅索引），冇就 -1。 */
    fun checkpointIndex(n: Int): Int = CHECKPOINTS.indexOfFirst { it.n == n }

    /**
     * 解鎖到第 [n] 課嗰陣學曬嘅字母。[n] 係「已完成幾多課」，0 就係一個都未學。
     * 課程進度只存一個數（`Prefs.lessonDone`），字母由呢度算返 —— 冇第二個狀態，
     * 就唔會出現「解鎖咗嘅字母」同「做到第幾課」對唔上。
     */
    fun lettersUpTo(n: Int): String = lesson(n.coerceIn(0, COUNT))?.learned ?: ""

    /** 而家應該做緊邊一課（做完 [done] 課之後）。全部做完就回最後一課。 */
    fun currentLesson(done: Int): Lesson = lesson((done + 1).coerceIn(1, COUNT))!!

    /** 全部做完未。 */
    fun allDone(done: Int): Boolean = done >= COUNT

    // ---------------------------------------------------------------- 過關

    /** 字根測驗過關要嘅準確率（百分比）。 */
    const val QUIZ_PASS = 75

    /** 一課字根測驗出幾多題。 */
    const val QUIZ_SIZE = 8

    /** 一課拆碼練習出幾多題。 */
    const val SPLIT_SIZE = 6

    /** 拆碼練習過關要嘅準確率（百分比）。同字根測驗一樣。 */
    const val SPLIT_PASS = 75

    /** 一課打字練習出幾多題。 */
    const val TYPE_SIZE = 12

    /** 打字部分過關要嘅準確率（百分比）；用咗提示嘅唔算答啱。 */
    const val TYPE_PASS = 80

    /** 階段溫習三部分嘅題數，比一課多。 */
    const val CHECK_QUIZ_SIZE = 12
    const val CHECK_SPLIT_SIZE = 10
    const val CHECK_TYPE_SIZE = 20

    /**
     * 過唔過到關。三部分都要夠：字根測驗、拆碼練習同打字。
     *
     * 打字嗰邊用「答啱減用過提示」除以總題數 —— 淨係睇一節嘅準確率
     * 嘅話，逐題撳提示打出嚟都係 100%。跳過嘅題唔計答錯，但係會拉低分母，
     * 所以一路跳都過唔到關。
     *
     * 拆碼練習有可能一題都出唔到（頭一兩課學過嘅字母太少，砌唔出四個唔同嘅選項），
     * 嗰陣就唔計呢部分 —— 唔可以因為題庫唔夠而卡死人。
     */
    fun passed(
        quizRight: Int, quizWrong: Int,
        splitRight: Int, splitWrong: Int,
        correct: Int, hinted: Int, total: Int
    ): Boolean {
        val quizTotal = quizRight + quizWrong
        val quizOk = quizTotal > 0 && quizRight * 100 / quizTotal >= QUIZ_PASS
        val splitTotal = splitRight + splitWrong
        val splitOk = splitTotal == 0 || splitRight * 100 / splitTotal >= SPLIT_PASS
        val typeOk = total > 0 && (correct - hinted).coerceAtLeast(0) * 100 / total >= TYPE_PASS
        return quizOk && splitOk && typeOk
    }
}
