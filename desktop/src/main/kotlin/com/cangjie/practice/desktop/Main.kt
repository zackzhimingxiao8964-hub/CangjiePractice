package com.cangjie.practice.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.cangjie.practice.AppInfo
import com.cangjie.practice.CangjieApp
import com.cangjie.practice.platform.appDataDir
import com.cangjie.practice.platform.openBundledAsset
import com.cangjie.practice.ui.UiLanguage
import com.cangjie.practice.ui.nav.AppCommands
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.io.File
import java.util.Locale
import java.util.Properties
import kotlinx.coroutines.launch

/**
 * 視窗左上角（同工作列）嗰個圖標。同安裝檔、同 Android 版嘅 launcher icon
 * 全部出自 `art/icon.svg`，見 `tools/make_icons.py`。裝咗之後個捷徑用嘅係
 * jpackage 嗰個（.ico／.png／.icns）；呢個係直接行嗰陣睇到嗰個。
 */
private val windowIcon by lazy {
    BitmapPainter(openBundledAsset("icon.png").use { it.readBytes() }.decodeToImageBitmap())
}

// 呢個尺寸計埋外框同餐單列。分割視窗可以細過一般手機，內容會按可用高度捲動。
private const val MIN_WIDTH = 360
private const val MIN_HEIGHT = 340

/**
 * 桌面版入口。App 嘅正身（[CangjieApp]）同 Android 版係同一份碼，
 * 呢度淨係負責開個窗、掛條餐單。
 *
 * 第一次開係 1100×760：夠闊，所以打字區會左邊出題右邊鍵盤、字典會清單同字卡並排
 * （見 AppScaffold 嘅 adaptive 部分）；縮細個窗就會變返一版一版噉行。
 * 之後就開返上次閂嗰陣嘅大細同位置（見 [WindowMemory]）。
 */
fun main(args: Array<String>) {
    if (args.contentEquals(arrayOf("--self-test"))) {
        ReleaseSmokeCheck.run()
        return
    }
    val systemLanguage = UiLanguage.fromLocale(Locale.getDefault(Locale.Category.DISPLAY))
    // Skia and native widgets need a Traditional Chinese fallback before the window opens.
    Locale.setDefault(systemLanguage.locale)
    DesktopMenuFonts.install()
    runApp(systemLanguage)
}

private fun runApp(systemLanguage: UiLanguage) = application {
    val commands = remember { AppCommands() }
    val closeScope = rememberCoroutineScope()
    var quitError by remember { mutableStateOf<Throwable?>(null) }
    // Compose 1.13 registers its graphics/text backend during window creation.
    // Decode only after that window exists, then update its normal icon parameter.
    var icon by remember { mutableStateOf<Painter?>(null) }
    val memory = remember { WindowMemory(File(appDataDir(), "window.properties")) }
    val state = rememberWindowState(
        placement = memory.placement,
        position = memory.position,
        size = memory.size
    )
    fun saveAndQuit() {
        quitError = null
        closeScope.launch {
            val failure = commands.flushPendingWrites()
            if (failure == null) {
                memory.save(state)
                exitApplication()
            } else quitError = failure
        }
    }
    fun quit() {
        if (commands.closing) return
        commands.closing = true
        saveAndQuit()
    }

    Window(
        onCloseRequest = ::quit,
        title = DesktopMenuFonts.windowTitle,
        icon = icon,
        state = state
    ) {
        LaunchedEffect(window) {
            icon = windowIcon
            window.minimumSize = Dimension(MIN_WIDTH, MIN_HEIGHT)
        }
        val language = commands.uiLanguage ?: systemLanguage
        AppMenuBar(commands, language, onQuit = ::quit)
        CangjieApp(commands, systemLanguage = systemLanguage)
        if (commands.closing) {
            val error = quitError
            AlertDialog(
                onDismissRequest = {},
                title = {
                    Text(
                        if (error == null) language.text("儲存緊…", "儲存中…")
                        else language.text("儲存唔到資料", "無法儲存資料")
                    )
                },
                text = if (error == null) null else {
                    {
                        Text(
                            language.text("檢查磁碟空間或者檔案權限，再試一次。", "請檢查磁碟空間或檔案權限後再試一次。") +
                                "\n${error.message ?: error.javaClass.simpleName}"
                        )
                    }
                },
                confirmButton = {
                    if (quitError != null) TextButton(onClick = ::saveAndQuit) { Text("儲存後離開") }
                },
                dismissButton = {
                    if (quitError != null) TextButton(onClick = { commands.closing = false; quitError = null }) {
                        Text("繼續使用")
                    }
                }
            )
        }
    }
}

/**
 * 記住個窗上次幾大、擺喺邊、係咪最大化，下次開返原位 —— 每次開 App 都要重新拉大個窗好煩。
 *
 * 獨立一個細檔（`window.properties`），唔同 App 設定撈埋：呢啲係「呢部機」嘅嘢，
 * 唔應該跟住備份去到另一部機（尤其係 Android），「恢復默認設定」亦唔使郁佢。
 *
 * 上次個窗喺一個而家已經拔咗嘅螢幕度，就唔用舊位置，交返俾系統擺。
 */
private class WindowMemory(private val file: File) {
    private val props = Properties().apply {
        try {
            if (file.exists()) file.inputStream().buffered().use { load(it) }
        } catch (e: Exception) {
            clear()
            System.err.println("Could not load window preferences: ${e.message}")
        }
    }

    private fun num(key: String): Float? = props.getProperty(key)?.toFloatOrNull()?.takeIf { it.isFinite() }

