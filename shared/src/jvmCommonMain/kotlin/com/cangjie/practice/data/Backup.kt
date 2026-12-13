package com.cangjie.practice.data

import com.cangjie.practice.platform.SettingsStore
import java.io.ByteArrayOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.OutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 學習資料備份（實驗性功能）。
 *
 * 一個 `.cjbak` 檔入面有：所有設定、練習紀錄（`attempts`）、錯字簿（`srs`）同最佳紀錄
 * （`best`）。**碼表唔會入去** —— 嗰廿二 MB 係由 App 內置資源解出嚟嘅，隨時砌得返，
 * 冇理由擺入備份度（Android 嘅 Auto Backup 配額先得 25 MB，見 `xml/backup_rules.xml`）。
 *
 * ## 防篡改
 *
 * 兩種模式，喺 UI 度揀：
 *
 * - **簽章**（預設）—— 用 App 內置嘅密鑰做 HMAC-SHA256。改過一個 byte 都還原唔到，
 *   所以個檔壞咗、傳輸途中改咗、或者有人手改個分數，一開就即刻話你知。
 *   但係 **App 本身有條密鑰**，所以有心人反編譯攞到條匙就照簽得返 ——
 *   呢個係**防得住手多多，防唔住有心人**，唔好當佢係加密。
 * - **密碼** —— 你自己入一個密碼，PBKDF2 拉長做金鑰，成份資料行 AES-256-GCM。
 *   GCM 本身就帶認證標籤，所以密碼唔啱、或者內容俾人改過，一律解唔開。
 *   呢個模式先至係真・防篡改（同埋順便加埋密），因為條匙唔喺 App 度，喺你個腦度。
 *
 * ## 檔案格式
 *
 * 頭 [HEADER] 個 byte 係檔頭，之後就係內容：
 *
 * ```
 *  0..3   "CJBK"
 *  4      格式版本
 *  5      模式：0 簽章、1 密碼
 *  6      KDF：0 無、1 PBKDF2-HMAC-SHA256、2 PBKDF2-HMAC-SHA1（Android 7 冇 SHA256）
 *  7      保留
 *  8..11  PBKDF2 圈數（大端 int32）
 *  12..27 salt
 *  28..39 GCM 嘅 iv
 *  40..71 HMAC（簽章模式先用）
 *  72..75 內容長度（大端 int32）
 *  76..   內容：簽章模式係 gzip 過嘅純文字，密碼模式係嗰嚿嘢再 AES-GCM 加密
 * ```
 *
 * 檔頭頭 40 個 byte 一齊落 HMAC／GCM 嘅 AAD，所以連檔頭都改唔到。
 */
object Backup {

    const val EXTENSION = "cjbak"

    /** 檔頭長度。 */
    private const val HEADER = 76

