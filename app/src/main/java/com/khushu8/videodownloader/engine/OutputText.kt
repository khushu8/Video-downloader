package com.khushu8.videodownloader.engine

/** Reads yt-dlp's console output: progress lines in, friendly status and error text out. */
object OutputText {

    private val PERCENT = Regex("""\[download]\s+(\d+(?:\.\d+)?)%""")
    private val SPEED = Regex("""at\s+(~?\s*[\d.]+\s*[KMGT]?i?B/s)""")
    private val ITEM = Regex("""\[download] Downloading item (\d+) of (\d+)""")

    data class Progress(val fraction: Float?, val stage: String?, val speed: String?, val item: String?)

    fun parse(line: String): Progress {
        val l = line.trim()
        val percent = PERCENT.find(l)?.groupValues?.get(1)?.toFloatOrNull()
        val speed = SPEED.find(l)?.groupValues?.get(1)?.replace(" ", "")
        val item = ITEM.find(l)?.let { "${it.groupValues[1]} of ${it.groupValues[2]}" }
        val stage = when {
            percent != null -> "Downloading"
            l.startsWith("[info]") || l.startsWith("[youtube]") || l.startsWith("[instagram]") -> "Preparing"
            l.startsWith("[Merger]") -> "Merging video and audio"
            l.startsWith("[ExtractAudio]") -> "Converting audio"
            l.startsWith("[VideoRemuxer]") || l.startsWith("[VideoConvertor]") -> "Finishing video"
            l.startsWith("[EmbedSubtitle]") -> "Adding subtitles"
            l.startsWith("[SubtitlesConvertor]") -> "Converting subtitles"
            l.startsWith("[ThumbnailsConvertor]") || l.startsWith("[EmbedThumbnail]") -> "Adding cover art"
            l.startsWith("[Metadata]") -> "Writing tags"
            l.startsWith("[SponsorBlock]") || l.startsWith("[ModifyChapters]") -> "Removing sponsor segments"
            l.startsWith("[FixupM3u8]") || l.startsWith("[Fixup") -> "Fixing up file"
            else -> null
        }
        return Progress(percent?.let { (it / 100f).coerceIn(0f, 1f) }, stage, speed, item)
    }

    /** Turns raw yt-dlp error output into one short sentence plus a hint. */
    fun humanizeError(raw: String?): String {
        val text = raw.orEmpty()
        val errorLine = text.lineSequence()
            .map { it.trim() }
            .lastOrNull { it.startsWith("ERROR:") }
            ?.removePrefix("ERROR:")
            ?.trim()
            ?.replace(Regex("""^\[[^\]]+]\s*[\w-]*:\s*"""), "")
            ?: text.lineSequence().map { it.trim() }.lastOrNull { it.isNotEmpty() }
            ?: "Something went wrong"
        val lower = text.lowercase()
        val hint = when {
            "unsupported url" in lower -> "This link isn't supported. Check that it opens a video page."
            "sign in to confirm" in lower || "not a bot" in lower ->
                "YouTube is asking for a bot check. Update the engine in Settings and try again in a few minutes."
            "login required" in lower || "rate-limit" in lower || "rate limit" in lower ||
                "cookies" in lower || "log in" in lower || "logged-in" in lower ->
                "This site wants you signed in. Go to Settings → Accounts, sign in, then try again."
            "private" in lower -> "This video is private."
            "unable to resolve host" in lower || "temporary failure in name resolution" in lower ||
                "network is unreachable" in lower || "connection reset" in lower ->
                "No internet connection. Check your Wi-Fi or mobile data."
            "http error 403" in lower -> "The site refused the download. Updating the engine in Settings usually fixes this."
            "no space left" in lower -> "Your phone is out of storage space."
            "requested format is not available" in lower -> "That quality isn't available. Pick another one."
            "there's no video" in lower || "no video formats" in lower -> "No video was found at this link."
            else -> null
        }
        val first = errorLine.take(300)
        return if (hint != null) "$hint\n\n$first" else first
    }
}
