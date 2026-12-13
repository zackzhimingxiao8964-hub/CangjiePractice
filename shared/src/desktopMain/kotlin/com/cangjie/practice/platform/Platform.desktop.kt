package com.cangjie.practice.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.cangjie.practice.AppInfo
import com.cangjie.practice.data.Backup
import java.security.MessageDigest
import java.security.DigestInputStream
import com.cangjie.practice.ui.tr
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.LinkOption
import java.util.Collections
import java.util.Properties
import java.util.WeakHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 資料夾跟返各個系統嘅慣例：
 * Linux `~/.local/share/cangjie-practice`（跟 XDG）、
 * Windows `%APPDATA%\CangjiePractice`、macOS `~/Library/Application Support/CangjiePractice`。
 */
private val dataDir: File by lazy {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val home = System.getProperty("user.home")
    // XDG 規定 XDG_DATA_HOME 唔係絕對路徑就要當冇設 —— 唔係嘅話就會跟住「而家喺邊個資料夾開 App」
    // 寫落一個相對路徑，每次開都唔同位，仲可能寫咗入人哋個專案資料夾度
    fun absEnv(name: String): String? = System.getenv(name)?.takeIf { it.isNotEmpty() && File(it).isAbsolute }
    val profile = System.getProperty("cangjie.dataDir")?.let { path ->
        File(path).also { require(it.isAbsolute) { "cangjie.dataDir must be an absolute path" } }
    }
    val dir = when {
        profile != null -> profile
        os.contains("win") ->
            File(absEnv("APPDATA") ?: "$home\\AppData\\Roaming", "CangjiePractice")
        os.contains("mac") ->
            File(home, "Library/Application Support/CangjiePractice")
        else ->
            File(absEnv("XDG_DATA_HOME") ?: "$home/.local/share", "cangjie-practice")
    }
    dir.mkdirs()
    dir
}

actual val platformName: String
    get() = System.getProperty("os.name").orEmpty().ifEmpty { "桌面" }

actual fun appDataDir(): File = dataDir

actual fun openBundledAsset(name: String): InputStream =
    checkNotNull(Thread.currentThread().contextClassLoader?.getResourceAsStream(name)
        ?: object {}.javaClass.classLoader?.getResourceAsStream(name)) { "Missing bundled resource: $name" }

actual fun sqliteDriver(): SQLiteDriver = BundledSQLiteDriver()

/**
 * 設定存做一個 properties 檔。
 *
 * 讀寫都係記憶體入面嗰份，寫檔排喺背景：拉一下拉桿（鍵盤大小、鮮豔度）就 put 幾十次，
 * 以前每次都即刻喺 UI 執行緒寫一次檔，拉起上嚟會窒。而家改咗先標「髒」，
 * [SAVE_DELAY_MS] 之後一次過寫；App 收工（包括撳交叉、Ctrl+Q、SIGTERM）嗰陣會補寫。
 */
internal class FileSettingsStore(private val file: File) : SettingsStore {
    private val props = Properties()
    private var originalNeedsPreservation = false
    private var startupIssue: IOException? = null
    override val startupFailure: Throwable? get() = startupIssue
    private val dirty = AtomicBoolean(false)

    /** 已經排咗一次背景寫檔未。同 [dirty] 分開：寫檔失敗會留返「髒」，下次改設定仍然要再排。 */
    private val scheduled = AtomicBoolean(false)

    init {
        if (file.exists()) {
            try {
                // Load into a separate map: malformed Unicode escapes can fail after
                // Properties has already inserted a partial set of values.
                val loaded = Properties()
                if (file.length() > MAX_SETTINGS_BYTES) throw IOException("Settings file exceeds the size limit")
                Files.newInputStream(file.toPath(), StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)
                    .buffered().use { input -> loaded.load(input) }
                props.putAll(loaded)
            } catch (failure: Exception) {
                if (failure !is IOException && failure !is IllegalArgumentException) throw failure
                originalNeedsPreservation = true
                startupIssue = IOException("Could not read settings. Defaults loaded for this session.", failure)
                try {
                    preserveUnreadableOriginal()
                } catch (preservation: IOException) {
                    startupIssue?.addSuppressed(preservation)
                }
            }
        }
        live.add(this)
    }

    /** Never replace unreadable settings unless the exact original has been preserved.
     * A failed move leaves writes blocked, including explicit save/quit retries. */
    private fun preserveUnreadableOriginal() {
        if (!originalNeedsPreservation) return
        if (!file.exists()) throw IOException("Settings file was moved. Restart to reload settings.")
        if (file.isDirectory) throw IOException("Settings path is a directory")
        val directory = file.absoluteFile.parentFile ?: throw IOException("Missing settings directory")
        val preserved = Files.createTempFile(directory.toPath(), "settings-recovery-", ".properties")
        var moved = false
        try {
            replaceWith(file, preserved.toFile())
            moved = true
            originalNeedsPreservation = false
            startupIssue = IOException("Could not read settings. Original saved to ${preserved.toAbsolutePath()}", startupIssue)
        } finally {
            if (!moved) Files.deleteIfExists(preserved)
        }
    }

