package com.khushu8.videodownloader

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khushu8.videodownloader.data.Settings
import com.khushu8.videodownloader.ui.AppRoot
import com.khushu8.videodownloader.ui.home.HomeViewModel
import com.khushu8.videodownloader.ui.theme.VideoDownloaderTheme
import com.khushu8.videodownloader.ui.theme.isAppInDarkTheme

class MainActivity : ComponentActivity() {

    private val homeVm: HomeViewModel by viewModels()
    private var showDownloads by mutableIntStateOf(0)
    private var showHome by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val settings by Settings.state.collectAsStateWithLifecycle()
            val dark = isAppInDarkTheme(settings)
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose { }
            }
            VideoDownloaderTheme(settings) {
                AppRoot(homeVm, showDownloads, showHome)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when {
            intent.getBooleanExtra(EXTRA_OPEN_DOWNLOADS, false) -> showDownloads++
            intent.action == Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
                showHome++
                homeVm.onLinkReceived(text)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_DOWNLOADS = "open_downloads"
    }
}
