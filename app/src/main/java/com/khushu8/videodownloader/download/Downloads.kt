package com.khushu8.videodownloader.download

import android.content.Context
import android.net.Uri
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.khushu8.videodownloader.engine.DownloadRequest
import com.khushu8.videodownloader.engine.Engine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

enum class TaskState { QUEUED, RUNNING, FAILED }

/** A download that is waiting, running or has failed. */
data class ActiveTask(
    val id: String,
    val request: DownloadRequest,
    val state: TaskState = TaskState.QUEUED,
    val progress: Float = -1f,
    val stage: String = "Waiting…",
    val speed: String? = null,
    val etaSec: Long? = null,
    val item: String? = null,
    val error: String? = null,
)

/** A finished file, shown in the Downloads tab. */
@Serializable
data class HistoryItem(
    val id: String,
    val title: String,
    val fileName: String,
    val uri: String,
    val mime: String,
    val size: Long,
    val thumbnail: String? = null,
    val sourceUrl: String,
    val label: String,
    val createdAt: Long,
)

/** Single source of truth for running downloads and download history. */
object Downloads {
    const val KEY_REQUEST = "request"
    private const val TAG = "download"

    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _active = MutableStateFlow<Map<String, ActiveTask>>(linkedMapOf())
    val active: StateFlow<Map<String, ActiveTask>> = _active.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveLock = Mutex()
    private lateinit var app: Context

    private val historyFile get() = File(app.filesDir, "history.json")

    fun init(context: Context) {
        app = context.applicationContext
        scope.launch {
            val loaded = runCatching {
                if (historyFile.exists()) json.decodeFromString<List<HistoryItem>>(historyFile.readText()) else emptyList()
            }.getOrDefault(emptyList())
            _history.update { current -> (current + loaded).distinctBy { it.id } }
        }
    }

    fun enqueue(request: DownloadRequest): String {
        val work = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(KEY_REQUEST to json.encodeToString(DownloadRequest.serializer(), request)))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(TAG)
            .build()
        val id = work.id.toString()
        _active.update { it + (id to ActiveTask(id, request)) }
        WorkManager.getInstance(app).enqueue(work)
        return id
    }

    fun cancel(id: String) {
        Engine.cancel(id)
        runCatching { WorkManager.getInstance(app).cancelWorkById(UUID.fromString(id)) }
        _active.update { it - id }
        File(app.cacheDir, "dl/$id").deleteRecursively()
    }

    fun retry(id: String) {
        val task = _active.value[id] ?: return
        _active.update { it - id }
        enqueue(task.request)
    }

    fun dismiss(id: String) = _active.update { it - id }

    // ---- called by DownloadWorker ----

    internal fun onStarted(id: String, request: DownloadRequest) = _active.update {
        it + (id to (it[id] ?: ActiveTask(id, request)).copy(state = TaskState.RUNNING, stage = "Starting…", error = null))
    }

    internal fun onProgress(id: String, transform: (ActiveTask) -> ActiveTask) = _active.update { map ->
        val t = map[id] ?: return@update map
        map + (id to transform(t))
    }

    internal fun onFailed(id: String, request: DownloadRequest, error: String) = _active.update {
        it + (id to (it[id] ?: ActiveTask(id, request)).copy(state = TaskState.FAILED, error = error))
    }

    internal fun onSucceeded(id: String, request: DownloadRequest, saved: List<MediaStoreSaver.Saved>) {
        val now = System.currentTimeMillis()
        val items = saved.mapIndexed { i, s ->
            HistoryItem(
                id = "$id-$i",
                title = if (saved.size == 1) request.title.ifBlank { s.name } else s.name.substringBeforeLast('.'),
                fileName = s.name,
                uri = s.uri.toString(),
                mime = s.mime,
                size = s.size,
                thumbnail = request.thumbnail,
                sourceUrl = request.url,
                label = request.label,
                createdAt = now,
            )
        }
        _active.update { it - id }
        _history.update { items.reversed() + it }
        persist()
    }

    // ---- history ----

    fun remove(item: HistoryItem, deleteFile: Boolean) {
        if (deleteFile) MediaStoreSaver.delete(app, Uri.parse(item.uri))
        _history.update { list -> list.filterNot { it.id == item.id } }
        persist()
    }

    fun clearHistory() {
        _history.value = emptyList()
        persist()
    }

    private fun persist() {
        val snapshot = _history.value
        scope.launch {
            saveLock.withLock {
                val tmp = File(app.filesDir, "history.json.tmp")
                tmp.writeText(json.encodeToString(kotlinx.serialization.builtins.ListSerializer(HistoryItem.serializer()), snapshot))
                tmp.renameTo(historyFile)
            }
        }
    }
}
