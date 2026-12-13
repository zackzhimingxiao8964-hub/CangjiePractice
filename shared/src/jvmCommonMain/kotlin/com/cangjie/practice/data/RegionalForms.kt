package com.cangjie.practice.data

/**
 * Regional spelling, modern script conversion and historical usage are separate facts.
 * These rules select extra exercises. They never convert input text or judge one code
 * point as an answer for another. Sources and limits in docs/REGIONAL-FORMS.md.
 */
object RegionalForms {
    // First HK, then TW. Cross-checked as *headwords* only, never a ban on other spellings.
    private const val REVIEWED_PAIRS = "兑兌 卧臥 囱囪 宂冗 峯峰 彝彞 悦悅 愠慍 户戶 敍敘 曬晒 氲氳 污汙 温溫 濕溼 牀床 税稅 羣群 脱脫 葱蔥 蓑簑 藴蘊 蜕蛻 衞衛 裏裡 説說 贋贗 醖醞 鈎鉤 鋭銳 閲閱 麪麵 鼈鱉"

    private class Pairing(val hk: Int, val tw: Int) {
        fun preferred(region: Region) = if (region == Region.HK) hk else tw
        fun other(cp: Int) = if (cp == hk) tw else hk
    }

    private val reviewed = REVIEWED_PAIRS.split(' ').associateByBothForms()
    private fun List<String>.associateByBothForms(): Map<Int, Pairing> = buildMap {
        for (pair in this@associateByBothForms) {
            val entry = Pairing(pair[0].code, pair[1].code)
            put(entry.hk, entry)
            put(entry.tw, entry)
        }
    }

    // Additional, contextual alternatives. 著 and 台 also have independent uses.
    private val alternatives = listOf("線綫", "枱檯", "着著", "台臺").associateByBothForms()

    private data class Example(val short: String, val note: String)
    private val examples = mapOf(
        '云' to Example("古字兼正字", "「云」古時可指天上的雲。今天「白雲」用雲，「人云亦云」的云指說話。"),
        '网' to Example("網的本字", "「网」本指捕捉用的網，古已有此形。今天繁體通常寫「網」。"),
        '从' to Example("古字形", "「从」以兩個人表示跟隨，甲骨文已有這種結構。今天繁體寫「從」。"),
        '气' to Example("古字形", "「气」早已用來表示雲氣、氣息。今天繁體寫「氣」。"),
        '无' to Example("無的古字", "「无」是古籍所記「無」的一種寫法，今天簡體也用這個字形。"),
        '礼' to Example("禮的古字形", "「礼」可追溯到「禮」的古文，後來也見於碑刻。今天繁體通常寫「禮」。"),
        '万' to Example("舊時俗字", "古代字書已記「万」為「萬」的俗字。「万俟」是複姓，保留万。"),
        '众' to Example("舊時俗字", "古代字書已有三個人組成的「众」作「眾」的俗字。今天繁體通常寫「眾」。"),
        '采' to Example("古今有別", "古書用「采」表示摘取，今天常寫「採摘」。「神采」仍用采。"),
        '后' to Example("另有本義", "古代「后」可指君主。今天「皇后」用后，「以後」用後。"),
        '于' to Example("古今有別", "「于」古已有之，可作介詞，也是姓氏。「于先生」保留于，「關於」一般用於。"),
        '几' to Example("另有本義", "古代「几」指小桌一類的家具。今天「茶几」用几，「幾個」用幾。"),
        '干' to Example("按義分字", "「干」古可指盾。「干涉」用干，「乾燥」用乾，「樹幹」用幹。"),
        '斗' to Example("按義分字", "「斗」是古代的量器，也見於「北斗」。表示競爭時用「鬥」，例如「奮鬥」。"),
        '里' to Example("按義分字", "「里」古指居處，也是長度單位。「公里」用里，表示內部時常寫「裏」或「裡」。"),
        '余' to Example("按義分字", "古文「余」可以指自己，也是姓氏。「余先生」用余，「剩餘」用餘。"),
        '面' to Example("按義分字", "「面」古已有臉的意思。「面孔」保留面，食物則可寫「麵」或「麪」。"),
        '舍' to Example("按義分字", "古籍可用「舍」表示捨棄。今天「宿舍」用舍，「捨得」用捨。"),
        '范' to Example("按義分字", "「范」是古已有之的姓氏。「范先生」用范，「範圍」用範。"),
        '帘' to Example("按義分字", "舊時酒店掛的招牌可叫「酒帘」。今天遮擋窗戶的布通常寫「窗簾」。")
    ).mapKeys { it.key.code }
    val historical: Set<Int> get() = examples.keys
    fun isHistorical(cp: Int) = cp in historical

