package com.cangjie.practice.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cangjie.practice.AppViewModel
import com.cangjie.practice.data.Backup
import com.cangjie.practice.platform.rememberBackupOpener
import com.cangjie.practice.platform.rememberBackupSaver
import com.cangjie.practice.ui.LocalUiLanguage
import com.cangjie.practice.ui.UiLanguage
import com.cangjie.practice.ui.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 設定頁嘅「備份與還原」。
 *
 * 備份入面有：所有設定、練習紀錄、錯字簿、最佳紀錄。碼表唔會入去（見 [Backup]）。
 * 個檔擺喺邊由使用者自己揀（Android 行 Storage Access Framework，桌面行系統嘅
 * 檔案對話框），App 唔會自己寫入任何共用資料夾。
 */
@Composable
fun BackupSection(vm: AppViewModel) {
    var showBackup by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<((UiLanguage) -> Pair<String, String>)?>(null) }

    // 還原分幾步：揀檔 → （要密碼就問密碼）→ 驗完之後預覽 → 撳實先真係換
    var pendingSource by remember { mutableStateOf<PendingRestore?>(null) }
    var parsed by remember { mutableStateOf<Backup.Parsed?>(null) }

    val save = rememberBackupSaver { sink ->
        val request = pendingBackup
        pendingBackup = null
        val pw = request?.password
        if (sink == null) {
            // 撳咗取消：密碼都要即刻抹走，唔好留喺記憶體度等 GC
            pw?.fill('\u0000')
            busy = false
            return@rememberBackupSaver
        }
        if (request == null) {
            busy = false
            message = { it.text("備份已取消", "備份已取消") to it.text("請重新揀備份位置。", "請重新選擇備份位置。") }
            return@rememberBackupSaver
        }
        vm.backupTo(sink, pw) { err ->
            pw?.fill('\u0000')
            busy = false
            message = if (err == null) {
                { it.text("備份好咗", "備份完成") to "" }
            } else {
                { it.text("備份唔到", "備份失敗") to backupError(err, it, saving = true) }
            }
        }
    }

    val open = rememberBackupOpener { source ->
        if (source == null) { busy = false; return@rememberBackupOpener }
        busy = true
        vm.readBackup(source, null) { r ->
            busy = false
            r.onSuccess { parsed = it }
            r.onFailure { t ->
                if (t is Backup.BadBackup && t.kind == Backup.BadBackup.Kind.PASSWORD) {
                    // 要密碼：問完再讀多次
                    pendingSource = PendingRestore(source)
                } else {
                    message = { it.text("讀唔到呢個備份", "無法讀取備份") to backupError(t, it) }
                }
            }
        }
    }

    // 桌面「檔案」餐單撳咗備份／還原，會 push 設定頁再喺呢度接手
    LaunchedEffect(vm.pendingBackupAction) {
        when (vm.pendingBackupAction) {
            true -> showBackup = true
            false -> if (!busy) { busy = true; open() }
            null -> Unit
        }
        vm.pendingBackupAction = null
    }

    SettingsGroup(tr("備份同還原", "備份與還原"), Icons.Default.Save) {
        SettingRow(
            "備份學習資料…", if (busy) tr("處理緊…", "處理中…") else "", Icons.Default.Save
        ) { if (!busy) showBackup = true }
        SettingRow(tr("由備份還原…", "從備份還原…"), "", Icons.Default.Restore) {
            if (!busy) { busy = true; open() }
        }
    }

    if (showBackup) {
        BackupDialog(
            onDismiss = { showBackup = false },
            onStart = { pw ->
                showBackup = false
                busy = true
                pendingBackup?.password?.fill('\u0000')
                pendingBackup = PendingBackup(pw)
                save(Backup.suggestedName())
            }
        )
    }

    pendingSource?.let { pending ->
        PasswordDialog(
            title = tr("呢個備份要密碼", "此備份需要密碼"),
            confirm = "解鎖",
            onDismiss = { pendingSource = null },
            onConfirm = { pw ->
                pendingSource = null
                busy = true
                vm.readBackup(pending.source, pw) { r ->
                    pw.fill('\u0000')
                    busy = false
                    r.onSuccess { parsed = it }
                    r.onFailure { t ->
                        message = { it.text("解唔開", "無法解鎖") to backupError(t, it) }
                    }
                }
            }
        )
    }

    parsed?.let { p ->
        RestorePreviewDialog(
            preview = p.preview,
            onDismiss = { parsed = null },
            onConfirm = {
                parsed = null
                busy = true
                vm.applyBackup(p) { err ->
                    busy = false
                    message = if (err == null) {
                        { it.text("還原咗", "還原完成") to "" }
                    } else {
                        { it.text("還原唔到", "還原失敗") to backupError(err, it) }
                    }
                }
            }
        )
    }

    message?.let { content ->
        val (title, body) = content(LocalUiLanguage.current)
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text(title) },
            text = if (body.isEmpty()) null else ({ Text(body) }),
            confirmButton = { TextButton(onClick = { message = null }) { Text(tr("知道喇", "確定")) } }
        )
    }
}

/**
 * 備份密碼最短幾多個字。PBKDF2 拉得慢，但係個檔可以拎走慢慢試，
 * 六個字（舊版下限）對住離線暴力試太短；最低接受八個，仍建議用較長嘅獨立密碼。
 */
private const val MIN_PASSWORD = 8

