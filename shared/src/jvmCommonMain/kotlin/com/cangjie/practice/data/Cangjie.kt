package com.cangjie.practice.data

/** 倉頡字母（主根）、鍵盤佈局與練習範圍定義。 */
object Cangjie {

    /** 26 個鍵對應的倉頡字母。X 為「難」，Z 為「重」（三代起已不用作字根）。 */
    val radicalOf: Map<Char, Char> = mapOf(
        'a' to '日', 'b' to '月', 'c' to '金', 'd' to '木', 'e' to '水',
        'f' to '火', 'g' to '土', 'h' to '竹', 'i' to '戈', 'j' to '十',
        'k' to '大', 'l' to '中', 'm' to '一', 'n' to '弓', 'o' to '人',
        'p' to '心', 'q' to '手', 'r' to '口', 's' to '尸', 't' to '廿',
        'u' to '山', 'v' to '女', 'w' to '田', 'x' to '難', 'y' to '卜', 'z' to '重'
    )

    fun keyOf(radical: Char): Char? = radicalOf.entries.firstOrNull { it.value == radical }?.key

    /** "jnd" -> "十弓木" */
    fun toRadicals(code: String): String =
        code.map { radicalOf[it.lowercaseChar()] ?: it }.joinToString("")

    /** 四大類別，用於字根表。 */
    val categories: List<Pair<String, String>> = listOf(
        "哲理類" to "abcdefg",
        "筆畫類" to "hijklmn",
        "人體類" to "opqr",
        "字形類" to "stuvwy",
        "特殊鍵" to "xz"
    )

    val categoryNote: Map<String, String> = mapOf(
        "哲理類" to "取自天地萬物，共七個字母。",
        "筆畫類" to "取自基本筆畫形狀，共七個字母。",
        "人體類" to "取自人體部位，共四個字母。",
        "字形類" to "取自常見字形結構，共六個字母。",
        "特殊鍵" to "「難」用於難以拆分的特殊字形；「重」自第三代起已不再用作字根。"
    )

    /** 標準 QWERTY 鍵盤上的倉頡佈局。 */
    val keyboardRows: List<String> = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

    val mnemonic = "日月金木水火土，竹戈十大中一弓，人心手口，尸廿山女田卜。"

    const val MAX_CODE_LEN = 6
}

/** Keep corpus frequency, school references and encodings separate. */
enum class ScopeGroup(val title: String) {
    DAILY("日常用字"),
    SCHOOL("小學參考"),
    FORMS("字形專練"),
    LEVEL("按字集"),
    BLOCK("按 Unicode 區塊")
}

/**
 * 練習取字範圍。
 *
 * tier 由資料庫預先計算：1–3 為香港小學程度，4–5 為 Big5 常用／次常用，餘此類推；
 * **tier 0 唔係漢字**（部首、筆畫、假名、注音、標點…），所有範圍都由 1 起計，唔會出到嗰啲。
 *
 * [blockId] 唔空嘅話就係區塊範圍，同 [UnicodeBlocks] 對得返，取字只限該區碼位。
 */
