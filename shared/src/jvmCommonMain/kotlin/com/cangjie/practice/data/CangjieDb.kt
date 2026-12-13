package com.cangjie.practice.data

import com.cangjie.practice.AppInfo
import com.cangjie.practice.platform.appDataDir
import com.cangjie.practice.platform.openBundledAsset
import com.cangjie.practice.platform.sqliteDriver
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * 唯讀倉頡碼表。資料庫以 gzip 形式放在內置資源，首次啟動時解壓到 App 資料夾。
 *
 * 資料來源：倉頡五代碼表 Jackchows/Cangjie5、倉頡三代碼表 Arthurmcarthur/Cangjie3-Plus、
 * 字音字義 Unicode Unihan Database。Unihan 冇收音嘅罕用字，粵拼同拼音會用異體字
 * 同聲旁推返（`tools/readings.py`，來源見 [ReadingSource]）。注音優先用教育部
 * 《重編國語辭典修訂本》，再用拼音轉寫（見 [CharInfo.bopomofo]）。
 */
class CangjieDb private constructor(private val db: Db) {

    /** 一次過攞返成張 meta 表。設定頁要五個值，逐個查即係五次查詢。 */
    fun allMeta(): Map<String, String> =
        db.rows("SELECT k,v FROM meta") { it.str(0) to it.str(1) }.toMap()

    private fun rowToInfo(r: Db.Row): CharInfo = CharInfo(
        cp = r.int(0),
        cj3 = r.str(1).split(' ').filter { it.isNotEmpty() },
        cj5 = r.str(2).split(' ').filter { it.isNotEmpty() },
        strokes = r.int(3),
        radical = r.int(4),
        jyutping = r.str(5),
        pinyin = r.str(6),
        definition = r.str(7),
        tier = r.int(8),
        block = r.str(9),
        bopomofo = r.str(10),
        readingSrc = r.int(11),
        meaningZh = r.str(12),
        englishPacked = r.str(13),
        yuePacked = r.str(14),
        hkForm = r.int(15),
        twForm = r.int(16),
        meaningZhStd = r.str(17),
        yueStdPacked = r.str(18),
        zhuyinFlags = r.int(19)
    )

    /**
     * 字料嘅欄位。表一律叫 `c`（`FROM chars c`）。
     *
     * 17、18 兩欄係順手攞埋標準字形嗰個字嘅釋義：呢個字唔係台灣正字（「綫」教育部淨係寫
     * 「「線」的異體字。」），就攞「線」嘅教育部釋義；粵典冇收、但係佢香港寫法有收，
     * 就攞香港寫法嘅粵典釋義。一次過查埋，唔使開字卡再撞多次資料庫。
     */
    private val cols = "c.cp,c.cj3,c.cj5,c.sk,c.rad,c.jp,c.py,c.df,c.tier,c.blk,COALESCE(c.tw_bpmf,c.bpmf),c.rsrc,c.zh," +
        "c.en,c.yue,c.hkf,c.twf," +
        "CASE WHEN c.twf>0 AND c.twf<>c.cp THEN (SELECT s.zh FROM chars s WHERE s.cp=c.twf) END," +
        "CASE WHEN c.hkf>0 AND c.hkf<>c.cp AND IFNULL(c.yue,'')='' " +
        "THEN (SELECT h.yue FROM chars h WHERE h.cp=c.hkf) END,IFNULL(c.tw_flags,0)"

    fun info(cp: Int): CharInfo? =
        db.first("SELECT $cols FROM chars c WHERE c.cp=?", cp) { rowToInfo(it) }

    fun infos(cps: List<Int>): Map<Int, CharInfo> {
        if (cps.isEmpty()) return emptyMap()
        val out = HashMap<Int, CharInfo>(cps.size)
        cps.chunked(400).forEach { chunk ->
            val q = chunk.joinToString(",")
            db.rows("SELECT $cols FROM chars c WHERE c.cp IN ($q)") { rowToInfo(it) }
                .forEach { out[it.cp] = it }
        }
        return out
    }

