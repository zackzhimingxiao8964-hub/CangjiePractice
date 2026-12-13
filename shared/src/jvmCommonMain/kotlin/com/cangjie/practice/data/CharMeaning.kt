package com.cangjie.practice.data

/**
 * 一個字嘅中文釋義，嚟自教育部《重編國語辭典修訂本》。
 *
 * 授權係「創用 CC 姓名標示－**禁止改作** 3.0 臺灣」，所以 [text] 由碼表到畫面
 * 全程都係原文，一個字都冇改過 —— 唔改寫、唔摘要、唔淨係攞第一條。
 * 出題嗰陣位細，就淨係喺畫面度截住尾（[preview]），完整原文喺字典嘅字卡度睇得返曬。
 *
 * 多音字（「行」ㄒㄧㄥˊ／ㄏㄤˊ）一個音一條，次序照原檔嘅「多音排序」。
 */
data class CharMeaning(
    /** 該條讀音嘅注音，例如 `ㄏㄤˊ`。原檔冇就係空。 */
    val bopomofo: String,
    /** 釋義原文，換行同原檔一樣。 */
    val text: String
) {
    /**
     * 位唔夠嗰陣顯示嘅一行版本：換行同連續空白壓做一個空格，內容一個字都冇少，
     * 淨係交返俾 `Text` 用 `maxLines` 截。同 CSS 嘅 ellipsis 一樣，唔算改作。
     */
    val oneLine: String
        get() = buildString(text.length) {
            for (c in text) {
                val ch = if (c == '\n' || c == '\r' || c == '\t') ' ' else c
                if (ch == ' ' && (isEmpty() || last() == ' ')) continue
                append(ch)
            }
        }.trim()

    companion object {
        private const val RS = '\u001E'   // 條目之間
        private const val US = '\u001F'   // 注音同釋義之間

        /** 解開碼表 `chars.zh` 嗰個緊湊格式，見 `tools/meanings.py`。 */
        fun unpack(packed: String): List<CharMeaning> {
            if (packed.isEmpty()) return emptyList()
            return packed.split(RS).mapNotNull { entry ->
                if (entry.isEmpty()) return@mapNotNull null
                val i = entry.indexOf(US)
                if (i < 0) CharMeaning("", entry)
                else CharMeaning(entry.substring(0, i), entry.substring(i + 1))
            }
        }
    }
}

/** 出題卡淨係擺得落一兩行，所以攞頭嗰個音嘅釋義做代表。 */
val List<CharMeaning>.preview: String
    get() = firstOrNull()?.oneLine.orEmpty()