enum class Scope(
    val label: String,
    val desc: String,
    val minTier: Int,
    val maxTier: Int,
    val blockId: String = ""
) {
    COMMON("日常常用字", "當地語料排名 1–1,000", 1, 9),
    COMMON2("次常用字", "當地語料排名 1,001–2,000", 1, 9),
    LESS("較少用字", "當地語料排名 2,001–3,000", 1, 9),
    SCHOOL_DAILY("小學常用字", "小學參考字與日常首千字的交集", 1, 3),
    P12("小一至小二", "", 1, 1),
    P34("小三至小四", "", 2, 2),
    P56("小五至小六", "", 3, 3),
    PRIMARY("小學參考全表", "所有參考級別", 1, 3),
    HISTORICAL("古已有之的字形", "如「云、后、网」等，字典附用法說明", 1, 9),
    BIG5_FIRST("香港小學參考字與 Big5 第一字區", "舊版「常用字」範圍", 1, 4),
    BIG5("香港小學參考字與 Big5 全集", "舊版「常用 + 次常用」範圍", 1, 5),
    HKSCS("加香港增補字", "再加 HKSCS 及國際核心字集", 1, 6),
    URO("基本區全部", "CJK 統一漢字 U+4E00–U+9FFF", 1, 7),
    BMP("基本平面全部", "再加擴展 A 區與相容漢字", 1, 8),
    ALL("全部 Unicode 漢字", "連擴展 B 至 J 區，逾十萬字", 1, 9),
    RARE("高階擴展字", "舊版罕用字範圍", 9, 9),

    // 逐個 Unicode 區塊。順序照碼位排。
    B_URO("基本區", "CJK 統一漢字", 1, 9, "URO"),
    B_EXT_A("擴展 A 區", "1999 年加入，多數係古籍用字", 1, 9, "ExtA"),
    B_EXT_B("擴展 B 區", "2001 年加入，全部區入面最大", 1, 9, "ExtB"),
    B_EXT_C("擴展 C 區", "2009 年加入", 1, 9, "ExtC"),
    B_EXT_D("擴展 D 區", "2010 年加入，得二百幾字", 1, 9, "ExtD"),
    B_EXT_E("擴展 E 區", "2015 年加入", 1, 9, "ExtE"),
    B_EXT_F("擴展 F 區", "2017 年加入", 1, 9, "ExtF"),
    B_EXT_G("擴展 G 區", "2020 年加入，第三平面之始", 1, 9, "ExtG"),
    B_EXT_H("擴展 H 區", "2022 年加入", 1, 9, "ExtH"),
    B_EXT_I("擴展 I 區", "2023 年加入，康熙字典補遺", 1, 9, "ExtI"),
    B_EXT_J("擴展 J 區", "2025 年加入，最新嗰批", 1, 9, "ExtJ"),
    B_COMPAT("相容漢字", "為咗同舊編碼對應而重複收錄", 1, 9, "Compat"),
    B_COMPAT_SUPP("相容漢字補充", "相容漢字嘅補充區", 1, 9, "CompatSupp");

    val block: UnicodeBlocks.Block? get() = if (blockId.isEmpty()) null else UnicodeBlocks.byId(blockId)

    val group: ScopeGroup get() = when (this) {
        COMMON, COMMON2, LESS -> ScopeGroup.DAILY
        P12, P34, P56, PRIMARY, SCHOOL_DAILY -> ScopeGroup.SCHOOL
        HISTORICAL -> ScopeGroup.FORMS
        else -> if (blockId.isEmpty()) ScopeGroup.LEVEL else ScopeGroup.BLOCK
    }

    val regional get() = group == ScopeGroup.DAILY || group == ScopeGroup.SCHOOL

    fun title(region: Region): String {
        if (!regional) return label
        if (region == Region.HK) return "香港$label"
        return "台灣" + when (this) {
            P12 -> "國小低年級"
            P34 -> "國小中年級"
            P56 -> "國小高年級"
            SCHOOL_DAILY -> "國小常用字"
            PRIMARY -> "國小參考全表"
            else -> label
        }
    }

    fun schoolRankLimit(filter: Boolean): Int? = when {
        this == SCHOOL_DAILY -> 1000
        !filter -> null
        this == P12 -> 1000
        this == P34 -> 2000
        this == P56 -> 3000
        else -> null
    }

    fun description(options: PracticeOptions): String = when (group) {
        ScopeGroup.SCHOOL -> when (this) {
            SCHOOL_DAILY -> "全部年級與日常首千字的交集"
            PRIMARY -> "全部年級，不限字頻"
            else -> schoolRankLimit(options.frequentSchoolOnly)?.let { "限日常前 $it 字" } ?: "不限字頻"
        }
        else -> detail
    }

    /** 取字嘅碼位範圍；非區塊範圍就係成個 Unicode。 */
    val cpFrom: Int get() = block?.first ?: 0
    val cpTo: Int get() = block?.last ?: 0x10FFFF

    /** 選單第二行嘅字。區塊範圍順手講埋佢個碼位範圍。 */
    val detail: String get() = block?.range ?: desc

    companion object {
        val DEFAULT = COMMON
    }
}

