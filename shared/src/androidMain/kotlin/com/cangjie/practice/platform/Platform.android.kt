package com.cangjie.practice.platform

import android.annotation.SuppressLint
import android.app.Activity
import android.net.Uri
import android.app.UiModeManager
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.cangjie.practice.data.Backup
import java.io.File
import java.io.InputStream
import java.io.IOException

/**
 * Application context。由 `CangjieApp`（見 :app）喺開機嗰陣入。
 * 存住嘅係 application context，唔會 leak Activity。
 */
object AndroidContext {
    @SuppressLint("StaticFieldLeak")
    lateinit var app: Context
        private set

    fun init(ctx: Context) {
        app = ctx.applicationContext
    }
}

actual val platformName: String get() = "Android ${Build.VERSION.RELEASE}"

actual fun appDataDir(): File = AndroidContext.app.filesDir

actual fun openBundledAsset(name: String): InputStream = AndroidContext.app.assets.open(name)

actual fun sqliteDriver(): SQLiteDriver = AndroidSQLiteDriver()

private class SharedPrefsSettingsStore(private val sp: SharedPreferences) : SettingsStore {
    // 型別唔啱（舊版、手整嘅備份）就當冇設過：SharedPreferences 攞錯型別會 ClassCastException，
    // 而設定係開 App 第一下就讀 —— 唔接住就變成每次開都閃退
    @Synchronized
    override fun getInt(key: String, def: Int): Int = typed(def) { sp.getInt(key, def) }
    @Synchronized
    override fun getBoolean(key: String, def: Boolean): Boolean = typed(def) { sp.getBoolean(key, def) }
    @Synchronized
    override fun getString(key: String, def: String): String = typed(def) { sp.getString(key, def) ?: def }

    private inline fun <T> typed(def: T, read: () -> T): T =
        try {
            read()
        } catch (_: ClassCastException) {
            def
        }
    @Synchronized
    override fun putInt(key: String, value: Int) = sp.edit { putInt(key, value) }
    @Synchronized
    override fun putBoolean(key: String, value: Boolean) = sp.edit { putBoolean(key, value) }
    @Synchronized
    override fun putString(key: String, value: String) = sp.edit { putString(key, value) }
    @Synchronized
    override fun contains(key: String): Boolean = sp.contains(key)
    @Synchronized
    override fun remove(key: String) = sp.edit { remove(key) }

    @Synchronized
    override fun snapshot(): Map<String, String> = sp.all.mapNotNull { (k, v) ->
        when (v) {
            is Int -> k to "i:$v"
            is Boolean -> k to "b:$v"
            is String -> k to "s:$v"
            else -> null      // 呢個 App 淨係用呢三隻型別
        }
    }.toMap()

    // commit（唔係 apply）：還原完即刻要重新讀，唔可以等背景寫完
    @Synchronized
    override fun restore(values: Map<String, String>) {
        val previous = snapshot()
        if (!replace(values)) {
            val failure = IOException("Could not save restored settings")
            // SharedPreferences updates memory even when commit fails. Put the old values
            // back before reporting failure so this session cannot observe a partial restore.
            if (!replace(previous)) failure.addSuppressed(IOException("Could not restore previous settings"))
            throw failure
        }
    }

    private fun replace(values: Map<String, String>): Boolean {
        val editor = sp.edit().clear()
        for ((k, v) in values) {
            // 冇型別標記嘅值（手整嘅檔）唔好 substring 到爆，當認唔到跳過
            if (v.length < 2 || v[1] != ':') continue
            val raw = v.substring(2)
            when (v[0]) {
                'i' -> raw.toIntOrNull()?.let { editor.putInt(k, it) }
                'b' -> raw.toBooleanStrictOrNull()?.let { editor.putBoolean(k, it) }
                's' -> editor.putString(k, raw)
            }
        }
        return editor.commit()
    }

    @Synchronized
    override fun flushPending() {
        if (!sp.edit().commit()) throw IOException("Could not save settings")
    }
}

