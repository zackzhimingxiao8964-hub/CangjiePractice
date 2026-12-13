package com.cangjie.practice.desktop

import com.cangjie.practice.AppInfo
import com.cangjie.practice.platform.openBundledAsset
import java.awt.EventQueue
import java.awt.Font
import javax.swing.JMenu
import javax.swing.JMenuItem
import javax.swing.UIManager
import javax.swing.plaf.FontUIResource

/** Swing renders the menu outside Compose. A minimal Linux desktop may have no CJK fonts. */
internal object DesktopMenuFonts {
    private const val labels =
        "檔案前往說明備份學習資料用從還原離開練課程挑戰文章字典進度根表拆碼法設定鍵盤快捷速來源同與授權關於倉頡…"
    private val keys = listOf("MenuBar.font", "Menu.font", "MenuItem.font")
    private val bundled by lazy {
        openBundledAsset("fonts/NotoSansCJKhk-Regular.otf").use { Font.createFont(Font.TRUETYPE_FONT, it) }
    }

    // A Linux window manager draws the title with system fonts outside the JVM.
    val windowTitle: String by lazy {
        if (System.getProperty("os.name").startsWith("Linux") &&
            Font(Font.DIALOG, Font.PLAIN, 12).canDisplayUpTo(AppInfo.NAME) >= 0
        ) "Cangjie Practice" else AppInfo.NAME
    }

    fun install(verify: Boolean = false) {
        EventQueue.invokeAndWait {
            for (key in keys) {
                val system = UIManager.getFont(key) ?: Font(Font.DIALOG, Font.PLAIN, 12)
                if (system.canDisplayUpTo(labels) >= 0) {
                    UIManager.put(key, FontUIResource(bundled.deriveFont(system.style, system.size2D)))
                }
            }
            if (verify) {
                for (item in listOf(JMenu("檔案"), JMenuItem("備份學習資料…"))) {
                    check(item.font.canDisplayUpTo(labels) == -1) { "Missing menu glyphs in ${item.font.fontName}" }
                }
            }
        }
    }
}
