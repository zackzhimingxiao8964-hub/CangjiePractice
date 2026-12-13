package com.cangjie.practice.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cangjie.practice.platform.platformName
import com.cangjie.practice.ui.KeyHint
import com.cangjie.practice.ui.tr

/**
 * 鍵盤快捷鍵一覽。設定 →「鍵盤快捷鍵一覽」同桌面「說明」餐單（Ctrl+/）都開呢個。
 *
 * 字母全部係倉頡碼，所以快捷鍵只可以用 Tab、Esc、/ 呢啲非字母鍵；
 * 實際處理喺 `cangjieHardwareKeys`，兩個平台一樣。
 */
@Composable
fun ShortcutsDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Default.Keyboard, null) },
        title = { Text("鍵盤快捷鍵") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Group(tr("打字", "輸入"))
                Line("A–Z", tr("打碼。答錯後直接打，新一輪由頭開始。", "輸入取碼。答錯後直接輸入可重試。"))
                Line("⌫", tr("刪最後一碼。", "刪除最後一碼。"))
                Line("Enter／Space", tr("確認答案或去下一題。", "確認答案或進入下一題。"))
                Line("/", tr("睇提示。再撳會顯示多啲。", "顯示提示。重按可查看更多提示。"))
                Line("Esc", tr("睇答案，當答錯。", "查看答案，計為答錯。"))
                Line("Tab", tr("跳過。有打碼就當答錯。", "跳過。已輸入取碼時，計為答錯。"))

                Group("字根測驗")
                Line("A–Z", tr("按字形揀字母。", "依字形選擇字母。"))
                Line("1–4", tr("按號碼揀字形。", "依選項編號選擇字形。"))
                Line("Enter／Space", "下一題")
                Line("Tab", tr("轉玩法", "切換題型"))

                Group("結果頁、遊戲")
                Line("Enter／Space", tr("開始或再嚟一組", "開始或再練一回"))
                Line("1–3", tr("限時挑戰揀 1、2 或 3 分鐘。", "限時挑戰選擇 1、2 或 3 分鐘。"))

                if (!platformName.startsWith("Android")) {
                    Group(tr("桌面版餐單", "桌面版選單"))
                    Line("Ctrl+1…6", "練習、課程、挑戰、文章、字典、進度")
                    Line("Ctrl+R／T", "字根表／拆碼法")
                    Line("Ctrl+,", "設定")
                    Line("Ctrl+S／O", "備份／還原")
                    Line("Ctrl+/", "鍵盤快捷鍵")
                    Line("Ctrl+Q", "離開")
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("關閉") } }
    )
}

@Composable
private fun Group(title: String) {
    Text(
        title,
        Modifier.padding(top = 12.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun Line(key: String, what: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(104.dp)) { KeyHint(key) }
        Text(what, style = MaterialTheme.typography.bodySmall)
    }
}