    private val MAGIC = byteArrayOf('C'.code.toByte(), 'J'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
    private const val FORMAT = 1

    const val MODE_SIGNED = 0
    const val MODE_PASSWORD = 1

    private const val KDF_NONE = 0
    private const val KDF_SHA256 = 1
    private const val KDF_SHA1 = 2

    /** PBKDF2 圈數。喺舊 Android 機大約行一秒，備份呢種一次性動作食得起。 */
    private const val ITERATIONS = 210_000

    /**
     * 讀檔頭嗰陣肯接受嘅 PBKDF2 圈數。圈數係寫喺檔頭度嘅，即係由個檔話事：
     * 唔封頂嘅話，一個整蠱嘅檔寫二十億圈，撳「解鎖」部機就會卡死幾個鐘。
     * 下限擋「一圈」嗰種將密碼保護變咗兒戲嘅檔（呢個 App 自己一定寫 [ITERATIONS]）。
     */
    private val ACCEPTED_ITERATIONS = 10_000..2_000_000

    /**
     * 備份檔最大幾大。一個用咗幾年嘅人，作答紀錄都係幾 MB；
     * 揀錯咗一段幾 GB 嘅影片落嚟，就唔好成個讀入記憶體先發覺唔啱（會 OOM 閃退）。
     */
    const val MAX_FILE_BYTES: Long = 64L shl 20

    /**
     * 解壓之後最多幾大。簽章模式條密鑰喺 App 入面（見 [BUILT_IN_KEY]），即係任何人都簽得出
     * 一個「合法」嘅備份 —— 包括一個幾十 KB、解開係幾 GB 嘅 gzip 炸彈。所以一定要封頂。
     */
    private const val MAX_PLAIN_BYTES: Int = 256 shl 20

    /**
     * 簽章模式用嘅內置密鑰。
     *
     * 講明白：呢條匙印咗喺 App 入面，所以佢**唔係秘密**。佢擋到嘅係「隨手改個檔」
     * ——改完個 HMAC 就唔啱，還原唔到。要真係擋人，就要用密碼模式。
     */
    private val BUILT_IN_KEY: ByteArray =
        MessageDigest.getInstance("SHA-256")
            .digest("倉頡練習・cangjie-practice backup v1".toByteArray(Charsets.UTF_8))

    // ---------------------------------------------------------------- 出

    /** 備份檔嘅建議檔名，例如 `倉頡練習備份-20260911-0032.cjbak`。 */
    fun suggestedName(now: Long = System.currentTimeMillis()): String =
        "倉頡練習備份-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(now)) +
            "." + EXTENSION

    /**
     * 砌一個備份檔出嚟。
     *
     * @param password 唔係 null 就行密碼模式（AES-256-GCM）；null 就行內置簽章。
     */
    fun build(
        settings: SettingsStore,
        progress: ProgressDb,
        appVersion: String,
        platform: String,
        password: CharArray? = null,
        now: Long = System.currentTimeMillis()
    ): ByteArray {
        require(password == null || password.size >= 8) { "備份密碼最少要有 8 個字。" }
        val snapshot = settings.snapshot()
        val history = progress.exportAll()
        try {
            validateExport(snapshot, history, appVersion, platform, now)
        } catch (failure: IllegalArgumentException) {
            throw BadBackup(BadBackup.Kind.FORMAT, "未能建立可還原嘅備份：${failure.message}")
        }
        val plain = gzip(
            writeText(snapshot, history, appVersion, platform, now)
        )

        val rnd = SecureRandom()
        val salt = ByteArray(16).also { if (password != null) rnd.nextBytes(it) }
        val iv = ByteArray(12).also { if (password != null) rnd.nextBytes(it) }
        val kdf = if (password == null) KDF_NONE else kdfId()

        val header = ByteArray(HEADER)
        MAGIC.copyInto(header, 0)
        header[4] = FORMAT.toByte()
        header[5] = (if (password == null) MODE_SIGNED else MODE_PASSWORD).toByte()
        header[6] = kdf.toByte()
        putInt(header, 8, if (password == null) 0 else ITERATIONS)
        salt.copyInto(header, 12)
        iv.copyInto(header, 28)

        val body: ByteArray
        if (password == null) {
            body = plain
            val mac = hmac(BUILT_IN_KEY, header.copyOfRange(0, 40), body)
            mac.copyInto(header, 40)
        } else {
            val key = deriveKey(password, salt, ITERATIONS, kdf)
            body = try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
                cipher.updateAAD(header.copyOfRange(0, 40))
                cipher.doFinal(plain)
            } finally {
                key.fill(0)
            }
        }
        putInt(header, 72, body.size)
        if (HEADER.toLong() + body.size > MAX_FILE_BYTES) {
            throw BadBackup(BadBackup.Kind.FORMAT, "備份資料超過可還原嘅檔案大小上限。")
        }
        return header + body
    }

    // ---------------------------------------------------------------- 入

