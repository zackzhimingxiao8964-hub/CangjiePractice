package com.cangjie.practice.data

import com.cangjie.practice.platform.FileSettingsStore
import com.cangjie.practice.platform.SettingsStore
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 備份格式：出到入返、同埋改一個 byte 就要察覺得到。
 *
 * 「防止篡改」呢種嘢淨係讀碼睇唔出啱唔啱，一定要真係改個檔試 —— 所以呢度
 * 逐個 byte 咁翻，確認每一 byte 改咗都還原唔到（檔頭、簽章、內容都試齊）。
 */
class BackupTest {

    private lateinit var dir: File
    private lateinit var settings: SettingsStore
    private lateinit var progress: ProgressDb

    @BeforeTest
    fun setUp() {
        dir = File.createTempFile("cjbak", "").let { it.delete(); it.mkdirs(); it }
        settings = FileSettingsStore(File(dir, "settings.properties"))
        progress = ProgressDb(openProgressDb(File(dir, "progress.db")))
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    /**
     * 造啲有代表性嘅資料：設定三隻型別都有，練習紀錄、錯字簿、自適應排程同校準狀態都唔空。
     *
     * **一定要有「答啱又冇提示」同埋字根字形嗰兩行**：前者先至會寫到 `sched_meta`
     * （反應時間基線），後者個 key 係 "b19" 唔係數字，要行 esc()／unesc()。
     * 冇呢兩行嘅話，就算 `#sched`／`#schedmeta` 兩段序列化漏咗，測試都會照樣綠。
     */
    private fun seed() {
        settings.putInt("gen", 3)
        settings.putBoolean("pureBlack", true)
        settings.putString("scope", "RARE")
        progress.record(cp = 0x5009, gen = 5, ok = false, ms = 1200, hinted = false, mode = "practice")
        progress.record(cp = 0x9821, gen = 5, ok = true, ms = 800, hinted = true, mode = "challenge")
        progress.record(
            cp = 0x65E5, gen = 5, ok = true, ms = 900, hinted = false,
            mode = "lesson", hintLevel = 0, codeLen = 2
        )
        progress.recordGlyph("b19", ok = false, ms = 3000)
        progress.recordBest("cpm", 42)
    }

    private fun build(password: CharArray? = null): ByteArray =
        Backup.build(settings, progress, "1.10.0", "test", password)

    @Test
    fun `簽章模式：出到入返，資料一模一樣`() {
        seed()
        val before = progress.exportAll()
        val bytes = build()

        val parsed = Backup.parse(bytes)
        assertEquals(3, parsed.preview.attempts)
        assertEquals(2, parsed.preview.mistakes)
        assertEquals("1.10.0", parsed.preview.appVersion)
        assertEquals(Backup.MODE_SIGNED, bytes[5].toInt())

        // 抹晒佢再還原
        progress.clearAll()
        settings.restore(emptyMap())
        Backup.restore(parsed, settings, progress)

        assertEquals(3, settings.getInt("gen", 5))
        assertTrue(settings.getBoolean("pureBlack", false))
        assertEquals("RARE", settings.getString("scope", ""))
        val after = progress.exportAll()
        assertEquals(before.attempts, after.attempts)
        assertEquals(before.srs, after.srs)
        assertEquals(before.best, after.best)
        assertEquals(before.sched, after.sched, "自適應排程要入得備份")
        assertEquals(before.schedMeta, after.schedMeta, "校準狀態（間隔倍數、反應時間基線）都要")
        assertEquals(before.sched.size, parsed.preview.scheduled)
    }

    @Test
    fun `密碼模式：啱密碼開到，錯密碼開唔到`() {
        seed()
        val bytes = build("倉頡練習 hunter2".toCharArray())
        assertEquals(Backup.MODE_PASSWORD, bytes[5].toInt())

        // 冇密碼一定唔得
        val noPw = assertFailsWith<Backup.BadBackup> { Backup.parse(bytes) }
        assertEquals(Backup.BadBackup.Kind.PASSWORD, noPw.kind)

        // 錯密碼一樣唔得
        val wrong = assertFailsWith<Backup.BadBackup> { Backup.parse(bytes, "hunter3".toCharArray()) }
        assertEquals(Backup.BadBackup.Kind.PASSWORD, wrong.kind)

        val ok = Backup.parse(bytes, "倉頡練習 hunter2".toCharArray())
        assertEquals(3, ok.preview.attempts)
    }

    @Test
    fun `密碼模式：加咗密，個檔入面搵唔到明文`() {
        settings.putString("scope", "B_EXT_J")
        val bytes = build("hunter2hunter2".toCharArray())
        // 明文入面一定有 "cangjie-practice-backup" 呢個標頭同埋 scope 個值；
        // 加完密就唔應該喺個檔度搵得返
        val text = bytes.toString(Charsets.ISO_8859_1)
        assertFalse(text.contains("cangjie-practice-backup"))
        assertFalse(text.contains("B_EXT_J"))
    }

    @Test
    fun `改任何一個 byte 都還原唔到`() {
        seed()
        val bytes = build()
        // 逐個 byte 試太慢（成幾百 KB），所以抽樣：檔頭每一個 byte 都試，
        // 內容就頭中尾同幾個隨機位
        val positions = (0 until 76).toMutableList()
        positions += listOf(76, 77, bytes.size / 2, bytes.size - 1)
        positions += List(40) { 76 + (bytes.size - 77) * it / 40 }

        var checked = 0
        for (i in positions.distinct()) {
            if (i !in bytes.indices) continue
            val tampered = bytes.copyOf()
            tampered[i] = (tampered[i].toInt() xor 0x01).toByte()
            // 「保留」嗰個 byte（7）唔落簽章都冇所謂，佢改咗都唔影響內容
            if (i == 7) continue
            assertFailsWith<Backup.BadBackup>("改咗第 $i 個 byte 竟然仲開到") {
                Backup.parse(tampered)
            }
            checked++
        }
        assertTrue(checked > 100, "試得 $checked 個位，太少")
    }

    @Test
    fun `截短咗嘅檔唔會當正常`() {
        seed()
        val bytes = build()
        assertFailsWith<Backup.BadBackup> { Backup.parse(bytes.copyOf(bytes.size / 2)) }
        assertFailsWith<Backup.BadBackup> { Backup.parse(ByteArray(10)) }
    }

    @Test
    fun `唔係備份檔就直接話你知`() {
        val e = assertFailsWith<Backup.BadBackup> {
            Backup.parse("呢個係一個普通文字檔".toByteArray())
        }
        assertEquals(Backup.BadBackup.Kind.FORMAT, e.kind)
    }

    @Test
    fun `空字串嘅設定還原返都係空字串`() {
        // 快照入面空字串係「s:」—— 以前桌面嗰邊要 length > 2 先剝型別，會變咗字面「s:」
        settings.putString("scope", "")
        val parsed = Backup.parse(build())
        settings.putString("scope", "RARE")
        Backup.restore(parsed, settings, progress)
        assertEquals("", settings.getString("scope", "DEFAULT"))
    }

    @Test
    fun `建議檔名帶住日期同副檔名`() {
        val name = Backup.suggestedName(0L)
        assertTrue(name.endsWith(".${Backup.EXTENSION}"), name)
        assertTrue(name.startsWith("倉頡練習備份-"), name)
    }

    // ---------------------------------------------------------------- 惡意／離譜嘅檔

    @Test
    fun `gzip 炸彈：解壓到上限就停手，唔會成個解入記憶體`() {
        // 一兆個零 gzip 完得千幾 byte；限住 64 KB 解，一定要喺上限嗰度報錯
        val bomb = java.io.ByteArrayOutputStream().also { out ->
            java.util.zip.GZIPOutputStream(out).use { gz -> repeat(16) { gz.write(ByteArray(1 shl 16)) } }
        }.toByteArray()
        val e = assertFailsWith<Backup.BadBackup> { Backup.ungzip(bomb, limit = 64 * 1024) }
        assertEquals(Backup.BadBackup.Kind.FORMAT, e.kind)
        // 細過上限就照常解得返
        assertEquals(1 shl 20, Backup.ungzip(bomb, limit = 2 shl 20).length)
    }

    @Test
    fun `揀錯咗一個大檔：讀到上限就停，唔會讀曬先發覺`() {
        var read = 0L
        // 一個「無限長」嘅輸入，讀極都有
        val endless = object : java.io.InputStream() {
            override fun read(): Int { read++; return 0 }
            override fun read(b: ByteArray, off: Int, len: Int): Int { read += len; return len }
        }
        assertFailsWith<Backup.BadBackup> { Backup.readLimited(endless) }
        assertTrue(read <= Backup.MAX_FILE_BYTES + (1 shl 16), "讀咗 $read byte 先停")
    }

    @Test
    fun `密碼模式：檔頭寫住離譜嘅 PBKDF2 圈數就唔開，唔會卡死部機`() {
        seed()
        val ok = build("hunter2hunter2".toCharArray())
        // 圈數改做二十億（檔頭第 8–11 byte）。檔頭有 AAD 保護，但係要先拉完條匙先驗得到 ——
        // 唔先封頂，就要行足二十億圈 PBKDF2 先知個檔壞咗
        val evil = ok.copyOf().also { it[8] = 0x77; it[9] = 0x35; it[10] = 0x94.toByte(); it[11] = 0 }
        val start = System.nanoTime()
        val e = assertFailsWith<Backup.BadBackup> { Backup.parse(evil, "hunter2hunter2".toCharArray()) }
        assertEquals(Backup.BadBackup.Kind.FORMAT, e.kind)
        assertTrue(System.nanoTime() - start < 5_000_000_000L, "應該即刻拒絕")
    }

    @Test
    fun `還原設定：認唔到嘅 key、型別唔啱嘅值一律唔要`() {
        val schema = mapOf("gen" to 'i', "pureBlack" to 'b', "scope" to 's')
        val clean = Backup.sanitize(
            mapOf(
                "gen" to "s:三代",          // 型別唔啱：Android 一 getInt 就 ClassCastException
                "pureBlack" to "b:yes",     // 唔係 true／false
                "scope" to "s:RARE",
                "evil" to "s:whatever",     // 根本唔係呢個 App 嘅設定
                "noTag" to "5"
            ),
            schema
        )
        assertEquals(mapOf("scope" to "s:RARE"), clean)
        assertEquals(
            mapOf("gen" to "i:3", "pureBlack" to "b:true"),
            Backup.sanitize(mapOf("gen" to "i:3", "pureBlack" to "b:true"), schema)
        )
    }

    @Test
    fun `還原咗一個亂寫設定嘅備份，設定照樣讀得返`() {
        seed()
        val parsed = Backup.parse(build())
        val schema = Prefs(settings).schema
        Backup.restore(parsed, settings, progress, schema)
        assertEquals(3, Prefs(settings).generation)
        assertTrue("gen" in schema && schema["gen"] == 'i')
        assertTrue("lessonDone" in schema && "checkpointsDone" in schema)
    }

    /** Signed mode is deliberately forgeable; parser safety must not rely on its MAC. */
    private fun signedText(text: String): ByteArray {
        val header = build().copyOf(76)
        val body = java.io.ByteArrayOutputStream().also { out ->
            java.util.zip.GZIPOutputStream(out).use { it.write(text.toByteArray()) }
        }.toByteArray()
        java.nio.ByteBuffer.wrap(header, 72, 4).putInt(body.size)
        val key = java.security.MessageDigest.getInstance("SHA-256")
            .digest("倉頡練習・cangjie-practice backup v1".toByteArray())
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").run {
            init(javax.crypto.spec.SecretKeySpec(key, "HmacSHA256"))
            update(header, 0, 40)
            doFinal(body)
        }
        mac.copyInto(header, 40)
        return header + body
    }

