package com.khushu8.videodownloader.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.khushu8.videodownloader.engine.DownloadRequest
import com.khushu8.videodownloader.engine.Mode
import com.khushu8.videodownloader.engine.SubtitleMode
import com.khushu8.videodownloader.engine.YtDlpArgs
import java.io.File
import java.io.IOException

/**
 * Moves finished files from the app's private cache into the public
 * "Download/Video Downloader" folder, where Gallery, Samsung Music and My Files can see them.
 * Uses MediaStore, so no storage permission is needed.
 */
object MediaStoreSaver {

    const val FOLDER = "Video Downloader"

    data class Saved(val uri: Uri, val name: String, val mime: String, val size: Long)

    private val TEMP_EXTENSIONS = setOf("part", "ytdl", "temp", "tmp")

    fun saveAll(context: Context, dir: File, request: DownloadRequest): List<Saved> {
        val dropSubtitleFiles = request.mode == Mode.VIDEO && request.subtitles && request.subMode == SubtitleMode.EMBED
        val files = dir.walkTopDown()
            .filter { it.isFile && it.length() > 0 }
            .filter { it.extension.lowercase() !in TEMP_EXTENSIONS }
            .filter { !(dropSubtitleFiles && it.extension.lowercase() in YtDlpArgs.SUBTITLE_EXTENSIONS) }
            .sortedBy { it.name }
            .toList()
        val subFolder = if (request.playlist) "/" + safeFolderName(request.playlistTitle ?: request.title) else ""
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER$subFolder"
        return files.map { save(context, it, relativePath) }
    }

    private fun save(context: Context, file: File, relativePath: String): Saved {
        val mime = mimeFor(file.extension)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IOException("Couldn't create the file in Downloads")
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("Couldn't write to Downloads")
            out.use { o -> file.inputStream().use { it.copyTo(o, 1 shl 16) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        // MediaStore may have renamed the file (e.g. "name (1).mp4") if one already existed.
        val finalName = resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: file.name
        return Saved(uri, finalName, mime, file.length())
    }

    fun mimeFor(extension: String): String {
        val ext = extension.lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (ext) {
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "opus" -> "audio/ogg"
            "m4a" -> "audio/mp4"
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            else -> "application/octet-stream"
        }
    }

    private fun safeFolderName(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_").trim().take(80).ifBlank { "Playlist" }

    fun delete(context: Context, uri: Uri): Boolean =
        runCatching { context.contentResolver.delete(uri, null, null) > 0 }.getOrDefault(false)

    fun exists(context: Context, uri: Uri): Boolean =
        runCatching {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
}