data class LookupMatch(val info: CharInfo, val code: String)

data class CharInfo(
    val cp: Int,
    val cj3: List<String>,
    val cj5: List<String>,
    val strokes: Int,
    val radical: Int,
    val jyutping: String,
    val pinyin: String,
    val definition: String,
    val tier: Int,
    val block: String,
    /**
     * 優先採用教育部收錄嘅注音，否則由拼音轉寫，見 [bopomofoFromPinyin]。
     * 兩欄嘅讀音數目同次序可以唔同，例如「危」拼音 wēi，台灣注音 ㄨㄟˊ。
     */
    val bopomofo: String = "",
    /**
     * 讀音邊度嚟：低 4 bit 粵拼、bit 4–7 拼音，值見 [ReadingSource]；
     * bit 8 = 兩地讀音有分歧（見 [taiwanDiffers]）。
     */
    private val readingSrc: Int = 0,
    /**
     * 中文釋義原文（教育部《重編國語辭典修訂本》），緊湊格式見 [CharMeaning.unpack]。
     * 收一萬一千幾個單字，罕用字多數係空 —— 嗰啲就靠 [definition] 嘅英文。
     */
    val meaningZh: String = "",
    /** CC-CEDICT 單字英文，每個讀音一條，見 [EnglishSense.unpack]。 */
    val englishPacked: String = "",
    /** 粵典（words.hk）粵語釋義，淨係「已公開」條目，見 [YueEntry.unpack]。 */
    val yuePacked: String = "",
    /** 香港標準字形嘅碼位：等於 [cp] 即係本身就係，0 即係唔知（見 `tools/lexicon.py` standards）。 */
    val hkForm: Int = 0,
    /** 台灣（教育部）標準字形嘅碼位，同上。 */
    val twForm: Int = 0,
    /**
     * 呢個字唔係台灣正字嗰陣（教育部淨係寫「「線」的異體字。」，或者根本冇收），
     * 台灣正字嗰個字嘅釋義原文。一樣係原文照搬。
     */
    val meaningZhStd: String = "",
    /** 粵典冇收呢個字、但係收咗佢香港寫法嗰陣，香港寫法嘅粵典釋義。 */
    val yueStdPacked: String = "",
    /** tools/taiwan_readings.py。低兩位記錄補充注音來源，bit 2 代表首讀有異。 */
    private val zhuyinFlags: Int = 0
) {
    /** 中文釋義，多音字一個音一條。原文照搬，冇改過（授權禁止改作）。 */
    val meanings: List<CharMeaning> get() = CharMeaning.unpack(meaningZh)

    /** 台灣正字嘅教育部釋義（見 [meaningZhStd]）。 */
    val standardMeanings: List<CharMeaning> get() = CharMeaning.unpack(meaningZhStd)

    /** 粵典粵語釋義；呢個字冇收就係空，香港寫法嘅見 [cantoneseStd]。 */
    val cantonese: List<YueEntry> get() = YueEntry.unpack(yuePacked)
    val cantoneseStd: List<YueEntry> get() = YueEntry.unpack(yueStdPacked)

    /** CC-CEDICT 英文，常用讀音行先。 */
    val englishSenses: List<EnglishSense> get() = EnglishSense.unpack(englishPacked)

    /**
     * 出題卡嗰一行英文：Unihan 最精簡，行先；Unihan 冇收就用 CC-CEDICT 第一個讀音，
     * 再冇就用粵典嘅英文解釋。
     */
    val englishGloss: String
        get() = definition
            .ifEmpty { englishSenses.firstOrNull()?.defs.orEmpty() }
            .ifEmpty { (cantonese.ifEmpty { cantoneseStd }).firstOrNull()?.senses?.firstOrNull()?.eng.orEmpty() }

    fun formIn(region: Region): Int = if (region == Region.HK) hkForm else twForm

    /**
     * 呢個地區標準寫法唔係呢個字嗰陣，回嗰個寫法（香港寫「衞」、台灣寫「衛」）；
     * 本身就係標準、或者唔知，回 null。
     */
    fun otherForm(region: Region): String? {
        val f = formIn(region)
        return if (f > 0 && f != cp) String(Character.toChars(f)) else null
    }

    val jyutpingSource: ReadingSource get() = ReadingSource.of(readingSrc and 15)

    val pinyinSource: ReadingSource get() = ReadingSource.of((readingSrc shr 4) and 15)

    val bopomofoSource: ReadingSource
        get() = when (zhuyinFlags and 3) {
            1, 3 -> ReadingSource.DICT  // 教育部原音或 CC-CEDICT 轉寫
            2 -> ReadingSource.VARIANT  // 教育部明確指向正字
            else -> pinyinSource
        }

    val bopomofoFromPinyin: Boolean
        get() = bopomofo.isNotEmpty() && (zhuyinFlags and 3 == 0 || zhuyinFlags and 3 == 3)

    /** 首讀同拼音首讀唔同，包括 Unihan kMandarin 兩地排序同教育部實收讀音。 */
    val taiwanDiffers: Boolean
        get() = if (zhuyinFlags == 0) readingSrc and 256 != 0 else zhuyinFlags and 4 != 0

    val text: String get() = String(Character.toChars(cp))

    fun codes(gen: Int): List<String> = if (gen == 3) cj3 else cj5

    fun primary(gen: Int): String = codes(gen).firstOrNull() ?: ""

    fun hasGen(gen: Int): Boolean = codes(gen).isNotEmpty()

    /** 三代與五代取碼是否不同。 */
    val gensDiffer: Boolean
        get() = cj3.isNotEmpty() && cj5.isNotEmpty() && cj3.first() != cj5.first()

    val unicodeLabel: String get() = "U+%04X".format(cp)
}

