package com.cangjie.practice.data

import com.cangjie.practice.engine.JudgeMode
import com.cangjie.practice.platform.FileSettingsStore
import com.cangjie.practice.platform.SettingsStore
import com.cangjie.practice.ui.UiLanguage
import com.cangjie.practice.ui.theme.ThemePreset
import com.cangjie.practice.ui.theme.ThemeMode
import com.cangjie.practice.ui.theme.resolveAppearance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 設定：舊版 key 點轉、還原返嚟嘅怪值點夾。 */
class PrefsTest {

    private lateinit var dir: File
    private lateinit var store: SettingsStore

    @BeforeTest
    fun setUp() {
        dir = File.createTempFile("prefs", "").let { it.delete(); it.mkdirs(); it }
        store = FileSettingsStore(File(dir, "settings.properties"))
    }

    @AfterTest
    fun tearDown() {
        store.flushPending()
        dir.deleteRecursively()
    }

    @Test
    fun legacyReadingHintsMigrateOnStartupAndRestoreWithoutOverwritingNewChoices() {
        store.putBoolean("readingHint", false)
        store.putBoolean("bopomofoHint", true)
        val prefs = Prefs(store)
        assertEquals(ReadingDisplay(false, false, true), prefs.practiceReadings)
        assertEquals(ReadingDisplay(true, true, true), prefs.dictionaryReadings)
        assertFalse(store.contains("readingHint"))

        fun restore(vararg entries: Pair<String, String>) {
            store.restore(Backup.sanitize(mapOf(*entries), prefs.schema))
            prefs.reload()
            assertFalse(store.contains("readingHint"))
        }
        restore("readingHint" to "b:false")
        assertEquals(ReadingDisplay(false, false, false), prefs.practiceReadings)
        restore("readingHint" to "b:true", "pinyinHint" to "b:false")
        assertEquals(ReadingDisplay(true, false, false), prefs.practiceReadings)
        restore("readingHint" to "b:false", "jyutpingHint" to "b:true", "pinyinHint" to "s:true")
        assertEquals(ReadingDisplay(true, false, false), prefs.practiceReadings)
        assertEquals("b:true", store.snapshot()["jyutpingHint"])
        assertEquals("b:false", store.snapshot()["pinyinHint"])
    }

    @Test
    fun dictionaryWordsOnlyShowChosenReadingsAndMarkConvertedZhuyin() {
        val word = Word("銀行", "ngan4 hong4", "yínháng", "bank", "", "", 2, "ㄧㄣˊ ㄏㄤˊ")
        val all = ReadingDisplay(true, true, true)
        assertEquals("ngan4 hong4・yínháng・ㄧㄣˊ ㄏㄤˊ", all.wordText(word))
        assertEquals("ngan4 hong4", ReadingDisplay(true, false, false).wordText(word))
        assertEquals("yínháng", ReadingDisplay(false, true, false).wordText(word))
        assertEquals("", ReadingDisplay(false, false, false).wordText(word))
        val derived = word.copy(bopomofoFromPinyin = true)
        assertEquals("ㄧㄣˊ ㄏㄤˊ＊", ReadingDisplay(false, false, true).wordText(derived))
        assertEquals("ngan4 hong4・yínháng", all.copy(bopomofo = false).wordText(derived))
        assertEquals("yínháng・ㄧㄣˊ ㄏㄤˊ", all.wordText(word.copy(jyutping = "")))
    }

    @Test
    fun allReadingCombinationsPersistIndependentlyInPracticeAndDictionary() {
        val prefs = Prefs(store)
        assertEquals(ReadingDisplay(true, true, false), prefs.practiceReadings)
        assertEquals(ReadingDisplay(true, true, true), prefs.dictionaryReadings)
        val info = CharInfo('好'.code, listOf("vnd"), listOf("vnd"), 6, 38,
            "hou2", "hǎo", "good", 1, "URO", bopomofo = "ㄏㄠˇ")
        for (mask in 0..7) {
            val jyutping = mask and 1 != 0
            val pinyin = mask and 2 != 0
            val bopomofo = mask and 4 != 0
            prefs.showJyutpingHint = jyutping
            prefs.showPinyinHint = pinyin
            prefs.showBopomofoHint = bopomofo
            prefs.dictionaryJyutping = !jyutping
            prefs.dictionaryPinyin = !pinyin
            prefs.dictionaryBopomofo = !bopomofo
            val practice = ReadingDisplay(jyutping, pinyin, bopomofo)
            val dictionary = ReadingDisplay(!jyutping, !pinyin, !bopomofo)
            val snapshot = store.snapshot()
            store.flushPending()
            val reopened = Prefs(FileSettingsStore(File(dir, "settings.properties")))
            assertEquals(practice, reopened.practiceReadings.forChar(info))
            assertEquals(dictionary, reopened.dictionaryReadings.forChar(info))
            assertEquals(mask.countOneBits(), reopened.practiceReadings.count)
            assertEquals(practice.copy(pinyin = false), practice.forChar(info.copy(pinyin = "")))
            assertEquals(dictionary.copy(bopomofo = false), dictionary.forChar(info.copy(bopomofo = "")))
            prefs.resetToDefaults()
            assertEquals(ReadingDisplay(true, true, false), prefs.practiceReadings)
            assertEquals(ReadingDisplay(true, true, true), prefs.dictionaryReadings)
            store.restore(Backup.sanitize(snapshot, prefs.schema))
            prefs.reload()
            assertEquals(practice, prefs.practiceReadings)
            assertEquals(dictionary, prefs.dictionaryReadings)
        }
    }

