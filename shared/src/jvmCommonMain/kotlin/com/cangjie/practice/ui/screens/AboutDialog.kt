package com.cangjie.practice.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cangjie.practice.AppInfo
import com.cangjie.practice.platform.appDataDir
import com.cangjie.practice.platform.platformName
import com.cangjie.practice.ui.tr

/**
 * 「關於」。
 *
 * 兩個平台同一個對話框 —— 桌面由「說明」餐單開，Android（同桌面）都由設定頁最底
 * 嗰行開。特登唔喺桌面另開一個 AWT 視窗：咁樣先跟得返主題（主色、對比度、純黑底），
 * 唔會彈個預設紫色嘅窗出嚟，同 Android 版對唔上。
 */
@Composable
fun AboutDialog(onClose: () -> Unit, onSources: () -> Unit = {}) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("關於${AppInfo.NAME}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "版本 ${AppInfo.VERSION} · $platformName · GPL-3.0-or-later",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    tr("離線練倉頡三代同五代。", "離線練習倉頡三代與五代。"),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!platformName.startsWith("Android")) {
                    Text("資料夾", style = MaterialTheme.typography.labelMedium)
                    Text(
                        appDataDir().absolutePath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("關閉") } },
        dismissButton = { TextButton(onClick = onSources) { Text("資料來源與授權") } }
    )
}