    val size: DpSize = run {
        val w = num("width")?.coerceIn(MIN_WIDTH.toFloat(), 16_384f)
        val h = num("height")?.coerceIn(MIN_HEIGHT.toFloat(), 16_384f)
        if (w != null && h != null) DpSize(w.dp, h.dp) else DpSize(DEFAULT_WIDTH.dp, DEFAULT_HEIGHT.dp)
    }

    val position: WindowPosition = run {
        val x = num("x")
        val y = num("y")
        if (x != null && y != null && onSomeScreen(x.toInt(), y.toInt(), size))
            WindowPosition(x.dp, y.dp)
        else WindowPosition.PlatformDefault
    }

    val placement: WindowPlacement =
        if (props.getProperty("maximized") == "true") WindowPlacement.Maximized else WindowPlacement.Floating

    /** 個窗起碼要有一嚿（標題列嗰度）喺某個螢幕入面，唔係就撳唔返佢出嚟。 */
    private fun onSomeScreen(x: Int, y: Int, size: DpSize): Boolean = runCatching {
        val title = Rectangle(x, y, size.width.value.toInt().coerceAtMost(400), 48)
        GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any { dev ->
            dev.defaultConfiguration.bounds.intersection(title).let { it.width >= 80 && it.height >= 24 }
        }
    }.getOrDefault(false)

    fun save(state: WindowState) {
        try {
            props.setProperty("maximized", (state.placement == WindowPlacement.Maximized).toString())
            // 最大化嗰陣個 size 係成個螢幕咁大，唔好記低 —— 還原嗰陣要返返之前嗰個大細
            if (state.placement == WindowPlacement.Floating) {
                props.setProperty("width", state.size.width.value.toString())
                props.setProperty("height", state.size.height.value.toString())
                val pos = state.position
                if (pos is WindowPosition.Absolute) {
                    props.setProperty("x", pos.x.value.toString())
                    props.setProperty("y", pos.y.value.toString())
                }
            }
            file.outputStream().buffered().use { props.store(it, "倉頡練習視窗位置") }
        } catch (e: Exception) {
            System.err.println("Could not save window preferences: ${e.message}")
        }
    }
}

private const val DEFAULT_WIDTH = 1100
private const val DEFAULT_HEIGHT = 760

/**
 * 餐單只做桌面本身嘅嘢：跳版、備份、關於、離開。
 *
 * **唔會**喺呢度另起一套介面 —— 每一項都係撳緊 App 入面本身就有嗰粒掣
 * （見 `ui/nav/AppCommands.kt`），連「關於」都係共用碼嗰個對話框，
 * 所以兩個平台望落做落都一樣，桌面淨係多咗鍵盤捷徑同一條合桌面習慣嘅餐單。
 *
 * 未載入完碼表（`commands.ready` 係 false）嗰陣啲項目會 disable，
 * 唔會撳到一個仲未存在嘅畫面。
 */
@Composable
private fun FrameWindowScope.AppMenuBar(commands: AppCommands, language: UiLanguage, onQuit: () -> Unit) {
    val ready = commands.ready
    MenuBar {
        Menu("檔案", mnemonic = 'F') {
            Item(
                "備份學習資料…",
                enabled = ready,
                shortcut = KeyShortcut(Key.S, ctrl = true),
                onClick = { commands.backup() }
            )
            Item(
                language.text("用備份還原…", "從備份還原…"),
                enabled = ready,
                shortcut = KeyShortcut(Key.O, ctrl = true),
                onClick = { commands.restore() }
            )
            Separator()
            Item("離開", shortcut = KeyShortcut(Key.Q, ctrl = true), onClick = onQuit)
        }
        Menu("前往", mnemonic = 'G') {
            // 六個底欄項目，次序同 Android 個底欄一模一樣（清單就係同一份，
            // 見 AppCommands.tabs）；Ctrl+1…6 係一般 app 揀分頁嘅慣例
            val digits = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six)
            commands.tabs.forEachIndexed { i, target ->
                Item(
                    target.label,
                    enabled = ready,
                    shortcut = digits.getOrNull(i)?.let { KeyShortcut(it, ctrl = true) },
                    onClick = target.go
                )
            }
            Separator()
            // 頂欄右邊嗰三粒掣：字根表、拆碼法、設定
            val keys = listOf(Key.R, Key.T, Key.Comma)
            commands.pages.forEachIndexed { i, target ->
                if (i == commands.pages.lastIndex) Separator()
                Item(
                    target.label,
                    enabled = ready,
                    shortcut = keys.getOrNull(i)?.let { KeyShortcut(it, ctrl = true) },
                    onClick = target.go
                )
            }
        }
        Menu("說明", mnemonic = 'H') {
            // 餐單捷徑用 Ctrl+/（好多程式開「快捷鍵一覽」都係呢粒）。唔用 F1：喺 Kali／XFCE
            // 實測 F1 連 Compose 最外層都收唔到（xmodmap 對應正常，唔知邊度食咗），Ctrl 組合就得。
            // App 入面照接 F1（見 CangjieApp 嘅 AppScaffold），收得到嘅系統當送嘅
            Item(
                language.text("鍵盤快捷鍵…", "鍵盤快速鍵…"),
                enabled = ready,
                shortcut = KeyShortcut(Key.Slash, ctrl = true),
                onClick = { commands.shortcuts() }
            )
            Item(language.text("資料來源同授權", "資料來源與授權"), enabled = ready, onClick = { commands.sources() })
            Separator()
            Item("關於${AppInfo.NAME}", enabled = ready, onClick = { commands.about() })
        }
    }
}

