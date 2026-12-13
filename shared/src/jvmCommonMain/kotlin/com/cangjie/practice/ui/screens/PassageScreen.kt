package com.cangjie.practice.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.data.PASSAGES
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import com.cangjie.practice.data.practiceCharacters
import com.cangjie.practice.data.takeCodePoints
import com.cangjie.practice.ui.HanText
import com.cangjie.practice.ui.hanInputTransformation
import com.cangjie.practice.ui.limitCodePoints
import com.cangjie.practice.ui.HantLocales
import com.cangjie.practice.ui.LocalUiLanguage
import com.cangjie.practice.ui.tr
import com.cangjie.practice.ui.hanFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PassageScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val prefs = vm.prefs
    val language = LocalUiLanguage.current
    val session = vm.passage
    val gen = prefs.generation
    val cscope = rememberCoroutineScope()
    val loadJob = remember { mutableStateOf<Job?>(null) }
    var picking by rememberSaveable { mutableStateOf(true) }
    var title by rememberSaveable { mutableStateOf("") }
    val customField = rememberTextFieldState()
    val custom = customField.text.toString()
    var showCustom by rememberSaveable { mutableStateOf(false) }
    // 貼咗段冇字練嘅文（全部係標點、英文，或者呢一代冇碼）。以前照開，
    // 一入去就係「完成！」同埋「1 / 0」，好似壞咗咁
    var nothingToType by remember { mutableStateOf(false) }

    fun startWith(name: String, text: String) {
        loadJob.value?.cancel()
        nothingToType = false
        loadJob.value = cscope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val all = text.practiceCharacters()
                val infos = vm.db.infos(all.distinct())
                val cps = all.filter { infos[it]?.hasGen(gen) == true }
                cps to infos
            }
            if (prefs.generation != gen) return@launch
            if (loaded.first.isEmpty()) {
                nothingToType = true
                return@launch
            }
            title = name
            session.load(loaded.first, loaded.second)
            session.configKey = gen.toString()
            picking = false
        }
    }

    // Process 回收後冇咗題目，或者設定轉咗代，都要重新揀文出題。
    if (picking || !session.loaded || session.configKey != gen.toString()) {
        LazyColumn(
            modifier.fillMaxSize().readablePane(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    tr("只練漢字，略過標點。", "僅練習漢字，略過標點。"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(PASSAGES) { p ->
                val lines = p.linesFor(language)
                ElevatedCard(
                    onClick = { startWith(p.title, lines.joinToString("")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(p.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            p.subtitle + "・" + remember(lines) { lines.sumOf { it.practiceCharacters().size } } + " 字",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        HanText(
                            lines.first().takeCodePoints(24),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1
                        )
                    }
                }
            }
            item {
                ElevatedCard(onClick = { showCustom = true }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("自訂文字", style = MaterialTheme.typography.titleMedium)
                        Text(
                            tr("貼段中文嚟練", "貼上中文文字進行練習"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    } else {
        Column(modifier.fillMaxSize()) {
            SessionBar(
                left = title,
                middle = "${session.index + 1} / ${session.total}",
                right = if (session.answered > 0) "準確率 ${session.accuracy}%" else "",
                progress = session.progress,
                onRestart = { picking = true }
            )
            if (session.finished) {
                RoundResult(session.correct, session.wrong, session.charsPerMinute()) { picking = true }
            } else {
                TypingArea(
                    session = session,
                    prefs = prefs,
                    onAnswered = { ok, ms, hinted ->
                        vm.record(
                            session.current?.cp ?: 0, gen, ok, ms, hinted, "passage",
                            hintLevel = session.hintLevel,
                            codeLen = session.suggestedCode(gen).length
                        )
                    },
                    onAdvance = { session.next() },
                    header = { PassageContext(session.queue, session.index) }
                )
            }
        }
    }

    if (showCustom) {
        AlertDialog(
            onDismissRequest = { showCustom = false },
            title = { Text("自訂練習文字") },
            text = {
                OutlinedTextField(
                    // 封頂：呢段字會跟 rememberSaveable 入 Android 嘅 Bundle，貼一本小說入嚟
                    // 會超過 Binder 嘅 1 MB 上限，App 一轉去背景就 TransactionTooLargeException 閃退
                    state = customField,
                    inputTransformation = remember { limitCodePoints(MAX_CUSTOM_CHARS) },
                    outputTransformation = hanInputTransformation(),
                    supportingText = { Text("${custom.codePointCount(0, custom.length)} / $MAX_CUSTOM_CHARS") },
                    label = { Text(tr("輸入或貼上中文", "輸入或貼上中文文字")) },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = custom.isNotBlank(),
                    onClick = { showCustom = false; startWith("自訂文字", custom) }
                ) { Text("開始") }
            },
            dismissButton = { TextButton(onClick = { showCustom = false }) { Text("取消") } }
        )
    }

    if (nothingToType) {
        AlertDialog(
            onDismissRequest = { nothingToType = false },
            title = { Text(tr("冇字可以練", "沒有可練習的字")) },
            text = {
                Text(tr("試吓另一段中文，或者轉倉頡版本。", "請試試其他中文文字，或切換倉頡版本。"))
            },
            confirmButton = { TextButton(onClick = { nothingToType = false }) { Text(tr("知道喇", "確定")) } }
        )
    }
}

/** 以 Unicode 碼位計算，補充平面嘅字同樣各佔一位。 */
private const val MAX_CUSTOM_CHARS = 20_000

/** 顯示前後文，令打字更似真實輸入。 */
@Composable
private fun PassageContext(queue: List<Int>, index: Int) {
    val cs = MaterialTheme.colorScheme
    val from = (index - 6).coerceAtLeast(0)
    val to = (index + 7).coerceAtMost(queue.size)
    // 前後文可以跨平面（例如基本區夾住一個擴展 B 區字），所以字型要逐個字揀，
    // 唔可以成串跟住第一個字 —— 唔係嗰啲跨平面嘅字就變豆腐格。
    val text = buildAnnotatedString {
        for (i in from until to) {
            val cp = queue[i]
            val s = String(Character.toChars(cp))
            val color = when {
                i < index -> cs.primary.copy(alpha = 0.55f)
                i == index -> cs.onSurface
                else -> cs.onSurfaceVariant.copy(alpha = 0.5f)
            }
            withStyle(
                SpanStyle(
                    color = color,
                    fontFamily = hanFontFamily(cp),
                    // 同 HanText 一樣標明繁體，唔係手機語言係英文嗰陣會出簡體字形
                    localeList = HantLocales,
                    fontWeight = if (i == index) FontWeight.Bold else null
                )
            ) { append(s) }
        }
    }
    Text(text, fontSize = 20.sp, modifier = Modifier.padding(bottom = 10.dp))
}
