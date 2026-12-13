package com.cangjie.practice.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cangjie.practice.data.AUX_SHAPES
import com.cangjie.practice.data.AuxShape
import kotlin.random.Random

/** 一個輔助字形，連佢屬邊個字母（大楷，同 [AUX_SHAPES] 一樣）、出自邊一組。 */
class QuizGlyph(val key: Char, val shape: AuxShape, val id: String)

/**
 * 字根測驗嘅狀態機：出題、判啱錯、計分。同 [TypingSession]、[SurvivalGame] 一樣
 * 唔識畫嘢，所以喺 desktopTest 度直接測得。
 *
 * **答案框一定要畫 [lastVerdict]，唔好即場用 [question] 砌。** 一落下一題，
 * [question] 即刻換咗，但答案框淡出嗰幾百毫秒仲會照畫 —— 即場讀嘅話，答啱之後
 * 就會閃一下「答錯」兼且露咗下一題嘅答案（1.10.1 或之前就係咁）。[lastVerdict]
 * 落咗下一題都仲留住上一題嘅結果，淡出嗰陣照畫佢就啱；[answered] 亦係由佢推出嚟，
 * 所以「答咗未」同「答成點」永遠係同一份資料，唔會一個換咗另一個未換。
 */
class RadicalQuiz(
    private val glyphs: List<QuizGlyph> = ALL_GLYPHS,
    private val random: Random = Random.Default,
    /**
     * 「睇字母揀字形」抽干擾項嘅池。預設就係出題池本身。
     *
     * 課程要「淨係考呢幾課教過嘅字形」，出題池就會細到得一兩個字母 ——
     * 但係四揀一要三個**唔同字母**嘅干擾項，所以課程會傳成個 [ALL_GLYPHS] 入嚟做干擾項：
     * 考你認得出啱嗰個，唔使你認得晒啲錯嘅。
     */
    private val distractors: List<QuizGlyph> = glyphs
) {
    init {
        require(glyphs.isNotEmpty()) { "字根測驗至少需要一個字形" }
    }

    enum class Mode { GLYPH_TO_KEY, KEY_TO_GLYPH }

    /** 一題。[serial] 每出一題加一，結果同延時跳題都靠佢認返係邊一題。 */
    class Question(val serial: Int, val entry: QuizGlyph, val options: List<QuizGlyph>)

    /** 答完嗰刻嘅結果。一出世就定死，之後點換題都唔會變。 */
    class Verdict(
        val serial: Int,
        val entry: QuizGlyph,
        val pickedKey: Char?,
        val pickedGlyph: String?
    ) {
        val isRight: Boolean get() = pickedKey == entry.key || pickedGlyph == entry.id
    }

    var mode by mutableStateOf(Mode.GLYPH_TO_KEY)
        private set

    private var serial = 0

    var question by mutableStateOf(newQuestion(avoid = null))
        private set

    /** 最近一次作答。落咗下一題都照留住，答案框淡出嗰陣要用。 */
    var lastVerdict by mutableStateOf<Verdict?>(null)
        private set

    var right by mutableIntStateOf(0)
        private set
    var wrong by mutableIntStateOf(0)
        private set
    var streak by mutableIntStateOf(0)
        private set

    /** 而家呢一題答咗未。 */
    val answered: Boolean get() = lastVerdict?.serial == question.serial

    /** 而家呢一題嘅結果；未答就係 null。 */
    val currentVerdict: Verdict? get() = lastVerdict?.takeIf { it.serial == question.serial }

    val accuracy: Int get() = if (right + wrong == 0) 0 else right * 100 / (right + wrong)

    /** 新開一輪：分數、連勝清零，出過第一題。 */
    fun restart() {
        right = 0
        wrong = 0
        streak = 0
        lastVerdict = null
        question = newQuestion(avoid = null)
    }

    /** 轉玩法。分數照計，淨係換過一題。 */
    fun switchMode(m: Mode) {
        if (m == mode) return
        mode = m
        question = newQuestion(avoid = question.entry)
    }

    /**
     * 睇字形揀字母。[key] 大細楷都得（鍵盤俾細楷，字形表係大楷）。
     * 呢題已經答咗（例如連撳兩粒掣）就唔計，回 null。
     */
    fun answerKey(key: Char): Verdict? {
        if (answered || mode != Mode.GLYPH_TO_KEY) return null
        return settle(Verdict(question.serial, question.entry, key.uppercaseChar(), null))
    }

    /** 睇字母揀字形。唔喺選項入面嘅字形唔收。 */
    fun answerGlyph(id: String): Verdict? {
        if (answered || mode != Mode.KEY_TO_GLYPH) return null
        if (question.options.none { it.id == id }) return null
        return settle(Verdict(question.serial, question.entry, null, id))
    }

    private fun settle(v: Verdict): Verdict {
        lastVerdict = v
        if (v.isRight) {
            right++
            streak++
        } else {
            wrong++
            streak = 0
        }
        return v
    }

    /**
     * 落下一題。[from] 係叫嗰陣以為自己喺邊一題 —— 自動跳題、撳「下一題」、
     * 實體鍵盤 Enter 隨時撞埋一齊，第二下嗰陣題目已經換咗，對唔上就唔郁，
     * 唔會一下跳過兩題。未答嘅題亦唔會跳。
     */
    fun next(from: Int = question.serial): Boolean {
        if (from != question.serial || !answered) return false
        question = newQuestion(avoid = question.entry)
        return true
    }

    private fun newQuestion(avoid: QuizGlyph?): Question {
        // Filter before drawing: preserve duplicate weights without an unbounded retry loop.
        val eligible = if (avoid == null) glyphs else glyphs.filter { it.id != avoid.id }.ifEmpty { glyphs }
        val e = eligible[random.nextInt(eligible.size)]
        if (mode == Mode.GLYPH_TO_KEY) return Question(++serial, e, emptyList())
        // Sample distinct key groups directly. Skewed lesson weights must not collapse four
        // available answers into a one-option question after thirty unlucky retries.
        val pool = distractors.ifEmpty { glyphs }
        val others = pool.filter { it.key != e.key }.groupBy { it.key }.values
            .shuffled(random).take(3).map { group -> group[random.nextInt(group.size)] }
        return Question(++serial, e, (others + e).shuffled(random))
    }

    companion object {
        val ALL_GLYPHS: List<QuizGlyph> = AUX_SHAPES.entries.flatMap { (key, shapes) ->
            shapes.flatMap { s -> s.glyphs.map { QuizGlyph(key, s, it) } }
        }

        private val THIRD_GLYPHS = ALL_GLYPHS.filterNot { it.shape.fifthOnly }

        fun glyphsFor(generation: Int): List<QuizGlyph> =
            if (generation == 3) THIRD_GLYPHS else ALL_GLYPHS
    }
}
