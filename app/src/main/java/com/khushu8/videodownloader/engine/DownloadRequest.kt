package com.khushu8.videodownloader.engine

import kotlinx.serialization.Serializable

/** What the user wants to get out of a link. */
@Serializable
enum class Mode { VIDEO, AUDIO, SUBTITLES, THUMBNAIL }

/** How subtitles are delivered when downloading a video. */
@Serializable
enum class SubtitleMode { EMBED, FILE, BOTH }

/**
 * Everything needed to run one download. Stored as JSON inside the WorkManager job,
 * so it survives the app being closed.
 */
@Serializable
data class DownloadRequest(
    val url: String,
    val title: String = "",
    val thumbnail: String? = null,
    val mode: Mode = Mode.VIDEO,
    /** Video container: mp4, mkv, webm, mov. */
    val container: String = "mp4",
    /** Highest resolution wanted, measured on the short side (1080 = 1080p). 0 = best available. */
    val maxRes: Int = 0,
    val resLabel: String = "",
    /** Prefer H.264 so the file plays everywhere (WhatsApp, old TVs, editors). */
    val h264: Boolean = false,
    /** Audio format: mp3, m4a, opus, flac, wav, ogg. */
    val audioFormat: String = "mp3",
    /** Audio bitrate in kbps for lossy formats. 0 = best quality VBR. */
    val audioBitrate: Int = 320,
    val subtitles: Boolean = false,
    val subLang: String = "en",
    /** Subtitle file format for subtitle-only downloads: srt, vtt, ass, lrc. */
    val subFormat: String = "srt",
    val subMode: SubtitleMode = SubtitleMode.EMBED,
    /** Image format for thumbnail downloads: jpg, png, webp. */
    val imageFormat: String = "jpg",
    val embedCover: Boolean = true,
    val squareCover: Boolean = true,
    val embedMetadata: Boolean = true,
    val playlist: Boolean = false,
    val playlistTitle: String? = null,
    val sponsorBlock: Boolean = false,
    val extraArgs: String = "",
) {
    /** Short human label, e.g. "MP4 · 1080p" or "MP3 · 320 kbps". */
    val label: String
        get() = when (mode) {
            Mode.VIDEO -> buildString {
                append(container.uppercase())
                append(" · ")
                append(if (maxRes > 0) resLabel.ifBlank { "${maxRes}p" } else "Best")
                if (h264) append(" · H.264")
            }
            Mode.AUDIO -> buildString {
                append(audioFormat.uppercase())
                if (audioFormat !in YtDlpArgs.LOSSLESS_AUDIO) {
                    append(" · ")
                    append(if (audioBitrate > 0) "$audioBitrate kbps" else "Best")
                }
            }
            Mode.SUBTITLES -> "Subtitles · ${subLang.uppercase()} · ${subFormat.uppercase()}"
            Mode.THUMBNAIL -> "Thumbnail · ${imageFormat.uppercase()}"
        }
}
