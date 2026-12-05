package com.khushu8.videodownloader.engine

import android.content.Context
import com.khushu8.videodownloader.data.CookieStore
import com.khushu8.videodownloader.data.Settings
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.util.UUID

/** Owns the bundled yt-dlp + FFmpeg: start-up, updates and link lookups. */
object Engine {

    sealed interface State {
        data object Starting : State
        data object Ready : State
        data object Updating : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Starting)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _version = MutableStateFlow<String?>(null)
    val version: StateFlow<String?> = _version.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ready = CompletableDeferred<Unit>()
    private lateinit var app: Context

    fun start(context: Context) {
        app = context.applicationContext
        scope.launch {
            try {
                YoutubeDL.getInstance().init(app)
                FFmpeg.getInstance().init(app)
                _version.value = YoutubeDL.getInstance().version(app)
                _state.value = State.Ready
                ready.complete(Unit)
            } catch (t: Throwable) {
                _state.value = State.Failed(describe(t))
                ready.completeExceptionally(t)
                return@launch
            }
            autoUpdateIfDue()
        }
    }

    suspend fun awaitReady() = ready.await()

    /** Root cause in one line, e.g. "NoSuchMethodException: …" instead of a bare wrapper error. */
    private fun describe(t: Throwable): String {
        var root = t
        while (root.cause != null && root.cause !== root) root = root.cause!!
        return "${root.javaClass.simpleName}: ${root.message ?: ""}".trim().trimEnd(':')
    }

    /** Keeps yt-dlp fresh: sites like YouTube change often and old versions break. */
    private suspend fun autoUpdateIfDue() {
        val s = Settings.current
        val day = 24L * 60 * 60 * 1000
        if (!s.autoUpdate || System.currentTimeMillis() - s.lastUpdateCheck < day) return
        runCatching { update() }
    }

    /** Updates yt-dlp. Returns true if a new version was installed. */
    suspend fun update(): Boolean {
        awaitReady()
        _state.value = State.Updating
        try {
            val channel = if (Settings.current.nightly) YoutubeDL.UpdateChannel.NIGHTLY else YoutubeDL.UpdateChannel.STABLE
            val status = runInterruptible(Dispatchers.IO) { YoutubeDL.getInstance().updateYoutubeDL(app, channel) }
            _version.value = YoutubeDL.getInstance().version(app)
            Settings.update { it.copy(lastUpdateCheck = System.currentTimeMillis()) }
            return status == YoutubeDL.UpdateStatus.DONE
        } finally {
            _state.value = State.Ready
        }
    }

    /** Looks up title, thumbnail, qualities and subtitles for a link. */
    suspend fun fetchInfo(
        url: String,
        wholePlaylist: Boolean = false,
        processId: String = UUID.randomUUID().toString(),
    ): MediaInfo {
        awaitReady()
        val request = YoutubeDLRequest(url).apply {
            addOption("-J")
            addOption("--flat-playlist")
            addOption(if (wholePlaylist) "--yes-playlist" else "--no-playlist")
            addOption("--no-warnings")
            CookieStore.fileForDownload(app)?.let { addOption("--cookies", it) }
        }
        val response = runInterruptible(Dispatchers.IO) {
            YoutubeDL.getInstance().execute(request, processId)
        }
        return MediaInfoParser.parse(url, response.out)
    }

    fun cancel(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }
}