    /**
     * 呢個字嘅常用詞語（最多十二個），按常用度排。揀法見 `tools/lexicon.py` build_words：
     * SUBTLEX-CH（普通話）同粵典語料（香港粵語）兩個詞頻一齊計，唔會偏向任何一邊。
     */
    fun words(cp: Int, limit: Int = 12): List<Word> = db.rows(
        "SELECT w.w,w.jp,w.py,w.en,w.yue,w.hen,w.src,w.bpmf,w.bpmf_converted FROM cw JOIN words w ON w.w=cw.w " +
            "WHERE cw.cp=? ORDER BY cw.r LIMIT ?",
        cp, limit
    ) { Word(it.str(0), it.str(1), it.str(2), it.str(3), it.str(4), it.str(5), it.int(6), it.str(7), it.int(8) == 1) }

    /**
     * 練習範圍嘅 WHERE 條件。tier 一定由 1 起計，所以 tier 0 嗰啲（部首、筆畫、
     * 假名、注音、標點…）唔會出題；區塊範圍再加埋碼位限制。
     * 全部值都由 [Scope] 嘅欄位嚟，冇使用者輸入，可以直接嵌落 SQL。
     */
    private fun scopeWhere(scope: Scope, gen: Int): String =
        "tier BETWEEN ${scope.minTier.coerceAtLeast(1)} AND ${scope.maxTier} " +
            "AND cp BETWEEN ${scope.cpFrom} AND ${scope.cpTo} " +
            "AND ${if (gen == 3) "p3" else "p5"}<>''"

    private fun rawPool(scope: Scope, gen: Int): IntArray =
        db.rows("SELECT cp FROM chars WHERE ${scopeWhere(scope, gen)} ORDER BY rank") { it.int(0) }
            .toIntArray()

    // Check additions too, including characters outside a legacy Big5 or school tier.
    private fun encoded(cps: IntArray, gen: Int): IntArray {
        val eligible = HashSet<Int>()
        val col = if (gen == 3) "p3" else "p5"
        cps.asList().chunked(400).forEach { part ->
            val ids = part.joinToString(",")
            eligible.addAll(db.rows("SELECT cp FROM chars WHERE cp IN ($ids) AND tier>0 AND $col<>''") { it.int(0) })
        }
        return cps.filter { eligible.remove(it) }.toIntArray()
    }

    fun pool(scope: Scope, gen: Int, options: PracticeOptions = PracticeOptions()): IntArray = when {
        scope.regional -> encoded(options.regionalPool(scope) { rawPool(scope, gen) }, gen)
        scope == Scope.HISTORICAL -> encoded(RegionalForms.historical.toIntArray(), gen)
        else -> rawPool(scope, gen)
    }

    /** Dictionary browsing only reorders entries, independent of practice filters. */
    fun browsePool(gen: Int, region: Region): IntArray {
        val all = rawPool(Scope.ALL, gen)
        val first = RegionalFrequency.ranked(region)
        val ranks = first.toHashSet()
        // Ranked characters are checked against both generations during generation and tests.
        return first.toIntArray() + all.filterNot { it in ranks }.toIntArray()
    }

    /**
     * 依倉頡碼反查。支援 * （零或多個字母）同 ? （一個字母）萬用字元。
     *
     * 用 GLOB 唔用 LIKE：碼表嘅碼一律細楷，GLOB 本身就係 `*`／`?` 呢套萬用字元（唔使轉換），
     * 而且分大細楷，所以 `oi*` 呢種前綴查詢用得到 `ix_codes(gen, code)` 個索引 ——
     * LIKE 唔分大細楷，SQLite 唔會用 BINARY 索引，每打一個字母都要掃成半個 `codes` 表。
     * 實測（五代、前綴 `oi`）LIKE 24ms、GLOB 1.6ms。
     */
    fun byCode(gen: Int, rawCode: String, prefix: Boolean, limit: Int = 200): List<LookupMatch> {
        val pattern = codePattern(rawCode, prefix) ?: return emptyList()
        return db.rows(
            "SELECT $cols,k.code FROM codes k JOIN chars c ON c.cp=k.cp " +
                "WHERE k.gen=? AND k.code GLOB ? ORDER BY LENGTH(k.code), k.pri DESC, c.rank, k.code, c.cp LIMIT ?",
            gen, pattern, limit
        ) { LookupMatch(rowToInfo(it), it.str(20)) }.distinctBy { it.info.cp }
    }

