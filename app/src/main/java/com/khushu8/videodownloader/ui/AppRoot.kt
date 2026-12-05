package com.khushu8.videodownloader.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khushu8.videodownloader.data.LoginSite
import com.khushu8.videodownloader.download.Downloads
import com.khushu8.videodownloader.download.TaskState
import com.khushu8.videodownloader.ui.cookies.SignInScreen
import com.khushu8.videodownloader.ui.downloads.DownloadsScreen
import com.khushu8.videodownloader.ui.home.HomeScreen
import com.khushu8.videodownloader.ui.home.HomeViewModel
import com.khushu8.videodownloader.ui.settings.SettingsScreen

enum class Tab(val label: String, val selected: ImageVector, val unselected: ImageVector) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    DOWNLOADS("Downloads", Icons.Rounded.Download, Icons.Outlined.Download),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

@Composable
fun AppRoot(homeVm: HomeViewModel, showDownloadsSignal: Int, showHomeSignal: Int, initialTab: Tab = Tab.HOME) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var signInSite by remember { mutableStateOf<LoginSite?>(null) }
    var signInRefresh by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val active by Downloads.active.collectAsStateWithLifecycle()
    val running = active.values.count { it.state != TaskState.FAILED }

    LaunchedEffect(showDownloadsSignal) { if (showDownloadsSignal > 0) { signInSite = null; tab = Tab.DOWNLOADS } }
    LaunchedEffect(showHomeSignal) { if (showHomeSignal > 0) { signInSite = null; tab = Tab.HOME } }

    signInSite?.let { site ->
        SignInScreen(site) {
            signInSite = null
            signInRefresh++
        }
        return
    }

    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        label = { Text(t.label) },
                        icon = {
                            BadgedBox(badge = {
                                if (t == Tab.DOWNLOADS && running > 0) Badge { Text("$running") }
                            }) {
                                Icon(if (tab == t) t.selected else t.unselected, t.label)
                            }
                        },
                    )
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tabs",
        ) { current ->
            when (current) {
                Tab.HOME -> HomeScreen(homeVm, padding, snackbar, onOpenDownloads = { tab = Tab.DOWNLOADS })
                Tab.DOWNLOADS -> DownloadsScreen(padding)
                Tab.SETTINGS -> SettingsScreen(padding, snackbar, onSignIn = { signInSite = it }, signInRefresh = signInRefresh)
            }
        }
    }
}
