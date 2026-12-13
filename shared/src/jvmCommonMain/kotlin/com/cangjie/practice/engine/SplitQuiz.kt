package com.cangjie.practice.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cangjie.practice.data.CharInfo
import com.cangjie.practice.data.CharSplit
import com.cangjie.practice.data.takenOf
import kotlin.random.Random

/**
 * 拆碼練習（課程第三步）：四揀一，練「點拆、點取碼」，唔係練手指。
 *
 * 字根測驗考嘅係「認得字形」，打字考嘅係「打得出」—— 中間仲差一步：識唔識將個字拆開、
 * 每件部件取邊幾個碼。以前課程冇呢步，答錯打字題淨係見到正確答案，唔知錯喺邊。兩種題：
 *
 *  - [Kind.PART]：「謝」入面嘅「言」（本身係卜一一口）喺呢度出咩碼？—— 練取碼規則
 *    （字首取首尾、字身取首次尾…）。選項就係同一件部件用其他取法取出嚟嘅碼，
 *    即係學倉頡嗰陣最常犯嘅錯。
 *  - [Kind.CODE]：「明」點拆？揀啱成個字嘅字根 —— 部件取法唔夠嚟出題（連體字、單一字根部件）
 *    嗰陣用。干擾項係調轉次序、換一個學過嘅字根、少一個或者多一個碼。
 *
 * 同 [RadicalQuiz]、[TypingSession] 一樣唔識畫嘢、唔識資料庫，喺 desktopTest 度直接測。
 * 答案框要畫 [lastVerdict]（見 [RadicalQuiz] 講點解唔可以即場用 [question] 砌）。
 */
class SplitQuiz(val questions: List<Question>) {

    enum class Kind { PART, CODE }

    /**
     * 出題要嘅料：一隻字（[gen] 嗰代嘅主碼同全部收錄碼 —— 干擾項唔可以係另一個啱嘅碼）、
     * 拆解（可以冇；淨係收「拆解碼 = 主碼」嗰啲）同每件部件本身嘅碼。
     * 帶住 [info]：答完個答案框要用返字卡嗰個拆解（`SplitBreakdown`）解釋。
     */
    class Item(
        val info: CharInfo,
        val gen: Int,
        val split: CharSplit?,
        val ownCodes: List<String>
    ) {
        val code: String get() = info.primary(gen)
        val allCodes: List<String> get() = info.codes(gen)
        val text: String get() = info.text
    }

    /**
     * 一題。[options] 同 [answer] 都係細楷字母碼（畫面再換做字根）。
     * [part] 係 PART 題問緊邊件（`split.parts` 嘅索引），CODE 題係 -1。
     */
    class Question(
        val serial: Int,
        val kind: Kind,
        val item: Item,
        val part: Int,
        val options: List<String>,
        val answer: String
    ) {
        /** PART 題嗰件部件本身嘅碼。 */
        val own: String get() = if (part >= 0) item.ownCodes.getOrElse(part) { "" } else ""
    }

    /** 答完嗰刻嘅結果，一出世就定死。 */
    class Verdict(val serial: Int, val question: Question, val picked: String) {
        val isRight: Boolean get() = picked == question.answer
    }

    var index by mutableIntStateOf(0)
        private set
    var lastVerdict by mutableStateOf<Verdict?>(null)
        private set
    var right by mutableIntStateOf(0)
        private set
    var wrong by mutableIntStateOf(0)
        private set

    val total: Int get() = questions.size
    val question: Question? get() = questions.getOrNull(index)
    val answered: Boolean get() = question?.let { lastVerdict?.serial == it.serial } == true
    val finished: Boolean get() = questions.isEmpty() || (index >= questions.lastIndex && answered)

    /** 揀咗第 [i] 個選項。答過咗（連撳兩下）就唔計，回 null。 */
    fun answer(i: Int): Verdict? {
        val q = question ?: return null
        if (answered) return null
        val picked = q.options.getOrNull(i) ?: return null
        val v = Verdict(q.serial, q, picked)
        lastVerdict = v
        if (v.isRight) right++ else wrong++
        return v
    }

    /**
     * 落下一題。[from] 係叫嗰陣以為自己喺邊一題 —— 自動跳題同 Enter 撞埋一齊，
     * 第二下對唔上就唔郁。未答、或者已經係最後一題都唔郁。
     */
    fun next(from: Int = question?.serial ?: -1): Boolean {
        val q = question ?: return false
        if (q.serial != from || !answered || index >= questions.lastIndex) return false
        index++
        return true
    }

    fun restart() {
        index = 0
        lastVerdict = null
        right = 0
        wrong = 0
    }

