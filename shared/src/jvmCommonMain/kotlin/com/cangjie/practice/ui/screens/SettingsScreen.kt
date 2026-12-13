package com.cangjie.practice.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.runtime.saveable.rememberSaveable
import com.cangjie.practice.ui.theme.ThemePreset
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cangjie.practice.AppInfo
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.data.Curriculum
import com.cangjie.practice.data.MeaningMode
import com.cangjie.practice.data.Prefs
import com.cangjie.practice.data.Region
import com.cangjie.practice.engine.JudgeMode
import com.cangjie.practice.platform.hapticsAvailable
import com.cangjie.practice.ui.ConnectedChoice
import com.cangjie.practice.ui.SchemePreview
import com.cangjie.practice.ui.SeedPicker
import com.cangjie.practice.ui.UiLanguage
import com.cangjie.practice.ui.readablePane
import com.cangjie.practice.ui.snapToStep
import com.cangjie.practice.ui.tr
import com.cangjie.practice.ui.theme.ColorSource
import com.cangjie.practice.ui.theme.ContrastLevel
import com.cangjie.practice.ui.theme.PaletteStyle
import com.cangjie.practice.ui.theme.ThemeMode
import com.cangjie.practice.ui.theme.LocalAppearance
import com.cangjie.practice.ui.theme.paletteStyleOf
import java.util.Locale

/**
 * 設定。
 *
 * 每一組擺喺一塊圓角卡入面（Material 3 Expressive 嘅分組清單），每行有個圖示、
 * 右邊係而家嘅值或者開關 —— 一眼睇得出邊行撳得、撳咗會去邊。
 * 危險動作（清除學習資料）用錯誤色，同其他設定分開擺喺最底。
 */
