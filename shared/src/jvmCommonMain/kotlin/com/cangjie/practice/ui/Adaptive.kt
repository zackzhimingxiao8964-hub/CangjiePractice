package com.cangjie.practice.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 跨裝置適應嘅共用零件。
 *
 * 兩類問題要分開處理：
 *
 * 一、**闊度**。平板、摺機打開、Chromebook 嘅視窗好闊，一行字扯到成米咁長就難睇。
 *    閱讀類嘅頁（設定、字根表、拆碼法…）用 [readablePane] 封頂再置中。
 *    導覽本身由 `NavigationSuiteScaffold` 負責（窄機底欄、闊機側欄）。
 *
 * 二、**高度同字型倍數**。呢個就係「某啲型號介面變形」嗰個真兇：
 *    - 有啲機（尤其係 21:9 以外嘅矮螢幕、細平板、分屏）高度得五百幾 dp，
 *      出題卡＋碼格＋提示掣＋鍵盤加埋唔夠位擺，個 `Column` 就會迫到啲字扁曬。
 *    - 系統字型倍數（設定 → 顯示大小同文字）最大到 2.0 倍，`sp` 會跟住乘。
 *      擺喺固定高度嘅盒入面嘅字（鍵帽、碼格、出題個字）一乘就爆格。
 *
 *    所以：會跟住縮嘅版面用 [BoxWithConstraints] 睇實際攞到幾多位（見
 *    `TypingArea`、`CangjieKeyboard`），而固定盒入面嘅字級用 [fixedSp] 由 dp 換算，
 *    唔跟字型倍數。**正文一律照用 sp**，唔好連正文都鎖死 —— 嗰啲人係真係睇唔清先開大。
 */

/** 閱讀類內容嘅最大闊度。再闊就一行太長，眼追唔到。 */
val ReadableMaxWidth: Dp = 640.dp

/** 出題區同鍵盤喺闊螢幕嘅最大闊度。鍵盤太闊反而撳唔到。 */
val TypingMaxWidth: Dp = 560.dp

/** 闊過呢個就值得將出題區同鍵盤打橫擺（平板、摺機打開、橫向）。 */
val TwoPaneMinWidth: Dp = 700.dp

/** 內容封頂再置中；闊螢幕先至見到分別，窄機同 `fillMaxWidth()` 一樣。 */
fun Modifier.readablePane(max: Dp = ReadableMaxWidth): Modifier =
    this.fillMaxWidth()
        .wrapContentWidth(Alignment.CenterHorizontally)
        .widthIn(max = max)

/**
 * 由 dp 直接換算嘅字級 —— render 出嚟就係 [dp] 咁大，唔會再乘系統字型倍數。
 *
 * 淨係用喺「盒本身唔會跟住大」嘅地方：鍵帽、碼格、出題嗰個大字。
 * 正文、標題、說明全部照用 `sp`。
 */
@Composable
fun fixedSp(dp: Dp): TextUnit = with(LocalDensity.current) { dp.toSp() }

/**
 * 置中、但係擺唔落就捲得嘅一版內容（成績、遊戲介紹嗰啲）。
 *
 * 淨係 `Column(fillMaxSize, verticalArrangement = Center)` 嘅話，
 * 矮螢幕或者字型開到 2 倍嗰陣啲嘢會直接俾人切走 —— 呢個係「介面變形」
 * 最常見嗰種。外面包個會捲嘅 Box 就兩樣都有：夠位就置中，唔夠位就碌。
 */
@Composable
fun CenteredPane(
    modifier: Modifier = Modifier,
    max: Dp = ReadableMaxWidth,
    padding: PaddingValues = PaddingValues(24.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .readablePane(max)
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

/**
 * 查緊資料庫嗰陣嘅一版。用 Expressive 嗰個會變形嘅 [LoadingIndicator]，同開 App 載入頁一致。
 *
 * 等 [delayMs] 先出個指示器：大部分查詢幾十毫秒就返，即刻出一個轉圈圈會「閃一下」，
 * 反而似窒咗；真係慢先俾人見到佢。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingPane(modifier: Modifier = Modifier, delayMs: Long = 150) {
    var visible by remember { mutableStateOf(delayMs <= 0) }
    LaunchedEffect(Unit) {
        delay(delayMs)
        visible = true
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (visible) LoadingIndicator()
    }
}

/**
 * 冇嘢出嗰陣嘅一版（揀咗個冇字嘅範圍、冇錯字要重溫…）：一句講發生咩事、一句講點算，
 * 再加粒掣（[action]）帶人去解決。唔好出一版吉或者一個「完成！0%」扮做完咗。
 */
@Composable
fun EmptyPane(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null
) {
    CenteredPane(modifier) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (body.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

/**
 * 搜尋欄嘅鍵盤設定：閂自動修正，鍵盤右下角係「搜尋」。
 *
 * 字典、字根表嗰幾個搜尋欄收倉頡碼（`oi*`、`yrhhi`）—— 手機輸入法嘅自動修正會當佢係
 * 英文串錯字，實測 Gboard 將 `oi*` 改咗做 `oiacct`，查極都話「查唔到」。
 */
val SearchKeyboardOptions: KeyboardOptions =
    KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search)
