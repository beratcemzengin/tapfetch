package app.tapfetch.ui

import android.app.DownloadManager
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tapfetch.R
import app.tapfetch.data.DownloadItem
import app.tapfetch.data.DownloadItem.Status

@Composable
fun DownloadRow(
    item: DownloadItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .clickable(
                    enabled = !item.isActive,
                    onClick = if (item.status == Status.FAILED) onRetry else onOpen,
                )
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(typeIcon(item.mimeType)), contentDescription = null)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                if (item.isActive) Progress(item)
                Text(
                    statusText(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = when (item.status) {
                        Status.DONE -> colors.tertiary
                        Status.FAILED -> colors.error
                        else -> colors.onSurfaceVariant
                    },
                )
            }
            if (item.isActive) {
                IconButton(onClick = onRemove) {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel_download),
                    )
                }
            } else {
                RowMenu(item, onOpen, onShare, onRetry, onRemove)
            }
        }
    }
}

@Composable
private fun Progress(item: DownloadItem) {
    if (item.status == Status.RUNNING && item.totalBytes > 0) {
        LinearProgressIndicator(
            progress = { item.downloadedBytes.toFloat() / item.totalBytes },
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
private fun RowMenu(
    item: DownloadItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painterResource(R.drawable.ic_more),
                contentDescription = stringResource(R.string.more_options, item.name),
            )
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            @Composable
            fun entry(label: Int, action: () -> Unit) = DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    expanded = false
                    action()
                },
            )
            if (item.status == Status.DONE) {
                entry(R.string.open, onOpen)
                entry(R.string.share, onShare)
                entry(R.string.delete) { confirmDelete = true }
            } else {
                entry(R.string.retry, onRetry)
                entry(R.string.remove_from_list, onRemove)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_body, item.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onRemove()
                    },
                ) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

private fun typeIcon(mimeType: String) = when (mimeType.substringBefore('/')) {
    "video" -> R.drawable.ic_video
    "image" -> R.drawable.ic_image
    "audio" -> R.drawable.ic_audio
    else -> R.drawable.ic_download
}

@Composable
private fun statusText(item: DownloadItem): String {
    val context = LocalContext.current
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes.coerceAtLeast(0))
    return when (item.status) {
        Status.RESOLVING -> stringResource(R.string.status_resolving)
        Status.SAVING -> stringResource(R.string.status_saving)
        Status.PENDING -> stringResource(R.string.status_pending)
        Status.WAITING -> stringResource(
            if (item.reason == DownloadManager.PAUSED_WAITING_TO_RETRY) {
                R.string.status_retrying
            } else {
                R.string.status_waiting_network
            },
        )
        Status.RUNNING -> if (item.totalBytes > 0) {
            stringResource(R.string.status_progress, size(item.downloadedBytes), size(item.totalBytes))
        } else {
            stringResource(R.string.status_progress_unknown, size(item.downloadedBytes))
        }
        Status.DONE -> stringResource(
            R.string.status_done,
            size(if (item.totalBytes > 0) item.totalBytes else item.downloadedBytes),
        )
        Status.FAILED -> if (item.error != null) stringResource(item.error.message()) else when (item.reason) {
            in 400..599 -> stringResource(R.string.status_failed_http, item.reason)
            DownloadManager.ERROR_INSUFFICIENT_SPACE -> stringResource(R.string.status_failed_space)
            else -> stringResource(R.string.status_failed)
        }
    }
}
