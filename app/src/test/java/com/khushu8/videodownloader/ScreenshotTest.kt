package com.khushu8.videodownloader

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.khushu8.videodownloader.data.AppSettings
import com.khushu8.videodownloader.data.Settings
import com.khushu8.videodownloader.data.ThemeMode
import com.khushu8.videodownloader.download.ActiveTask
import com.khushu8.videodownloader.download.Downloads
import com.khushu8.videodownloader.download.HistoryItem
import com.khushu8.videodownloader.download.TaskState
import com.khushu8.videodownloader.engine.DownloadRequest
import com.khushu8.videodownloader.engine.Engine
import com.khushu8.videodownloader.engine.MediaInfo
import com.khushu8.videodownloader.engine.Mode
import com.khushu8.videodownloader.engine.Quality
import com.khushu8.videodownloader.engine.SubLang
import com.khushu8.videodownloader.ui.AppRoot
import com.khushu8.videodownloader.ui.Tab
import com.khushu8.videodownloader.ui.home.FetchState
import com.khushu8.videodownloader.ui.home.HomeViewModel
import com.khushu8.videodownloader.ui.theme.VideoDownloaderTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the main screens to PNG for a visual check. Skipped unless VD_SCREENSHOTS=<output dir> is set.
 * Size matches a Samsung Galaxy S24 Ultra at its default display size.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi", application = Application::class)
class ScreenshotTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val outDir = System.getenv("VD_SCREENSHOTS")

    @Suppress("UNCHECKED_CAST")
    private fun <T> setFlow(owner: Any, cls: Class<*>, field: String, value: T) {
        val f = cls.getDeclaredField(field).apply { isAccessible = true }
        (f.get(owner) as MutableStateFlow<T>).value = value
    }

    private fun thumbnail(name: String, c1: Int, c2: Int): String {
        val bmp = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawRect(0f, 0f, 640f, 360f, Paint().apply { shader = LinearGradient(0f, 0f, 640f, 360f, c1, c2, Shader.TileMode.CLAMP) })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF }
        canvas.drawCircle(470f, 150f, 110f, p)
        canvas.drawCircle(180f, 260f, 70f, p)
        val f = File(System.getProperty("java.io.tmpdir"), "$name.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return "file://${f.absolutePath}"
    }

    private fun sampleInfo(thumb: String) = MediaInfo(
        url = "https://youtu.be/dQw4w9WgXcQ",
        title = "Lo-fi Beats to Study & Relax — Autumn Mix 2026",
        uploader = "Chillhop Café",
        thumbnail = thumb,
        durationSec = 3725,
        site = "YouTube",
        isPlaylist = false,
        playlistCount = 0,
        qualities = listOf(
            Quality("4K", 2160, 1_240_000_000), Quality("1440p", 1440, 690_000_000), Quality("1080p", 1080, 412_000_000),
            Quality("720p", 720, 205_000_000), Quality("480p", 480, 98_000_000), Quality("360p", 360, 61_000_000),
        ),
        bestAudioBytes = 58_000_000,
        subtitles = listOf(SubLang("en", "English", false), SubLang("en-orig", "English (Original)", true), SubLang("de", "German", true)),
    )

    private fun shoot(name: String, settings: AppSettings, tab: Tab, prepare: (HomeViewModel) -> Unit = {}) {
        assumeTrue(outDir != null)
        setFlow(Settings, Settings::class.java, "_state", settings)
        setFlow(Engine, Engine::class.java, "_state", Engine.State.Ready)
        setFlow(Engine, Engine::class.java, "_version", "2026.11.23")
        val vm = HomeViewModel()
        prepare(vm)
        compose.setContent {
            VideoDownloaderTheme(settings) { AppRoot(vm, 0, 0, initialTab = tab) }
        }
        repeat(30) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(40)
            compose.waitForIdle()
        }
        val root = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { root.draw(Canvas(bmp)) }
        File(outDir!!).mkdirs()
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun homeIdle() = shoot("1_home_idle", AppSettings(dynamicColor = false), Tab.HOME)

    @Test fun homeVideo() = shoot("2_home_video", AppSettings(dynamicColor = false, maxRes = 1080, subtitles = true), Tab.HOME) { vm ->
        setFlow(vm, HomeViewModel::class.java, "_url", "https://youtu.be/dQw4w9WgXcQ")
        setFlow(vm, HomeViewModel::class.java, "_fetch", FetchState.Loaded(sampleInfo(thumbnail("t1", 0xFF2B1B5A.toInt(), 0xFFFF7A59.toInt()))))
    }

    @Test fun homeAudioDark() = shoot(
        "3_home_audio_dark",
        AppSettings(dynamicColor = false, theme = ThemeMode.DARK, pureBlack = true, mode = Mode.AUDIO, audioFormat = "mp3", audioBitrate = 320),
        Tab.HOME,
    ) { vm ->
        setFlow(vm, HomeViewModel::class.java, "_url", "https://youtu.be/dQw4w9WgXcQ")
        setFlow(vm, HomeViewModel::class.java, "_fetch", FetchState.Loaded(sampleInfo(thumbnail("t2", 0xFF0F3D3E.toInt(), 0xFF8E44AD.toInt()))))
    }

    @Test fun downloadsDark() {
        val t1 = thumbnail("t3", 0xFF1E3C72.toInt(), 0xFF2A5298.toInt())
        val t2 = thumbnail("t4", 0xFFFF5F6D.toInt(), 0xFFFFC371.toInt())
        val now = System.currentTimeMillis()
        setFlow(Downloads, Downloads::class.java, "_active", linkedMapOf(
            "a" to ActiveTask("a", DownloadRequest("u", "Sunset drive — synthwave mix", t1, maxRes = 1080, resLabel = "1080p"),
                TaskState.RUNNING, 0.62f, "Downloading", "4.8MiB/s", 41),
            "b" to ActiveTask("b", DownloadRequest("u", "Private reel", null, mode = Mode.VIDEO),
                TaskState.FAILED, error = "This site wants you signed in. Go to Settings → Accounts, sign in, then try again."),
        ))
        setFlow(Downloads, Downloads::class.java, "_history", listOf(
            HistoryItem("1", "Golden hour in Lisbon (4K)", "Golden hour.mp4", "content://x/1", "video/mp4", 412_000_000, t2, "u", "MP4 · 4K", now - 3_600_000),
            HistoryItem("2", "Lo-fi Beats to Study & Relax", "Lo-fi.mp3", "content://x/2", "audio/mpeg", 9_400_000, t1, "u", "MP3 · 320 kbps", now - 86_400_000),
            HistoryItem("3", "Cooking reel", "reel.mp4", "content://x/3", "video/mp4", 18_300_000, null, "u", "MP4 · 720p", now - 3 * 86_400_000),
        ))
        shoot("4_downloads_dark", AppSettings(dynamicColor = false, theme = ThemeMode.DARK), Tab.DOWNLOADS)
    }

    @Test fun settings() = shoot("5_settings", AppSettings(dynamicColor = false), Tab.SETTINGS)
}