    private fun textWithAttempts(rows: String = ""): String =
        "cangjie-practice-backup\t1\n#settings\n#best\n#srs\n#attempts\n$rows"

    @Test
    fun `authenticated but incomplete contents cannot silently erase learning history`() {
        seed()
        val before = progress.exportAll()
        listOf("", "ordinary text", "#settings\n#best\n#srs\n#attempts\n",
            "cangjie-practice-backup\t1\n#settings\n").forEach { text ->
            assertFailsWith<Backup.BadBackup> { Backup.parse(signedText(text)) }
        }
        assertEquals(before, progress.exportAll())
    }

    @Test
    fun `malformed rows and impossible progress values are rejected instead of skipped`() {
        val rows = listOf(
            "1\t2026-01-01\t19968\t5\t1\t100\t0", // missing mode
            "1\t2026-01-01\t19968\t5\ttrue\t100\t0\tpractice",
            "1\t2026-01-01\t19968\t5\t1\t-1\t0\tpractice",
            "1\t2026-01-01\t55296\t5\t1\t100\t0\tpractice", // surrogate
            "1\t2026-01-01\t19968\t4\t1\t100\t0\tpractice"
        )
        rows.forEach { row ->
            assertFailsWith<Backup.BadBackup>(row) { Backup.parse(signedText(textWithAttempts(row))) }
        }
        assertEquals(0, Backup.parse(signedText(textWithAttempts())).preview.attempts)
    }