    /**
     * 課程一課嘅可練字池：個碼**淨係用學過嘅字母**，而且至少用到呢一課新教嗰幾個。
     *
     * [learned] 同 [newKeys] 都係 [Curriculum] 生成嘅細楷字母，冇使用者輸入，
     * 所以同 [scopeWhere] 一樣可以直接嵌落 SQL。
     *
     * 三個實測坑：
     *  1. [learned] 空嗰陣 `'abc' NOT GLOB '*[^]*'` 係 **1** —— 即係會原封不動撈返成個碼表。
     *     一定要喺呢度先截住，唔好靠 SQL。
     *  2. GLOB 分大細楷，字母集一定要細楷（`'*[^ABC]*'` 會配中全部字）。
     *  3. 要保留「至少用到新字母」嗰句，唔係第 2 課（水）會撈到第 1 課已經練過嗰批字。
     *
     * 排序用 `rank`（常用行先），所以第 1 課出嘅係 明 月 日 木 朋 林 金，
     * 唔係 鈅 昍 嗰啲罕用字。tier 封死喺 1–5（Big5 全部），課程有自己嘅深度，
     * 唔跟練習頁嗰個範圍 —— 兩邊各有各行先唔會互相打交。
     */
    fun lessonPool(learned: String, newKeys: String, gen: Int, maxTier: Int = 5, limit: Int = 200): List<Int> {
        val set = learned.filter { it in 'a'..'z' }.toSortedSet().joinToString("")
        val fresh = newKeys.filter { it in set }
        if (set.isEmpty() || fresh.isEmpty()) return emptyList()
        val col = if (gen == 3) "p3" else "p5"
        return db.rows(
            "SELECT cp FROM chars WHERE tier BETWEEN 1 AND ${maxTier.coerceIn(1, 9)} AND $col<>'' " +
                "AND $col NOT GLOB '*[^$set]*' AND $col GLOB '*[$fresh]*' ORDER BY rank LIMIT ?",
            limit
        ) { it.int(0) }
    }

    /** 範圍內隨機抽字。 */
    fun randomFrom(scope: Scope, gen: Int, n: Int, options: PracticeOptions = PracticeOptions()): List<Int> {
        if (scope.regional || scope == Scope.HISTORICAL) {
            return pool(scope, gen, options).apply { shuffle() }.take(n)
        }
        return db.rows("SELECT cp FROM chars WHERE ${scopeWhere(scope, gen)} ORDER BY RANDOM() LIMIT ?", n) { it.int(0) }
    }

    /**
     * 按常用度層（tier）隨機抽字。生存挑戰用嚟逐關加難度：
     * 第一關喺小一小二嗰批度抽，之後一層層行落去擴展區。
     *
     * 抽唔到（例如三代喺嗰層冇字）就放寬做成個碼表，唔好卡死個遊戲。
     */
    fun randomTier(gen: Int, minTier: Int, maxTier: Int, n: Int): List<Int> {
        fun pick(lo: Int, hi: Int): List<Int> = db.rows(
            "SELECT cp FROM chars WHERE tier BETWEEN ${lo.coerceAtLeast(1)} AND $hi " +
                "AND ${if (gen == 3) "p3" else "p5"}<>'' ORDER BY RANDOM() LIMIT ?", n
        ) { it.int(0) }
        return pick(minTier, maxTier).ifEmpty { pick(1, 9) }
    }

    fun countIn(scope: Scope, gen: Int, options: PracticeOptions = PracticeOptions()): Int =
        if (scope.regional || scope == Scope.HISTORICAL) pool(scope, gen, options).size
        else db.int("SELECT COUNT(*) FROM chars WHERE ${scopeWhere(scope, gen)}")