    private fun glyph(cp: Int) = String(Character.toChars(cp))

    // No UTF-16 indexing of individual Han characters in the Unihan pair data.
    private inline fun String.forEachHan(visit: (Int) -> Unit) {
        var i = 0
        while (i < length) {
            val cp = codePointAt(i)
            visit(cp)
            i += Character.charCount(cp)
        }
    }

    private object Script {
        val traditional = HashMap<Int, String>(9400)
        val simplified = HashMap<Int, String>(9400)
        val common = buildSet<Int> { RegionalFormIndex.commonSimplified.forEachHan { add(it) } }
        init {
            for (row in RegionalFormIndex.pairs) {
                var short = -1
                row.forEachHan { cp ->
                    if (short < 0) {
                        short = cp
                    } else {
                        traditional[short] = traditional[short].orEmpty() + glyph(cp)
                        simplified[cp] = simplified[cp].orEmpty() + glyph(short)
                        short = -1
                    }
                }
            }
        }
    }

    private val hkGlyphs = RegionalFormIndex.hkGlyphs.toCharArray()
    private val bothScripts = RegionalFormIndex.bothScripts.toCharArray()
    private fun hasHKIndex(cp: Int) = cp in 0..0xffff && hkGlyphs.binarySearch(cp.toChar()) >= 0
    private fun both(cp: Int) = cp in 0..0xffff && bothScripts.binarySearch(cp.toChar()) >= 0

    // kGradeLevel includes seven alternate spellings in P1-P4. Keep the educational
    // grouping, choose the current spelling, and avoid weighting duplicates twice.
    private const val OLD_SCHOOL = "参弃烟协踪叙迹"
    private const val HK_SCHOOL = "參棄煙協蹤敍跡"
    fun hongKongSchool(cps: IntArray): IntArray = cps.map { cp ->
        val i = if (cp in 0..0xffff) OLD_SCHOOL.indexOf(cp.toChar()) else -1
        if (i < 0) cp else HK_SCHOOL[i].code
    }.distinct().toIntArray()

    // Keep shared traditional uses, including colloquial HK 吓 and 晒. A spelling
    // already observed in a local selection should not silently become a different word.
    private fun independent(cp: Int, region: Region): Boolean {
        if (cp == '揾'.code || cp == '晒'.code || cp == '么'.code || cp == '荐'.code) return true
        if (!both(cp)) return false
        return RegionalFrequency.rank(region, cp) != null ||
            (hasHKIndex(cp) && cp.toChar() !in "丢别匀叙够携柜烟踪迹韵")
    }

    private fun preferred(cp: Int, region: Region): Int {
        reviewed[cp]?.let { return it.preferred(region) }
        return when (cp) {
            '綫'.code -> '線'.code
            '着'.code -> if (region == Region.TW) '著'.code else cp
            '枱'.code, '檯'.code -> alternatives.getValue(cp).preferred(region)
            else -> cp
        }
    }

    /** Use only on automatically selected exercises, never on a dictionary or custom passage. */
    fun allows(
        cp: Int, region: Region, includeVariants: Boolean,
        includeSimplified: Boolean, includeHistorical: Boolean
    ): Boolean {
        if (cp in reviewed || cp in alternatives) {
            // These spellings also occur directly in the legacy HK grade list.
            val school = region == Region.HK && cp.toChar() in "臥說脫閱溼銳兌"
            return school || includeVariants || preferred(cp, region) == cp ||
                RegionalFrequency.rank(region, cp) != null
        }
        if (includeSimplified || cp !in Script.traditional) return true
        return (includeHistorical && isHistorical(cp)) || independent(cp, region)
    }

