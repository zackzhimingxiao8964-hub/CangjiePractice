package com.cangjie.practice.ui.nav

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cangjie.practice.ui.UiLanguage

/**
 * 桌面餐單同 App 正身之間嘅橋。
 *
 * 桌面版個視窗（`:desktop` 嘅 `main()`）喺 `CangjieApp` 外面，攞唔到入面條 back stack
 * 同 view model，所以由佢整一個 [AppCommands] 傳入去；`AppScaffold` 一 compose 好就
 * 登記返啲實際動作。**Android 冇餐單，唔使理呢個 class**（`CangjieApp()` 唔傳就得）。
 *
 * 未登記好（App 仲喺載入頁）之前撳餐單係唔會做嘢嘅，唔會爆。
 */
@Stable
class AppCommands {

    /** 實際做嘢嗰邊。由 `AppScaffold` 登記，畫面走咗就取消。 */
    interface Handler {
        fun goTo(key: CjKey)
        fun requestBackup(export: Boolean)
        fun showAbout()
        fun showShortcuts()
    }

    internal var handler by mutableStateOf<Handler?>(null)
    internal var flushHandler: (suspend () -> Throwable?)? = null
    var uiLanguage by mutableStateOf<UiLanguage?>(null)
        internal set

    /** Set while desktop quit waits for accepted learning records to reach durable storage. */
    var closing by mutableStateOf(false)

    suspend fun flushPendingWrites(): Throwable? = flushHandler?.invoke()

    /** App 準備好未（載入碼表嗰陣係未）。餐單靠佢決定啲項目 enable 唔 enable。 */
    val ready: Boolean get() = handler != null

    fun goTo(key: CjKey) {
        handler?.goTo(key)
    }

    /** 開設定頁，順手彈備份嗰個對話框。 */
    fun backup() {
        handler?.requestBackup(true)
    }

    /** 開設定頁，順手彈還原嗰個檔案選擇器。 */
    fun restore() {
        handler?.requestBackup(false)
    }

    /** 彈「關於」。同設定頁最底嗰行開嘅係同一個對話框。 */
    fun about() {
        handler?.showAbout()
    }

    /** 彈「鍵盤快捷鍵」一覽。同設定頁嗰行開嘅係同一個對話框。 */
    fun shortcuts() {
        handler?.showShortcuts()
    }

    /** 開「資料來源與授權」。 */
    fun sources() {
        handler?.goTo(SourcesKey)
    }

    /** 餐單一項：一個名同埋撳落去去邊。 */
    class Target(val label: String, val go: () -> Unit)

    /**
     * 底欄嗰六版，次序同 Android 個底欄一模一樣 —— 餐單同底欄係同一份清單，
     * 唔會出現一邊加咗版另一邊唔記得。
     */
    val tabs: List<Target> = TOP_LEVEL.map { key -> Target(key.label) { goTo(key) } }

    /** 頂欄右邊嗰三粒掣（字根表、拆碼法、設定），一樣係同一份定義。 */
    val pages: List<Target> = listOf(
        Target("字根表") { goTo(RadicalKey) },
        Target("拆碼法") { goTo(SplitKey) },
        Target("設定") { goTo(SettingsKey) }
    )
}
