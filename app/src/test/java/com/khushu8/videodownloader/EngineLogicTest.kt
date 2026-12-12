package com.khushu8.videodownloader

import com.khushu8.videodownloader.engine.DownloadRequest
import com.khushu8.videodownloader.engine.MediaInfoParser
import com.khushu8.videodownloader.engine.Mode
import com.khushu8.videodownloader.engine.OutputText
import com.khushu8.videodownloader.engine.SubtitleMode
import com.khushu8.videodownloader.engine.YtDlpArgs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EngineLogicTest {

    private val url = "https://www.youtube.com/watch?v=abc"

    private fun args(r: DownloadRequest) = YtDlpArgs.build(r, "/out")

    private fun List<String>.valueOf(flag: String): String? = indexOf(flag).takeIf { it >= 0 }?.let { getOrNull(it + 1) }

    @Test
    fun videoMp4At1080() {
        val a = args(DownloadRequest(url, mode = Mode.VIDEO, container = "mp4", maxRes = 1080))
        assertEquals("bv*+ba/b", a.valueOf("-f"))
        assertEquals("res:1080,ext:mp4:m4a", a.valueOf("-S"))
        assertEquals("mp4", a.valueOf("--merge-output-format"))
        assertEquals("mp4", a.valueOf("--remux-video"))
        assertTrue("--no-playlist" in a)
        assertEquals("/out/%(title).150B.%(ext)s", a.valueOf("-o"))
    }

    @Test
    fun videoBestWebmH264() {
        val a = args(DownloadRequest(url, container = "webm", maxRes = 0, h264 = true))
        assertEquals("vcodec:h264,ext:webm:webm", a.valueOf("-S"))
        assertEquals("webm/mp4", a.valueOf("--merge-output-format"))
        assertFalse("--remux-video" in a)
        val mov = args(DownloadRequest(url, container = "mov", maxRes = 720))
        assertEquals("vcodec:h264,res:720,ext:mp4:m4a", mov.valueOf("-S"))
    }

    @Test
    fun subtitleModes() {
        val embed = args(DownloadRequest(url, subtitles = true, subLang = "de", subMode = SubtitleMode.EMBED))
        assertTrue("--embed-subs" in embed && "--write-subs" in embed && "--write-auto-subs" in embed)
        assertEquals("de", embed.valueOf("--sub-langs"))
        assertFalse("--convert-subs" in embed)

        val file = args(DownloadRequest(url, subtitles = true, subMode = SubtitleMode.FILE))
        assertFalse("--embed-subs" in file)
        assertEquals("srt", file.valueOf("--convert-subs"))
    }

    @Test
    fun audioMp3WithSquareCover() {
        val a = args(DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "mp3", audioBitrate = 192))
        assertEquals("ba/b", a.valueOf("-f"))
        assertEquals("mp3", a.valueOf("--audio-format"))
        assertEquals("192K", a.valueOf("--audio-quality"))
        assertTrue("--embed-thumbnail" in a && "-x" in a)
        assertTrue(a.valueOf("--ppa")!!.startsWith("ThumbnailsConvertor+ffmpeg_o:"))
        assertEquals("png", a.valueOf("--convert-thumbnails"))
        val plain = args(DownloadRequest(url, mode = Mode.AUDIO, squareCover = false))
        assertEquals("jpg", plain.valueOf("--convert-thumbnails"))
        assertFalse("--ppa" in plain)
    }

    @Test
    fun audioLosslessAndOgg() {
        val flac = args(DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "flac"))
        assertFalse("--audio-quality" in flac)
        val wav = args(DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "wav"))
        assertFalse("--embed-thumbnail" in wav)
        val ogg = args(DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "ogg", audioBitrate = 0))
        assertEquals("vorbis", ogg.valueOf("--audio-format"))
        assertEquals("0", ogg.valueOf("--audio-quality"))
    }

    @Test
    fun subtitlesAndThumbnailOnly() {
        val s = args(DownloadRequest(url, mode = Mode.SUBTITLES, subLang = "en", subFormat = "lrc"))
        assertTrue("--skip-download" in s)
        assertEquals("lrc", s.valueOf("--convert-subs"))
        val t = args(DownloadRequest(url, mode = Mode.THUMBNAIL, imageFormat = "png"))
        assertEquals("png", t.valueOf("--convert-thumbnails"))
    }

    @Test
    fun playlistAndExtras() {
        val a = args(DownloadRequest(url, playlist = true, sponsorBlock = true, extraArgs = "--limit-rate 2M -o \"x y\""))
        assertTrue("--yes-playlist" in a)
        assertTrue(a.valueOf("-o")!!.contains("%(playlist_index)03d"))
        assertEquals("sponsor,selfpromo,interaction", a.valueOf("--sponsorblock-remove"))
        assertEquals(listOf("--limit-rate", "2M", "-o", "x y"), a.takeLast(4))
    }

    @Test
    fun splitArgsHandlesQuotes() {
        assertEquals(listOf("a", "b c", "", "d"), YtDlpArgs.splitArgs("a 'b c' \"\" d"))
        assertEquals(emptyList<String>(), YtDlpArgs.splitArgs("   "))
    }

    @Test
    fun savedSubsModeFallsBackToVideoWhenLinkHasNoSubtitles() {
        val info = MediaInfoParser.parse(url, """{"title":"Reel","formats":[{"vcodec":"avc1","acodec":"aac","width":720,"height":1280}]}""")
        val saved = com.khushu8.videodownloader.data.AppSettings(mode = Mode.SUBTITLES)
        assertEquals(Mode.VIDEO, com.khushu8.videodownloader.ui.home.HomeViewModel.effectiveMode(info, saved))
    }

    @Test
    fun labels() {
        assertEquals("MP4 · 1080p", DownloadRequest(url, maxRes = 1080, resLabel = "1080p").label)
        assertEquals("MKV · Best", DownloadRequest(url, container = "mkv").label)
        assertEquals("FLAC", DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "flac").label)
        assertEquals("MP3 · 320 kbps", DownloadRequest(url, mode = Mode.AUDIO).label)
    }

    @Test
    fun parsesVideoInfo() {
        val json = """
            WARNING: something
            {"_type":"video","id":"abc","title":"My Song","uploader":"Artist","duration":215.4,
             "extractor_key":"Youtube","thumbnail":"https://i.ytimg.com/vi/abc/maxresdefault.jpg",
             "formats":[
               {"format_id":"sb0","vcodec":"none","acodec":"none","ext":"mhtml"},
               {"format_id":"140","vcodec":"none","acodec":"mp4a.40.2","filesize":3500000},
               {"format_id":"251","vcodec":"none","acodec":"opus","filesize":3800000},
               {"format_id":"137","vcodec":"avc1","acodec":"none","width":1920,"height":1080,"filesize":40000000},
               {"format_id":"248","vcodec":"vp9","acodec":"none","width":1920,"height":1080,"filesize_approx":30000000},
               {"format_id":"313","vcodec":"vp9","acodec":"none","width":3840,"height":2160,"filesize":150000000},
               {"format_id":"18","vcodec":"avc1","acodec":"mp4a","width":640,"height":360,"filesize":9000000},
               {"format_id":"x","vcodec":"vp9","acodec":"none","width":1080,"height":1920,"has_drm":true}
             ],
             "subtitles":{"en":[{"ext":"vtt","name":"English"}],"live_chat":[{"ext":"json"}]},
             "automatic_captions":{"en":[{"name":"English"}],"de":[{"name":"German"}],"en-orig":[{"name":"English (Original)"}],"zu":[{"name":"Zulu"}]}
            }
        """.trimIndent()
        val info = MediaInfoParser.parse(url, json)
        assertEquals("My Song", info.title)
        assertEquals("Artist", info.uploader)
        assertEquals("YouTube", info.site)
        assertEquals(215L, info.durationSec)
        assertFalse(info.isPlaylist)
        assertEquals(listOf("4K", "1080p", "360p"), info.qualities.map { it.label })
        assertEquals(listOf(2160, 1080, 360), info.qualities.map { it.maxRes })
        assertEquals(40_000_000L + 3_800_000L, info.qualities[1].approxBytes)
        assertEquals(9_000_000L, info.qualities[2].approxBytes)
        assertEquals(listOf("en", "en-orig", "de"), info.subtitles.map { it.code })
        assertEquals("English", info.subtitles.first().name)
    }

    @Test
    fun parsesPortraitAndPlaylist() {
        val reel = MediaInfoParser.parse(
            "https://www.instagram.com/reel/x/",
            """{"title":"Reel","extractor_key":"Instagram","formats":[{"vcodec":"avc1","acodec":"aac","width":720,"height":1280}]}""",
        )
        assertEquals(listOf("720p"), reel.qualities.map { it.label })
        assertEquals("Instagram", reel.site)

        val list = MediaInfoParser.parse(
            "https://www.youtube.com/playlist?list=PL1",
            """{"_type":"playlist","title":"Mix","playlist_count":3,"extractor_key":"YoutubeTab",
               "entries":[{"title":"a","thumbnails":[{"url":"t1"},{"url":"t2"}]},{"title":"b"},{"title":"c"}]}""",
        )
        assertTrue(list.isPlaylist)
        assertEquals(3, list.playlistCount)
        assertEquals("t2", list.thumbnail)
        assertTrue(list.urlHasPlaylist)
        assertTrue(list.qualities.isEmpty())
    }

    @Test
    fun progressAndErrors() {
        val p = OutputText.parse("[download]  45.3% of ~ 120.33MiB at    2.35MiB/s ETA 00:41 (frag 12/80)")
        assertEquals(0.453f, p.fraction!!, 0.001f)
        assertEquals("2.35MiB/s", p.speed)
        assertEquals("Downloading", p.stage)
        assertEquals("3 of 20", OutputText.parse("[download] Downloading item 3 of 20").item)
        assertEquals("Merging video and audio", OutputText.parse("[Merger] Merging formats into \"x.mp4\"").stage)
        assertNull(OutputText.parse("random").stage)

        val err = OutputText.humanizeError("WARNING: x\nERROR: [Instagram] abc: Requested content is not available, rate-limit reached or login required")
        assertTrue(err.startsWith("This site wants you signed in"))
        assertTrue(err.endsWith("Requested content is not available, rate-limit reached or login required"))
        assertTrue(OutputText.humanizeError("ERROR: Unsupported URL: https://x").startsWith("This link isn't supported"))
    }

    /** Writes the argument lists used by the desktop yt-dlp integration check (scripts/check-args.py). */
    @Test
    fun dumpArgsForIntegrationCheck() {
        val dir = System.getenv("VD_ARGS_DUMP") ?: return
        val cases = mapOf(
            "video_mp4_720" to DownloadRequest(url, container = "mp4", maxRes = 720),
            "video_mkv_best_subs_both" to DownloadRequest(url, container = "mkv", subtitles = true, subLang = "en", subMode = SubtitleMode.BOTH),
            "video_mp4_subs_embed" to DownloadRequest(url, container = "mp4", subtitles = true, subLang = "en", subMode = SubtitleMode.EMBED),
            "video_mov_h264" to DownloadRequest(url, container = "mov", h264 = true),
            "video_webm" to DownloadRequest(url, container = "webm"),
            "audio_mp3_square" to DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "mp3", audioBitrate = 320),
            "audio_m4a" to DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "m4a", audioBitrate = 256),
            "audio_mp3_plain_cover" to DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "mp3", squareCover = false),
            "audio_opus_cover" to DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "opus", audioBitrate = 0),
            "audio_flac_cover" to DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "flac"),
            "audio_ogg" to DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "ogg", audioBitrate = 192),
            "audio_wav" to DownloadRequest(url, mode = Mode.AUDIO, audioFormat = "wav"),
            "subs_srt" to DownloadRequest(url, mode = Mode.SUBTITLES, subLang = "en", subFormat = "srt"),
            "subs_lrc" to DownloadRequest(url, mode = Mode.SUBTITLES, subLang = "en", subFormat = "lrc"),
            "thumb_png" to DownloadRequest(url, mode = Mode.THUMBNAIL, imageFormat = "png"),
        )
        File(dir).mkdirs()
        cases.forEach { (name, req) ->
            File(dir, "$name.args").writeText(YtDlpArgs.build(req, "@OUT@").joinToString("\u0000"))
        }
    }
}