    /** 三代與五代取碼不同的字。 */
    fun differingChars(limit: Int, offset: Int): List<CharInfo> = db.rows(
        "SELECT $cols FROM chars c WHERE c.tier>0 AND c.p3<>'' AND c.p5<>'' AND c.p3<>c.p5 " +
            "ORDER BY c.rank LIMIT ? OFFSET ?",
        limit, offset
    ) { rowToInfo(it) }

    /** 逐字拆碼。gen 0 嘅行係兩代通用。 */
    fun split(cp: Int, gen: Int): CharSplit? = db.first(
        "SELECT op,code,parts FROM split WHERE cp=? AND gen IN (0,?) ORDER BY gen DESC LIMIT 1",
        cp, gen
    ) { rowToSplit(it) }

    fun splits(cps: List<Int>, gen: Int): Map<Int, CharSplit> {
        if (cps.isEmpty()) return emptyMap()
        val out = HashMap<Int, CharSplit>(cps.size)
        cps.chunked(400).forEach { chunk ->
            db.rows(
                "SELECT cp,op,code,parts FROM split WHERE cp IN (${chunk.joinToString(",")}) " +
                    "AND gen IN (0,?) ORDER BY gen ASC", gen
            ) {
                // gen ASC：兩代通用嗰行行先，之後該代專屬嗰行覆寫佢
                it.int(0) to rowToSplit(it, 1)
            }.forEach { (cp, split) -> if (split != null) out[cp] = split }
        }
        return out
    }

    private fun rowToSplit(r: Db.Row, off: Int = 0): CharSplit? {
        val code = r.str(off + 1)
        val op = r.str(off).singleOrNull()?.takeIf { it in '⿰'..'⿻' } ?: return null
        val parts = CharSplit.unpack(r.str(off + 2), code)
        return if (parts.isEmpty()) null else CharSplit(op, code, parts)
    }

    fun countDiffering(): Int =
        db.int("SELECT COUNT(*) FROM chars WHERE tier>0 AND p3<>'' AND p5<>'' AND p3<>p5")

    companion object {
        private const val ASSET = "cangjie.dbz"   // 用中性副檔名，避免 aapt2 自動處理 .gz
        // 改咗結構或者內容就要換名，舊檔會喺 prepare() 度清走，逼所有裝置重新解壓。
        // v3：補返擴展 J 區，非漢字改做 tier 0。
        // v4：加注音（bpmf）同讀音來源（rsrc），罕用字嘅粵拼／拼音用異體同聲旁補齊。
        // v5：注音改跟台灣審定音（Unihan kMandarin 第二個值），輕聲補返個「˙」。
        // v6：加中文釋義（zh），教育部《重編國語辭典修訂本》嘅單字條目，原文照搬。
        // v7：加粵典粵語釋義（yue）、CC-CEDICT 英文（en）、港台標準字形（hkf／twf）、
        //     詞語（words／cw）。見 tools/lexicon.py。
        // v8：Unicode 18.0 —— Unihan 18（筆畫、讀音、英文釋義有更新）、補 U+2B81E，
        //     教育部辭典 2026-09-29 版、CC-CEDICT 2026-10-11 版。
        // v9: commercial distribution omits the words.hk data licensed for noncommercial use.
        // v10: add Cangjie 3 compatibility codes for 捏 and 撐 from cj3-special.
        // v11: full CJ3 supplement, corrected CJ5 alternatives, same progress schema.
        // v12: Taiwan readings and separate provenance for characters and words.
        private const val FILE = "cangjie-v${AppInfo.DICTIONARY_VERSION}.db"
        private const val ASSET_BYTES = AppInfo.DICTIONARY_BYTES
        private const val ASSET_SHA256 = AppInfo.DICTIONARY_SHA256

        @Volatile
        private var instance: CangjieDb? = null

        private fun dbFile() = File(appDataDir(), FILE)

        private fun installer() = BundledDatabaseInstaller(
            dbFile(), ASSET_BYTES, ASSET_SHA256
        ) { openBundledAsset(ASSET) }

        /** Performs disk I/O, including an integrity digest; call on a background dispatcher. */
        fun isReady(): Boolean = installer().isReady()

        /** 首次啟動時解壓資料庫；回呼傳回已解壓位元組數。 */
        @Synchronized
        fun prepare(onProgress: (Long) -> Unit = {}) {
            installer().prepare(onProgress)
            // Only remove known obsolete dictionary files, after the new asset is verified.
            // A user's cangjie-*.cjbak backup in this directory must never be deleted.
            val oldDictionary = Regex("cangjie-v[0-9]+\\.db(?:-(?:wal|shm))?")
            appDataDir().listFiles()?.forEach {
                if (it.name != FILE && it.name != "$FILE-wal" && it.name != "$FILE-shm" &&
                    oldDictionary.matches(it.name)) it.delete()
            }
        }

        fun get(): CangjieDb {
            instance?.let { return it }
            synchronized(this) {
                instance?.let { return it }
                prepare()
                val conn = sqliteDriver().open(dbFile().absolutePath)
                val db = Db(conn)
                // 碼表係唯讀嘅：
                //  - query_only：萬一有碼寫錯落呢個庫，即刻爆出嚟，唔會靜靜雞改咗碼表；
                //  - mmap：三十幾 MB 嘅唯讀檔，直接 map 入嚟讀，唔使逐頁抄入 SQLite 個 cache；
                //  - temp_store：`ORDER BY RANDOM()`、`ORDER BY rank` 嗰啲暫存 B-tree 擺記憶體，唔寫暫存檔。
                // 部機唔支援（例如 Android 某啲版本封咗 mmap）就當冇呢句，照開到。
                for (setting in listOf("query_only=1", "mmap_size=67108864", "temp_store=MEMORY")) {
                    try {
                        db.exec("PRAGMA $setting")
                    } catch (_: androidx.sqlite.SQLiteException) {
                        // The selected SQLite build may not support this optional setting.
                    }
                }
                return CangjieDb(db).also { instance = it }
            }
        }
    }
}