private fun backupError(failure: Throwable, language: UiLanguage, saving: Boolean = false): String {
    val kind = (failure as? Backup.BadBackup)?.kind
    return when (kind) {
        Backup.BadBackup.Kind.VERSION -> language.text("請更新程式再試。", "請更新應用程式後再試。")
        Backup.BadBackup.Kind.PASSWORD -> language.text("請檢查密碼。", "請確認密碼。")
        Backup.BadBackup.Kind.TAMPERED -> language.text("密碼唔啱，或者檔案有損毀。", "密碼錯誤或檔案已損毀。")
        Backup.BadBackup.Kind.FORMAT -> if (saving) {
            language.text("備份資料超出格式限制。", "備份資料超出格式限制。")
        } else {
            language.text("請揀有效嘅 .cjbak 檔案。", "請選擇有效的 .cjbak 檔案。")
        }
        null -> language.text("請檢查檔案權限同磁碟空間。", "請檢查檔案權限與磁碟空間。")
    }
}

/** 揀咗檔、但係要密碼先讀得到。 */
private class PendingRestore(val source: com.cangjie.practice.platform.BackupSource)

/**
 * 密碼要由「撳備份」嗰陣一路帶到系統檔案選擇器回嚟嗰陣先用得着，
 * 中間隔咗一個 activity result，所以擺喺呢度過渡。用完即刻抹走。
 */
private class PendingBackup(val password: CharArray?)
private var pendingBackup: PendingBackup? = null

/** Password state must not be saved into Android's instance-state bundle. */
@Composable
private fun rememberPasswordState(): TextFieldState {
    val state = remember { TextFieldState() }
    DisposableEffect(state) {
        onDispose { state.clearPassword() }
    }
    return state
}

private fun TextFieldState.clearPassword() {
    clearText()
    undoState.clearHistory()
}

private fun TextFieldState.passwordChars(): CharArray {
    val value = text
    return CharArray(value.length) { value[it] }
}

@Composable
private fun BackupDialog(onDismiss: () -> Unit, onStart: (CharArray?) -> Unit) {
    var withPassword by remember { mutableStateOf(false) }
    val pw = rememberPasswordState()
    val pw2 = rememberPasswordState()
    val matches = pw.text.contentEquals(pw2.text)
    val mismatch = withPassword && pw2.text.isNotEmpty() && !matches
    val tooShort = withPassword && pw.text.length < MIN_PASSWORD

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("備份學習資料") },
        text = {
            Column {
                Spacer(Modifier.height(10.dp))
                ModeRow(
                    icon = { Icon(Icons.Default.Verified, null) },
                    title = tr("簽章（唔使密碼）", "簽章（無須密碼）"),
                    body = tr("可以檢查檔案有冇損毀，內容冇加密。", "可檢查檔案是否損毀，內容未加密。"),
                    selected = !withPassword
                ) { withPassword = false }
                ModeRow(
                    icon = { Icon(Icons.Default.Lock, null) },
                    title = tr("用密碼加密", "使用密碼加密"),
                    body = tr("要有密碼先還原到。忘記密碼就開唔返。", "還原時需要密碼。忘記密碼便無法復原。"),
                    selected = withPassword
                ) { withPassword = true }

                if (withPassword) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedSecureTextField(
                        state = pw,
                        label = { Text(tr("密碼（最少 $MIN_PASSWORD 個字元）", "密碼（至少 $MIN_PASSWORD 個字元）")) },
                        textObfuscationMode = TextObfuscationMode.Hidden,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedSecureTextField(
                        state = pw2,
                        label = { Text(tr("再入一次", "再次輸入密碼")) },
                        isError = mismatch,
                        textObfuscationMode = TextObfuscationMode.Hidden,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mismatch) {
                        Text(
                            tr("兩次入嘅密碼唔同", "兩次輸入的密碼不同"),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !withPassword || (!tooShort && matches),
                onClick = {
                    val password = if (withPassword) pw.passwordChars() else null
                    pw.clearPassword()
                    pw2.clearPassword()
                    onStart(password)
                }
            ) { Text(tr("揀個位儲存", "選擇儲存位置")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModeRow(
    icon: @Composable () -> Unit,
    title: String,
    body: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    ListItem(
        onClick = onSelect,
        leadingContent = { RadioButton(selected = selected, onClick = onSelect) },
        trailingContent = icon,
        supportingContent = { Text(body, style = MaterialTheme.typography.labelSmall) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    ) { Text(title) }
}

@Composable
private fun PasswordDialog(
    title: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: (CharArray) -> Unit
) {
    val pw = rememberPasswordState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedSecureTextField(
                state = pw,
                label = { Text("密碼") },
                textObfuscationMode = TextObfuscationMode.Hidden,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(enabled = pw.text.isNotEmpty(), onClick = {
                val password = pw.passwordChars()
                pw.clearPassword()
                onConfirm(password)
            }) {
                Text(confirm)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/**
 * 還原之前照一照：呢個備份幾時整、邊個版本、入面有幾多嘢。
 * 還原係覆蓋性動作，所以一定要俾人見到自己揀緊乜先好撳落去。
 */
@Composable
private fun RestorePreviewDialog(
    preview: Backup.Preview,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val when0 = remember(preview.createdAt) {
        if (preview.createdAt <= 0L) "—"
        else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(preview.createdAt))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("還原呢個備份？", "還原此備份？")) },
        text = {
            Column {
                Text("$when0 ・ ${preview.platform} ・ App ${preview.appVersion}")
                Spacer(Modifier.height(8.dp))
                Text(
                    tr(
                        "${preview.attempts} 次作答、${preview.mistakes} 個錯字、${preview.scheduled} 項重溫排程、${preview.settings} 項設定",
                        "${preview.attempts} 次作答、${preview.mistakes} 個錯字、${preview.scheduled} 項複習排程、${preview.settings} 項設定"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    tr("會覆蓋呢部機嘅設定同學習資料，冇得取消。", "這將覆蓋本機的設定與學習資料，且無法復原。"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(tr("覆蓋並還原", "確認還原"), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