@Composable
fun SettingsScreen(
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    onOpenSources: () -> Unit = {},
    onShowShortcuts: () -> Unit = {}
) {
    val prefs = vm.prefs
    var showScope by remember { mutableStateOf(false) }
    var showLanguage by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmLesson by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .readablePane()
            .padding(bottom = 32.dp)
    ) {
        SettingsGroup("一般", Icons.Default.Tune) {
            val value = when (prefs.uiLanguageTag) {
                UiLanguage.HONG_KONG.tag -> "香港廣東話"
                UiLanguage.TAIWAN.tag -> "台灣繁體中文"
                else -> tr("跟系統", "跟隨系統")
            }
            SettingRow("介面語言", value, Icons.Default.Language) { showLanguage = true }
        }

        SettingsGroup("倉頡版本", Icons.Default.Keyboard) {
            ConnectedChoice(
                options = listOf(5 to "倉頡五代", 3 to "倉頡三代"),
                selected = prefs.generation,
                onSelect = { prefs.generation = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Note(tr("用 Microsoft 倉頡就揀三代。", "使用 Microsoft 倉頡時，請選擇三代。"))
        }

        SettingsGroup(tr("地區同練習字形", "地區與練習字形"), Icons.Default.Translate) {
            RegionChoice(prefs)
            Note(prefs.region.note)
            SchoolFilter(prefs)
            SwitchRow("加入異體字", "例如「裏、裡」", prefs.includeVariants) { prefs.includeVariants = it }
            SwitchRow("加入常見簡化字", "例如「書、书」", prefs.includeSimplified) { prefs.includeSimplified = it }
            SwitchRow("加入古已有之的字形", "例如「雲、云」", prefs.includeHistorical) { prefs.includeHistorical = it }
            Note(tr(
                "日常同小學範圍會加埋相關字形。繁體本身有用嘅字會保留，例如「皇后」嘅「后」。字典、字集同自訂文章照舊保留原字。",
                "選項會擴充日常與國小範圍。繁體另有本義的字會保留，例如「皇后」的「后」。字典、編碼字集及自訂文章保留原字。"
            ))
        }

        SettingsGroup("練習", Icons.Default.Edit) {
            SettingRow("練習範圍", prefs.scope.title(prefs.region), Icons.Default.Tune) { showScope = true }
            SliderRow(tr("每組題數", "每回題數"), prefs.sessionSize, 5..60, 5, Icons.Default.Flag) { prefs.sessionSize = it }
            SliderRow("每日目標（字）", prefs.dailyGoal, 10..300, 10, Icons.Default.Today) { prefs.dailyGoal = it }
            SwitchRow(tr("答啱自動去下一題", "答對後自動進入下一題"), "", prefs.autoAdvance, Icons.Default.SkipNext) {
                prefs.autoAdvance = it
            }
            GroupDivider()
            JudgeModeSection(prefs)
            GroupDivider()
            ReviewOptions(prefs)
        }

        SettingsGroup(tr("課程同重溫", "課程與複習"), Icons.Default.School) {
            SettingRow(
                "重設課程進度", "${prefs.lessonDone} / ${Curriculum.COUNT} 課", Icons.Default.School
            ) { confirmLesson = true }
            GroupDivider()
            SliderRow(
                tr("目標記得幾多", "目標記憶保留率"), prefs.targetRetention, 70..95, 5,
                Icons.Default.Psychology, unit = "%"
            ) { prefs.targetRetention = it }
            SliderRow("每日新字上限", prefs.newPerDay, 5..40, 5, Icons.Default.Today) {
                prefs.newPerDay = it
            }
            SliderRow(tr("每節重溫上限（題）", "每次複習上限（題）"), prefs.reviewCap, 10..100, 10, Icons.Default.History) {
                prefs.reviewCap = it
            }
            Note(tr("目標愈高，重溫得愈密。", "目標越高，複習越頻繁。"))
        }

        SettingsGroup("字義", Icons.Default.Translate) {
            MeaningSection(prefs)
            GroupDivider()
            SwitchRow(
                "出題時顯示詞語",
                "例如「銀行 bank」。",
                prefs.showWordHint,
                Icons.AutoMirrored.Filled.MenuBook
            ) { prefs.showWordHint = it }
        }

        ThemeSection(prefs)
        SettingsGroup("顯示", Icons.Default.Visibility) {
            FieldLabel("練習讀音")
            SwitchRow("顯示粵拼", "", prefs.showJyutpingHint, Icons.Default.Language) {
                prefs.showJyutpingHint = it
            }
            SwitchRow(tr("顯示普通話拼音", "顯示漢語拼音"), "", prefs.showPinyinHint, Icons.Default.Translate) {
                prefs.showPinyinHint = it
            }
            SwitchRow("顯示注音（ㄅㄆㄇㄈ）", "", prefs.showBopomofoHint, Icons.Default.TextFields) {
                prefs.showBopomofoHint = it
            }
            Note(tr("查字時可以喺字典嘅「讀音」另外揀。", "查字時可在字典的「讀音」另行選擇。"))
            GroupDivider()
            SwitchRow(tr("提示三代同五代嘅取碼差異", "標示三代與五代的取碼差異"), "", prefs.showDiffBadge, Icons.Default.Info) {
                prefs.showDiffBadge = it
            }
            SliderRow(tr("題目字大細", "題目字體大小"), prefs.charSize, 72..200, 8, Icons.Default.FormatSize) { prefs.charSize = it }
        }

        SettingsGroup("鍵盤", Icons.Default.Keyboard) {
            SwitchRow("鍵盤顯示英文字母", "", prefs.showKeyLetters, Icons.Default.Keyboard) {
                prefs.showKeyLetters = it
            }
            // 打字區同字根測驗嘅畫面鍵盤。矮螢幕照樣會自動縮，唔會迫走出題區（見 TypingArea）
            SliderRow(
                tr("鍵盤大細", "鍵盤大小"), prefs.keyboardScale.coerceIn(Prefs.KEYBOARD_SCALES), Prefs.KEYBOARD_SCALES, 5,
                Icons.Default.ZoomOutMap, unit = "%"
            ) { prefs.keyboardScale = it }
            // 桌面冇得震，唔好擺個做唔到嘢嘅掣出嚟
            if (hapticsAvailable) {
                SwitchRow(tr("撳掣震動", "按鍵震動"), "", prefs.haptics, Icons.Default.Vibration) { prefs.haptics = it }
            }
            SwitchRow(
                "顯示快捷鍵提示",
                tr("接實體鍵盤先會顯示。", "連接實體鍵盤後顯示。"),
                prefs.showShortcutHints,
                Icons.Default.Info
            ) { prefs.showShortcutHints = it }
            SettingRow("鍵盤快捷鍵", "", Icons.Default.Keyboard) { onShowShortcuts() }
        }

        DataSection(vm, onOpenSources)

        BackupSection(vm)

        SettingsGroup("重設", Icons.Default.RestartAlt) {
            SettingRow(
                tr("還原預設設定", "恢復預設設定"), "", Icons.Default.RestartAlt
            ) { confirmReset = true }
            DangerRow(
                "清除所有學習資料",
                Icons.Default.DeleteForever
            ) { confirmClear = true }
        }

        SettingsGroup("關於", Icons.Default.Info) {
            SettingRow(AppInfo.NAME, "版本 ${AppInfo.VERSION}", Icons.Default.Info) {
                vm.showAboutRequest = true
            }
        }
    }

    if (showLanguage) {
        LanguageDialog(
            selected = prefs.uiLanguageTag,
            onPick = { prefs.uiLanguageTag = it; showLanguage = false },
            onDismiss = { showLanguage = false }
        )
    }
    if (showScope) {
        ScopeDialog(
            prefs = prefs,
            current = prefs.scope,
            countOf = { s -> vm.scopeCount(s, prefs.generation) },
            onPick = { prefs.scope = it; showScope = false },
            onDismiss = { showScope = false }
        )
    }
    if (confirmLesson) {
        AlertDialog(
            onDismissRequest = { confirmLesson = false },
            icon = { Icon(Icons.Default.School, null) },
            title = { Text("重設課程進度") },
            text = {
                Text(
                    tr("課程會由第 1 課重新開始，階段溫習進度會清除。練習紀錄會保留。",
                        "課程將從第 1 課重新開始，階段複習進度將清除。練習紀錄會保留。")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.lessonDone = 0
                    prefs.checkpointsDone = 0
                    confirmLesson = false
                }) {
                    Text("重設", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmLesson = false }) { Text("取消") } }
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            icon = { Icon(Icons.Default.RestartAlt, null) },
            title = { Text(tr("還原預設設定？", "恢復預設設定？")) },
            text = {
                Text(
                    tr("所有設定會還原預設值。學習資料會保留。", "所有設定將恢復預設值。學習資料會保留。")
                )
            },
            confirmButton = {
                TextButton(onClick = { prefs.resetToDefaults(); confirmReset = false }) {
                    Text(tr("還原", "恢復"))
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("取消") } }
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            icon = { Icon(Icons.Default.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("清除所有學習資料") },
            text = { Text(tr("會刪走練習紀錄、錯字簿同最佳紀錄，做咗就還原唔到。",
                "將刪除練習紀錄、錯字簿與最佳紀錄，此操作無法復原。")) },
            confirmButton = {
                TextButton(onClick = { vm.clearAll(); confirmClear = false }) {
                    Text("清除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LanguageDialog(selected: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val choices = listOf(
        "" to tr("跟系統", "跟隨系統"),
        UiLanguage.HONG_KONG.tag to "香港廣東話",
        UiLanguage.TAIWAN.tag to "台灣繁體中文"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("介面語言") },
        text = {
            Column {
                choices.forEach { (tag, label) ->
                    ListItem(
                        selected = tag == selected,
                        onClick = { onPick(tag) },
                        leadingContent = { if (tag == selected) Icon(Icons.Default.Check, null) }
                    ) { Text(label) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun MeaningSection(prefs: Prefs) {
    FieldLabel("出題時顯示字義")
    ConnectedChoice(
        options = MeaningMode.entries.map {
            it.ordinal to if (it == MeaningMode.OFF) tr("唔顯示", "不顯示") else it.label
        },
        selected = prefs.meaningModeOrdinal,
        onSelect = { prefs.meaningModeOrdinal = it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    )
    if (prefs.meaningMode == MeaningMode.CHINESE) {
        Note(tr("用教育部辭典，搵唔到就顯示英文釋義。", "採用教育部辭典，缺少中文釋義時顯示英文。"))
    }
}

@Composable
internal fun RegionChoice(prefs: Prefs) {
    ConnectedChoice(
        options = Region.entries.map { it.ordinal to it.label },
        selected = prefs.regionOrdinal,
        onSelect = { prefs.regionOrdinal = it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

/**
 * 判斷模式。呢個係最影響手感嘅一個設定，所以三檔並排擺，
 * 跟住下面即刻寫清楚揀咗嗰檔會點。
 */
@Composable
private fun JudgeModeSection(prefs: Prefs) {
    FieldLabel("判斷模式")
    ConnectedChoice(
        options = JudgeMode.entries.map { it.ordinal to it.label },
        selected = prefs.judgeModeOrdinal,
        onSelect = { prefs.judgeModeOrdinal = it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    )
    Note(when (prefs.judgeMode) {
        JudgeMode.STRICT -> tr("撳錯一碼即刻判錯。", "輸入錯碼時立即判錯。")
        JudgeMode.NORMAL -> tr("打齊碼即刻判分。", "輸入完整取碼後立即判分。")
        JudgeMode.LENIENT -> tr("撳確認先判分。挑戰同小遊戲用普通模式。", "確認後才判分。挑戰與小遊戲使用普通模式。")
    })
}

/**
 * 碼表收咗幾多嘢。數字一次過喺背景查（AppViewModel.loadMeta），
 * 唔好喺 composition 入面逐個 db.meta() —— 嗰啲係主執行緒撞 SQLite。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataSection(vm: AppViewModel, onOpenSources: () -> Unit) {
    LaunchedEffect(vm.ready) { vm.loadMeta() }
    SettingsGroup("資料", Icons.Default.Storage) {
        val m = vm.meta
        if (m.isNotEmpty()) {
            FlowRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // chars 連埋部首、筆畫、注音嗰啲非漢字（查得到但唔出題），所以唔叫「漢字」
                StatTile(m["chars"], "收錄字")
                StatTile(m["cj5_chars"], "倉頡五代")
                StatTile(m["cj3_chars"], "倉頡三代")
                StatTile(m["jp_chars"], "粵拼")
                StatTile(m["py_chars"], tr("普通話拼音", "漢語拼音"))
                StatTile(m["bpmf_chars"], "注音")
                m["yue_chars"]?.takeIf { it.toIntOrNull()?.let { count -> count > 0 } == true }?.let {
                    StatTile(it, "粵語釋義")
                }
                StatTile(m["zh_chars"], "教育部釋義")
                StatTile(m["df_or_en_chars"], "英文釋義")
                StatTile(m["word_count"], "詞語")
            }
            m["unicode"]?.removeSuffix(".0")?.let { Note("Unicode $it") }
        }
        SettingRow("資料來源與授權", "", Icons.Default.Description) { onOpenSources() }
    }
}

@Composable
private fun StatTile(value: String?, label: String) {
    val shown = value?.toIntOrNull()?.let { String.format(Locale.US, "%,d", it) } ?: (value ?: "?")
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(shown, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------- 顏色

/**
 * Material You 嘅色彩設定。改邊樣都即刻見到成個 app 變色（配色係由主色即場算出嚟，
 * 見 ui.theme.Palettes），所以呢一段本身就係最好嘅預覽。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeSection(prefs: Prefs) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val contrast = ContrastLevel.toFloat(prefs.contrastLevel)
    SettingsGroup("主題", Icons.Default.Palette) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            val compact = maxWidth < 302.dp || LocalDensity.current.fontScale > 1.2f
            ConnectedChoice(
                options = listOf(
                    ThemeMode.SYSTEM to if (compact) "自動" else tr("跟系統", "跟隨系統"),
                    ThemeMode.LIGHT to "淺色",
                    ThemeMode.DARK to "深色"
                ),
                selected = prefs.themeMode,
                onSelect = { prefs.themeMode = it },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (LocalAppearance.current.expanded) {
            Note("已跟隨系統加強深色主題，使用純黑背景")
        } else {
            SwitchRow("深色時用純黑背景", "", prefs.pureBlack) { prefs.pureBlack = it }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            val scale = LocalDensity.current.fontScale
            val columns = when {
                maxWidth >= 600.dp && scale <= 1.1f -> 6
                maxWidth >= 300.dp && scale <= 1.35f -> 3
                else -> 2
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (group in ThemePreset.entries.chunked(columns)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (theme in group) {
                            val preview = remember(theme, contrast) { theme.preview(contrast) }
                            val active = theme.isSelected(prefs)
                            Surface(
                                onClick = { theme.applyTo(prefs) },
                                modifier = Modifier.weight(1f).semantics { selected = active },
                                color = preview.surface,
                                contentColor = preview.onSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = if (active) BorderStroke(2.dp, preview.primary)
                                    else BorderStroke(1.dp, preview.outlineVariant)
                            ) {
                                Column(
                                    Modifier.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.size(24.dp).background(preview.primary, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (active) Icon(Icons.Default.Check, null, Modifier.size(16.dp), preview.onPrimary)
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Box(Modifier.size(14.dp).background(preview.tertiary, CircleShape))
                                        Spacer(Modifier.width(4.dp))
                                        Box(Modifier.size(14.dp).background(preview.secondaryContainer, CircleShape))
                                    }
                                    Text(theme.label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(if (expanded) "收起配色設定" else "自訂配色")
        }
        if (expanded) ColorSection(prefs)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColorSection(prefs: Prefs) {
    val dynamicOk = ColorSource.available

    Column {
        Spacer(Modifier.height(8.dp))
        SchemePreview(Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(14.dp))

        FieldLabel("主色")
        if (dynamicOk) Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            ToggleButton(
                checked = prefs.colorSource == ColorSource.SEED || !dynamicOk,
                onCheckedChange = { if (it) prefs.colorSource = ColorSource.SEED },
                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Palette, null, Modifier.size(ToggleButtonDefaults.IconSize))
                Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                Text(tr("自己揀", "自訂"))
            }
            ToggleButton(
                checked = prefs.colorSource == ColorSource.DYNAMIC && dynamicOk,
                onCheckedChange = { if (it) prefs.colorSource = ColorSource.DYNAMIC },
                enabled = dynamicOk,
                shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Wallpaper, null, Modifier.size(ToggleButtonDefaults.IconSize))
                Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                Text(tr("跟桌布", "配合桌布"))
            }
        }
        if (!dynamicOk && hapticsAvailable) {
            Note(tr("跟桌布要 Android 12 或以上。", "桌布配色需要 Android 12 以上版本。"))
        }

        AnimatedVisibility(prefs.colorSource == ColorSource.SEED || !dynamicOk) {
            Column {
                Spacer(Modifier.height(6.dp))
                SeedPicker(
                    seed = Color(prefs.seedColor),
                    onSeed = { prefs.seedColor = it.toArgb() }
                )
            }
        }

        GroupDivider()
        FieldLabel("色彩風格")
        val style = paletteStyleOf(prefs.paletteStyle)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp)
        ) {
            items(PaletteStyle.entries.size) { i ->
                val s = PaletteStyle.entries[i]
                FilterChip(
                    selected = s == style,
                    onClick = { prefs.paletteStyle = s.ordinal },
                    label = { Text(s.label) }
                )
            }
        }

        GroupDivider()
        FieldLabel("對比度")
        ConnectedChoice(
            options = ContrastLevel.OPTIONS,
            selected = prefs.contrastLevel,
            onSelect = { prefs.contrastLevel = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )
    }
}

// ---------------------------------------------------------------- 共用零件

/**
 * 一組設定：標題（連圖示）喺卡外面，內容喺一塊圓角卡入面。
 * 備份與還原（BackupSection）都係用呢個，所以成版睇落一致。
 */
@Composable
internal fun SettingsGroup(
    title: String,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 20.dp)
    ) {
        Row(
            Modifier.padding(start = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(vertical = 6.dp), content = content)
        }
    }
}

/** 卡入面分隔兩小段設定嘅線。 */
@Composable
internal fun GroupDivider() {
    HorizontalDivider(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

/** 一組連體掣上面嗰行細標題（「判斷模式」、「主題」…）。 */
@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp),
        style = MaterialTheme.typography.labelLarge
    )
}

@Composable
internal fun Note(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * 撳落去會開嘢嘅一行：左邊圖示、右邊而家嘅值同一個「›」，一睇就知撳得。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingRow(
    title: String,
    value: String,
    icon: ImageVector? = null,
    supporting: String = "",
    onClick: () -> Unit
) {
    ListItem(
        onClick = onClick,
        leadingContent = icon?.let { { Icon(it, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
        supportingContent = if (supporting.isEmpty()) null else ({ Text(supporting) }),
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value.isNotEmpty()) {
                    Text(value, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    ) { Text(title) }
}

/** 危險動作：成行用錯誤色，撳落去一定會先問過。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DangerRow(title: String, icon: ImageVector, onClick: () -> Unit) {
    val err = MaterialTheme.colorScheme.error
    ListItem(
        onClick = onClick,
        leadingContent = { Icon(icon, null, tint = err) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    ) { Text(title, color = err) }
}

@Composable
private fun SliderRow(
    title: String,
    value: Int,
    range: IntRange,
    step: Int,
    icon: ImageVector? = null,
    /** 數值後面加乜（例如「%」）。 */
    unit: String = "",
    onChange: (Int) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
            }
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    "$value$unit",
                    Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        com.cangjie.practice.ui.SettingSlider(
            value = value.toFloat(),
            onValueChange = { onChange(snapToStep(it, range, step)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step) - 1,
            modifier = if (icon != null) Modifier.padding(start = 40.dp) else Modifier
        )
    }
}
