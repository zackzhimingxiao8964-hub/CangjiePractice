package com.cangjie.practice.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.data.SPLIT_RULES
import com.cangjie.practice.ui.RuleCard
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.ui.rememberTeachingCodes
import com.cangjie.practice.ui.tr

/**
 * 拆碼法：八條取碼規則同字例。撳字例就開嗰個字嘅字卡，睇佢逐件拆解同動畫。
 *
 * 以前呢版仲有個「逐字拆解」分頁 —— 自己一個搜尋欄、自己一張拆解卡，
 * 同字典嗰個查字＋字卡做緊同一件事，兩邊仲要各自維護。而家拆解併咗入字典字卡
 * （見 [com.cangjie.practice.ui.SplitBreakdown]），呢度淨係講規則。
 */
@Composable
fun SplitScreen(vm: AppViewModel, onOpenChar: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val codes = rememberTeachingCodes(vm)
    LazyColumn(modifier.fillMaxSize().readablePane(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(16.dp)) {
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("撳字例睇拆碼同動畫。", "點選範例字可查看拆碼與動畫。"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }
        items(SPLIT_RULES.size, key = { SPLIT_RULES[it].title }) { i ->
            RuleCard(SPLIT_RULES[i], codes, onPick = { ch -> onOpenChar(ch.codePointAt(0)) })
        }
        item {
            Text(
                tr("拆解由碼表推算。", "拆解依碼表推算。"),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
        }
    }
}
