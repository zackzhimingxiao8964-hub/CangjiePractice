package com.cangjie.practice.data

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.cangjie.practice.engine.JudgeMode
import com.cangjie.practice.platform.SettingsStore
import com.cangjie.practice.platform.settingsStore
import kotlin.reflect.KProperty

/**
 * 設定值：以 Compose state 儲存，改動即時反映到畫面並寫返落去。
 * 實際存喺邊（Android 係 SharedPreferences，桌面係個 properties 檔）
 * 見 [com.cangjie.practice.platform.SettingsStore]。
 */
class Prefs(internal val sp: SettingsStore = settingsStore()) {

    /**
     * 全部設定項，順住宣告次序。「恢復默認設定」同還原備份要一次過掃曬佢哋，
     * 所以每個 [Pref] 一出世就登記入嚟。
     */
    private val all = ArrayList<Pref<*>>()

    /**
     * @param record 呢個值係「紀錄」唔係「設定」（例如最佳連勝）。
     *   「恢復默認設定」唔會清走紀錄 —— 嗰啲屬於學習資料，要清就係「清除所有學習資料」。
     */
    inner class Pref<T>(val key: String, private val def: T, val record: Boolean = false) {

        /** 備份快照入面嘅型別標記（見 [SettingsStore.snapshot]）：i 整數、b 開關、s 字串。 */
        val typeTag: Char = when (def) {
            is Int -> 'i'
            is Boolean -> 'b'
            else -> 's'
        }

        private val state: MutableState<T> = mutableStateOf(read())

        init {
            all.add(this)
        }

        @Suppress("UNCHECKED_CAST")
        private fun read(): T = when (def) {
            is Int -> normalizeInt(key, sp.getInt(key, def)) as T
            is Boolean -> sp.getBoolean(key, def) as T
            is String -> sp.getString(key, def) as T
            else -> def
        }

        /** 底層個檔喺 App 背後改咗（還原備份）之後，重新讀返落 Compose state。 */
        fun reload() {
            state.value = read()
        }

        /** 抹返做預設值。 */
        fun reset() {
            sp.remove(key)
            state.value = def
        }

        operator fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

        @Suppress("UNCHECKED_CAST")
        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            val safeValue = if (value is Int) normalizeInt(key, value) as T else value
            // 拉桿拉一下會連續 set 幾十次同一個值，冇變就唔好寫落底層（Android 每次 apply 都排一次寫檔）
            val storedMatches = when (safeValue) {
                is Int -> sp.getInt(key, safeValue.inv()) == safeValue
                is Boolean -> sp.getBoolean(key, !safeValue) == safeValue
                is String -> sp.getString(key, safeValue + '\u0000') == safeValue
                else -> false
            }
            // A bounded in-memory value may still have an invalid persisted original.
            // Rewriting the same visible value must repair that original too.
            if (safeValue == state.value && sp.contains(key) && storedMatches) return
            state.value = safeValue
            when (safeValue) {
                is Int -> sp.putInt(key, safeValue)
                is Boolean -> sp.putBoolean(key, safeValue)
                is String -> sp.putString(key, safeValue)
                else -> {}
            }
        }
    }

    /** 3 或 5 */
    var generation: Int by Pref("gen", 5)
    var scopeName: String by Pref("scope", Scope.DEFAULT.name)
    var uiLanguageTag: String by Pref("uiLanguage", "")

    // ---------------------------------------------------------------- 顏色
    // 見 ui.theme：ColorSource、ThemeMode、PaletteStyle、ContrastLevel

    /** 0 跟隨系統、1 淺色、2 深色 */
    var themeMode: Int by Pref("theme", 0)

    /** 0 自訂主色、1 跟系統桌布（Material You） */
    var colorSource: Int by Pref("colorSource", 0)

    /** 自訂主色（ARGB）。預設係 App 原本嗰隻玉青 #0B6B62。 */
    var seedColor: Int by Pref("seedColor", 0xFF0B6B62.toInt())

    /** 色彩風格，ui.theme.PaletteStyle 嘅 ordinal。預設「紙感」。 */
    var paletteStyle: Int by Pref("paletteStyle", 0)

    /** 對比度：0 標準、1 加強、2 最高 */
    var contrastLevel: Int by Pref("contrast", 0)

    /** 深色主題用真・#000000 做底（OLED 慳電）。 */
    var pureBlack: Boolean by Pref("pureBlack", false)

    // ---------------------------------------------------------------- 其他
    var showKeyLetters: Boolean by Pref("keyLetters", true)

    /**
     * 畫面鍵盤大細，百分比（範圍見 [KEYBOARD_SCALES]），打字區同字根測驗都跟。
     * 矮螢幕照樣會自動縮 —— 鍵盤揀大咗都唔會迫走出題區。
     */
    var keyboardScale: Int by Pref("keyboardScale", 100)
    var showJyutpingHint: Boolean by Pref("jyutpingHint", true)
    var showPinyinHint: Boolean by Pref("pinyinHint", true)
    var showBopomofoHint: Boolean by Pref("bopomofoHint", false)

    /** 練習可以收埋提示，查字時仍然睇得返。字典清單同字卡共用同一組開關。 */
    var dictionaryJyutping: Boolean by Pref("dictionaryJyutping", true)
    var dictionaryPinyin: Boolean by Pref("dictionaryPinyin", true)
    var dictionaryBopomofo: Boolean by Pref("dictionaryBopomofo", true)

    val practiceReadings: ReadingDisplay
        get() = ReadingDisplay(showJyutpingHint, showPinyinHint, showBopomofoHint)
    val dictionaryReadings: ReadingDisplay
        get() = ReadingDisplay(dictionaryJyutping, dictionaryPinyin, dictionaryBopomofo)

    /** 出題時顯示邊隻字義，值見 [MeaningMode]。 */
    var meaningModeOrdinal: Int by Pref("meaningMode", MeaningMode.OFF.ordinal)

    /** 字義同異體字跟邊度嘅標準，見 [Region]。預設香港。 */
    var regionOrdinal: Int by Pref("region", Region.HK.ordinal)
    var includeVariants: Boolean by Pref("includeVariants", false)
    var includeSimplified: Boolean by Pref("includeSimplified", false)
    var includeHistorical: Boolean by Pref("includeHistorical", false)
    var frequentSchoolOnly: Boolean by Pref("frequentSchoolOnly", true)

    val practiceOptions: PracticeOptions
        get() = PracticeOptions(region, includeVariants, includeSimplified, includeHistorical, frequentSchoolOnly)

    /** 出題卡下面順手出兩個常用詞語（連英文）。 */
    var showWordHint: Boolean by Pref("wordHint", false)

    /** 接咗實體鍵盤嗰陣，喺掣旁邊標住快捷鍵（Tab、Esc、/…）。 */
    var showShortcutHints: Boolean by Pref("shortcutHints", true)

    /**
     * 判斷模式，見 [com.cangjie.practice.engine.JudgeMode]。
     * 0 嚴格、1 普通（預設）、2 寬鬆。
     */
    var judgeModeOrdinal: Int by Pref("judgeMode", 1)
    var autoAdvance: Boolean by Pref("autoAdvance", true)
    var haptics: Boolean by Pref("haptics", true)
    var sessionSize: Int by Pref("sessionSize", 20)
    var charSize: Int by Pref("charSize", 152)
    var dailyGoal: Int by Pref("dailyGoal", 50)
    var showDiffBadge: Boolean by Pref("diffBadge", true)
    /** 每組練習頭嗰幾題，安排返之前答錯、到期要重溫嘅字。 */
    var reviewFirst: Boolean by Pref("reviewFirst", true)

    /** 重溫錯字只限而家揀咗嘅練習範圍；閂咗就成本錯字簿都撈得返出嚟。 */
    var reviewInScope: Boolean by Pref("reviewInScope", true)

    /** 每組最多有幾多分之一係重溫字（分母）。3 即係最多三分一。 */
    var reviewShare: Int by Pref("reviewShare", 3)

    /** 字根測驗最佳連勝。呢個係紀錄，唔係設定。 */
    var quizBest: Int by Pref("quizBest", 0, record = true)

    // ---------------------------------------------------------------- 課程同自適應重溫

    /**
     * 字根課程做完咗幾多課（0 – [Curriculum.COUNT]）。**呢個係學習進度，唔係設定**，
     * 所以要標 `record` —— 唔係撳一次「恢復默認設定」就會連課程進度一齊清走，
     * 但粒掣明明寫住「練習紀錄同錯字簿唔會郁」。
     *
     * 已解鎖嘅字母冇另外存，由 [Curriculum.lettersUpTo] 算返：得一個狀態變數，
     * 就唔會出現「解鎖咗嘅字母」同「做到第幾課」對唔上。
     */
    var lessonDone: Int by Pref("lessonDone", 0, record = true)

    /**
     * 做完咗邊幾個階段溫習（[Curriculum.CHECKPOINTS] 嘅索引做 bit）。一樣係學習進度，標 `record`。
     * 溫習唔擋課程，所以同 [lessonDone] 分開存，唔會互相影響。
     */
    var checkpointsDone: Int by Pref("checkpointsDone", 0, record = true)

    /**
     * 目標保留率（百分比）。排程器會將間隔排到「啱啱記得住咁多成」為止 ——
     * 調低就練少啲、忘多啲，調高就練密啲。見 [com.cangjie.practice.engine.Scheduler]。
     */
    var targetRetention: Int by Pref("targetRetention", 90)

    /** 課程一日最多教幾多隻新字。重溫量係跟住新字量滾雪球嘅，所以要有個掣。 */
    var newPerDay: Int by Pref("newPerDay", 10)

    /** 一節重溫最多出幾多題。 */
    var reviewCap: Int by Pref("reviewCap", 40)

    var scope: Scope
        get() = runCatching { Scope.valueOf(scopeName) }.getOrDefault(Scope.DEFAULT)
        set(v) { scopeName = v.name }

    var judgeMode: JudgeMode
        get() = JudgeMode.of(judgeModeOrdinal)
        set(v) { judgeModeOrdinal = v.ordinal }

    var meaningMode: MeaningMode
        get() = MeaningMode.of(meaningModeOrdinal)
        set(v) { meaningModeOrdinal = v.ordinal }

    var region: Region
        get() = Region.of(regionOrdinal)
        set(v) { regionOrdinal = v.ordinal }

    /**
     * 挑戰同小遊戲用嘅判斷模式。呢啲係鬥快嘅玩法，逐個字撳剔會慢一半，
     * 所以一律打到最後一個碼即刻出結果（普通）；不過揀咗嚴格嘅人係想逼自己
     * 唔好撳錯，咁就連遊戲都跟嚴格。
     */
    val gameJudgeMode: JudgeMode
        get() = if (judgeMode == JudgeMode.STRICT) JudgeMode.STRICT else JudgeMode.NORMAL

    /** [keyboardScale] 換做倍數。還原返嚟嘅備份唔保證喺範圍入面，所以夾一夾。 */
    val keyboardFactor: Float
        get() = keyboardScale.coerceIn(KEYBOARD_SCALES) / 100f

    /** 備份／還原要成份設定，唔經 [Pref] 逐個攞。 */
    val store: SettingsStore get() = sp

    /**
     * 恢復默認設定：所有設定抹返做出廠值，但係**唔會碰學習資料**
     * —— 練習紀錄、錯字簿同最佳紀錄照樣留返（要清嗰啲就撳「清除所有學習資料」）。
     */
    fun resetToDefaults() {
        all.filterNot { it.record }.forEach { it.reset() }
    }

    /**
     * 每個設定嘅 key 同型別標記，還原備份嗰陣用嚟篩：認唔到嘅 key、型別唔啱嘅值一律唔要。
     *
     * 唔篩嘅話，一個手整（或者整蠱）嘅備份將 `gen` 寫成字串，Android 嘅 SharedPreferences
     * 一 `getInt` 就 ClassCastException —— 而 [Prefs] 係開 App 第一下就讀，即係每次開都閃退，
     * 唔清資料都救唔返。舊版用過、[migrate] 仲認得嘅 key 照收。
     */
    val schema: Map<String, Char>
        get() = all.associate { it.key to it.typeTag } + LEGACY_KEYS

    /** 底層設定喺 App 背後俾人換咗（還原備份）之後，重新讀一次。 */
    fun reload() {
        all.forEach { it.reload() }
        // 舊版整嘅備份帶住嘅係舊 key／舊值，還原完即刻要轉，唔係要等下次開 App 先啱
        migrate()
    }

    init {
        migrate()
    }

    /** 舊版設定轉做而家嘅格式。開 App 同還原備份之後都要行。 */
    private fun migrate() {
        // 舊版共用一個練習提示開關。還原混合版本備份時，已經獨立揀過嘅值優先。
        if (sp.contains("readingHint")) {
            val old = sp.getBoolean("readingHint", true)
            if (!sp.contains("jyutpingHint")) showJyutpingHint = old
            if (!sp.contains("pinyinHint")) showPinyinHint = old
            sp.remove("readingHint")
        }
        // 舊版嘅「純黑」係第四個主題模式；而家拆咗做「深色 + 純黑底 + 最高對比」，
        // 揀過嗰啲人升級上嚟要轉返，唔係個 when 會跌落「跟隨系統」度。
        if (themeMode == 3) {
            themeMode = 2
            pureBlack = true
            contrastLevel = 2
        }
        // 舊版（1.6 或之前）得一個「嚴格模式」開關（strict）。而家有三檔：開過嗰啲人
        // 升級上嚟要接返落「嚴格」，其餘一律當「普通」—— 「普通」就係舊版閂咗嚴格
        // 嗰陣嘅行為（打到最後一個碼即刻判啱錯），所以手感原封不動。
        if (sp.contains("strict")) {
            judgeMode = if (sp.getBoolean("strict", false)) JudgeMode.STRICT else JudgeMode.NORMAL
            sp.remove("strict")
        }
        // 1.9 或之前個「顯示字義」係開／閂一個掣，淨係得英文。而家分中英文，
        // 開過嗰啲人接返落「中文為主」（冇中文釋義嗰啲字仍然出英文）。
        if (sp.contains("meaningHint")) {
            if (sp.getBoolean("meaningHint", false)) meaningMode = MeaningMode.CHINESE
            sp.remove("meaningHint")
        }
    }

    companion object {
        /** Apply the same bounds to disk/backup values and UI writes. A typed integer can
         * still be hostile (negative font size or billions of questions). */
        private fun normalizeInt(key: String, value: Int): Int = when (key) {
            "gen" -> if (value == 3) 3 else 5
            "theme" -> value.coerceIn(0, 3) // 3 is migrated from the old pure-black theme.
            "colorSource" -> value.coerceIn(0, 1)
            "paletteStyle" -> value.coerceIn(0, 6)
            "contrast", "judgeMode" -> value.coerceIn(0, 2)
            "meaningMode" -> value.coerceIn(0, MeaningMode.entries.lastIndex)
            "region" -> value.coerceIn(0, Region.entries.lastIndex)
            "keyboardScale" -> value.coerceIn(KEYBOARD_SCALES)
            "sessionSize" -> value.coerceIn(5, 60)
            "charSize" -> value.coerceIn(72, 200)
            "dailyGoal" -> value.coerceIn(10, 300)
            "reviewShare" -> value.coerceIn(1, 5)
            "quizBest" -> value.coerceAtLeast(0)
            "lessonDone" -> value.coerceIn(0, Curriculum.COUNT)
            "checkpointsDone" -> value and ((1 shl Curriculum.CHECKPOINTS.size) - 1)
            "targetRetention" -> value.coerceIn(70, 95)
            "newPerDay" -> value.coerceIn(5, 40)
            "reviewCap" -> value.coerceIn(10, 100)
            else -> value // ARGB seedColor deliberately accepts every signed Int.
        }

        /** 「鍵盤大小」揀得嘅範圍（百分比）。再細就撳唔中，再大就食晒出題區。 */
        val KEYBOARD_SCALES = 80..130

        /** 舊版嘅設定 key，[migrate] 會轉走佢哋；還原舊備份嗰陣要收得入。 */
        private val LEGACY_KEYS = mapOf("strict" to 'b', "meaningHint" to 'b', "readingHint" to 'b')
    }
}

/**
 * 出題嗰陣顯示邊隻字義。
 *
 * 中文使用教育部《重編國語辭典修訂本》（一萬一千幾字）；本版本已移除粵典非商用字義。
 * 再罕用嘅字就淨係有英文（Unihan、CC-CEDICT），
 * 所以「中文」實際上係**中文行先、冇先出英文**，唔會因為揀咗中文就成版吉。
 */
enum class MeaningMode(val label: String, val note: String) {
    OFF("唔顯示", "出題時淨係顯示讀音同筆畫。"),
    CHINESE("中文", "顯示教育部中文釋義；冇收錄嘅罕用字改出英文。下面「字義標準」亦會影響港台異體字提示。"),
    ENGLISH("英文", "Unihan 嘅英文釋義（最精簡）；Unihan 冇收就用 CC-CEDICT。"),
    BOTH("中英", "中文喺上、英文喺下，兩樣都有嘅字先會出齊。");

    val showsChinese: Boolean get() = this == CHINESE || this == BOTH
    val showsEnglish: Boolean get() = this == ENGLISH || this == BOTH

    companion object {
        fun of(ordinal: Int): MeaningMode = entries.getOrElse(ordinal) { OFF }
    }
}
