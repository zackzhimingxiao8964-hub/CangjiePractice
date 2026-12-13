package com.cangjie.practice

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.cangjie.practice.ui.nav.*
import com.cangjie.practice.ui.screens.*
import com.cangjie.practice.ui.theme.CangjieTheme
import com.cangjie.practice.data.Curriculum
import com.cangjie.practice.ui.LocalSystemUiLanguage
import com.cangjie.practice.ui.LocalUiLanguage
import com.cangjie.practice.ui.LocalHanRegion
import com.cangjie.practice.ui.UiLanguage
import com.cangjie.practice.ui.tr
import java.util.Locale

/**
 * App 嘅正身：Android（MainActivity）同桌面（main()）都係入呢度。
 * 兩邊唯一唔同係外面嗰層 —— Android 要 edge-to-edge，桌面要開個窗同一條餐單。
 *
 * @param commands 桌面餐單嘅出口，見 [AppCommands]。Android 唔使傳。
 */
@Composable
fun CangjieApp(
    commands: AppCommands? = null,
    systemLanguage: UiLanguage = UiLanguage.fromLocale(Locale.getDefault())
) {
    val vm: AppViewModel = viewModel { AppViewModel() }
    val language = UiLanguage.resolve(vm.prefs.uiLanguageTag, systemLanguage)
    SideEffect { commands?.uiLanguage = language }
    DisposableEffect(commands, vm) {
        commands?.flushHandler = vm::flushPendingWrites
        onDispose { commands?.flushHandler = null }
    }
    CompositionLocalProvider(
        LocalUiLanguage provides language,
        LocalHanRegion provides vm.prefs.region,
        LocalSystemUiLanguage provides systemLanguage
    ) {
        AppContent(vm, commands)
    }
}

