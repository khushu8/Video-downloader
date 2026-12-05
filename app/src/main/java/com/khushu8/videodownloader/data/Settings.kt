package com.khushu8.videodownloader.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.khushu8.videodownloader.engine.Mode
import com.khushu8.videodownloader.engine.SubtitleMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** All user preferences. Last-used download choices are remembered here too. */
@Serializable
data class AppSettings(
    // Appearance
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val pureBlack: Boolean = false,

    // Last used choices on the home screen
    val mode: Mode = Mode.VIDEO,
    val container: String = "mp4",
    val maxRes: Int = 1080,
    val h264: Boolean = false,
    val audioFormat: String = "mp3",
    val audioBitrate: Int = 320,
    val subtitles: Boolean = false,
    val subLang: String = "en",
    val subFormat: String = "srt",
    val imageFormat: String = "jpg",

    // Download behaviour
    val subMode: SubtitleMode = SubtitleMode.EMBED,
    val embedCover: Boolean = true,
    val squareCover: Boolean = true,
    val embedMetadata: Boolean = true,
    val sponsorBlock: Boolean = false,
    val extraArgs: String = "",
    val useCookies: Boolean = true,

    // Engine
    val autoUpdate: Boolean = true,
    val nightly: Boolean = false,
    val lastUpdateCheck: Long = 0,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

object Settings {
    private val KEY = stringPreferencesKey("settings_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AppSettings())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val current: AppSettings get() = _state.value

    private lateinit var app: Context

    /** Loads settings synchronously-ish at startup so the first frame uses the right theme. */
    suspend fun load(context: Context) {
        app = context.applicationContext
        val prefs = app.dataStore.data.first()
        _state.value = prefs[KEY]?.let {
            runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull()
        } ?: AppSettings()
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        _state.update(transform)
        val snapshot = _state.value
        scope.launch {
            app.dataStore.edit { it[KEY] = json.encodeToString(AppSettings.serializer(), snapshot) }
        }
    }
}
