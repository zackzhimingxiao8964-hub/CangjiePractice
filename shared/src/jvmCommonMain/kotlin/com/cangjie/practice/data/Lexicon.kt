package com.cangjie.practice.data

/**
 * 字義嘅其餘幾樣：香港粵語釋義（粵典）、英文（CC-CEDICT）、詞語、港台字形標準。
 * 碼表嘅緊湊格式見 `tools/lexicon.py`；呢度淨係負責解返開。
 *
 * 教育部嗰份中文釋義喺 [CharMeaning]（授權禁止改作，要原文照搬，所以分開擺）。
 */

private const val RS = '\u001E'   // 條目之間
private const val US = '\u001F'   // 欄位之間
private const val GS = '\u001D'   // 義項入面嘅粵語／英文／例句

/** 字義同字形跟邊度嘅標準。預設香港。 */
enum class Region(val label: String, val note: String) {
    HK(
        "香港",
        "香港粵語語料、朗文小學分級及香港字形參考。"
    ),
    TW(
        "台灣",
        "台灣書面與口語語料、國小字頻及教育部字形參考。"
    );

    companion object {
        fun of(ordinal: Int): Region = entries.getOrElse(ordinal) { HK }
    }
}

/** 粵典一個義項：粵語解釋、英文解釋，同第一句例句（連英譯）。 */
data class YueSense(val yue: String, val eng: String, val example: String, val exampleEng: String)

/** 粵典一個條目（同一個讀音、同一個詞性）。 */
data class YueEntry(val jyutping: String, val pos: String, val senses: List<YueSense>) {
    companion object {
        fun unpack(packed: String): List<YueEntry> {
            if (packed.isEmpty()) return emptyList()
            return packed.split(RS).mapNotNull { e ->
                val f = e.split(US)
                if (f.size < 3) return@mapNotNull null
                YueEntry(
                    jyutping = f[0],
                    pos = f[1],
                    senses = f.drop(2).map { s ->
                        val p = s.split(GS)
                        YueSense(p.getOrElse(0) { "" }, p.getOrElse(1) { "" },
                            p.getOrElse(2) { "" }, p.getOrElse(3) { "" })
                    }.filter { it.yue.isNotEmpty() || it.eng.isNotEmpty() }
                )
            }.filter { it.senses.isNotEmpty() }
        }
    }
}

/** CC-CEDICT 一個讀音嘅英文釋義。 */
data class EnglishSense(val pinyin: String, val defs: String) {
    companion object {
        fun unpack(packed: String): List<EnglishSense> {
            if (packed.isEmpty()) return emptyList()
            return packed.split(RS).mapNotNull { e ->
                val i = e.indexOf(US)
                if (i < 0) null else EnglishSense(e.substring(0, i), e.substring(i + 1))
            }
        }
    }
}

/**
 * 一個詞語。英文有兩個來源：[english] 係 CC-CEDICT，[yueEnglish] 係粵典嘅英文解釋；
 * [yue] 係粵典嘅粵語解釋。
 */
data class Word(
    val text: String,
    val jyutping: String,
    val pinyin: String,
    val english: String,
    val yue: String,
    val yueEnglish: String,
    private val src: Int,
    /** 教育部原詞注音，或按 CC-CEDICT 原資料嘅音節邊界轉寫。 */
    val bopomofo: String = "",
    val bopomofoFromPinyin: Boolean = false
) {
    val fromWordsHk: Boolean get() = src and 1 != 0
    val fromCedict: Boolean get() = src and 2 != 0

    /** 一行英文：粵典有就用粵典（經人手覆核、以香港用法為準），冇先用 CC-CEDICT。 */
    val gloss: String get() = yueEnglish.ifEmpty { english }
}

/** 教育部釋義淨係一句「「X」的異體字。」嗰陣，回 X；有正式釋義就 null。 */
private val MOE_VARIANT = Regex("^「(.+?)」的異體字。?$")

fun List<CharMeaning>.variantOf(): String? {
    if (isEmpty()) return null
    val targets = map { MOE_VARIANT.matchEntire(it.text.trim())?.groupValues?.get(1) ?: return null }
    return targets.distinct().singleOrNull()
}

/**
 * 教育部釋義嘅一行版本，異體字換成正字嗰條。
 *
 * 「綫」教育部淨係寫「「線」的異體字。」—— 出題卡得兩行位，淨係話人知係異體冇乜用，
 * 所以改出「線」嗰條，前面標「〔同「線」〕」。釋義本身一個字都冇改（授權禁止改作），
 * 個標記係 App 自己加、而且用六角括號分開，唔會混入原文。
 * 教育部根本冇收（「着」）而台灣寫法有收，就出台灣寫法嗰條。
 */
fun CharInfo.moePreview(): String {
    val own = meanings
    val std = standardMeanings
    val target = own.variantOf()
    return when {
        target != null && std.isNotEmpty() -> "〔同「$target」〕" + std.preview
        own.isEmpty() && std.isNotEmpty() ->
            (otherForm(Region.TW)?.let { "〔參閱「$it」〕" } ?: "") + std.preview
        else -> own.preview
    }
}

/** 粵典嘅一行版本：第一個義項嘅粵語解釋。呢個字冇收、香港寫法有收，就用香港寫法嗰條。 */
fun CharInfo.yuePreview(): String {
    val own = cantonese
    val first = own.ifEmpty { cantoneseStd }.firstOrNull()?.senses?.firstOrNull()?.yue.orEmpty()
    if (own.isEmpty() && first.isNotEmpty()) {
        otherForm(Region.HK)?.let { return "〔香港寫「$it」〕$first" }
    }
    return first
}

/** 出題卡嗰行中文：跟 [Region] 揀邊本行先，冇就用另一本。 */
fun CharInfo.chinesePreview(region: Region): String =
    if (region == Region.HK) yuePreview().ifEmpty { moePreview() }
    else moePreview().ifEmpty { yuePreview() }