    @Test
    fun practiceOptionsSurviveRestartAndResetWithoutAffectingLanguage() {
        val prefs = Prefs(store)
        assertEquals(PracticeOptions(), prefs.practiceOptions)
        prefs.uiLanguageTag = UiLanguage.HONG_KONG.tag
        prefs.region = Region.TW
        prefs.includeVariants = true
        prefs.includeSimplified = true
        prefs.includeHistorical = true
        prefs.frequentSchoolOnly = false
        prefs.scope = Scope.LESS
        store.flushPending()
        val restored = Prefs(FileSettingsStore(File(dir, "settings.properties")))
        assertEquals(PracticeOptions(Region.TW, true, true, true, false), restored.practiceOptions)
        assertEquals(UiLanguage.HONG_KONG.tag, restored.uiLanguageTag)
        assertEquals(Scope.LESS, restored.scope)
        restored.resetToDefaults()
        restored.store.flushPending()
        assertEquals(PracticeOptions(), restored.practiceOptions)
        assertEquals(Scope.COMMON, restored.scope)
    }

    @Test
    fun newInstallFollowsSystemAndDoesNotPersistTransientChanges() {
        val prefs = Prefs(store)
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
        assertFalse(prefs.pureBlack)
        val light = resolveAppearance(prefs.themeMode, false, true, prefs.pureBlack)
        val normal = resolveAppearance(prefs.themeMode, true, false, prefs.pureBlack)
        val expanded = resolveAppearance(prefs.themeMode, true, true, prefs.pureBlack)
        assertFalse(light.dark || light.black || light.expanded)
        assertTrue(normal.dark && !normal.black && !normal.expanded)
        assertTrue(expanded.dark && expanded.black && expanded.expanded)
        assertFalse(prefs.pureBlack)
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
    }

    @Test
    fun manualAppearanceIsIndependentOfSystemNightAndExpandedOptions() {
        for (systemDark in listOf(false, true)) {
            for (expanded in listOf(false, true)) {
                for (preferBlack in listOf(false, true)) {
                    val light = resolveAppearance(ThemeMode.LIGHT, systemDark, expanded, preferBlack)
                    val dark = resolveAppearance(ThemeMode.DARK, systemDark, expanded, preferBlack)
                    val auto = resolveAppearance(ThemeMode.SYSTEM, systemDark, expanded, preferBlack)
                    assertFalse(light.dark || light.black || light.expanded)
                    assertTrue(dark.dark && !dark.expanded)
                    assertEquals(preferBlack, dark.black)
                    assertEquals(systemDark, auto.dark)
                    assertEquals(systemDark && (preferBlack || expanded), auto.black)
                    assertEquals(systemDark && expanded, auto.expanded)
                }
            }
        }
    }

    @Test
    fun `interface language follows the locale unless explicitly selected`() {
        val prefs = Prefs(store)
        val hongKong = UiLanguage.HONG_KONG
        val taiwan = UiLanguage.TAIWAN

        assertEquals(hongKong, UiLanguage.fromLocale(Locale.forLanguageTag("zh-Hant-HK")))
        assertEquals(hongKong, UiLanguage.fromLocale(Locale.forLanguageTag("yue-Hant-HK")))
        assertEquals(taiwan, UiLanguage.fromLocale(Locale.forLanguageTag("zh-TW")))
        assertEquals(taiwan, UiLanguage.fromLocale(Locale.forLanguageTag("zh-Hant")))
        assertEquals(taiwan, UiLanguage.resolve(prefs.uiLanguageTag, taiwan))

        prefs.uiLanguageTag = hongKong.tag
        store.flushPending()
        val reopened = Prefs(FileSettingsStore(File(dir, "settings.properties")))
        assertEquals(hongKong, UiLanguage.resolve(reopened.uiLanguageTag, taiwan))

        store.restore(mapOf("uiLanguage" to "s:unsupported"))
        prefs.reload()
        assertEquals(taiwan, UiLanguage.resolve(prefs.uiLanguageTag, taiwan))
        store.restore(emptyMap())
        prefs.reload()
        assertEquals(taiwan, UiLanguage.resolve(prefs.uiLanguageTag, taiwan))
    }

