package com.khushu8.videodownloader.ui.downloads

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.khushu8.videodownloader.download.ActiveTask
import com.khushu8.videodownloader.download.Downloads
import com.khushu8.videodownloader.download.HistoryItem
import com.khushu8.videodownloader.download.TaskState
import com.khushu8.videodownloader.ui.components.EmptyState
import com.khushu8.videodownloader.ui.components.SectionLabel
import com.khushu8.videodownloader.ui.components.formatBytes
import com.khushu8.videodownloader.ui.components.formatDuration
import com.khushu8.videodownloader.ui.components.openFile
import com.khushu8.videodownloader.ui.components.relativeTime
import com.khushu8.videodownloader.ui.components.shareFile

@Composable
fun DownloadsScreen(contentPadding: PaddingValues) {
    val active by Downloads.active.collectAsStateWithLifecycle()
    val history by Downloads.history.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = contentPadding.calculateTopPadding() + 20.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Downloads", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    IconButton(onClick = { confirmClear = true }) { Icon(Icons.Rounded.DeleteSweep, "Clear list") }
                }
            }
        }
        if (active.isEmpty() && history.isEmpty()) {
            item {
                EmptyState(
                    Icons.Rounded.Download,
                    "Nothing here yet",
                    "Videos and music you download will show up here.",
                    Modifier.padding(top = 60.dp),
                )
            }
        }
        if (active.isNotEmpty()) {
            item { SectionLabel("In progress") }
            items(active.values.toList(), key = { it.id }) { ActiveTaskCard(it) }
        }
        if (history.isNotEmpty()) {
            item { SectionLabel("Finished", Modifier.padding(top = 8.dp)) }
            items(history, key = { it.id }) { HistoryRow(it) }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear the list?") },
            text = { Text("This only clears the list. Your files stay in Download › Video Downloader.") },
            confirmButton = {
                TextButton(onClick = { Downloads.clearHistory(); confirmClear = false }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Thumb(url: String?, fallback: ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier.size(width = 104.dp, height = 60.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Icon(fallback, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun ActiveTaskCard(task: ActiveTask) {
    val failed = task.state == TaskState.FAILED
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumb(task.request.thumbnail, Icons.Rounded.Movie)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        task.request.title.ifBlank { task.request.url },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        task.request.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
                    )
                }
                if (!failed) {
                    IconButton(onClick = { Downloads.cancel(task.id) }) { Icon(Icons.Rounded.Close, "Cancel") }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (failed) {
                Text(task.error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                Row(Modifier.align(Alignment.End).padding(top = 6.dp)) {
                    TextButton(onClick = { Downloads.dismiss(task.id) }) { Text("Dismiss") }
                    FilledTonalButton(onClick = { Downloads.retry(task.id) }) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            } else {
                if (task.progress >= 0f) {
                    LinearProgressIndicator(
                        progress = { task.progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                    )
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)))
                }
                Spacer(Modifier.height(8.dp))
                val status = buildList {
                    task.item?.let { add("Item $it") }
                    add(task.stage)
                    if (task.progress >= 0f && task.stage == "Downloading") add("${(task.progress * 100).toInt()}%")
                    task.speed?.let { add(it) }
                    formatDuration(task.etaSec)?.let { add("$it left") }
                }.joinToString(" · ")
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun iconFor(mime: String): ImageVector = when {
    mime.startsWith("audio") -> Icons.Rounded.Audiotrack
    mime.startsWith("image") -> Icons.Rounded.Image
    mime.startsWith("video") -> Icons.Rounded.Movie
    else -> Icons.Rounded.ClosedCaption
}

@Composable
private fun HistoryRow(item: HistoryItem) {
    val context = LocalContext.current
    val uri = remember(item.uri) { Uri.parse(item.uri) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { openFile(context, uri, item.mime) }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Images saved by the app are shown from the file itself.
        val thumb = if (item.mime.startsWith("image")) item.uri else item.thumbnail
        Thumb(thumb, iconFor(item.mime))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(item.label, formatBytes(item.size), relativeTime(item.createdAt)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Open") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    onClick = { menu = false; openFile(context, uri, item.mime) },
                )
                DropdownMenuItem(
                    text = { Text("Share") },
                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                    onClick = { menu = false; shareFile(context, uri, item.mime) },
                )
                DropdownMenuItem(
                    text = { Text("Copy source link") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                    onClick = {
                        menu = false
                        val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("link", item.sourceUrl))
                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Remove from list") },
                    leadingIcon = { Icon(Icons.Rounded.PlaylistRemove, null) },
                    onClick = { menu = false; Downloads.remove(item, deleteFile = false) },
                )
                DropdownMenuItem(
                    text = { Text("Delete file") },
                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                    onClick = { menu = false; confirmDelete = true },
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this file?") },
            text = { Text("\"${item.fileName}\" will be deleted from your phone.") },
            confirmButton = {
                TextButton(onClick = { Downloads.remove(item, deleteFile = true); confirmDelete = false }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