    companion object {

        /** 選項數。少過呢個數就唔出嗰題（二揀一太易估）。 */
        const val OPTIONS = 4

        /** 倉頡碼最長五碼（X 開頭嘅重碼先會去到六），干擾項唔好長過呢個數。 */
        private const val MAX_LEN = 5

        /**
         * 由 [items] 出最多 [size] 題。[letters] 係學過嘅字母（細楷）—— 換字根嗰類干擾項
         * 淨係由佢度揀，唔會用未教過嘅字母嚟擾亂人。出唔夠題就出少啲，唔會死循環。
         */
        fun build(items: List<Item>, letters: String, size: Int, random: Random = Random.Default): SplitQuiz {
            val alphabet = letters.filter { it in 'a'..'y' }.toSet().toList().ifEmpty { ('a'..'y').toList() }
            val out = ArrayList<Question>(size)
            for (item in items.shuffled(random)) {
                if (out.size >= size) break
                val q = partQuestion(item, alphabet.toSet(), out.size + 1, random)
                    ?: codeQuestion(item, items, alphabet, out.size + 1, random)
                    ?: continue
                out += q
            }
            return SplitQuiz(out)
        }

        /** 揀一件「取法有得揀錯」嘅部件出題；冇就 null。 */
        private fun partQuestion(item: Item, learned: Set<Char>, serial: Int, random: Random): Question? {
            val split = item.split ?: return null
            if (split.code != item.code) return null
            val candidates = split.parts.indices.filter { i ->
                val p = split.parts[i]
                val own = item.ownCodes.getOrElse(i) { "" }
                // 要部件本身嘅碼長過佢出嘅碼，先至有「取咗邊幾個」可言；
                // 而且要對得返取碼規則（見 takenOf），字形碼嗰類（take = L）唔出。
                // 部件本身嘅碼都要淨係用學過嘅字母 —— 唔係選項會出現未教過嘅字根
                !p.isAuxiliary && own.length in 2..6 && own.all { it in learned } && takenOf(own, p.code, p.take) != null
            }
            if (candidates.isEmpty()) return null
            val i = candidates[random.nextInt(candidates.size)]
            val own = item.ownCodes[i]
            val answer = split.parts[i].code
            val wrongs = takeVariants(own).filter { it != answer }.distinct().shuffled(random)
            if (wrongs.size < OPTIONS - 1) return null
            val options = (wrongs.take(OPTIONS - 1) + answer).shuffled(random)
            return Question(serial, Kind.PART, item, i, options, answer)
        }

        /** 同一件部件用唔同取法取出嚟嘅碼：全取、首尾、首次尾、首次、首、尾。 */
        internal fun takeVariants(own: String): List<String> = buildList {
            add(own)
            if (own.length >= 2) {
                add("${own.first()}${own.last()}")
                add(own.take(2))
                add(own.takeLast(2))
            }
            if (own.length >= 3) add(own.take(2) + own.last())
            add(own.take(1))
            add(own.takeLast(1))
        }.distinct()

        private fun codeQuestion(
            item: Item,
            pool: List<Item>,
            alphabet: List<Char>,
            serial: Int,
            random: Random
        ): Question? {
            val answer = item.code
            if (answer.isEmpty()) return null
            val valid = item.allCodes.toSet() + answer
            val cands = LinkedHashSet<String>()
            // 1. 調轉相鄰兩個字根
            for (k in 0 until answer.length - 1) {
                if (answer[k] != answer[k + 1]) {
                    cands += answer.substring(0, k) + answer[k + 1] + answer[k] + answer.substring(k + 2)
                }
            }
            // 2. 換走一個字根（淨係用學過嘅字母）
            repeat(6) {
                val k = random.nextInt(answer.length)
                val c = alphabet[random.nextInt(alphabet.size)]
                if (c != answer[k]) cands += answer.substring(0, k) + c + answer.substring(k + 1)
            }
            // 3. 少咗尾嗰個／多咗一個 —— 唔記得「最多五碼」、或者連體字取多咗
            if (answer.length >= 2) cands += answer.dropLast(1)
            if (answer.length < MAX_LEN) cands += answer + alphabet[random.nextInt(alphabet.size)]
            // 4. 同一課其他字嘅碼（同樣長度），睇落最似
            pool.asSequence().map { it.code }.filter { it.length == answer.length }.forEach { cands += it }

            val wrongs = cands.filter { it.isNotEmpty() && it.length <= MAX_LEN && it !in valid }.shuffled(random)
            if (wrongs.size < OPTIONS - 1) return null
            val options = (wrongs.take(OPTIONS - 1) + answer).shuffled(random)
            return Question(serial, Kind.CODE, item, -1, options, answer)
        }
    }
}
