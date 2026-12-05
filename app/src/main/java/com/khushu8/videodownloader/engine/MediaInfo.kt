package com.khushu8.videodownloader.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlin.math.abs

/** A selectable video quality, e.g. "1080p" (~85 MB). */
data class Quality(val label: String, val maxRes: Int, val approxBytes: Long?)

data class SubLang(val code: String, val name: String, val auto: Boolean)

/** What we learned about a link before downloading it. */
data class MediaInfo(
    val url: String,
    val title: String,
    val uploader: String?,
    val thumbnail: String?,
    val durationSec: Long?,
    val site: String?,
    val isPlaylist: Boolean,
    val playlistCount: Int,
    val qualities: List<Quality>,
    val bestAudioBytes: Long?,
    val subtitles: List<SubLang>,
) {
    val urlHasPlaylist: Boolean get() = Regex("[?&]list=").containsMatchIn(url)
}

object MediaInfoParser {

    private val json = Json { ignoreUnknownKeys = true }

    private val STANDARD = listOf(4320, 2160, 1440, 1080, 720, 480, 360, 240, 144)
    private val PREFERRED_AUTO_LANGS = listOf("en", "de", "hi", "es", "fr", "it", "pt", "ru", "tr", "ar", "ja", "ko")
    private val SITE_NAMES = mapOf(
        "youtube" to "YouTube", "youtubetab" to "YouTube", "instagram" to "Instagram",
        "instagramstory" to "Instagram", "facebook" to "Facebook", "facebookreel" to "Facebook",
        "tiktok" to "TikTok", "twitter" to "X", "reddit" to "Reddit", "vimeo" to "Vimeo",
        "dailymotion" to "Dailymotion", "twitch" to "Twitch", "soundcloud" to "SoundCloud",
        "pinterest" to "Pinterest", "threads" to "Threads", "generic" to "Web",
    )

    fun parse(url: String, rawJson: String): MediaInfo {
        // yt-dlp may print warnings before the JSON; start at the first '{'.
        val start = rawJson.indexOf('{')
        require(start >= 0) { "yt-dlp returned no information for this link" }
        val root = json.parseToJsonElement(rawJson.substring(start)).jsonObject

        val isPlaylist = root.str("_type") == "playlist"
        val entries = (root["entries"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

        val thumbnail = root.str("thumbnail")
            ?: bestThumbnail(root)
            ?: entries.firstOrNull()?.let { it.str("thumbnail") ?: bestThumbnail(it) }

        val formats = (root["formats"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            .filter { it.bool("has_drm") != true }

        val audioOnly = formats.filter { it.str("vcodec") == "none" && it.str("acodec").let { a -> a != null && a != "none" } }
        val bestAudioBytes = audioOnly.mapNotNull { it.size() }.maxOrNull()

        return MediaInfo(
            url = url,
            title = root.str("title") ?: root.str("fulltitle") ?: root.str("id") ?: "Untitled",
            uploader = root.str("uploader") ?: root.str("channel") ?: root.str("uploader_id"),
            thumbnail = thumbnail,
            durationSec = root.num("duration")?.toLong(),
            site = siteName(root.str("extractor_key") ?: root.str("ie_key") ?: root.str("extractor")),
            isPlaylist = isPlaylist,
            playlistCount = root.num("playlist_count")?.toInt() ?: entries.size,
            qualities = qualities(formats, bestAudioBytes),
            bestAudioBytes = bestAudioBytes,
            subtitles = subtitles(root),
        )
    }

    private fun qualities(formats: List<JsonObject>, bestAudioBytes: Long?): List<Quality> {
        data class V(val shortSide: Int, val bytes: Long?, val hasAudio: Boolean)

        val videos = formats.mapNotNull { f ->
            val vcodec = f.str("vcodec")
            if (vcodec == "none") return@mapNotNull null
            val w = f.num("width")?.toInt() ?: 0
            val h = f.num("height")?.toInt() ?: 0
            val short = when {
                w > 0 && h > 0 -> minOf(w, h)
                h > 0 -> h
                else -> return@mapNotNull null
            }
            val acodec = f.str("acodec")
            V(short, f.size(), acodec != null && acodec != "none")
        }
        if (videos.isEmpty()) return emptyList()

        return videos
            .groupBy { v -> STANDARD.minBy { abs(it - v.shortSide) } }
            .map { (bucket, group) ->
                val actual = group.maxOf { it.shortSide }
                val label = when {
                    abs(actual - bucket) <= 16 && bucket == 2160 -> "4K"
                    abs(actual - bucket) <= 16 && bucket == 4320 -> "8K"
                    abs(actual - bucket) <= 16 -> "${bucket}p"
                    else -> "${actual}p"
                }
                val biggest = group.filter { it.bytes != null }.maxByOrNull { it.bytes!! }
                val bytes = biggest?.let { v -> v.bytes!! + if (v.hasAudio) 0 else (bestAudioBytes ?: 0) }
                Quality(label, actual, bytes)
            }
            .sortedByDescending { it.maxRes }
    }

    private fun subtitles(root: JsonObject): List<SubLang> {
        val manual = (root["subtitles"] as? JsonObject).orEmpty()
            .filterKeys { it != "live_chat" }
            .map { (code, list) -> SubLang(code, langName(code, list), auto = false) }
        val manualCodes = manual.map { it.code }.toSet()
        val autoAll = (root["automatic_captions"] as? JsonObject).orEmpty()
        val auto = autoAll
            .filterKeys { code -> code !in manualCodes && (code.endsWith("-orig") || code in PREFERRED_AUTO_LANGS) }
            .map { (code, list) -> SubLang(code, langName(code, list), auto = true) }
            .sortedBy { s -> if (s.code.endsWith("-orig")) -1 else PREFERRED_AUTO_LANGS.indexOf(s.code) }
        return manual + auto
    }

    private fun langName(code: String, list: JsonElement): String {
        val name = (list as? JsonArray)?.firstOrNull()?.let { (it as? JsonObject)?.str("name") }
        return name?.takeIf { it.isNotBlank() } ?: code
    }

    private fun bestThumbnail(obj: JsonObject): String? =
        (obj["thumbnails"] as? JsonArray)?.mapNotNull { (it as? JsonObject)?.str("url") }?.lastOrNull()

    private fun siteName(key: String?): String? {
        if (key == null) return null
        return SITE_NAMES[key.lowercase()] ?: key.removeSuffix("IE")
    }

    private fun JsonObject.size(): Long? = num("filesize")?.toLong() ?: num("filesize_approx")?.toLong()

    private fun JsonObject.str(key: String): String? {
        val v = this[key]
        return if (v is JsonPrimitive && v !is JsonNull && v.isString) v.content else null
    }

    private fun JsonObject.num(key: String): Double? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.doubleOrNull

    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.booleanOrNull
}
