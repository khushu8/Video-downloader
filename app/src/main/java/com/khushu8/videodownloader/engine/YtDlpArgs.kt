package com.khushu8.videodownloader.engine

/**
 * Turns a [DownloadRequest] into yt-dlp command-line arguments (the URL itself is passed separately).
 * Pure Kotlin so it can be unit-tested on the desktop.
 */
object YtDlpArgs {

    val VIDEO_CONTAINERS = listOf("mp4", "mkv", "webm", "mov")
    val AUDIO_FORMATS = listOf("mp3", "m4a", "opus", "flac", "wav", "ogg")
    val AUDIO_BITRATES = listOf(320, 256, 192, 128, 96)
    val SUB_FORMATS = listOf("srt", "vtt", "ass", "lrc")
    val IMAGE_FORMATS = listOf("jpg", "png", "webp")

    val LOSSLESS_AUDIO = setOf("flac", "wav")

    /** Audio formats that can carry cover art (yt-dlp uses FFmpeg or mutagen, both are bundled). */
    val COVER_ART_AUDIO = setOf("mp3", "m4a", "opus", "flac", "ogg")

    /** File extensions of subtitle files yt-dlp may leave next to a video. */
    val SUBTITLE_EXTENSIONS = setOf("srt", "vtt", "ass", "ssa", "lrc", "ttml", "srv1", "srv2", "srv3", "json3")

    /**
     * Crops the cover to a square, like an album cover. Passed to FFmpeg through yt-dlp.
     * It only runs when the thumbnail is converted, so square covers are converted to PNG
     * (site thumbnails are JPG or WebP, never PNG, so the conversion always happens).
     */
    private const val SQUARE_CROP =
        "ThumbnailsConvertor+ffmpeg_o:-vf crop=\"'if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)'\""

    fun build(request: DownloadRequest, outputDir: String, cookieFile: String? = null): List<String> {
        val args = mutableListOf<String>()

        val name = if (request.playlist) {
            "%(playlist_index)03d - %(title).120B.%(ext)s"
        } else {
            "%(title).150B.%(ext)s"
        }
        args += listOf("-o", "$outputDir/$name")
        args += "--no-mtime"
        args += if (request.playlist) "--yes-playlist" else "--no-playlist"
        args += listOf("--concurrent-fragments", "4", "--retries", "10", "--fragment-retries", "10")
        if (cookieFile != null) args += listOf("--cookies", cookieFile)

        when (request.mode) {
            Mode.VIDEO -> video(request, args)
            Mode.AUDIO -> audio(request, args)
            Mode.SUBTITLES -> {
                args += listOf(
                    "--skip-download", "--write-subs", "--write-auto-subs",
                    "--sub-langs", request.subLang,
                    "--convert-subs", request.subFormat,
                )
            }
            Mode.THUMBNAIL -> {
                args += listOf("--skip-download", "--write-thumbnail", "--convert-thumbnails", request.imageFormat)
            }
        }

        if (request.sponsorBlock && (request.mode == Mode.VIDEO || request.mode == Mode.AUDIO)) {
            args += listOf("--sponsorblock-remove", "sponsor,selfpromo,interaction")
        }
        args += splitArgs(request.extraArgs)
        return args
    }

    private fun video(r: DownloadRequest, args: MutableList<String>) {
        val sort = buildList {
            // MOV is for editing apps, which expect H.264.
            if (r.h264 || r.container == "mov") add("vcodec:h264")
            if (r.maxRes > 0) add("res:${r.maxRes}")
            when (r.container) {
                "mp4", "mov" -> add("ext:mp4:m4a")
                "webm" -> add("ext:webm:webm")
            }
        }
        args += listOf("-f", "bv*+ba/b")
        if (sort.isNotEmpty()) args += listOf("-S", sort.joinToString(","))
        // WebM only holds VP9/AV1 + Opus. Sites that only offer H.264 (Instagram, Facebook) fall back to MP4.
        args += listOf("--merge-output-format", if (r.container == "webm") "webm/mp4" else r.container)
        // WebM can only hold VP8/VP9/AV1, so re-muxing an H.264 source into it would fail.
        if (r.container != "webm") args += listOf("--remux-video", r.container)
        if (r.embedMetadata) args += listOf("--embed-metadata", "--embed-chapters")

        if (r.subtitles) {
            args += listOf("--write-subs", "--write-auto-subs", "--sub-langs", r.subLang)
            val keepFile = r.subMode != SubtitleMode.EMBED
            if (r.subMode != SubtitleMode.FILE) args += "--embed-subs"
            if (keepFile && r.container != "webm") args += listOf("--convert-subs", "srt")
        }
    }

    private fun audio(r: DownloadRequest, args: MutableList<String>) {
        val format = r.audioFormat
        args += listOf(
            "-f",
            when (format) {
                "m4a" -> "ba[ext=m4a]/ba/b"
                "opus" -> "ba[acodec^=opus]/ba/b"
                else -> "ba/b"
            },
        )
        args += listOf("-x", "--audio-format", if (format == "ogg") "vorbis" else format)
        if (format !in LOSSLESS_AUDIO) {
            args += listOf("--audio-quality", if (r.audioBitrate > 0) "${r.audioBitrate}K" else "0")
        }
        if (r.embedMetadata) args += "--embed-metadata"
        if (r.embedCover && format in COVER_ART_AUDIO) {
            args += "--embed-thumbnail"
            if (r.squareCover) {
                args += listOf("--convert-thumbnails", "png", "--ppa", SQUARE_CROP)
            } else {
                args += listOf("--convert-thumbnails", "jpg")
            }
        }
    }

    /** Splits a user-typed argument string, honouring "double" and 'single' quotes. */
    fun splitArgs(input: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var hasToken = false
        for (c in input) {
            when {
                quote != null && c == quote -> quote = null
                quote != null -> current.append(c)
                c == '"' || c == '\'' -> { quote = c; hasToken = true }
                c.isWhitespace() -> {
                    if (hasToken) out += current.toString()
                    current.clear(); hasToken = false
                }
                else -> { current.append(c); hasToken = true }
            }
        }
        if (hasToken) out += current.toString()
        return out
    }
}