    /**
     * 寫落一個 .tmp 再改名 —— 直接寫個正本嘅話，寫到一半熄機（或者 App 死咗）
     * 就會剩返半個檔，下次開機成份設定歸零。改名喺同一個檔案系統係原子操作。
     *
     * 要鎖住：背景嗰條寫檔線、還原備份、收工補寫可能同一時間嚟。
     */
    @Synchronized
    internal fun flush(throwOnFailure: Boolean = false) {
        try {
            preserveUnreadableOriginal()
            if (!dirty.getAndSet(false)) return
            atomicWrite(file) { props.store(it, "倉頡練習設定") }
        } catch (e: IOException) {
            // 寫唔到（磁碟滿、權限）就留返個「髒」標記，下次改設定或者收工再試
            dirty.set(true)
            if (throwOnFailure) throw e
            System.err.println("Could not write settings at $file: $e")
        }
    }

    override fun flushPending() { flush(throwOnFailure = true) }

    private fun changed() {
        dirty.set(true)
        if (scheduled.compareAndSet(false, true)) {
            saver.schedule({ scheduled.set(false); flush() }, SAVE_DELAY_MS, TimeUnit.MILLISECONDS)
        }
    }

    @Synchronized
    override fun getInt(key: String, def: Int): Int = props.getProperty(key)?.toIntOrNull() ?: def
    @Synchronized
    override fun getBoolean(key: String, def: Boolean): Boolean =
        props.getProperty(key)?.toBooleanStrictOrNull() ?: def
    @Synchronized
    override fun getString(key: String, def: String): String = props.getProperty(key) ?: def

    override fun putInt(key: String, value: Int) = put(key, value.toString())
    override fun putBoolean(key: String, value: Boolean) = put(key, value.toString())
    override fun putString(key: String, value: String) = put(key, value)
    @Synchronized
    override fun contains(key: String): Boolean = props.containsKey(key)
    @Synchronized
    override fun remove(key: String) {
        if (props.remove(key) != null) changed()
    }

    @Synchronized
    private fun put(key: String, value: String) {
        if (props.setProperty(key, value) != value) changed()
    }

    /**
     * properties 檔本身冇型別，全部係字串；型別標記要靠 Android 嗰邊嗰份快照。
     * 所以呢度睇個值似乜就標乜（`true`／`false` → b、整數 → i、其餘 → s），
     * 咁一份桌面備份還原落 Android 一樣入到正確嘅型別。
     */
    @Synchronized
    override fun snapshot(): Map<String, String> =
        props.stringPropertyNames().associateWith { k ->
            val v = props.getProperty(k).orEmpty()
            when {
                v.toBooleanStrictOrNull() != null -> "b:$v"
                v.toIntOrNull() != null -> "i:$v"
                else -> "s:$v"
            }
        }

    @Synchronized
    override fun restore(values: Map<String, String>) {
        val previous = Properties().apply { putAll(props) }
        val previouslyDirty = dirty.get()
        props.clear()
        for ((k, v) in values) {
            // 型別標記喺呢邊唔重要（全部存做字串），剝走佢就得
            // （`>= 2`：空字串嘅設定係「s:」，都要剝，唔係會變咗字面上嘅「s:」）
            props.setProperty(k, if (v.length >= 2 && v[1] == ':') v.substring(2) else v)
        }
        // 還原係一次性嘅大動作，即刻寫落去，唔等背景
        dirty.set(true)
        try {
            flush(throwOnFailure = true)
        } catch (failure: Exception) {
            props.clear()
            props.putAll(previous)
            dirty.set(previouslyDirty)
            throw failure
        }
    }

    private companion object {
        const val SAVE_DELAY_MS = 400L
        const val MAX_SETTINGS_BYTES = 1L shl 20

        /** 一條背景線負責寫檔。daemon：唔會因為佢而令 App 閂唔到。 */
        val saver: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "settings-writer").apply { isDaemon = true }
        }

        /** 仲喺度用緊嘅設定檔，收工嗰陣逐個補寫。 */
        val live: MutableSet<FileSettingsStore> = Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))

        init {
            Runtime.getRuntime().addShutdownHook(Thread({
                synchronized(live) { live.toList() }.forEach { it.flush() }
            }, "settings-flush"))
        }
    }
}

actual fun settingsStore(): SettingsStore = FileSettingsStore(File(dataDir, "settings.properties"))

/**
 * 用 [tmp] 換走 [target]。同一個檔案系統就係原子操作；有啲檔案系統（網絡磁碟、FAT）
 * 唔支援原子搬，就退返做普通覆蓋 —— 唔可以因為咁就永遠寫唔到。
 */
