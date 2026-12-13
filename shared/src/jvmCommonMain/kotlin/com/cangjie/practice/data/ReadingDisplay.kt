package com.cangjie.practice.data

/** 讀音可任意組合。缺某一項資料只影響該字，唔會令其他項目一齊消失。 */
data class ReadingDisplay(
    val jyutping: Boolean,
    val pinyin: Boolean,
    val bopomofo: Boolean
) {
    val count: Int get() = listOf(jyutping, pinyin, bopomofo).count { it }

    fun forChar(info: CharInfo) = ReadingDisplay(
        jyutping && info.jyutping.isNotBlank(),
        pinyin && info.pinyin.isNotBlank(),
        bopomofo && info.bopomofo.isNotBlank()
    )

    /** 詞語可有自己嘅讀音，唔可以由個別字有冇資料推斷。＊嘅圖例見 WordsBlock。 */
    fun wordText(word: Word): String = buildList {
        if (jyutping && word.jyutping.isNotBlank()) add(word.jyutping)
        if (pinyin && word.pinyin.isNotBlank()) add(word.pinyin)
        if (bopomofo && word.bopomofo.isNotBlank()) {
            add(word.bopomofo + if (word.bopomofoFromPinyin) "＊" else "")
        }
    }.joinToString("・")
}