/** Installs only a complete, verified asset; failed extraction leaves no partial final database. */
internal class BundledDatabaseInstaller(
    private val file: File,
    private val expectedBytes: Long,
    private val expectedSha256: String,
    private val openAsset: () -> InputStream
) {
    fun isReady(): Boolean {
        if (!file.isFile || file.length() != expectedBytes) return false
        return try {
            file.inputStream().buffered(BUFFER_SIZE).use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
                digest.digest().hex() == expectedSha256
            }
        } catch (_: IOException) {
            false
        }
    }

    fun prepare(onProgress: (Long) -> Unit = {}): Unit = synchronized(installLock) {
        val directory = checkNotNull(file.absoluteFile.parentFile) { "無效的資料庫位置" }
        check(directory.isDirectory || directory.mkdirs()) { "無法建立資料庫資料夾" }
        // Desktop users may launch two app processes before the first installation finishes.
        // Keep the lock file: deleting it could allow a third process to lock a different inode.
        RandomAccessFile(File(directory, ".${file.name}.install.lock"), "rw").channel.use { channel ->
            channel.lock().use { installVerified(directory, onProgress) }
        }
    }

    private fun installVerified(directory: File, onProgress: (Long) -> Unit) {
        if (isReady()) return
        val tmp = File.createTempFile("${file.name}-", ".tmp", directory)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            GZIPInputStream(openAsset(), BUFFER_SIZE).use { input ->
                tmp.outputStream().buffered(BUFFER_SIZE).use { out ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        check(total <= expectedBytes) { "內置資料庫超出預期大小" }
                        out.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        onProgress(total)
                    }
                }
            }
            check(total == expectedBytes && digest.digest().hex() == expectedSha256) {
                "內置資料庫完整性驗證失敗"
            }
            check(!file.exists() || file.delete()) { "無法更換資料庫" }
            check(tmp.renameTo(file)) { "無法寫入資料庫" }
        } finally {
            tmp.delete()
        }
    }

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private companion object {
        const val BUFFER_SIZE = 1 shl 16
        val installLock = Any()
    }
}