actual fun settingsStore(): SettingsStore =
    SharedPrefsSettingsStore(AndroidContext.app.getSharedPreferences("settings", Context.MODE_PRIVATE))

/**
 * 字型由 AssetManager 直接開。assets 入面啲 ttf 係未壓縮嘅（見 :app 嘅 androidResources
 * noCompress），所以行時 mmap，唔使將二十幾 MB 讀入記憶體。
 */
actual fun bundledFont(name: String): FontFamily =
    FontFamily(Font("fonts/$name", AndroidContext.app.assets))

actual val hapticsAvailable: Boolean get() = true

@Composable
actual fun hasHardwareKeyboard(): Boolean {
    val cfg = LocalConfiguration.current
    return cfg.keyboard == Configuration.KEYBOARD_QWERTY &&
        cfg.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES
}

actual val dynamicColorAvailable: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
actual fun wallpaperSeedColor(dark: Boolean): Color? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val ctx = LocalContext.current
    return (if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)).primary
}

@Composable
actual fun systemContrastLevel(): Float {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return 0f
    val uiModeManager =
        LocalContext.current.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return (uiModeManager?.contrast ?: 0f).coerceIn(0f, 1f)
}

// AOSP Android 16 QPR2 / Android 17: @Readable, but the constant is not part of
// the public SDK. Use the public read-only provider API. An absent or restricted
// setting must never break startup or be confused with display colour inversion.
private const val EXPANDED_DARK = "accessibility_force_invert_color_enabled"

@Composable
actual fun systemExpandedDark(): Boolean {
    if (Build.VERSION.SDK_INT < 36) return false
    val resolver = LocalContext.current.applicationContext.contentResolver
    fun readExpanded() = try {
        Settings.Secure.getInt(resolver, EXPANDED_DARK, 0) == 1
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    val enabled = remember(resolver) { mutableStateOf(readExpanded()) }
    // Android can batch notifications to a background process. Refresh before
    // the first foreground frame when returning from Display settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { enabled.value = readExpanded() }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled.value = readExpanded()
            }
        }
        val registered = try {
            resolver.registerContentObserver(Settings.Secure.getUriFor(EXPANDED_DARK), false, observer)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
        // Close the gap between the first read and observer registration.
        enabled.value = readExpanded()
        onDispose {
            if (registered) resolver.unregisterContentObserver(observer)
        }
    }
    return enabled.value
}

@Composable
actual fun ApplySystemBarAppearance(lightBars: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightBars
            isAppearanceLightNavigationBars = lightBars
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// ---------------------------------------------------------------- 備份檔案

/**
 * 備份檔案一律行 Storage Access Framework：使用者自己揀擺喺邊，App 唔使攞
 * 儲存權限，個檔亦唔會落喺一個第三方 App 讀得到嘅公共資料夾
 * （[官方建議](https://developer.android.com/privacy-and-security/risks/backup-best-practices)）。
 */
private const val BACKUP_MIME = "application/octet-stream"

@Composable
actual fun rememberBackupSaver(onPicked: (BackupSink?) -> Unit): (String) -> Unit {
    val ctx = LocalContext.current
    val cb by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME)
    ) { uri: Uri? ->
        cb(uri?.let { u ->
            BackupSink { bytes ->
                ctx.contentResolver.openOutputStream(u, "wt")?.use { it.write(bytes) }
                    ?: throw IOException("Could not open backup for writing")
            }
        })
    }
    return remember(launcher) { { name -> launcher.launch(name) } }
}

@Composable
actual fun rememberBackupOpener(onPicked: (BackupSource?) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val cb by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        cb(uri?.let { u ->
            BackupSource {
                ctx.contentResolver.openInputStream(u)?.use { Backup.readLimited(it) }
                    ?: throw IOException("Could not open backup for reading")
            }
        })
    }
    // 好多檔案管理員唔識 .cjbak 個 MIME，所以連 */* 都收，揀完自己驗個檔頭
    return remember(launcher) { { launcher.launch(arrayOf(BACKUP_MIME, "*/*")) } }
}