@Composable
private fun AppContent(vm: AppViewModel, commands: AppCommands?) {
    CangjieTheme(vm.prefs, fontsReady = vm.ready) {
        // 換主色／對比度嗰陣成塊底柔和咁過渡，唔好硬跳
        val bg by animateColorAsState(
            MaterialTheme.colorScheme.background,
            MaterialTheme.motionScheme.slowEffectsSpec(),
            label = "background"
        )
        Surface(Modifier.fillMaxSize(), color = bg) {
            if (!vm.ready) LoadingScreen(vm) else AppScaffold(vm, commands)
        }
        val saveError = vm.storageError
        if (saveError != null && commands?.closing != true) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(tr("讀寫資料出咗問題", "資料讀寫失敗")) },
                text = {
                    Text(tr("檢查磁碟空間同檔案權限，再撳重試。", "請檢查磁碟空間與檔案權限，再試一次。") +
                        "\n\n${saveError.message ?: saveError.javaClass.simpleName}")
                },
                confirmButton = {
                    TextButton(onClick = vm::retryPendingWrites, enabled = !vm.retryingSave) {
                        Text(if (vm.retryingSave) "儲存中…" else tr("再試", "重試"))
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingScreen(vm: AppViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(AppInfo.NAME, style = MaterialTheme.typography.displaySmallEmphasized)
        Spacer(Modifier.height(24.dp))
        val err = vm.error
        if (err != null) {
            Text(
                "載入失敗：$err",
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            // 解壓到一半冇位、檔案俾人鎖住嗰類問題，清完位撳一下就得，唔使殺咗個 App 重開
            Button(onClick = vm::retryLoad) { Text(tr("再試", "重試")) }
        } else {
            ContainedLoadingIndicator()
            // 碼表已經解壓過嘅話載入得好快，唔好閃一句「首次啟動」出嚟
            if (vm.prepareBytes > 0) {
                Spacer(Modifier.height(14.dp))
                Text(
                    tr("準備緊碼表…", "正在準備碼表…") + " ${vm.prepareBytes / 1_048_576} MB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * App 骨架：導覽用 Navigation 3。
 *
 * 三層：
 *  1. [NavigationSuiteScaffold] —— 手機底欄、平板側欄；矮分屏用頂欄餐單。
 *  2. [Scaffold] —— 頂欄。
 *  3. [NavDisplay] —— Nav3 嘅畫面切換器。餵佢一條 `List<NavKey>`（見 [TopLevelBackStack]），
 *     佢負責動畫、predictive back 同埋 scene strategy。
 *
 * Scene strategy 就係「跨裝置適應」嗰part：夠闊嘅時候，字典嘅清單同字卡會
 * 自動變成左右兩欄（[ListDetailSceneStrategy]）；唔夠闊就照樣一版一版噉行。
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3AdaptiveApi::class
)
@Composable
private fun AppScaffold(vm: AppViewModel, commands: AppCommands? = null) {
    val nav = rememberTopLevelBackStack()
    val current = nav.current
    val atTopLevel = nav.atTopLevel
    var showAbout by remember { mutableStateOf(false) }
    var showShortcuts by remember { mutableStateOf(false) }

    // 桌面餐單要撳得郁條 back stack；Android 冇餐單，commands 係 null，呢段就唔做嘢
    if (commands != null) {
        DisposableEffect(nav, vm) {
            commands.handler = object : AppCommands.Handler {
                override fun goTo(key: CjKey) {
                    if (key is TopLevelKey) nav.switchTo(key) else nav.push(key)
                }

                override fun requestBackup(export: Boolean) {
                    vm.pendingBackupAction = export
                    nav.push(SettingsKey)
                }

                override fun showAbout() {
                    showAbout = true
                }

                override fun showShortcuts() {
                    showShortcuts = true
                }
            }
            onDispose { commands.handler = null }
        }
    }
    // 設定頁最底撳「關於」都係開呢個
    LaunchedEffect(vm.showAboutRequest) {
        if (vm.showAboutRequest) {
            showAbout = true
            vm.showAboutRequest = false
        }
    }
    LaunchedEffect(vm.showShortcutsRequest) {
        if (vm.showShortcutsRequest) {
            showShortcuts = true
            vm.showShortcutsRequest = false
        }
    }
    if (showAbout) {
        AboutDialog(
            onClose = { showAbout = false },
            onSources = { showAbout = false; nav.push(SourcesKey) }
        )
    }
    if (showShortcuts) ShortcutsDialog(onClose = { showShortcuts = false })

    // 底欄／側欄：入咗真・內頁就收起（打字嗰陣每一 dp 都要慳），
    // 但係字典嘅字卡唔算 —— 佢喺闊螢幕根本同清單並排（見 CjKey.staysInTab）。
    val showNavigation = atTopLevel || current.staysInTab
    val windowSize = LocalWindowInfo.current.containerDpSize
    val fontScale = LocalDensity.current.fontScale
    val compactNavigation = windowSize.height < 440.dp || windowSize.width < 300.dp * fontScale
    val compactActions = windowSize.width < 380.dp * fontScale || compactNavigation
    val suiteType = if (showNavigation && !compactNavigation) {
        NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())
    } else NavigationSuiteType.None

    val listDetail = rememberListDetailSceneStrategy<CjKey>()

    NavigationSuiteScaffold(
        // F1 開「鍵盤快捷鍵」：桌面程式嘅慣例，Android 接實體鍵盤一樣得。
        // 喺最外層 preview，打字區、測驗入面都收到（佢哋淨係食字母、數字同幾粒指令鍵）。
        // 注意：Kali／XFCE 實測 F1 根本入唔到嚟，所以介面同文件寫嘅係 Ctrl+/（桌面餐單）
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.F1) {
                    showShortcuts = true
                    true
                } else false
            },
        navigationItems = {
            TOP_LEVEL.forEach { dest ->
                NavigationSuiteItem(
                    selected = nav.topLevelKey == dest,
                    onClick = { nav.switchTo(dest) },
                    icon = { Icon(dest.icon, contentDescription = null) },
                    label = { Text(dest.label, fontSize = 11.sp, maxLines = 1) },
                    navigationSuiteType = suiteType
                )
            }
        },
        navigationSuiteType = suiteType,
        // 底色交返俾外面嗰塊會過渡顏色嘅 Surface
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            topBar = {
                // 字卡喺闊螢幕係同清單並排嘅，佢自己有個大字做標題，
                // 所以頂欄照舊顯示嗰個 tab 嘅名，唔跟住字轉。
                val shown = if (current is CharDetailKey) nav.topLevelKey else current
                var menuOpen by remember { mutableStateOf(false) }
                TopAppBar(
                    title = {
                        Text(
                            shown.title(LocalUiLanguage.current),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        if (!atTopLevel) {
                            IconButton(onClick = { nav.pop() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                            }
                        }
                    },
                    actions = {
                        // 同底欄一樣：字卡都當仲喺個 tab 入面，唔好郁走啲頂欄掣
                        if (showNavigation && compactActions) {
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Default.MoreVert, tr("導覽同工具", "導覽與工具"))
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    if (compactNavigation) {
                                        TOP_LEVEL.forEach { dest ->
                                            DropdownMenuItem(
                                                text = { Text(dest.label) },
                                                leadingIcon = { Icon(dest.icon, null) },
                                                onClick = { menuOpen = false; nav.switchTo(dest) }
                                            )
                                        }
                                        HorizontalDivider()
                                    }
                                    DropdownMenuItem(
                                        text = { Text("字根表") },
                                        leadingIcon = { Icon(Icons.Default.Keyboard, null) },
                                        onClick = { menuOpen = false; nav.push(RadicalKey) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("拆碼法") },
                                        leadingIcon = { Icon(Icons.Default.AccountTree, null) },
                                        onClick = { menuOpen = false; nav.push(SplitKey) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("設定") },
                                        leadingIcon = { Icon(Icons.Default.Settings, null) },
                                        onClick = { menuOpen = false; nav.push(SettingsKey) }
                                    )
                                }
                            }
                        } else if (showNavigation) {
                            IconButton(onClick = { nav.push(RadicalKey) }) {
                                Icon(Icons.Default.Keyboard, "字根表")
                            }
                            IconButton(onClick = { nav.push(SplitKey) }) {
                                Icon(Icons.Default.AccountTree, "拆碼法")
                            }
                            IconButton(onClick = { nav.push(SettingsKey) }) {
                                Icon(Icons.Default.Settings, "設定")
                            }
                        }
                    }
                )
            }
        ) { pad ->
            NavDisplay(
                backStack = nav.backStack,
                onBack = { nav.pop() },
                modifier = Modifier.padding(pad).consumeWindowInsets(pad),
                sceneStrategies = listOf(listDetail),
                entryProvider = entryProvider {
                    entry<PracticeKey> { PracticeScreen(vm) }
                    entry<CurriculumKey> {
                        CurriculumScreen(
                            vm,
                            onLesson = { n -> nav.push(LessonKey(n)) },
                            onCheckpoint = { n -> nav.push(CheckpointKey(n)) }
                        )
                    }
                    // 一課同階段溫習行同一個畫面。落下一課／去溫習：換走而家嗰版，
                    // 唔好一路叠上去（撳返回應該返課程總覽）
                    entry<LessonKey> { key ->
                        Curriculum.lesson(key.n)?.let { lesson ->
                            LessonScreen(
                                vm, lesson,
                                onBack = { nav.pop() },
                                onNext = { n -> nav.pop(); nav.push(LessonKey(n)) },
                                onCheckpoint = { n -> nav.pop(); nav.push(CheckpointKey(n)) }
                            )
                        }
                    }
                    entry<CheckpointKey> { key ->
                        Curriculum.checkpoint(key.n)?.let { lesson ->
                            LessonScreen(
                                vm, lesson,
                                onBack = { nav.pop() },
                                onNext = { n -> nav.pop(); nav.push(LessonKey(n)) },
                                onCheckpoint = {}
                            )
                        }
                    }
                    entry<ChallengeKey> {
                        ChallengeHubScreen(
                            vm,
                            onTimeAttack = { nav.push(TimeAttackKey) },
                            onSurvival = { nav.push(SurvivalKey) }
                        )
                    }
                    entry<TimeAttackKey> { TimeAttackScreen(vm, onBack = { nav.pop() }) }
                    entry<SurvivalKey> { SurvivalScreen(vm, onBack = { nav.pop() }) }
                    entry<PassageKey> { PassageScreen(vm) }
                    entry<LookupKey>(
                        metadata = ListDetailSceneStrategy.listPane(
                            detailPlaceholder = { CharDetailPlaceholder() }
                        )
                    ) {
                        LookupScreen(vm, onOpen = { cp -> nav.push(CharDetailKey(cp)) })
                    }
                    entry<CharDetailKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                        CharDetailScreen(vm, key.cp, onOpenSources = { nav.push(SourcesKey) })
                    }
                    entry<SourcesKey> { SourcesScreen() }
                    entry<StatsKey> { StatsScreen(vm, onReview = { nav.push(ReviewKey) }) }
                    entry<RadicalKey> {
                        RadicalScreen(vm, onQuiz = { nav.push(QuizKey) }, onOpenChar = { nav.push(CharDetailKey(it)) })
                    }
                    entry<QuizKey> { QuizScreen(vm) }
                    // 拆碼法撳字例：喺而家嗰條 stack 開字卡，撳返回就返規則嗰版
                    entry<SplitKey> { SplitScreen(vm, onOpenChar = { cp -> nav.push(CharDetailKey(cp)) }) }
                    entry<SettingsKey> {
                        SettingsScreen(
                            vm,
                            onOpenSources = { nav.push(SourcesKey) },
                            onShowShortcuts = { showShortcuts = true }
                        )
                    }
                    entry<ReviewKey> { ReviewScreen(vm, onBack = { nav.pop() }) }
                }
            )
        }
    }
}