private fun replaceWith(tmp: File, target: File) {
    try {
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

/** Create an unpredictable, exclusive temporary file beside the destination. NOFOLLOW_LINKS
 * prevents a substituted symlink from redirecting a write; flush before the rename. */
internal fun atomicWrite(target: File, write: (OutputStream) -> Unit) {
    val directory = target.absoluteFile.parentFile
        ?: throw IOException("Missing destination directory")
    val tmp = Files.createTempFile(directory.toPath(), ".cangjie-", ".tmp")
    try {
        FileChannel.open(tmp, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS).use { channel ->
            val output = Channels.newOutputStream(channel).buffered()
            write(output)
            output.flush()
            channel.force(true)
        }
        replaceWith(tmp.toFile(), target)
    } finally {
        Files.deleteIfExists(tmp)
    }
}

/** Cache only verified bytes. The digest in the name permits upgrades while an older
 * process still has its previous generation of the font memory-mapped on Windows. */
internal fun verifiedFontFile(
    directory: File,
    name: String,
    expected: String,
    open: () -> InputStream
): File {
    require(name == File(name).name && name !in listOf("", ".", ".."))
    val output = File(directory, "${expected.take(16)}-$name")
    fun copyAndHash(input: InputStream, target: OutputStream): String {
        val sha = MessageDigest.getInstance("SHA-256")
        DigestInputStream(input, sha).use { it.copyTo(target, 65536) }
        return sha.digest().joinToString("") { "%02x".format(it) }
    }
    if (Files.isRegularFile(output.toPath(), LinkOption.NOFOLLOW_LINKS) &&
        copyAndHash(output.inputStream(), OutputStream.nullOutputStream()) == expected
    ) return output
    atomicWrite(output) { target ->
        if (copyAndHash(open(), target) != expected) throw IOException("Invalid bundled font: $name")
    }
    return output
}

actual fun bundledFont(name: String): FontFamily {
    val file = verifiedFontFile(File(dataDir, "fonts").apply { mkdirs() }, name, AppInfo.FONT_DIGESTS.getValue(name)) {
        openBundledAsset("fonts/$name")
    }
    return FontFamily(Font(file))
}

actual val hapticsAvailable: Boolean get() = false

@Composable
actual fun hasHardwareKeyboard(): Boolean = true

actual val dynamicColorAvailable: Boolean get() = false

@Composable
actual fun wallpaperSeedColor(dark: Boolean): Color? = null

@Composable
actual fun systemContrastLevel(): Float = 0f

@Composable
actual fun systemExpandedDark(): Boolean = false

@Composable
actual fun ApplySystemBarAppearance(lightBars: Boolean) = Unit

// ---------------------------------------------------------------- 備份檔案

/**
 * 桌面用 AWT 個 [FileDialog] —— 佢係系統原生嘅選擇器（Windows 出 Explorer、
 * macOS 出 Finder、Linux 出 GTK 嗰個），唔似 Swing 個 JFileChooser 咁一睇就知
 * 唔係本地嘢。開對話框一定要喺 EDT 度行，所以包住 `invokeLater`。
 *
 * 個對話框掛喺 App 個窗度（而家攞住焦點嗰個 Frame）：冇 parent 嘅話，
 * 有啲視窗管理員會將佢擺咗去 App 後面，好似撳咗冇反應。
 */
private fun fileDialog(title: String, save: Boolean, suggested: String, onFile: (File?) -> Unit) {
    java.awt.EventQueue.invokeLater {
        val owner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow as? java.awt.Frame
            ?: java.awt.Frame.getFrames().firstOrNull { it.isVisible }
        val dlg = java.awt.FileDialog(
            owner,
            title,
            if (save) java.awt.FileDialog.SAVE else java.awt.FileDialog.LOAD
        )
        val picked = try {
            if (save) dlg.file = suggested
            dlg.isVisible = true
            val dir = dlg.directory
            val name = dlg.file
            if (dir != null && name != null) File(dir, name) else null
        } finally {
            dlg.dispose()
        }
        onFile(picked)
    }
}

/** 使用者自己打檔名嗰陣成日唔記得個副檔名；冇就幫佢補返，還原嗰陣先認得出。 */
private fun File.withBackupExtension(): File =
    if (name.endsWith(".${Backup.EXTENSION}", ignoreCase = true)) this
    else File(parentFile, "$name.${Backup.EXTENSION}")

@Composable
actual fun rememberBackupSaver(onPicked: (BackupSink?) -> Unit): (String) -> Unit {
    val cb by rememberUpdatedState(onPicked)
    val title by rememberUpdatedState(tr("備份學習資料", "備份學習資料"))
    return remember {
        { suggested ->
            fileDialog(title, save = true, suggested = suggested) { f ->
                cb(f?.withBackupExtension()?.let { file ->
                    BackupSink { bytes ->
                        // 同設定檔一樣先寫 .tmp 再改名：寫到一半出事唔會整爛之前嗰份備份
                        atomicWrite(file) { it.write(bytes) }
                    }
                })
            }
        }
    }
}

@Composable
actual fun rememberBackupOpener(onPicked: (BackupSource?) -> Unit): () -> Unit {
    val cb by rememberUpdatedState(onPicked)
    val title by rememberUpdatedState(tr("用備份還原", "從備份還原"))
    return remember {
        {
            fileDialog(title, save = false, suggested = "") { f ->
                cb(f?.let { file -> BackupSource { file.inputStream().use { Backup.readLimited(it) } } })
            }
        }
    }
}
