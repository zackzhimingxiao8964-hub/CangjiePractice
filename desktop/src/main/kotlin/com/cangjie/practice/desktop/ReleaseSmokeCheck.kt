package com.cangjie.practice.desktop

import com.cangjie.practice.AppInfo
import com.cangjie.practice.data.Backup
import com.cangjie.practice.data.Scope
import com.cangjie.practice.data.PracticeOptions
import com.cangjie.practice.data.Region
import com.cangjie.practice.data.RegionalForms
import com.cangjie.practice.data.Prefs
import com.cangjie.practice.platform.openBundledAsset
import com.cangjie.practice.ui.theme.ThemePreset
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import com.cangjie.practice.data.CangjieDb
import com.cangjie.practice.data.ProgressDb
import com.cangjie.practice.engine.CodeState
import com.cangjie.practice.engine.JudgeMode
import com.cangjie.practice.engine.TypingSession
import com.cangjie.practice.platform.settingsStore
import java.nio.file.Files

/** Runs against the packaged classpath/native SQLite and an isolated temporary profile. */
internal object ReleaseSmokeCheck {
    private fun verifyRenderedGlyphs(): Int {
        val samples = mapOf(
            "NotoSansCJKhk-Regular.otf" to listOf('倉'.code, '頡'.code, '骨'.code, '練'.code),
            "plangothic_p1.ttf" to listOf(0x4DBF, 0x20000, 0x20BB7, 0x282E2, 0x2B81E, 0x2EE5D, 0x2FA1D),
            "plangothic_p2.ttf" to listOf(0x30000, 0x31350, 0x323B0, 0x33479)
        )
        val rendered = mutableSetOf<Int>()
        for ((file, characters) in samples) {
            val font = openBundledAsset("fonts/$file").use { Font.createFont(Font.TRUETYPE_FONT, it) }.deriveFont(72f)
            for (cp in characters) {
                check(font.canDisplay(cp)) { "Missing U+${cp.toString(16)} in $file" }
                val image = BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB)
                val graphics = image.createGraphics()
                try {
                    graphics.font = font
                    graphics.color = Color.BLACK
                    graphics.drawString(String(Character.toChars(cp)), 18, 88)
                } finally {
                    graphics.dispose()
                }
                val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
                check(pixels.count { it != 0 } > 20 && rendered.add(pixels.contentHashCode())) {
                    "Blank or duplicate raster at U+${cp.toString(16)}"
                }
            }
        }
        return rendered.size
    }

    fun run() {
        val profile = Files.createTempDirectory("cangjie-release-smoke-").toFile()
        System.setProperty("cangjie.dataDir", profile.absolutePath)
        val started = System.nanoTime()
        DesktopMenuFonts.install(verify = true)
        val db = CangjieDb.get()
        check(db.info('倉'.code)?.cj5?.isNotEmpty() == true) { "Dictionary lookup failed" }
        val meta = db.allMeta()
        check(meta["data_profile"] == "without-wordshk-dictionary-v1") {
            "Unexpected dictionary license profile"
        }
        check(meta["version"] == AppInfo.DICTIONARY_VERSION) { "Unexpected dictionary version" }
        for (gen in listOf(3, 5)) {
            check(db.countIn(Scope.ALL, gen) == 102999)
            check('喺'.code in db.pool(Scope.COMMON, gen, PracticeOptions(Region.HK)))
            check('妳'.code in db.pool(Scope.COMMON, gen, PracticeOptions(Region.TW)))
            check('抹'.code !in db.pool(Scope.P12, gen))
            check('学'.code in db.pool(Scope.COMMON, gen, PracticeOptions(includeSimplified = true)))
            check(RegionalForms.historyNote('雲'.code)?.contains("人云亦云") == true)
            check(db.info(0x2B81E)?.primary(gen) == "ano")
            check(db.info(0x33479)?.codes(gen)?.isNotEmpty() == true)
        }
        check(db.byCode(5, "xvop", prefix = false).any { it.info.cp == '㤀'.code })
        check(db.byCode(5, "xvop", prefix = false).none { it.info.cp == 0x216d0 })
        val rendered = verifyRenderedGlyphs()
        val face = checkNotNull(db.info('面'.code))
        check(face.primary(3) == "mwyl" && face.primary(5) == "mwsl")
        for ((char, code) in listOf('捏' to "qhxm", '撐' to "qfbq")) {
            val found = checkNotNull(db.byCode(3, code, prefix = false).find { it.info.cp == char.code })
            check(found.code == code && code in found.info.cj3.drop(1) && code !in found.info.cj5)
        }
        val practiceChar = checkNotNull(db.info('練'.code))
        val practice = TypingSession("smoke")
        practice.load(listOf(practiceChar.cp), mapOf(practiceChar.cp to practiceChar))
        "vfdw".forEach { check(!practice.onKey(it, 5, JudgeMode.NORMAL)) }
        check(practice.awaitingSubmit(5, JudgeMode.NORMAL))
        check(practice.onKey('f', 5, JudgeMode.NORMAL) && practice.state == CodeState.Correct)
        val settings = settingsStore()
        val prefs = Prefs(settings)
        for (theme in ThemePreset.entries) {
            theme.applyTo(prefs)
            check(ThemePreset.entries.single { it.isSelected(prefs) } == theme)
            theme.preview(0f)
        }
        settings.putInt("sessionSize", 25)
        settings.flushPending()
        val progress = ProgressDb()
        progress.migrateAsync()
        progress.record('倉'.code, 5, true, 1200, false, "practice")
        check(progress.exportAll().attempts.size == 1)
        val password = "release-smoke-only".toCharArray()
        try {
            val bytes = Backup.build(settings, progress, AppInfo.VERSION, "release-smoke", password)
            val parsed = Backup.parse(bytes, password)
            progress.clearAll()
            settings.putInt("sessionSize", 10)
            Backup.restore(parsed, settings, progress)
            check(progress.exportAll().attempts.size == 1) { "Progress restore failed" }
            check(settings.getInt("sessionSize", 0) == 25) { "Settings restore failed" }
            val corrupt = bytes.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            check(runCatching { Backup.parse(corrupt, password) }.exceptionOrNull() is Backup.BadBackup) {
                "Modified encrypted backup was accepted"
            }
        } finally {
            password.fill('\u0000')
        }
        val elapsed = (System.nanoTime() - started) / 1_000_000
        println("RELEASE_SMOKE_OK version=${AppInfo.VERSION} dictionary=${meta["version"]} backup=AES-GCM glyphs=$rendered themes=${ThemePreset.entries.size} menu=ok elapsedMs=$elapsed")
        // Files are isolated and intentionally left for diagnosis; no user profile is touched.
        println("SMOKE_PROFILE=${profile.absolutePath}")
    }
}