    @Test
    fun `還原舊版備份之後即刻轉做新設定，唔使等重開 App`() {
        val prefs = Prefs(store)
        // 1.6 或之前嘅「嚴格模式」開關、舊版第四個主題「純黑」、1.9 或之前嘅「顯示字義」
        store.restore(mapOf("strict" to "b:true", "theme" to "i:3", "meaningHint" to "b:true"))
        prefs.reload()
        assertEquals(JudgeMode.STRICT, prefs.judgeMode)
        assertEquals(2, prefs.themeMode)
        assertTrue(prefs.pureBlack)
        assertEquals(MeaningMode.CHINESE, prefs.meaningMode)
        assertFalse(store.contains("strict"))
        assertFalse(store.contains("meaningHint"))
    }

    @Test
    fun `鍵盤大小：預設一倍，範圍以外嘅值夾返入去`() {
        val prefs = Prefs(store)
        assertEquals(1f, prefs.keyboardFactor)
        // 手改過或者將來版本嘅備份可能帶住範圍以外嘅數
        prefs.keyboardScale = 500
        assertEquals(Prefs.KEYBOARD_SCALES.last / 100f, prefs.keyboardFactor)
        prefs.keyboardScale = 10
        assertEquals(Prefs.KEYBOARD_SCALES.first / 100f, prefs.keyboardFactor)
    }

    @Test
    fun `typed backup integers cannot create negative sizes or unbounded practice sessions`() {
        store.restore(mapOf(
            "sessionSize" to "i:2147483647", "charSize" to "i:-2147483648",
            "dailyGoal" to "i:0", "gen" to "i:4", "reviewCap" to "i:2147483647",
            "lessonDone" to "i:2147483647", "newPerDay" to "i:-1"
        ))
        val prefs = Prefs(store)
        assertEquals(60, prefs.sessionSize)
        assertEquals(72, prefs.charSize)
        assertEquals(10, prefs.dailyGoal)
        assertEquals(5, prefs.generation)
        assertEquals(100, prefs.reviewCap)
        assertEquals(Curriculum.COUNT, prefs.lessonDone)
        assertEquals(5, prefs.newPerDay)
        prefs.sessionSize = Int.MAX_VALUE
        assertEquals(60, store.getInt("sessionSize", 0))
    }

    @Test
    fun allSixPresetsPersistAndRetainPracticeAndContrastSettings() {
        val prefs = Prefs(store)
        prefs.contrastLevel = 2
        prefs.generation = 3
        prefs.sessionSize = 15
        assertEquals(6, ThemePreset.entries.size)
        assertEquals(6, ThemePreset.entries.map { it.preview(0f).primary }.toSet().size)
        for (theme in ThemePreset.entries) {
            theme.applyTo(prefs)
            store.flushPending()
            val restored = Prefs(FileSettingsStore(File(dir, "settings.properties")))
            assertEquals(theme, ThemePreset.entries.single { it.isSelected(restored) })
            assertEquals(2, restored.contrastLevel)
            assertEquals(3, restored.generation)
            assertEquals(15, restored.sessionSize)
            for (level in listOf(0f, .5f, 1f)) {
                val scheme = theme.preview(level)
                if (theme.black) assertEquals(Color.Black, scheme.surface)
                for ((bg, fg) in listOf(
                    scheme.surface to scheme.onSurface, scheme.primary to scheme.onPrimary,
                    scheme.primaryContainer to scheme.onPrimaryContainer,
                    scheme.secondaryContainer to scheme.onSecondaryContainer,
                    scheme.surfaceContainerLow to scheme.onSurfaceVariant
                )) {
                    val a = bg.luminance()
                    val b = fg.luminance()
                    assertTrue((maxOf(a, b) + .05f) / (minOf(a, b) + .05f) >= 4.5f, theme.label)
                }
            }
            prefs.seedColor = 0xFF111111.toInt()
            assertFalse(theme.isSelected(prefs))
        }
    }
}