/**
 * 讀音邊度嚟。Unihan 得四萬幾個字有普通話音、三萬個有粵音，碼表十萬個字
 * 一大半（多數係擴展 B 區以上嘅罕用字）字典查唔到音，所以起碼表嗰陣會用
 * 異體字同聲旁補（見 `tools/readings.py`）。推返嚟嘅要標清楚，唔好扮字典。
 */
enum class ReadingSource(val label: String) {
    NONE(""),
    DICT(""),
    VARIANT("異體"),
    PHONETIC("推測"),
    GUESS("存疑");

    val isInferred: Boolean get() = this == VARIANT || this == PHONETIC || this == GUESS

    companion object {
        fun of(v: Int): ReadingSource = entries.getOrElse(v) { NONE }
    }
}

val KANGXI_RADICALS =
    "一丨丶丿乙亅二亠人儿入八冂冖冫几凵刀力勹匕匚匸十卜卩厂厶又口囗土士夂夊夕大女子宀寸小尢尸屮山巛工己巾干幺广廴廾弋弓彐彡彳" +
    "心戈戶手支攴文斗斤方无日曰月木欠止歹殳毋比毛氏气水火爪父爻爿片牙牛犬玄玉瓜瓦甘生用田疋疒癶白皮皿目矛矢石示禸禾穴立" +
    "竹米糸缶网羊羽老而耒耳聿肉臣自至臼舌舛舟艮色艸虍虫血行衣襾見角言谷豆豕豸貝赤走足身車辛辰辵邑酉釆里" +
    "金長門阜隶隹雨青非面革韋韭音頁風飛食首香馬骨高髟鬥鬯鬲鬼魚鳥鹵鹿麥麻黃黍黑黹黽鼎鼓鼠鼻齊齒龍龜龠"
