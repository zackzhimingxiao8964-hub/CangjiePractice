package com.cangjie.practice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.cangjie.practice.data.Source
import com.cangjie.practice.data.SourceGroup
import com.cangjie.practice.data.Sources
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.ui.tr

/**
 * 資料來源與授權。
 *
 * 書目跟 APA 第七版（見 [Sources]），按用途分組；每條寫明呢個 App 點用佢
 * （原文照搬、淨係排序…）同授權。授權要求附上嘅告示（粵典嘅英文版權聲明、免責聲明、
 * 《特別鳴謝》名單）撳開就睇到，一字不改。書目文字揀得、複製得，方便寫報告引用。
 */
@Composable
fun SourcesScreen(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .readablePane()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            tr("資料已隨程式提供，可以離線查閱。", "資料隨附於應用程式，可離線查閱。"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SourceGroup.entries.forEach { group ->
            val items = Sources.all.filter { it.group == group }
            if (items.isEmpty()) return@forEach
            Text(
                group.title,
                Modifier.padding(top = 20.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            items.forEach { s ->
                SourceCard(s)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SourceCard(s: Source) {
    val cs = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    var openFailed by remember(s.url) { mutableStateOf(false) }
    var showNotice by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MetaPill(s.key, cs.secondaryContainer, cs.onSecondaryContainer)
            }
            Spacer(Modifier.height(6.dp))
            SelectionContainer {
                Text(s.citation, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(6.dp))
            LabeledText("用途", s.usage)
            LabeledText("授權", s.license)
            Text(
                s.url,
                Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                color = cs.primary
            )
            Row {
                TextButton(onClick = {
                    openFailed = runCatching { uri.openUri(s.url) }.isFailure
                }) { Text(tr("開網頁", "開啟網頁")) }
                if (s.notice.isNotEmpty()) {
                    TextButton(onClick = { showNotice = !showNotice }) {
                        Text(if (showNotice) tr("收埋授權告示", "收合授權公告") else tr("睇授權告示", "查看授權公告"))
                    }
                }
            }
            if (openFailed) SelectionContainer {
                Text(tr("開唔到網頁，請複製網址", "無法開啟網頁，請複製網址") + "\n" + s.url, color = cs.error)
            }
            AnimatedVisibility(showNotice) {
                SelectionContainer {
                    Text(
                        s.notice,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledText(label: String, text: String) {
    Row(Modifier.padding(vertical = 1.dp)) {
        Text(
            label,
            Modifier.width(40.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