    /**
     * Keep original order and add only direct relations. In particular, 發 → 发 must
     * never add 髮. Do not interpret script output as regional variants.
     */
    fun expand(
        cps: IntArray, region: Region, includeVariants: Boolean,
        includeSimplified: Boolean, includeHistorical: Boolean
    ): IntArray {
        val out = LinkedHashSet<Int>(cps.size)
        for (cp in cps) {
            if (allows(cp, region, includeVariants, includeSimplified, includeHistorical)) {
                out.add(cp)
            } else if (cp in reviewed || cp in alternatives) {
                out.add(preferred(cp, region))
            }
            val pair = reviewed[cp] ?: alternatives[cp]
            if (pair != null && includeVariants) {
                out.add(cp)
                out.add(pair.other(cp))
            }
            if (!includeSimplified && !includeHistorical) continue
            // Either regional spelling may carry the relevant Unihan conversion.
            fun addForms(base: Int) {
                Script.simplified[base]?.forEachHan { form ->
                    if (form !in reviewed && form !in alternatives &&
                        ((includeSimplified && form in Script.common) ||
                            (includeHistorical && isHistorical(form)))) out.add(form)
                }
            }
            addForms(cp)
            // Unihan pairs 線 with the rarer 缐, and 綫 with the general-use 线.
            if (cp == '線'.code) addForms('綫'.code)
            // Exclude contextual pairs such as 台 / 臺 from this additional conversion.
            reviewed[cp]?.let { addForms(it.other(cp)) }
        }
        return out.toIntArray()
    }

    /** Distinguish direct attestations from software conversion suggestions. */
    fun regionNote(info: CharInfo, region: Region): String? {
        val cp = info.cp
        reviewed[cp]?.let {
            val target = glyph(it.preferred(region))
            if (region == Region.HK && cp == '晒'.code)
                return "日照義的字表字頭為「曬」。粵語「唔該晒」的晒另有用法"
            return if (region == Region.HK) "《常用字字形表》重排本字頭「$target」"
            else "《常用國字標準字體表》字頭「$target」"
        }
        if (cp == '線'.code || cp == '綫'.code) return if (region == Region.HK)
            "「線」「綫」在 2000 年字形表索引同號，重排本字頭為「線」"
        else "常用字表列「線」，《重編國語辭典》列「綫」為異體"
        if (cp == '著'.code || cp == '着'.code) return if (region == Region.HK)
            "「着」「著」均有收錄，須按詞義選字，例如穿着、著作"
        else "常用字表列「著」，例如穿著、著作"
        if (cp == '台'.code || cp == '臺'.code) return if (region == Region.HK)
            "「台」「臺」在 2000 年字形表索引同號，重排本字頭為「台」"
        else "常用字表同時收「台」「臺」，須按詞義選字"
        return when (region) {
            Region.HK -> if (hasHKIndex(cp)) "列於 2000 年《常用字字形表》索引" else null
            Region.TW -> {
                val variant = info.meanings.variantOf()
                when {
                    !variant.isNullOrEmpty() && variant.codePointAt(0) in 0x3400..0x9FFF ->
                        "《重編國語辭典》列為「$variant」的異體"
                    info.meaningZh.isNotBlank() && variant == null -> "《重編國語辭典》有條目"
                    else -> null
                }
            }
        }
    }

    fun scriptNote(cp: Int): String? {
        if (cp == '線'.code || cp == '綫'.code)
            return "一般簡體寫「线」。Unihan 另有「線」對應「缐」的記錄"
        if (cp == '线'.code) return "繁體常寫「線」，另見「綫」"
        val traditional = Script.traditional[cp]
        val simplified = Script.simplified[cp]
        if (traditional == null && simplified == null) return null
        fun choices(text: String) = buildList { text.forEachHan { add(glyph(it)) } }.joinToString("、")
        return buildList {
            if (both(cp)) add("Unihan 有多種對應，須按詞義選字")
            traditional?.let { add("繁體對應「${choices(it)}」") }
            simplified?.let { add("簡體對應「${choices(it)}」") }
        }.joinToString("。")
    }

    /** Show the explanation on both sides of a reviewed example. */
    fun historyNote(cp: Int): String? {
        examples[cp]?.let { return it.note }
        val related = Script.simplified[cp] ?: reviewed[cp]?.let { Script.simplified[it.other(cp)] }
        related?.forEachHan { short -> examples[short]?.let { return it.note } }
        return null
    }

    fun hint(cp: Int, region: Region): String? {
        examples[cp]?.let { return it.short }
        val target = preferred(cp, region)
        if (cp == '晒'.code && region == Region.HK) return "如「唔該晒」"
        if (cp != target) return "${region.label}亦見「${glyph(target)}」"
        if (cp in reviewed) return "${region.label}字表"
        if (cp in Script.traditional && !independent(cp, region) && cp !in alternatives)
            return "有繁體對應"
        return null
    }
}
