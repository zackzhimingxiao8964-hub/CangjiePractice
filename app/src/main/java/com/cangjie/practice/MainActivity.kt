package com.cangjie.practice

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import com.cangjie.practice.ui.UiLanguage

/**
 * Android 側嘅外殼。App 嘅正身喺 :shared 嘅 [CangjieApp]，
 * 桌面版（:desktop）行嘅係同一個 composable。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 系統列全透明，深淺色圖示交返俾主題（見 CangjieTheme）處理，
        // 免得揀咗淺色主題但系統係深色嗰陣，狀態列圖示同背景撞色。
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        setContent {
            val locale = LocalConfiguration.current.locales[0]
            CangjieApp(systemLanguage = UiLanguage.fromLocale(locale))
        }
    }
}
