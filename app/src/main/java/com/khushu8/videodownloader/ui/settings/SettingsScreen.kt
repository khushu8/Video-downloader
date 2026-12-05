@file:OptIn(ExperimentalMaterial3Api::class)

package com.khushu8.videodownloader.ui.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khushu8.videodownloader.BuildConfig
import com.khushu8.videodownloader.data.CookieStore
import com.khushu8.videodownloader.data.LoginSite
import com.khushu8.videodownloader.data.Settings
import com.khushu8.videodownloader.data.ThemeMode
import com.khushu8.videodownloader.engine.Engine
import com.khushu8.videodownloader.engine.SubtitleMode
import com.khushu8.videodownloader.ui.components.SectionLabel
import com.khushu8.videodownloader.ui.home.SwitchRow
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    snackbar: SnackbarHostState,
    onSignIn: (LoginSite) -> Unit,
    signInRefresh: Int,
) {
    val s by Settings.state.collectAsStateWithLifecycle()
    val engine by Engine.state.collectAsStateWithLifecycle()
    val version by Engine.version.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editArgs by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var signedIn by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(signInRefresh) { signedIn = CookieStore.signedInSites() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        Text("Settings", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))

        Group("Appearance") {
            Text("Theme", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
            val themes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                themes.forEachIndexed { i, (mode, label) ->
                    SegmentedButton(
                        selected = s.theme == mode,
                        onClick = { Settings.update { it.copy(theme = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(i, themes.size),
                        label = { Text(label) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SwitchRow("Material You colours", "Match your wallpaper colours", s.dynamicColor, { v -> Settings.update { it.copy(dynamicColor = v) } })
            }
            SwitchRow("Pure black", "True black dark mode for AMOLED screens", s.pureBlack, { v -> Settings.update { it.copy(pureBlack = v) } })
        }

        Group("Downloads") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Save location", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Internal storage › Download › Video Downloader",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SwitchRow("Cover art on music", "Use the video thumbnail as album art", s.embedCover, { v -> Settings.update { it.copy(embedCover = v) } })
            SwitchRow("Square cover art", "Crop covers to a square like real albums", s.squareCover, { v -> Settings.update { it.copy(squareCover = v) } }, enabled = s.embedCover)
            SwitchRow("Title & artist tags", "Write title, artist, date and chapters into files", s.embedMetadata, { v -> Settings.update { it.copy(embedMetadata = v) } })
            SwitchRow(
                "Skip sponsor segments",
                "Cut sponsor ads out of YouTube videos (uses SponsorBlock)",
                s.sponsorBlock,
                { v -> Settings.update { it.copy(sponsorBlock = v) } },
            )
            Text("Subtitles in videos", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
            val subModes = listOf(SubtitleMode.EMBED to "Inside", SubtitleMode.FILE to ".srt file", SubtitleMode.BOTH to "Both")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                subModes.forEachIndexed { i, (mode, label) ->
                    SegmentedButton(
                        selected = s.subMode == mode,
                        onClick = { Settings.update { it.copy(subMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(i, subModes.size),
                        label = { Text(label) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            ClickRow(
                "Extra yt-dlp options",
                s.extraArgs.ifBlank { "For power users, e.g. --limit-rate 2M" },
                onClick = { editArgs = true },
            )
        }

        Group("Accounts") {
            Text(
                "Sign in so login-only or private videos (Instagram, Facebook…) work. Your login stays on this phone and is only sent to that site.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            CookieStore.SITES.forEach { site ->
                val isIn = site.name in signedIn
                ClickRow(
                    title = site.name,
                    subtitle = if (isIn) "Signed in" else "Not signed in",
                    onClick = { onSignIn(site) },
                    signedIn = isIn,
                )
            }
            SwitchRow("Use sign-ins when downloading", null, s.useCookies, { v -> Settings.update { it.copy(useCookies = v) } })
            if (signedIn.isNotEmpty()) {
                TextButton(onClick = { confirmSignOut = true }) { Text("Sign out of all sites") }
            }
        }

        Group("Engine") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("yt-dlp", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        version ?: "Starting…",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val busy = engine is Engine.State.Updating || engine is Engine.State.Starting
                FilledTonalButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            val msg = try {
                                if (Engine.update()) "Engine updated to ${Engine.version.value}" else "Already up to date"
                            } catch (e: Exception) {
                                "Update failed: ${e.message?.take(120)}"
                            }
                            snackbar.showSnackbar(msg)
                        }
                    },
                ) {
                    if (engine is Engine.State.Updating) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.SystemUpdateAlt, null, Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Update")
                }
            }
            Text(
                "Sites change all the time. If a download breaks, update the engine first.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            SwitchRow("Update automatically", "Check once a day when the app opens", s.autoUpdate, { v -> Settings.update { it.copy(autoUpdate = v) } })
            SwitchRow("Nightly builds", "Newest fixes first, slightly less tested", s.nightly, { v -> Settings.update { it.copy(nightly = v) } })
        }

        Group("About") {
            Text("Video Downloader ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Built with yt-dlp and FFmpeg. Download only for your own personal use, and respect creators and each site's terms.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (editArgs) {
        var text by remember { mutableStateOf(s.extraArgs) }
        AlertDialog(
            onDismissRequest = { editArgs = false },
            title = { Text("Extra yt-dlp options") },
            text = {
                Column {
                    Text(
                        "Added to every download. Leave empty if you're not sure.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("--limit-rate 2M") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { Settings.update { it.copy(extraArgs = text.trim()) }; editArgs = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editArgs = false }) { Text("Cancel") } },
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out of all sites?") },
            text = { Text("Removes every saved login from this app.") },
            confirmButton = {
                TextButton(onClick = {
                    CookieStore.clear(context)
                    signedIn = emptySet()
                    confirmSignOut = false
                }) { Text("Sign out") }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    SectionLabel(title, Modifier.padding(top = 12.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            content()
        }
    }
}

@Composable
private fun ClickRow(title: String, subtitle: String?, onClick: () -> Unit, signedIn: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (signedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
        if (signedIn) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
        else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
