package com.cangjie.practice.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.sqlite.SQLiteDriver
import java.io.File
import java.io.InputStream

/**
 * Android 同桌面唔同嘅嗰幾樣嘢。
 *
 * 其餘所有嘢（包括成個 UI）都喺 jvmCommon 度共用 —— 兩邊都係 JVM，
 * 所以連 java.io、SimpleDateFormat 呢啲都唔使包一層。
 */

/** 而家行緊邊個平台，寫落備份檔同「關於」度，例如 `Android 16` 或者 `Linux`。 */
expect val platformName: String

/** App 自己嗰個資料夾：解壓咗嘅碼表、進度資料庫、設定都放喺度。 */
expect fun appDataDir(): File

/** 打開內置資源（assets／classpath），例如 `cangjie.dbz`、`fonts/plangothic_p1.ttf`。 */
expect fun openBundledAsset(name: String): InputStream

/** SQLite driver：Android 用系統嗰個，桌面用捆綁嗰個（自帶 native library）。 */
expect fun sqliteDriver(): SQLiteDriver

/**
 * 設定儲存：Android 係 SharedPreferences，桌面係一個 properties 檔。
 *
 * [snapshot] 同 [restore] 係備份用。值一定要連型別一齊帶 —— Android 嘅
 * SharedPreferences 分 int／boolean／string，攞錯型別會即刻 ClassCastException，
 * 所以快照入面每個值都寫成 `i:20`、`b:true`、`s:practice` 咁樣。
 *
 * 係普通 interface，由 [settingsStore] 交返平台嗰個實作 —— 唔使用仲係 Beta 嘅
 * `expect class`（亦唔使為佢開 `-Xexpect-actual-classes`）。
 */
interface SettingsStore {
    /** A preserved unreadable settings file requires a visible recovery message. */
    val startupFailure: Throwable? get() = null

    fun getInt(key: String, def: Int): Int
    fun getBoolean(key: String, def: Boolean): Boolean
    fun getString(key: String, def: String): String
    fun putInt(key: String, value: Int)
    fun putBoolean(key: String, value: Boolean)
    fun putString(key: String, value: String)
    fun contains(key: String): Boolean
    fun remove(key: String)

    /** 成份設定倒出嚟（帶型別標記），備份用。 */
    fun snapshot(): Map<String, String>

    /** 用 [snapshot] 嗰份倒返入去；原本有而新嗰份冇嘅 key 會清走。 */
    fun restore(values: Map<String, String>)

    /** Persist delayed writes before quitting; throws if saving fails. Call off the UI thread. */
    fun flushPending() {}
}

expect fun settingsStore(): SettingsStore

/**
 * 罕用字字型。Android 由 AssetManager 直接開（未壓縮，行時 mmap，
 * 唔使將二十幾 MB 讀入記憶體）；桌面就解到資料夾再由檔案開，一樣係 mmap。
 */
expect fun bundledFont(name: String): FontFamily

/** 有冇得震。桌面冇，個設定會收埋。 */
expect val hapticsAvailable: Boolean

/**
 * 而家有冇實體鍵盤。有先喺掣旁邊標快捷鍵（Tab、Esc、/…），手機淨係得觸控嗰陣唔好阻住位。
 * 桌面一定有；Android 睇 Configuration（接咗藍牙／USB 鍵盤、Chromebook 會變）。
 */
@Composable
expect fun hasHardwareKeyboard(): Boolean

/** Material You（跟系統桌布嗰隻色）有冇得揀。桌面冇。 */
expect val dynamicColorAvailable: Boolean

/** 系統桌布嗰隻主色；冇得跟就 null。 */
@Composable
expect fun wallpaperSeedColor(dark: Boolean): Color?

/** 系統設定要求嘅對比度（Android 14+ 嘅「加強對比度」），0f–1f。 */
@Composable
expect fun systemContrastLevel(): Float

/** True only if Android exposes an enabled expanded dark theme. Other platforms return false. */
@Composable
expect fun systemExpandedDark(): Boolean

/** Edge-to-edge：狀態列／導覽列圖示要深定淺。桌面冇呢樣嘢，係 no-op。 */
@Composable
expect fun ApplySystemBarAppearance(lightBars: Boolean)

// ---------------------------------------------------------------- 備份檔案

/**
 * 備份檔案嘅出入口。
 *
 * 兩邊都係交返俾系統嘅檔案選擇器揀位置 —— Android 用 Storage Access Framework
 * （[官方建議](https://developer.android.com/privacy-and-security/risks/backup-best-practices)：
 * 自訂備份唔好自己寫落一個第三方 App 讀得到嘅資料夾），桌面用系統原生嘅 `FileDialog`。
 *
 * 揀完（或者取消）都一定會回呼一次，`null` 即係使用者撳咗取消。
 */
fun interface BackupSink {
    /** 寫落使用者揀嗰個位置。行喺背景執行緒。 */
    fun write(bytes: ByteArray)
}

fun interface BackupSource {
    /** 讀返使用者揀嗰個檔。行喺背景執行緒。 */
    fun read(): ByteArray
}

/** 「另存新檔」。回傳嗰個 lambda 收一個建議檔名，撳落去就開系統嘅選擇器。 */
@Composable
expect fun rememberBackupSaver(onPicked: (BackupSink?) -> Unit): (String) -> Unit

/** 「開啟檔案」。 */
@Composable
expect fun rememberBackupOpener(onPicked: (BackupSource?) -> Unit): () -> Unit
