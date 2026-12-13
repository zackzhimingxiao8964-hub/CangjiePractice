package com.cangjie.practice.data

/**
 * 逐字拆碼：一個字分做邊幾個部件、每個部件出邊幾個碼。
 *
 * 資料由 `tools/build_split.py` 預先算好，放喺資料庫 `split` 表。每個拆解都要同碼表對得上
 * （各部件貢獻嘅碼砌返埋一定等於該字嘅倉頡碼）先會收錄，當中標記 L 嘅字形碼由其他例字推斷。
 */
// 作偏旁時有指定字根。只在實際拆碼吻合時採用，保留字庫原有的推定標記供核查。
private val componentRoots = mapOf(
    "曰" to "a", "冂" to "b", "冖" to "b", "爫" to "b", "釒" to "c", "丷" to "c", "八" to "c",
    "又" to "e", "氵" to "e", "灬" to "f", "⺌" to "f", "士" to "g", "⺮" to "h", "丿" to "h",
    "丶" to "i", "广" to "i", "厶" to "i", "宀" to "j", "乂" to "k", "疒" to "k", "丨" to "l",
    "衤" to "l", "厂" to "m", "工" to "m", "亅" to "n", "⺈" to "n", "亻" to "o", "忄" to "p",
    "⺗" to "p", "勹" to "p", "扌" to "q", "匚" to "s", "艹" to "t", "凵" to "u", "屮" to "u",
    "囗" to "w", "亠" to "y", "辶" to "y"
)

data class SplitPart(val comp: String, val code: String, val take: Char) {

    val isAuxiliary: Boolean get() = componentRoots[comp] == code

    /** 呢個部件係點取碼。 */
    val takeLabel: String
        get() = if (isAuxiliary) "輔助字形" else when (take) {
            'F' -> "全取"
            'H' -> "取首尾"
            'T' -> "取首、次、尾"
            'D' -> "取首、次"
            'S' -> "只取首碼"
            'E' -> "只取尾碼"
            else -> "推定字形碼"  // L：部件本身嘅碼同佢喺字入面出嘅碼唔同，例如「亻」出「人」
        }

    /** [takeLabel] 嘅短版，擺喺拆字動畫嗰啲細格度。 */
    val takeShort: String
        get() = if (isAuxiliary) "輔形" else when (take) {
            'F' -> "全取"
            'H' -> "首尾"
            'T' -> "首次尾"
            'D' -> "首次"
            'S' -> "取首"
            'E' -> "取尾"
            else -> "推定"
        }
}

/**
 * 由部件本身嘅碼 [own] 反推「取咗邊幾個位」。取碼方式同 `tools/build_split.py`
 * 嗰邊生資料嗰陣一模一樣，所以推完一定要對返 [code] ——
 * 對唔上（資料有出入、或者 take 係 L 字形碼）就寧願唔演呢一步。
 *
 * [own] 同 [code] 一樣嗰陣都返 null：冇嘢淘汰，演出嚟等於空轉。
 * 拆字動畫（演「本身成串碼 → 淘汰」）同拆碼練習（出「取咗邊幾個」題）都靠佢。
 */
fun takenOf(own: String, code: String, take: Char): List<Int>? {
    if (own.isEmpty() || own == code || own.length > 6) return null
    val idx = when (take) {
        'F' -> own.indices.toList()
        'H' -> if (own.length >= 2) listOf(0, own.lastIndex) else null
        'T' -> if (own.length >= 3) listOf(0, 1, own.lastIndex) else null
        'D' -> if (own.length >= 2) listOf(0, 1) else null
        'S' -> listOf(0)
        'E' -> listOf(own.lastIndex)
        else -> null
    } ?: return null
    return if (idx.map { own[it] }.joinToString("") == code) idx else null
}

data class CharSplit(val op: Char, val code: String, val parts: List<SplitPart>) {

    val structure: String get() = STRUCTURES[op] ?: "組合"

    fun roleOf(i: Int): String = if (i == 0) "字首" else "字身"

