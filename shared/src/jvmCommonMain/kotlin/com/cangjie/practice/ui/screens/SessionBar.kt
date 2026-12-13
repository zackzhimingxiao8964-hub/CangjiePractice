package com.cangjie.practice.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cangjie.practice.ui.noFocus

/** Reserve space for both actions even before the first accuracy score appears. */
internal fun stackSessionProgress(widthDp: Float, fontScale: Float, actions: Int): Boolean =
    widthDp < (320f * fontScale.coerceAtLeast(1f) + 48f * actions)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SessionBar(
    left: String,
    middle: String,
    right: String,
    progress: Float,
    onSettings: (() -> Unit)? = null,
    onRestart: (() -> Unit)? = null
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val buttons = (if (onSettings != null) 1 else 0) + (if (onRestart != null) 1 else 0)
                val stacked = stackSessionProgress(maxWidth.value, LocalDensity.current.fontScale, buttons)
                Row(
                    Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            left, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (stacked) SessionProgress(middle, right, compact = true)
                    }
                    if (!stacked) SessionProgress(middle, right, compact = false)
                    onSettings?.let {
                        IconButton(onClick = it, modifier = Modifier.noFocus()) { Icon(Icons.Default.Tune, "選擇範圍") }
                    }
                    onRestart?.let {
                        IconButton(onClick = it, modifier = Modifier.noFocus()) { Icon(Icons.Default.Refresh, "重新開始") }
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SessionProgress(middle: String, right: String, compact: Boolean) {
    if (middle.isEmpty() && right.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (middle.isNotEmpty()) {
            Text(
                middle, maxLines = 1,
                style = if (compact) MaterialTheme.typography.labelMediumEmphasized
                        else MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (right.isNotEmpty()) {
            Text(
                right, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
