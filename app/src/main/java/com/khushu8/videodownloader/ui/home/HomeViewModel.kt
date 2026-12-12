package com.khushu8.videodownloader.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khushu8.videodownloader.data.AppSettings
import com.khushu8.videodownloader.data.Settings
import com.khushu8.videodownloader.download.Downloads
import com.khushu8.videodownloader.engine.DownloadRequest
import com.khushu8.videodownloader.engine.Engine
import com.khushu8.videodownloader.engine.MediaInfo
import com.khushu8.videodownloader.engine.Mode
import com.khushu8.videodownloader.engine.OutputText
import com.khushu8.videodownloader.engine.Quality
import com.khushu8.videodownloader.engine.SubLang
import com.khushu8.videodownloader.ui.components.extractUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface FetchState {
    data object Idle : FetchState
    data object Loading : FetchState
    data class Error(val message: String) : FetchState
    data class Loaded(val info: MediaInfo) : FetchState
}

class HomeViewModel : ViewModel() {

    private val _url = MutableStateFlow("")
    val url: StateFlow<String> = _url.asStateFlow()

    private val _fetch = MutableStateFlow<FetchState>(FetchState.Idle)
    val fetch: StateFlow<FetchState> = _fetch.asStateFlow()

    private val _playlist = MutableStateFlow(false)
    val playlist: StateFlow<Boolean> = _playlist.asStateFlow()

    private var fetchJob: Job? = null
    private var fetchProcessId: String? = null

    fun onUrlChange(value: String) {
        _url.value = value
        val loaded = (_fetch.value as? FetchState.Loaded)?.info?.url
        if (loaded != value.trim()) {
            cancelFetch()
            _fetch.value = FetchState.Idle
        }
    }

    /** A link arrived from the share sheet or the paste button: look it up straight away. */
    fun onLinkReceived(text: String) {
        val link = extractUrl(text) ?: run {
            _url.value = text.trim()
            _fetch.value = FetchState.Error("That doesn't look like a link. Copy the video's link and paste it here.")
            return
        }
        _url.value = link
        _playlist.value = false
        fetch()
    }

    fun clear() {
        cancelFetch()
        _url.value = ""
        _playlist.value = false
        _fetch.value = FetchState.Idle
    }

    fun fetch() {
        val link = extractUrl(_url.value) ?: run {
            _fetch.value = FetchState.Error("That doesn't look like a link. Copy the video's link and paste it here.")
            return
        }
        _url.value = link
        cancelFetch()
        val pid = UUID.randomUUID().toString()
        fetchProcessId = pid
        _fetch.value = FetchState.Loading
        val wholePlaylist = _playlist.value
        fetchJob = viewModelScope.launch {
            _fetch.value = try {
                FetchState.Loaded(Engine.fetchInfo(link, wholePlaylist, pid))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (fetchProcessId != pid) return@launch
                FetchState.Error(OutputText.humanizeError(e.message ?: e.toString()))
            }
        }
    }

    fun cancelFetch() {
        fetchProcessId?.let(Engine::cancel)
        fetchProcessId = null
        fetchJob?.cancel()
        fetchJob = null
        if (_fetch.value is FetchState.Loading) _fetch.value = FetchState.Idle
    }

    fun setWholePlaylist(on: Boolean) {
        if (_playlist.value == on) return
        _playlist.value = on
        fetch()
    }

    /** Queues the download with the current choices. Returns the label shown to the user. */
    fun download(): String? {
        val info = (_fetch.value as? FetchState.Loaded)?.info ?: return null
        val s = Settings.current
        val quality = selectedQuality(info, s)
        val sub = selectedSubtitle(info, s)
        val isPlaylist = info.isPlaylist
        val request = DownloadRequest(
            url = info.url,
            title = info.title,
            thumbnail = info.thumbnail,
            mode = effectiveMode(info, s),
            container = s.container,
            maxRes = quality?.maxRes ?: 0,
            resLabel = quality?.label.orEmpty(),
            h264 = s.h264,
            audioFormat = s.audioFormat,
            audioBitrate = s.audioBitrate,
            subtitles = s.subtitles && (sub != null || isPlaylist),
            subLang = sub?.code ?: s.subLang,
            subFormat = s.subFormat,
            subMode = s.subMode,
            imageFormat = s.imageFormat,
            embedCover = s.embedCover,
            squareCover = s.squareCover,
            embedMetadata = s.embedMetadata,
            playlist = isPlaylist,
            playlistTitle = if (isPlaylist) info.title else null,
            sponsorBlock = s.sponsorBlock && info.site == "YouTube",
            extraArgs = s.extraArgs,
        )
        Downloads.enqueue(request)
        return request.label
    }

    override fun onCleared() {
        cancelFetch()
    }

    companion object {
        /** Qualities offered when we can't see the formats (e.g. playlists). */
        val GENERIC_QUALITIES = listOf(2160, 1440, 1080, 720, 480, 360).map {
            Quality(if (it == 2160) "4K" else "${it}p", it, null)
        }

        fun qualitiesFor(info: MediaInfo): List<Quality> =
            if (info.qualities.isEmpty() && info.isPlaylist) GENERIC_QUALITIES else info.qualities

        /** The chip that matches the remembered preference: same or the next lower quality. 0 = Best. */
        fun selectedQuality(info: MediaInfo, s: AppSettings): Quality? {
            if (s.maxRes <= 0) return null
            val list = qualitiesFor(info)
            if (list.isEmpty()) return null
            return list.firstOrNull { it.maxRes <= s.maxRes + 16 } ?: list.last()
        }

        fun selectedSubtitle(info: MediaInfo, s: AppSettings): SubLang? {
            val subs = info.subtitles
            return subs.firstOrNull { it.code == s.subLang }
                ?: subs.firstOrNull { it.code.substringBefore('-') == s.subLang.substringBefore('-') && !it.auto }
                ?: subs.firstOrNull { it.code.substringBefore('-') == s.subLang.substringBefore('-') }
                ?: subs.firstOrNull { !it.auto }
                ?: subs.firstOrNull()
        }

        /** The tab the screen shows and the download uses: the saved mode, unless this link can't do it. */
        fun effectiveMode(info: MediaInfo, s: AppSettings): Mode =
            if (modeEnabled(info, s.mode)) s.mode else Mode.VIDEO

        fun modeEnabled(info: MediaInfo, mode: Mode): Boolean =
            mode != Mode.SUBTITLES || info.subtitles.isNotEmpty() || info.isPlaylist
    }
}