    companion object {
        private val STRUCTURES = mapOf(
            '⿰' to "左右", '⿱' to "上下", '⿲' to "左中右", '⿳' to "上中下",
            '⿴' to "全包圍", '⿵' to "上包下", '⿶' to "下包上", '⿷' to "左包右",
            '⿸' to "左上包", '⿹' to "右上包", '⿺' to "左下包", '⿻' to "疊合"
        )

        /** "言2H射3T" + "yrhhi" -> [言 yr 首尾、射 hhi 首次尾]。部件可以係擴展區字，要按碼位行。 */
        fun unpack(packed: String, code: String): List<SplitPart> {
            if (code.length !in 2..5 || code.any { it !in 'a'..'z' }) return emptyList()
            val out = ArrayList<SplitPart>(4)
            var i = 0
            var pos = 0
            while (i < packed.length) {
                val cp = packed.codePointAt(i)
                val n = Character.charCount(cp)
                if (cp in 0xD800..0xDFFF || i + n + 1 >= packed.length) return emptyList()
                val len = packed[i + n] - '0'
                val take = packed[i + n + 1]
                if (len !in 1..5 || pos + len > code.length || take !in "FHTDSEL") return emptyList()
                out.add(SplitPart(packed.substring(i, i + n), code.substring(pos, pos + len), take))
                pos += len
                i += n + 2
            }
            return if (out.size >= 2 && pos == code.length) out else emptyList()
        }
    }
}

/** 五碼可能係缺少部件資料嘅分體字，只標碼序。 */
fun positionLabels(n: Int): List<String> = when (n) {
    1 -> listOf("單碼")
    2 -> listOf("首", "尾")
    3 -> listOf("首", "次", "尾")
    4 -> listOf("首", "次", "三", "尾")
    else -> List(n) { "第${it + 1}碼" }
}

data class SplitRule(
    val title: String,
    val body: String,
    val examples: List<String>,
    val taiwanBody: String,
    val taiwanTitle: String = title
)

/** 拆碼規則概要。字例嘅碼同拆解一律即場查碼表，唔會寫死。 */
val SPLIT_RULES: List<SplitRule> = listOf(
    SplitRule(
        "一、拆字次序",
        "由外到內、由上到下、由左到右。",
        listOf("明", "早", "國", "近"),
        taiwanBody = "依序從外到內、從上到下、從左到右。"
    ),
    SplitRule(
        "二、連體字最多四碼",
        "拆唔開做獨立部件嘅字叫連體字。最多取首、次、三、尾四碼，四個字根或以下就取晒。",
        listOf("山", "女", "車", "馬", "鳥"),
        taiwanBody = "無法分成獨立部件的字稱為連體字。最多取首、次、三、尾四碼。四個字根以下全取。"
    ),
    SplitRule(
        "三、分體字嘅字首同字身",
        "第一個部件叫字首，剩低嘅係字身。字首取首尾，字身取首、次、尾，全字最多五碼。",
        listOf("明", "想", "謝", "語"),
        taiwanBody = "第一個部件為字首，其餘為字身。字首取首尾，字身取首、次、尾，全字最多五碼。",
        taiwanTitle = "三、分體字的字首與字身"
    ),
    SplitRule(
        "四、字首得一個字根",
        "字首淨係得一個字根，就只取嗰一碼。字身仍然最多取三碼。",
        listOf("信", "你", "字", "打", "花"),
        taiwanBody = "字首只有一個字根時只取一碼。字身仍可取三碼。",
        taiwanTitle = "四、字首只有一個字根"
    ),
    SplitRule(
        "五、三個或以上部件",
        "中間嘅部件通常只取一碼，全字最多五碼。",
        listOf("聽", "器", "賓", "意"),
        taiwanBody = "中間的部件通常只取一碼，全字最多五碼。",
        taiwanTitle = "五、三個以上的部件"
    ),
    SplitRule(
        "六、包圍結構外面行先",
        "外框係字首，入面係字身。全包圍、上包下、左上包、左下包都適用。",
        listOf("國", "回", "園", "病", "過"),
        taiwanBody = "外框為字首，內側為字身。適用於全包圍、上包下、左上包與左下包。",
        taiwanTitle = "六、包圍結構先取外框"
    ),
    SplitRule(
        "七、偏旁按對應字根取碼",
        "亻＝人、氵＝水、艹＝廿、辶＝卜、忄＝心、扌＝手、宀＝十。",
        listOf("你", "江", "花", "近", "快", "打", "字"),
        taiwanBody = "亻＝人、氵＝水、艹＝廿、辶＝卜、忄＝心、扌＝手、宀＝十。"
    ),
    SplitRule(
        "八、特殊字形用「難」X",
        "部分特殊字形用 X（難）代替。",
        listOf("龜", "興", "慶", "鹿"),
        taiwanBody = "部分特殊字形以 X（難）代替。",
        taiwanTitle = "八、特殊字形使用「難」X"
    ),
)
