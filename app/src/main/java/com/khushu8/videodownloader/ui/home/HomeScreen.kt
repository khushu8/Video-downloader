@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.khushu8.videodownloader.ui.home

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.khushu8.videodownloader.data.AppSettings
import com.khushu8.videodownloader.data.Settings
import com.khushu8.videodownloader.engine.Engine
import com.khushu8.videodownloader.engine.MediaInfo
import com.khushu8.videodownloader.engine.Mode
import com.khushu8.videodownloader.engine.SubtitleMode
import com.khushu8.videodownloader.engine.YtDlpArgs
import com.khushu8.videodownloader.ui.components.Badge
import com.khushu8.videodownloader.ui.components.GradientButton
import com.khushu8.videodownloader.ui.components.SectionLabel
import com.khushu8.videodownloader.ui.components.formatBytes
import com.khushu8.videodownloader.ui.components.formatDuration
import com.khushu8.videodownloader.ui.theme.BrandGradient
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    contentPadding: PaddingValues,
    snackbar: SnackbarHostState,
    onOpenDownloads: () -> Unit,
) {
    val url by vm.url.collectAsStateWithLifecycle()
    val fetch by vm.fetch.collectAsStateWithLifecycle()
    val playlist by vm.playlist.collectAsStateWithLifecycle()
    val settings by Settings.state.collectAsStateWithLifecycle()
    val engine by Engine.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun startDownload() {
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        val label = vm.download() ?: return
        scope.launch {
            val result = snackbar.showSnackbar(
                message = "Downloading · $label",
                actionLabel = "View",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onOpenDownloads()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        Text(
            "Video Downloader",
            style = MaterialTheme.typography.headlineLarge.copy(brush = BrandGradient),
        )
        Text(
            "YouTube · Instagram · Facebook · TikTok · X · 1000+ sites",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        EngineBanner(engine)

        // ---- Link input ----
        OutlinedTextField(
            value = url,
            onValueChange = vm::onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Paste a video link…") },
            leadingIcon = { Icon(Icons.Rounded.Link, null) },
            trailingIcon = {
                if (url.isNotEmpty()) {
                    IconButton(onClick = vm::clear) { Icon(Icons.Rounded.Close, "Clear") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); vm.fetch() }),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(
                onClick = {
                    focus.clearFocus()
                    val text = readClipboard(context)
                    if (text.isNullOrBlank()) {
                        scope.launch { snackbar.showSnackbar("Clipboard is empty. Copy a link first.") }
                    } else {
                        vm.onLinkReceived(text)
                    }
                },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Paste")
            }
            Button(
                onClick = { focus.clearFocus(); vm.fetch() },
                enabled = url.isNotBlank() && fetch !is FetchState.Loading,
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Find video")
            }
        }
        Spacer(Modifier.height(20.dp))

        AnimatedContent(
            targetState = fetch,
            contentKey = { it::class },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "fetch",
        ) { state ->
            when (state) {
                FetchState.Idle -> Tips()
                FetchState.Loading -> LoadingCard(onCancel = vm::cancelFetch)
                is FetchState.Error -> ErrorCard(state.message, onRetry = vm::fetch)
                is FetchState.Loaded -> Column {
                    PreviewCard(state.info)
                    Spacer(Modifier.height(16.dp))
                    OptionsCard(
                        info = state.info,
                        settings = settings,
                        wholePlaylist = playlist,
                        onWholePlaylist = vm::setWholePlaylist,
                    )
                    Spacer(Modifier.height(16.dp))
                    GradientButton(
                        text = "Download",
                        icon = Icons.Rounded.Download,
                        onClick = ::startDownload,
                        enabled = engine is Engine.State.Ready || engine is Engine.State.Updating,
                    )
                    Text(
                        "Saved to Download › Video Downloader",
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun readClipboard(context: Context): String? {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

@Composable
private fun EngineBanner(state: Engine.State) {
    val text = when (state) {
        Engine.State.Starting -> "Getting the download engine ready… (first start takes a few seconds)"
        Engine.State.Updating -> "Updating the download engine…"
        is Engine.State.Failed -> "The download engine couldn't start: ${state.message}"
        Engine.State.Ready -> null
    } ?: return
    val failed = state is Engine.State.Failed
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!failed) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(Icons.Rounded.ErrorOutline, null)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Tips() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("How it works", style = MaterialTheme.typography.titleMedium)
            TipRow("1", "Copy a link in YouTube, Instagram, Facebook or any site — or tap Share → Video Downloader.")
            TipRow("2", "Pick video or audio, the quality and the format.")
            TipRow("3", "Tap Download. Files land in Download › Video Downloader.")
        }
    }
}

@Composable
private fun TipRow(number: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(10.dp)).background(BrandGradient),
            contentAlignment = Alignment.Center,
        ) { Text(number, color = Color.White, style = MaterialTheme.typography.labelLarge) }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LoadingCard(onCancel: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            Spacer(Modifier.height(16.dp))
            Text("Reading the link…", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) { Text("Cancel") }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.width(10.dp))
                Text("Couldn't read this link", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            Spacer(Modifier.height(10.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Try again")
            }
        }
    }
}

@Composable
private fun PreviewCard(info: MediaInfo) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (info.thumbnail != null) {
                    AsyncImage(
                        model = info.thumbnail,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Movie, null,
                        Modifier.size(48.dp).align(Alignment.Center),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.45f)),
                    ),
                )
                info.site?.let { Badge(it, Modifier.align(Alignment.TopStart).padding(10.dp)) }
                if (info.isPlaylist) {
                    Badge("${info.playlistCount} videos", Modifier.align(Alignment.BottomEnd).padding(10.dp), Icons.AutoMirrored.Rounded.PlaylistPlay)
                } else {
                    formatDuration(info.durationSec)?.let { Badge(it, Modifier.align(Alignment.BottomEnd).padding(10.dp)) }
                }
            }
            Column(Modifier.padding(horizontal = 6.dp, vertical = 12.dp)) {
                Text(info.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                info.uploader?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

private data class ModeTab(val mode: Mode, val label: String, val icon: ImageVector)

private val MODES = listOf(
    ModeTab(Mode.VIDEO, "Video", Icons.Rounded.Movie),
    ModeTab(Mode.AUDIO, "Audio", Icons.Rounded.Audiotrack),
    ModeTab(Mode.SUBTITLES, "Subs", Icons.Rounded.ClosedCaption),
    ModeTab(Mode.THUMBNAIL, "Image", Icons.Rounded.Image),
)

@Composable
private fun OptionsCard(
    info: MediaInfo,
    settings: AppSettings,
    wholePlaylist: Boolean,
    onWholePlaylist: (Boolean) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            val mode = if (HomeViewModel.modeEnabled(info, settings.mode)) settings.mode else Mode.VIDEO
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                MODES.forEachIndexed { i, tab ->
                    SegmentedButton(
                        selected = mode == tab.mode,
                        onClick = { Settings.update { it.copy(mode = tab.mode) } },
                        enabled = HomeViewModel.modeEnabled(info, tab.mode),
                        shape = SegmentedButtonDefaults.itemShape(i, MODES.size),
                        icon = { Icon(tab.icon, null, Modifier.size(18.dp)) },
                        label = { Text(tab.label, maxLines = 1) },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            when (mode) {
                Mode.VIDEO -> VideoOptions(info, settings)
                Mode.AUDIO -> AudioOptions(info, settings)
                Mode.SUBTITLES -> SubtitleOptions(info, settings, showFormat = true)
                Mode.THUMBNAIL -> ChipGroup("Image format", YtDlpArgs.IMAGE_FORMATS, settings.imageFormat, { it.uppercase() }) { f ->
                    Settings.update { it.copy(imageFormat = f) }
                }
            }
            if (info.isPlaylist || info.urlHasPlaylist) {
                SwitchRow(
                    title = "Whole playlist",
                    subtitle = if (info.isPlaylist) "${info.playlistCount} videos, saved in their own folder" else "Download every video in this playlist",
                    checked = info.isPlaylist,
                    // A link that is itself a playlist can't be narrowed to one video.
                    enabled = !info.isPlaylist || wholePlaylist,
                    onChange = onWholePlaylist,
                )
            }
        }
    }
}

@Composable
private fun VideoOptions(info: MediaInfo, s: AppSettings) {
    val qualities = HomeViewModel.qualitiesFor(info)
    val selected = HomeViewModel.selectedQuality(info, s)
    SectionLabel("Quality")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val bestSize = qualities.firstOrNull()?.approxBytes
        QualityChip("Best", formatBytes(bestSize), selected == null) { Settings.update { it.copy(maxRes = 0) } }
        qualities.forEach { q ->
            QualityChip(q.label, formatBytes(q.approxBytes), selected == q) { Settings.update { it.copy(maxRes = q.maxRes) } }
        }
    }
    Spacer(Modifier.height(10.dp))
    ChipGroup("Format", YtDlpArgs.VIDEO_CONTAINERS, s.container, { it.uppercase() }) { c ->
        Settings.update { it.copy(container = c) }
    }
    val containerHint = when (s.container) {
        "webm" -> "WebM needs VP9 video. Sites without it (Instagram, Facebook) save as MP4."
        "mov" -> "MOV uses H.264 for editing apps (YouTube gives up to 1080p)."
        "mkv" -> "MKV holds any codec, so you always get the very best quality."
        else -> null
    }
    containerHint?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
    SwitchRow(
        title = "Max compatibility",
        subtitle = "H.264 video that plays everywhere (WhatsApp, TVs, editors). YouTube tops out at 1080p.",
        checked = s.h264,
        onChange = { v -> Settings.update { it.copy(h264 = v) } },
    )
    if (info.subtitles.isNotEmpty() || info.isPlaylist) {
        SwitchRow(
            title = "Subtitles",
            subtitle = when (s.subMode) {
                SubtitleMode.EMBED -> "Added inside the video"
                SubtitleMode.FILE -> "Saved as a separate .srt file"
                SubtitleMode.BOTH -> "Inside the video and as a .srt file"
            },
            checked = s.subtitles,
            onChange = { v -> Settings.update { it.copy(subtitles = v) } },
        )
        AnimatedVisibility(s.subtitles) { SubtitleOptions(info, s, showFormat = false) }
    }
}

@Composable
private fun AudioOptions(info: MediaInfo, s: AppSettings) {
    ChipGroup("Format", YtDlpArgs.AUDIO_FORMATS, s.audioFormat, { it.uppercase() }) { f ->
        Settings.update { it.copy(audioFormat = f) }
    }
    if (s.audioFormat !in YtDlpArgs.LOSSLESS_AUDIO) {
        Spacer(Modifier.height(10.dp))
        val options = listOf(0) + YtDlpArgs.AUDIO_BITRATES
        ChipGroup("Bitrate", options, s.audioBitrate, { if (it == 0) "Best" else "$it kbps" }) { b ->
            Settings.update { it.copy(audioBitrate = b) }
        }
    } else {
        Text(
            "Lossless: keeps the full quality of the source (bigger files).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    formatBytes(info.bestAudioBytes)?.let {
        Text(
            "Source audio ≈ $it",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    if (s.audioFormat in YtDlpArgs.COVER_ART_AUDIO) {
        SwitchRow(
            title = "Cover art",
            subtitle = if (s.squareCover) "Thumbnail as a square album cover" else "Thumbnail as the album cover",
            checked = s.embedCover,
            onChange = { v -> Settings.update { it.copy(embedCover = v) } },
        )
    }
}

@Composable
private fun SubtitleOptions(info: MediaInfo, s: AppSettings, showFormat: Boolean) {
    Column {
        val selected = HomeViewModel.selectedSubtitle(info, s)
        if (info.subtitles.isNotEmpty()) {
            SectionLabel("Language")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                info.subtitles.take(24).forEach { sub ->
                    FilterChip(
                        selected = sub == selected,
                        onClick = { Settings.update { it.copy(subLang = sub.code) } },
                        label = { Text(if (sub.auto) "${sub.name} · auto" else sub.name, maxLines = 1) },
                    )
                }
            }
        } else {
            Text(
                "Language: ${s.subLang.uppercase()} (if available)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showFormat) {
            Spacer(Modifier.height(10.dp))
            ChipGroup("File format", YtDlpArgs.SUB_FORMATS, s.subFormat, { it.uppercase() }) { f ->
                Settings.update { it.copy(subFormat = f) }
            }
        }
    }
}

@Composable
private fun QualityChip(label: String, size: String?, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(label, fontWeight = FontWeight.SemiBold)
                if (size != null) Text("~$size", style = MaterialTheme.typography.labelSmall)
            }
        },
    )
}

@Composable
private fun <T> ChipGroup(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SectionLabel(title)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