    /** 個檔壞咗、改過、或者密碼唔啱。 */
    class BadBackup(val kind: Kind, override val message: String) : Exception(message) {
        enum class Kind { FORMAT, TAMPERED, PASSWORD, VERSION }
    }

    /** 未還原之前，可以睇下入面有咩。 */
    data class Preview(
        val appVersion: String,
        val platform: String,
        val createdAt: Long,
        val attempts: Int,
        val mistakes: Int,
        val settings: Int,
        /** 自適應排程有幾多個項目。舊版（1.11 或之前）整嘅備份冇呢段，所以係 0。 */
        val scheduled: Int = 0
    )

    class Parsed internal constructor(
        val preview: Preview,
        internal val settings: Map<String, String>,
        internal val progress: ProgressExport
    )

    /**
     * 讀使用者揀嗰個檔，最多讀 [MAX_FILE_BYTES]。揀錯咗一段幾 GB 嘅影片，就喺讀到上限嗰刻停手，
     * 唔好成個讀入記憶體先發覺唔啱 —— 嗰陣已經 OOM 閃退咗。兩個平台嘅 `BackupSource` 都經呢度讀。
     */
    fun readLimited(input: java.io.InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1 shl 16)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (out.size() + n > MAX_FILE_BYTES) {
                throw BadBackup(BadBackup.Kind.FORMAT, "個檔太大，唔似係倉頡練習嘅備份。")
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /**
     * 驗完簽章／解完密，讀返入面啲嘢。**唔會**改到任何嘢 ——
     * 要真係寫落去就再叫 [restore]。
     */
    fun parse(bytes: ByteArray, password: CharArray? = null): Parsed {
        if (bytes.size < HEADER || !bytes.copyOfRange(0, 4).contentEquals(MAGIC)) {
            throw BadBackup(BadBackup.Kind.FORMAT, "唔係倉頡練習嘅備份檔。")
        }
        if (bytes.size > MAX_FILE_BYTES) {
            throw BadBackup(BadBackup.Kind.FORMAT, "個檔太大，唔似係倉頡練習嘅備份。")
        }
        val format = bytes[4].toInt() and 0xFF
        if (format > FORMAT) {
            throw BadBackup(
                BadBackup.Kind.VERSION,
                "呢個備份係新版本 App 整嘅（格式 v$format），請先更新到最新版。"
            )
        }
        if (format != FORMAT || bytes[7].toInt() != 0) {
            throw BadBackup(BadBackup.Kind.FORMAT, "認唔到嘅備份格式。")
        }
        val mode = bytes[5].toInt()
        val kdf = bytes[6].toInt()
        val iterations = getInt(bytes, 8)
        val salt = bytes.copyOfRange(12, 28)
        val iv = bytes.copyOfRange(28, 40)
        val mac = bytes.copyOfRange(40, 72)
        val len = getInt(bytes, 72)
        // 唔可以寫 `HEADER + len > bytes.size`：個檔頭俾人改成 0x7FFFFFD0 嘅話，
        // 加落去會整數溢位變負數，成個 guard 過晒，跟住 copyOfRange 就會去 allocate 兩 GB
        if (len < 0 || len != bytes.size - HEADER) {
            throw BadBackup(BadBackup.Kind.FORMAT, "備份檔唔完整，可能傳輸途中截斷咗。")
        }
        val aad = bytes.copyOfRange(0, 40)
        val body = bytes.copyOfRange(HEADER, HEADER + len)

        val plain: ByteArray = when (mode) {
            MODE_SIGNED -> {
                val expect = hmac(BUILT_IN_KEY, aad, body)
                if (!MessageDigest.isEqual(expect, mac)) {
                    throw BadBackup(
                        BadBackup.Kind.TAMPERED,
                        "簽章對唔上 —— 個備份檔壞咗或者俾人改過，唔還原得。"
                    )
                }
                body
            }
            MODE_PASSWORD -> {
                if (mac.any { it.toInt() != 0 }) {
                    throw BadBackup(BadBackup.Kind.FORMAT, "備份檔頭有無效值。")
                }
                val pw = password ?: throw BadBackup(BadBackup.Kind.PASSWORD, "呢個備份要密碼先開到。")
                if (iterations !in ACCEPTED_ITERATIONS || kdf !in KDF_SHA256..KDF_SHA1) {
                    throw BadBackup(BadBackup.Kind.FORMAT, "備份檔頭嘅加密參數唔合理，唔似係呢個 App 整嘅。")
                }
                val key = deriveKey(pw, salt, iterations, kdf)
                try {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
                    cipher.updateAAD(aad)
                    cipher.doFinal(body)
                } catch (t: java.security.GeneralSecurityException) {
                    // GCM 個認證標籤唔啱：密碼錯，或者內容俾人改過 —— 分唔開，
                    // 亦都唔應該分開講（講得太清楚等於幫緊人試密碼）
                    throw BadBackup(
                        BadBackup.Kind.PASSWORD,
                        "解唔開 —— 密碼唔啱，或者個備份檔俾人改過。"
                    )
                } finally {
                    key.fill(0)
                }
            }
            else -> throw BadBackup(BadBackup.Kind.FORMAT, "認唔到嘅備份模式（$mode）。")
        }

        return try {
            // Parse as a stream: splitting a 256 MB string into millions of lines used
            // several times the decoded size and could exhaust a phone's heap.
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            GZIPInputStream(plain.inputStream(), 1 shl 16).use { gzip ->
                BufferedReader(InputStreamReader(limitedPlainInput(gzip), decoder)).use { reader ->
                    readText(boundedLines(reader))
                }
            }
        } catch (e: BadBackup) {
            throw e
        } catch (t: Exception) {
            // 過到簽章／GCM 認證先至解得爛，理應唔會發生；真係發生就當格式問題報返
            throw BadBackup(BadBackup.Kind.FORMAT, "備份檔內容讀唔到：${t.message ?: t}")
        }
    }

    /**
     * 真係寫落去。設定同學習資料一次過換走，換完 [Prefs.reload] 就見到。
     *
     * @param schema 設定嘅 key → 型別標記（[Prefs.schema]）。有就淨係還原認得、型別又啱嘅設定，
     *   其餘丟走 —— 見 [Prefs.schema] 講點解唔篩會令 Android 版一開就閃退。
     */
    fun restore(
        parsed: Parsed,
        settings: SettingsStore,
        progress: ProgressDb,
        schema: Map<String, Char>? = null
    ) {
        val previous = settings.snapshot()
        var settingsStarted = false
        try {
            progress.replaceAll(parsed.progress) {
                settingsStarted = true
                settings.restore(if (schema == null) parsed.settings else sanitize(parsed.settings, schema))
            }
        } catch (failure: Exception) {
            if (settingsStarted) {
                try {
                    settings.restore(previous)
                } catch (rollback: Exception) {
                    failure.addSuppressed(rollback)
                }
            }
            throw failure
        }
    }

    /** 淨係留 [schema] 認得、型別標記對得上、值又讀得返嘅設定。 */
    internal fun sanitize(values: Map<String, String>, schema: Map<String, Char>): Map<String, String> =
        values.filter { (k, v) ->
            val tag = schema[k] ?: return@filter false
            if (v.length < 2 || v[0] != tag || v[1] != ':') return@filter false
            val raw = v.substring(2)
            when (tag) {
                'i' -> raw.toIntOrNull() != null
                'b' -> raw.toBooleanStrictOrNull() != null
                else -> raw.length <= MAX_SETTING_CHARS
            }
        }

    /** 字串設定最長幾多（範圍名、enum 名嗰啲，十幾個字）。 */
    private const val MAX_SETTING_CHARS = 200

    // ---------------------------------------------------------------- 內容（純文字）

    /**
     * 內容用一種行對行嘅純文字：一段一個標題（`#settings`…），
     * 每行用 tab 分欄。冇用 JSON 係因為呢個 App 完全唔用反射式序列化
     * （R8 會改走類別名，見 `proguard-rules.pro`），自己寫仲清楚。
     */
    private fun writeText(
        settings: Map<String, String>,
        p: ProgressExport,
        appVersion: String,
        platform: String,
        now: Long
    ): String = buildString {
        append("cangjie-practice-backup\t").append(FORMAT).append('\n')
        append("app\t").append(esc(appVersion)).append('\n')
        append("platform\t").append(esc(platform)).append('\n')
        append("created\t").append(now).append('\n')
        append("#settings\n")
        settings.toSortedMap().forEach { (k, v) -> append(esc(k)).append('\t').append(esc(v)).append('\n') }
        append("#best\n")
        p.best.toSortedMap().forEach { (k, v) -> append(esc(k)).append('\t').append(v).append('\n') }
        append("#srs\n")
        p.srs.forEach {
            append(it.cp).append('\t').append(it.gen).append('\t').append(it.box).append('\t')
                .append(it.due).append('\t').append(it.wrong).append('\t').append(it.right)
                .append('\t').append(it.last).append('\n')
        }
        // 自適應排程（1.12 加）。舊版讀唔識呢一段，個 when 冇 else 分支，會靜靜雞跳過，
        // 所以唔使升 FORMAT —— 一升，所有舊版對住新備份就係硬 fail，連原本啲紀錄都攞唔返。
        append("#sched\n")
        p.sched.forEach {
            append(it.kind).append('\t').append(esc(it.key)).append('\t').append(it.gen).append('\t')
                .append(it.s).append('\t').append(it.d).append('\t').append(it.due).append('\t')
                .append(it.last).append('\t').append(it.reps).append('\t').append(it.lapses)
                .append('\t').append(it.ivl).append('\t').append(it.born).append('\n')
        }
        // 排程器校準出嚟嗰幾個純量。唔帶走嘅話，換部機還原完頭 250 次複習
        // 都係用返個預設基線去判快慢
        append("#schedmeta\n")
        p.schedMeta.toSortedMap().forEach { (k, v) -> append(esc(k)).append('\t').append(v).append('\n') }
        append("#attempts\n")
        p.attempts.forEach {
            append(it.ts).append('\t').append(esc(it.day)).append('\t').append(it.cp).append('\t')
                .append(it.gen).append('\t').append(if (it.ok) 1 else 0).append('\t').append(it.ms)
                .append('\t').append(if (it.hint) 1 else 0).append('\t').append(esc(it.mode)).append('\n')
        }
    }

    private fun readText(lines: Sequence<String>): Parsed {
        var appVersion = "?"
        var platform = "?"
        var created = 0L
        val settings = LinkedHashMap<String, String>()
        val best = LinkedHashMap<String, Int>()
        val srs = ArrayList<SrsRow>()
        val sched = ArrayList<SchedRow>()
        val schedMeta = LinkedHashMap<String, Int>()
        val attempts = ArrayList<AttemptRow>()
        var section = ""
        var headerSeen = false
        val sections = HashSet<String>()
        var records = 0

        for (raw in lines) {
            if (raw.isEmpty()) continue
            if (!headerSeen) {
                require(raw == "cangjie-practice-backup\t$FORMAT") { "備份內容標頭唔完整。" }
                headerSeen = true
                continue
            }
            if (raw.startsWith('#')) {
                require(sections.add(raw)) { "備份內容有重複段落。" }
                require(raw.length <= 100 && sections.size <= 32) { "備份段落太多。" }
                section = raw
                continue
            }
            require(++records <= MAX_RECORDS) { "備份記錄太多。" }
            val f = raw.split('\t')
            val columns = when (section) {
                "", "#settings", "#best", "#schedmeta" -> 2
                "#srs" -> 7
                "#sched" -> 11
                "#attempts" -> 8
                else -> null // Preserve forward-compatible optional sections.
            }
            require(columns == null || f.size == columns) { "備份記錄欄位唔完整。" }
            when (section) {
                "" -> when (f[0]) {
                    "cangjie-practice-backup" -> Unit
                    "app" -> appVersion = unesc(f.getOrElse(1) { "?" })
                    "platform" -> platform = unesc(f.getOrElse(1) { "?" })
                    "created" -> {
                        created = f[1].toLong()
                        require(created >= 0) { "備份日期有無效值。" }
                    }
                }
                "#settings" -> {
                    require(settings.put(unesc(f[0]), unesc(f[1])) == null) { "重複設定。" }
                    require(settings.size <= 200) { "設定太多。" }
                }
                "#best" -> {
                    require(best.put(unesc(f[0]), f[1].toInt()) == null) { "重複最佳紀錄。" }
                }
                "#srs" -> if (f.size >= 7) srs.add(
                    SrsRow(
                        f[0].toInt(), f[1].toInt(), f[2].toInt(),
                        f[3].toLong(), f[4].toInt(), f[5].toInt(), f[6].toLong()
                    )
                )
                "#sched" -> if (f.size >= 11) sched.add(
                    SchedRow(
                        f[0].toInt(), unesc(f[1]), f[2].toInt(), f[3].toInt(), f[4].toInt(),
                        f[5].toLong(), f[6].toLong(), f[7].toInt(), f[8].toInt(),
                        f[9].toInt(), f[10].toLong()
                    )
                )
                "#schedmeta" -> {
                    require(schedMeta.put(unesc(f[0]), f[1].toInt()) == null) { "重複排程設定。" }
                }
                "#attempts" -> {
                    require((f[4] == "0" || f[4] == "1") && (f[6] == "0" || f[6] == "1")) { "作答記錄有無效值。" }
                    attempts.add(
                        AttemptRow(
                            f[0].toLong(), unesc(f[1]), f[2].toInt(), f[3].toInt(),
                            f[4] == "1", f[5].toInt(), f[6] == "1", unesc(f[7])
                        )
                    )
                }
            }
        }
        require(headerSeen && sections.containsAll(listOf("#settings", "#best", "#srs", "#attempts"))) {
            "備份內容唔完整。"
        }
        val export = ProgressExport(attempts, srs, best, sched, schedMeta)
        validateProgress(export)
        return Parsed(
            Preview(appVersion, platform, created, attempts.size, srs.size, settings.size, sched.size),
            settings, export
        )
    }

    /** Limit lines and records before allocating parsed objects, even for authenticated input. */
    private const val MAX_LINE_CHARS = 4096
    private const val MAX_RECORDS = 1_000_000

    /** Export must obey the same limits as import, rather than successfully saving a
     * file that this very version will later refuse to restore. */
    private fun validateExport(
        settings: Map<String, String>, p: ProgressExport,
        appVersion: String, platform: String, now: Long
    ) {
        validateProgress(p)
        require(now >= 0) { "備份日期有無效值。" }
        require(settings.size <= 200) { "設定太多。" }
        fun line(vararg fields: String) {
            val length = fields.sumOf { value ->
                value.sumOf { if (it == '\\' || it == '\t' || it == '\r' || it == '\n') 2L else 1L }
            } + fields.size - 1
            require(length <= MAX_LINE_CHARS) { "備份記錄太長。" }
        }
        line("app", appVersion)
        line("platform", platform)
        settings.forEach { (key, value) ->
            require(!key.startsWith('#')) { "設定名稱唔可以同備份段落標記重疊。" }
            line(key, value)
        }
        val records = 3L + settings.size + p.best.size + p.srs.size +
            p.sched.size + p.schedMeta.size + p.attempts.size
        require(records <= MAX_RECORDS) { "備份記錄太多。" }
    }

    private fun limitedPlainInput(input: InputStream): InputStream = object : FilterInputStream(input) {
        private var bytesRead = 0L
        private fun count(n: Int): Int {
            if (n > 0) bytesRead += n
            if (bytesRead > MAX_PLAIN_BYTES) {
                throw BadBackup(BadBackup.Kind.FORMAT, "備份檔內容大得唔合理，唔還原。")
            }
            return n
        }
        override fun read(): Int = super.read().also { if (it >= 0) count(1) }
        override fun read(b: ByteArray, off: Int, len: Int): Int = count(super.read(b, off, len))
    }

    private fun boundedLines(reader: BufferedReader): Sequence<String> = sequence {
        var total = 0
        val line = StringBuilder()
        while (true) {
            val c = reader.read()
            if (c < 0) {
                if (line.isNotEmpty()) yield(line.toString().removeSuffix("\r"))
                break
            }
            require(++total <= MAX_PLAIN_BYTES) { "備份內容太大。" }
            if (c == '\n'.code) {
                yield(line.toString().removeSuffix("\r"))
                line.setLength(0)
            } else {
                require(line.length < MAX_LINE_CHARS) { "備份記錄太長。" }
                line.append(c.toChar())
            }
        }
    }

    private fun validateProgress(p: ProgressExport) {
        fun cp(value: Int) = value in 1..0x10FFFF && value !in 0xD800..0xDFFF
        fun gen(value: Int) = value == 3 || value == 5
        fun counter(value: Int) = value in 0 until Int.MAX_VALUE / 4
        fun key(value: String) = value.isNotEmpty() && value.length <= 100 && value.none { it.isISOControl() }
        val dayPattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val validDays = HashSet<String>()
        p.attempts.forEach {
            require(it.ts >= 0 && it.day.matches(dayPattern) &&
                cp(it.cp) && gen(it.gen) && it.ms >= 0 && key(it.mode)) { "作答記錄有無效值。" }
            if (validDays.add(it.day)) dayFormat.parse(it.day)
        }
        val seenSrs = HashSet<Pair<Int, Int>>()
        p.srs.forEach {
            require(cp(it.cp) && gen(it.gen) && it.box in 0..4 && it.due >= 0 && it.last >= 0 &&
                counter(it.wrong) && counter(it.right) && seenSrs.add(it.cp to it.gen)) { "錯字簿有無效值。" }
        }
        val seenSched = HashSet<Triple<Int, String, Int>>()
        p.sched.forEach {
            val validKey = when (it.kind) {
                KIND_CHAR -> gen(it.gen) && it.key.toIntOrNull()?.let(::cp) == true
                KIND_GLYPH -> it.gen == 0 && key(it.key)
                else -> false
            }
            require(validKey && it.s in 0..3_650_000 && it.d in 100..1000 && it.ivl in 0..36_500 &&
                it.due >= 0 && it.last >= 0 && it.born >= 0 && counter(it.reps) &&
                it.lapses in 0..it.reps && seenSched.add(Triple(it.kind, it.key, it.gen))) { "排程有無效值。" }
        }
        require(p.best.size <= 200 && p.best.all { (k, v) -> key(k) && v >= 0 }) { "最佳紀錄有無效值。" }
        require(p.schedMeta.size <= 200 && p.schedMeta.all { (k, v) -> key(k) && counter(v) }) { "排程設定有無效值。" }
        val basePattern = Regex("base[01]-[0-9]")
        p.schedMeta.forEach { (k, v) ->
            val range = when {
                k.matches(basePattern) -> 0..8000
                k == "mult0" || k == "mult1" -> 500..2000
                k == "caln0" || k == "caln1" || k == "calok0" || k == "calok1" -> 0..49
                k == "meas0" || k == "meas1" -> 0..100
                else -> return@forEach
            }
            require(v in range) { "排程校準有無效值。" }
        }
    }

    // 值入面唔會有 tab／換行（設定係 enum 名同數字、mode 係 practice 嗰啲），
    // 但係轉義咗就唔使靠呢個假設，將來加新欄位都唔會整爛個檔
    private fun esc(s: String): String = buildString(s.length) {
        for (c in s) when (c) {
            '\\' -> append("\\\\")
            '\t' -> append("\\t")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(c)
        }
    }

    private fun unesc(s: String): String {
        if ('\\' !in s) return s
        return buildString(s.length) {
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '\\' && i + 1 < s.length) {
                    i++
                    when (s[i]) {
                        't' -> append('\t')
                        'n' -> append('\n')
                        'r' -> append('\r')
                        else -> append(s[i])
                    }
                } else append(c)
                i++
            }
        }
    }

    // ---------------------------------------------------------------- 細嘢

    private fun gzip(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out, 1 shl 16).use { gzip ->
            val bounded = object : OutputStream() {
                private var written = 0L
                private fun reserve(bytes: Int) {
                    written += bytes
                    if (written > MAX_PLAIN_BYTES) {
                        throw BadBackup(BadBackup.Kind.FORMAT, "備份資料超過可還原嘅內容大小上限。")
                    }
                }
                override fun write(value: Int) { reserve(1); gzip.write(value) }
                override fun write(bytes: ByteArray, offset: Int, length: Int) {
                    reserve(length)
                    gzip.write(bytes, offset, length)
                }
                override fun flush() = gzip.flush()
            }
            // Avoid another full-size UTF-8 byte array while serializing long histories.
            OutputStreamWriter(bounded, Charsets.UTF_8).use { it.write(text) }
        }
        return out.toByteArray()
    }

    /** 解壓，但係最多解 [limit] 個 byte —— 見 [MAX_PLAIN_BYTES] 講嘅 gzip 炸彈。 */
    internal fun ungzip(bytes: ByteArray, limit: Int = MAX_PLAIN_BYTES): String {
        val out = ByteArrayOutputStream()
        try {
            GZIPInputStream(bytes.inputStream(), 1 shl 16).use { input ->
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    if (out.size() + n > limit) {
                        throw BadBackup(BadBackup.Kind.FORMAT, "備份檔內容大得唔合理，唔還原。")
                    }
                    out.write(buf, 0, n)
                }
            }
        } catch (e: BadBackup) {
            throw e
        } catch (t: Throwable) {
            throw BadBackup(BadBackup.Kind.FORMAT, "備份檔內容解唔開，可能壞咗。")
        }
        // 唔用 `toString(Charset)`：Android 要 API 33 先有
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    private fun hmac(key: ByteArray, aad: ByteArray, body: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            update(aad)
            update(body)
            doFinal()
        }

    /** Android 7（API 24–25）冇 `PBKDF2WithHmacSHA256`，要跌返落 SHA1。 */
    private fun kdfId(): Int = try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        KDF_SHA256
    } catch (t: java.security.NoSuchAlgorithmException) {
        KDF_SHA1
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int, kdf: Int): ByteArray {
        val algo = when (kdf) {
            KDF_SHA1 -> "PBKDF2WithHmacSHA1"
            else -> "PBKDF2WithHmacSHA256"
        }
        val spec = PBEKeySpec(password, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun putInt(a: ByteArray, at: Int, v: Int) {
        a[at] = (v ushr 24).toByte()
        a[at + 1] = (v ushr 16).toByte()
        a[at + 2] = (v ushr 8).toByte()
        a[at + 3] = v.toByte()
    }

    private fun getInt(a: ByteArray, at: Int): Int =
        ((a[at].toInt() and 0xFF) shl 24) or ((a[at + 1].toInt() and 0xFF) shl 16) or
            ((a[at + 2].toInt() and 0xFF) shl 8) or (a[at + 3].toInt() and 0xFF)
}