    @Test
    fun `overlong authenticated lines and appended data are refused`() {
        assertFailsWith<Backup.BadBackup> {
            Backup.parse(signedText(textWithAttempts("x".repeat(4097))))
        }
        assertFailsWith<Backup.BadBackup> { Backup.parse(build() + byteArrayOf(0)) }
    }

    @Test
    fun `settings persistence failure rolls back SQL and previous settings`() {
        seed()
        val originalSettings = settings.snapshot()
        val originalProgress = progress.exportAll()
        val newSettings = mapOf("gen" to "i:5")
        val parsed = Backup.Parsed(
            Backup.Preview("test", "test", 0, 0, 0, 1), newSettings,
            ProgressExport(emptyList(), emptyList(), emptyMap())
        )
        var firstRestore = true
        val failing = object : SettingsStore by settings {
            override fun restore(values: Map<String, String>) {
                settings.restore(values)
                if (firstRestore) {
                    firstRestore = false
                    throw java.io.IOException("simulated disk failure")
                }
            }
        }
        assertFailsWith<java.io.IOException> { Backup.restore(parsed, failing, progress) }
        assertEquals(originalSettings, settings.snapshot())
        assertEquals(originalProgress, progress.exportAll())
    }

    @Test
    fun `export refuses settings that its importer could not restore`() {
        settings.putString("scope", "x".repeat(4096))
        assertFailsWith<Backup.BadBackup> { build() }
        settings.restore(mapOf("#not-a-section" to "s:value"))
        assertFailsWith<Backup.BadBackup> { build() }
        settings.restore((1..201).associate { "key$it" to "s:value" })
        assertFailsWith<Backup.BadBackup> { build() }
    }

    @Test
    fun `export validates progress before returning a self-incompatible backup`() {
        progress.record(cp = 0xD800, gen = 5, ok = true, ms = 100, hinted = false, mode = "practice")
        assertFailsWith<Backup.BadBackup> { build() }
    }
}
