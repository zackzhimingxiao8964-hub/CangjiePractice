package com.cangjie.practice.data

/**
 * Unicode 漢字區塊表。同 `tools/blocks.py` 一定要保持一致 —— 碼表入面 `chars.blk`
 * 就係用嗰邊嘅代號寫入去。
 *
 * 唔用 [Character.isIdeographic]：佢跟裝置嗰個 ICU 嘅 Unicode 版本，
 * 舊機（Android 7–12）唔識擴展 H／I／J 區，貼隻擴展區字入去會當唔係漢字，
 * 查字同文章模式就會靜雞雞漏咗佢。呢度自己拉一份區塊表，邊部機都一樣。
 */
object UnicodeBlocks {

    /** [id] 對應碼表 `blk` 欄；[han] 為真代表係漢字本體（會出題）。 */
    data class Block(
        val id: String,
        val label: String,
        val first: Int,
        val last: Int,
        val han: Boolean = true
    ) {
        val range: String get() = "U+%04X–U+%04X".format(first, last)
        operator fun contains(cp: Int): Boolean = cp in first..last
    }

    /** 漢字本體，由基本區到擴展 J 區（Unicode 18.0）。次序照碼位排；範圍跟 Blocks.txt。 */
    val HAN: List<Block> = listOf(
        Block("ExtA", "擴展 A 區", 0x3400, 0x4DBF),
        Block("URO", "基本區", 0x4E00, 0x9FFF),
        Block("Compat", "相容漢字", 0xF900, 0xFAFF),
        Block("ExtB", "擴展 B 區", 0x20000, 0x2A6DF),
        Block("ExtC", "擴展 C 區", 0x2A700, 0x2B73F),
        Block("ExtD", "擴展 D 區", 0x2B740, 0x2B81F),
        Block("ExtE", "擴展 E 區", 0x2B820, 0x2CEAF),
        Block("ExtF", "擴展 F 區", 0x2CEB0, 0x2EBEF),
        Block("ExtI", "擴展 I 區", 0x2EBF0, 0x2EE5F),
        Block("CompatSupp", "相容漢字補充", 0x2F800, 0x2FA1F),
        Block("ExtG", "擴展 G 區", 0x30000, 0x3134F),
        Block("ExtH", "擴展 H 區", 0x31350, 0x323AF),
        Block("ExtJ", "擴展 J 區", 0x323B0, 0x3347F)
    )

    /** 同漢字有關但唔算漢字本體，碼表查得到、唔會攞去出題。 */
    private val NON_HAN: List<Block> = listOf(
        Block("RadSupp", "部首補充", 0x2E80, 0x2EFF, han = false),
        Block("Kangxi", "康熙部首", 0x2F00, 0x2FDF, han = false),
        Block("IDC", "表意文字描述符", 0x2FF0, 0x2FFF, han = false),
        Block("Strokes", "漢字筆畫", 0x31C0, 0x31EF, han = false)
    )

    private val ALL: List<Block> = HAN + NON_HAN
    private val BY_ID: Map<String, Block> = ALL.associateBy { it.id }

    /** 碼表冇歸類到嘅（假名、注音、希臘字母、標點、數字符號…）。 */
    val OTHER = Block("Other", "其他符號", 0, 0, han = false)

    /** 由碼表 `blk` 欄查返個區塊；認唔到就當「其他符號」。 */
    fun byId(id: String): Block = BY_ID[id] ?: OTHER

    /** 係咪漢字本體。取代 [Character.isIdeographic]。 */
    // UnicodeData.txt 18.0.0 includes gaps and reserved tails inside the named blocks.
    // This must also work on Android 7 with an older ICU and Kotlin/JVM on JDK 21.
    fun isHan(cp: Int): Boolean = when (cp) {
        in 0x3400..0x4DBF, in 0x4E00..0x9FFF, in 0xF900..0xFA6D, in 0xFA70..0xFAD9,
        in 0x20000..0x2A6DF, in 0x2A700..0x2B81E, in 0x2B820..0x2CEAD, in 0x2CEB0..0x2EBE0,
        in 0x2EBF0..0x2EE5D, in 0x2F800..0x2FA1D, in 0x30000..0x3134A, in 0x31350..0x33479 -> true
        else -> false
    }
}

/** 由碼表 `blk` 欄拎個中文名出嚟顯示，例如 "ExtJ" → "擴展 J 區"。 */
val CharInfo.blockLabel: String get() = UnicodeBlocks.byId(block).label
