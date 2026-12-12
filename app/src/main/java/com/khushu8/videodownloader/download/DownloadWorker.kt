package com.khushu8.videodownloader.download

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkInfo
import androidx.work.WorkerParameters
import com.khushu8.videodownloader.data.CookieStore
import com.khushu8.videodownloader.engine.DownloadRequest
import com.khushu8.videodownloader.engine.Engine
import com.khushu8.videodownloader.engine.OutputText
import com.khushu8.videodownloader.engine.YtDlpArgs
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.File

/** Runs one yt-dlp download in the background, with a progress notification. */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val taskId = id.toString()

    private fun request(): DownloadRequest? =
        inputData.getString(Downloads.KEY_REQUEST)?.let {
            runCatching { Downloads.json.decodeFromString(DownloadRequest.serializer(), it) }.getOrNull()
        }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        foregroundInfo(request()?.title.orEmpty(), -1f, "Starting…")

    private fun foregroundInfo(title: String, fraction: Float, text: String) = ForegroundInfo(
        Notifications.progressId(taskId),
        Notifications.progress(applicationContext, taskId, title, fraction, text),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    override suspend fun doWork(): Result {
        val request = request() ?: return Result.failure()
        val ctx = applicationContext
        Downloads.onStarted(taskId, request)
        // May be refused if the app is in the background on newer Android; the download still runs.
        runCatching { setForeground(foregroundInfo(request.title, -1f, "Starting…")) }

        val workDir = File(ctx.cacheDir, "dl/$taskId")
        try {
            Engine.awaitReady()
            workDir.deleteRecursively()
            workDir.mkdirs()

            val args = YtDlpArgs.build(request, workDir.absolutePath, CookieStore.fileForDownload(ctx))
            val ytRequest = YoutubeDLRequest(request.url).addCommands(args)

            var lastNotify = 0L
            var stage = "Starting…"
            var item: String? = null
            val response = runInterruptible(Dispatchers.IO) {
                YoutubeDL.getInstance().execute(ytRequest, taskId) { libProgress, eta, line ->
                    val p = OutputText.parse(line)
                    p.stage?.let { stage = it }
                    p.item?.let { item = it }
                    val fraction = p.fraction ?: if (p.stage != null && p.stage != "Downloading") -1f else libProgress / 100f
                    Downloads.onProgress(taskId) { t ->
                        t.copy(
                            progress = fraction,
                            stage = stage,
                            speed = p.speed ?: t.speed.takeIf { stage == "Downloading" },
                            etaSec = eta.takeIf { it > 0 && stage == "Downloading" },
                            item = item,
                        )
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastNotify > 700) {
                        lastNotify = now
                        val text = buildString {
                            item?.let { append("Item $it · ") }
                            append(stage)
                            if (fraction >= 0f && stage == "Downloading") append(" · ${(fraction * 100).toInt()}%")
                            p.speed?.let { append(" · $it") }
                        }
                        Notifications.update(ctx, taskId, request.title, fraction, text)
                    }
                }
            }

            Downloads.onProgress(taskId) { it.copy(progress = -1f, stage = "Saving to Downloads…", speed = null, etaSec = null) }
            val saved = withContext(Dispatchers.IO) { MediaStoreSaver.saveAll(ctx, workDir, request) }
            if (saved.isEmpty()) throw IllegalStateException("yt-dlp finished but produced no file.\n" + (response.err + response.out).trim().lines().takeLast(3).joinToString("\n"))

            Downloads.onSucceeded(taskId, request, saved)
            Notifications.done(ctx, taskId, request.title.ifBlank { saved.first().name }, saved.first().uri, saved.first().mime, saved.size)
            return Result.success()
        } catch (e: CancellationException) {
            Engine.cancel(taskId)
            if (stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP) {
                Downloads.dismiss(taskId)
            } else {
                // Stopped by the system; WorkManager will run it again later.
                Downloads.onProgress(taskId) { it.copy(stage = "Paused, will resume…", progress = -1f) }
            }
            throw e
        } catch (e: YoutubeDL.CanceledException) {
            Downloads.dismiss(taskId)
            return Result.failure()
        } catch (e: Exception) {
            val message = OutputText.humanizeError(e.message ?: e.toString())
            Downloads.onFailed(taskId, request, message)
            Notifications.failed(ctx, taskId, request.title, message)
            return Result.failure()
        } finally {
            workDir.deleteRecursively()
            NotificationManagerCompat.from(ctx).cancel(Notifications.progressId(taskId))
        }
    }
}
