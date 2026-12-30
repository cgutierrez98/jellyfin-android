package com.carlos.jellyfinclient.data.local

import android.app.DownloadManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Environment
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.api.buildMediaBrowserAuthHeader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Serializable
data class OfflineSubtitle(
    val language: String = "",
    val label: String = "",
    val format: String = "vtt",
    val filePath: String,
)

@Serializable
data class OfflineDownload(
    val itemId: String,
    val title: String,
    val subtitle: String = "",
    val fileName: String,
    val filePath: String,
    val imageUrl: String = "",
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val subtitles: List<OfflineSubtitle> = emptyList(),
    val pendingSync: Boolean = false,
    val downloadId: Long = -1L,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class PendingUserAction(
    val itemId: String,
    val type: String, // "played" or "favorite"
    val value: Boolean,
    val createdAtMs: Long = System.currentTimeMillis(),
)

enum class OfflineDownloadState { PENDING, DOWNLOADING, COMPLETED, FAILED }

data class OfflineDownloadStatus(
    val state: OfflineDownloadState,
    val progressPercent: Int = 0,
    val speedMBps: Double = 0.0,
)

class OfflineDownloadsManager(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val liveStatuses = ConcurrentHashMap<String, OfflineDownloadStatus>()
    private val fastHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .connectionSpecs(com.carlos.jellyfinclient.data.api.ConnectionSecurity.secureConnectionSpecs)
        .followSslRedirects(false)
        .addInterceptor(com.carlos.jellyfinclient.data.api.CleartextGuardInterceptor())
        .build()
    private val indexFile = File(context.filesDir, "offline_downloads.json")
    private val actionsFile = File(context.filesDir, "pending_actions.json")
    private val _downloads = MutableStateFlow<List<OfflineDownload>>(loadFromDisk())
    val downloadsFlow: StateFlow<List<OfflineDownload>> = _downloads.asStateFlow()

    private fun isDownloadActiveInManager(downloadId: Long): Boolean {
        if (downloadId < 0L) return false
        return runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val query = DownloadManager.Query().setFilterById(downloadId)
            dm.query(query)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use false
                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                status == DownloadManager.STATUS_PENDING ||
                    status == DownloadManager.STATUS_PAUSED ||
                    status == DownloadManager.STATUS_RUNNING
            } ?: false
        }.getOrDefault(false)
    }

    private fun loadFromDisk(): List<OfflineDownload> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<OfflineDownload>>(indexFile.readText())
                .filter { File(it.filePath).exists() || isDownloadActiveInManager(it.downloadId) }
        }.getOrDefault(emptyList())
    }

    private fun persist(list: List<OfflineDownload>) {
        synchronized(lock) {
            _downloads.value = list
            runCatching {
                val tmp = File(indexFile.parentFile, "${indexFile.name}.tmp")
                tmp.writeText(json.encodeToString(list))
                if (!tmp.renameTo(indexFile)) {
                    indexFile.writeText(json.encodeToString(list))
                    tmp.delete()
                }
            }
        }
    }

    fun getEntry(itemId: String): OfflineDownload? =
        _downloads.value.firstOrNull { it.itemId == itemId }

    fun getLocalFileIfExists(itemId: String): File? {
        val entry = getEntry(itemId) ?: return null
        val file = File(entry.filePath)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun isDownloaded(itemId: String): Boolean = getLocalFileIfExists(itemId) != null

    fun getDownloadStatus(itemId: String): OfflineDownloadStatus? {
        liveStatuses[itemId]?.let { return it }
        val entry = getEntry(itemId) ?: return null
        if (entry.downloadId >= 0L) {
            val status = runCatching {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val query = DownloadManager.Query().setFilterById(entry.downloadId)
                dm.query(query)?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val dmStatus = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val percent = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 99) else 0
                    when (dmStatus) {
                        DownloadManager.STATUS_SUCCESSFUL -> OfflineDownloadStatus(OfflineDownloadState.COMPLETED, 100)
                        DownloadManager.STATUS_RUNNING -> OfflineDownloadStatus(OfflineDownloadState.DOWNLOADING, percent)
                        DownloadManager.STATUS_PENDING,
                        DownloadManager.STATUS_PAUSED -> OfflineDownloadStatus(OfflineDownloadState.PENDING, percent)
                        DownloadManager.STATUS_FAILED -> OfflineDownloadStatus(OfflineDownloadState.FAILED, 0)
                        else -> OfflineDownloadStatus(OfflineDownloadState.PENDING, percent)
                    }
                }
            }.getOrNull()
            if (status != null) return status
        }
        val file = File(entry.filePath)
        return if (file.exists() && file.length() > 0L) {
            OfflineDownloadStatus(OfflineDownloadState.COMPLETED, 100)
        } else {
            OfflineDownloadStatus(OfflineDownloadState.FAILED, 0)
        }
    }

    fun isDownloading(itemId: String): Boolean {
        val state = getDownloadStatus(itemId)?.state
        return state == OfflineDownloadState.PENDING || state == OfflineDownloadState.DOWNLOADING
    }

    fun refresh() {
        persist(loadFromDisk())
    }

    fun enqueueDownload(session: JellyfinSession, item: BaseItemDto): Result<OfflineDownload> = runCatching {
        val mediaSource = item.mediaSources.firstOrNull()
        val ext = mediaSource?.container
            ?.substringBefore(',')
            ?.replace(Regex("[^a-zA-Z0-9]"), "")
            ?.lowercase()
            ?.takeIf { it.isNotBlank() && it.length <= 5 }
            ?: "mp4"
        val safeTitle = item.name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40)
        val fileName = "${safeTitle}_${item.id.take(8)}.$ext"
        val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: context.filesDir
        if (!targetDir.exists()) targetDir.mkdirs()
        val destFile = File(targetDir, fileName)
        val partFile = File(targetDir, "$fileName.part")
        if (destFile.exists()) runCatching { destFile.delete() }

        // Respect Wi-Fi only preference before launching fast OkHttp transfer
        if (!session.allowMeteredDownloads) {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (cm.isActiveNetworkMetered) {
                error("Descarga bloqueada: estás en datos móviles (solo Wi-Fi activado en Cuenta).")
            }
        }

        val url = UrlUtils.buildDirectPlayUrl(
            serverUrl = session.serverUrl,
            itemId = item.id,
            accessToken = session.accessToken,
            mediaSourceId = mediaSource?.id ?: item.id,
        )
        val authHeader = buildMediaBrowserAuthHeader(deviceId = session.deviceId, token = session.accessToken)

        val subtitle = if (!item.seriesName.isNullOrBlank()) {
            val code = if (item.parentIndexNumber != null && item.indexNumber != null) {
                "T${item.parentIndexNumber}:E${item.indexNumber} • "
            } else ""
            "$code${item.seriesName}"
        } else {
            item.productionYear?.toString().orEmpty()
        }
        val imageUrl = UrlUtils.buildPrimaryImageUrl(
            serverUrl = session.serverUrl,
            itemId = item.id,
            tag = item.imageTags["Primary"],
            maxWidth = 320,
        )

        // Prepare external subtitle entries
        val offlineSubs = mutableListOf<OfflineSubtitle>()
        val subTargets = mutableListOf<Pair<String, File>>()
        val sourceId = mediaSource?.id ?: item.id
        mediaSource?.mediaStreams
            ?.filter { it.type.equals("Subtitle", ignoreCase = true) && it.isExternal }
            ?.forEach { subStream ->
                val fmt = when (subStream.codec?.lowercase()) {
                    "subrip", "srt" -> "srt"
                    "ass", "ssa" -> "ass"
                    else -> "vtt"
                }
                val subFile = File(targetDir, "${safeTitle}_${item.id.take(8)}_sub${subStream.index}.$fmt")
                val subUrl = UrlUtils.buildSubtitleUrl(
                    serverUrl = session.serverUrl,
                    itemId = item.id,
                    mediaSourceId = sourceId,
                    streamIndex = subStream.index,
                    accessToken = session.accessToken,
                    format = fmt,
                )
                subTargets.add(subUrl to subFile)
                offlineSubs.add(
                    OfflineSubtitle(
                        language = subStream.language.orEmpty(),
                        label = subStream.displayTitle ?: subStream.title ?: subStream.language?.uppercase() ?: "Sub ${subStream.index}",
                        format = fmt,
                        filePath = subFile.absolutePath,
                    )
                )
            }

        val entry = OfflineDownload(
            itemId = item.id,
            title = item.name,
            subtitle = subtitle,
            fileName = fileName,
            filePath = destFile.absolutePath,
            imageUrl = imageUrl,
            durationMs = UrlUtils.ticksToMs(item.runTimeTicks ?: 0L),
            subtitles = offlineSubs,
            downloadId = -1L,
        )
        val updated = (_downloads.value.filterNot { it.itemId == item.id } + entry)
        persist(updated)

        // Cancel any previous job for this item
        activeJobs.remove(item.id)?.cancel()
        liveStatuses[item.id] = OfflineDownloadStatus(OfflineDownloadState.PENDING, 0, 0.0)

        val job = downloadScope.launch {
            runCatching {
                // Download external subtitles first (tiny files)
                subTargets.forEach { (subUrl, subFile) ->
                    runCatching {
                        val subReq = Request.Builder()
                            .url(subUrl)
                            .header("Authorization", authHeader)
                            .header("X-Emby-Token", session.accessToken)
                            .build()
                        fastHttpClient.newCall(subReq).execute().use { resp ->
                            if (resp.isSuccessful) {
                                resp.body?.byteStream()?.use { input ->
                                    subFile.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                                }
                            }
                        }
                    }
                }

                // High-speed video stream with 256 KB buffer + 1 MB BufferedOutputStream + Range resume & auto-retry
                var attempt = 0
                val maxAttempts = 4
                var completed = false
                while (isActive && !completed && attempt < maxAttempts) {
                    attempt++
                    val attemptResult = runCatching {
                        val existingBytes = if (partFile.exists()) partFile.length() else 0L
                        val reqBuilder = Request.Builder()
                            .url(url)
                            .header("Authorization", authHeader)
                            .header("X-Emby-Token", session.accessToken)
                        if (existingBytes > 0L) {
                            reqBuilder.header("Range", "bytes=$existingBytes-")
                        }

                        fastHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                            if (!response.isSuccessful) error("HTTP ${response.code}")
                            val body = response.body ?: error("Respuesta vacía")
                            val resumed = response.code == 206 && existingBytes > 0L
                            val baseBytes = if (resumed) existingBytes else 0L
                            val totalBytes = if (body.contentLength() > 0L) baseBytes + body.contentLength() else -1L

                            var downloaded = baseBytes
                            var windowBytes = 0L
                            var lastTickMs = System.currentTimeMillis()
                            var currentSpeed = 0.0

                            BufferedOutputStream(FileOutputStream(partFile, resumed), 1024 * 1024).use { output ->
                                body.byteStream().use { input ->
                                    val buffer = ByteArray(256 * 1024)
                                    while (isActive) {
                                        val read = input.read(buffer)
                                        if (read == -1) break
                                        output.write(buffer, 0, read)
                                        downloaded += read
                                        windowBytes += read

                                        val now = System.currentTimeMillis()
                                        val elapsedMs = now - lastTickMs
                                        if (elapsedMs >= 250L) {
                                            currentSpeed = (windowBytes / (1024.0 * 1024.0)) / (elapsedMs / 1000.0)
                                            windowBytes = 0L
                                            lastTickMs = now
                                            val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99) else 0
                                            liveStatuses[item.id] = OfflineDownloadStatus(OfflineDownloadState.DOWNLOADING, pct, currentSpeed)
                                        }
                                    }
                                }
                                output.flush()
                            }
                            if (!isActive) return@use
                            if (!partFile.renameTo(destFile)) {
                                partFile.copyTo(destFile, overwrite = true)
                                partFile.delete()
                            }
                            completed = true
                        }
                    }
                    if (!completed && isActive) {
                        val err = attemptResult.exceptionOrNull()
                        if (err is java.io.IOException && attempt < maxAttempts) {
                            kotlinx.coroutines.delay(2_000L * attempt)
                        } else if (err != null) {
                            throw err
                        }
                    }
                }
                if (!isActive || !completed) return@launch
                liveStatuses[item.id] = OfflineDownloadStatus(OfflineDownloadState.COMPLETED, 100, 0.0)
                persist(_downloads.value)
            }.onFailure {
                if (isActive) {
                    liveStatuses[item.id] = OfflineDownloadStatus(OfflineDownloadState.FAILED, 0, 0.0)
                }
            }
            activeJobs.remove(item.id)
        }
        activeJobs[item.id] = job
        DownloadForegroundService.start(context)
        entry
    }

    data class ActiveDownloadSummary(
        val count: Int,
        val avgPercent: Int,
        val totalSpeedMBps: Double,
    )

    fun activeSummary(): ActiveDownloadSummary? {
        val activeIds = activeJobs.entries.filter { it.value.isActive }.map { it.key }
        if (activeIds.isEmpty()) return null
        val statuses = activeIds.mapNotNull { liveStatuses[it] }
        val avgPct = if (statuses.isNotEmpty()) statuses.sumOf { it.progressPercent } / statuses.size else 0
        val totalSpeed = statuses.sumOf { it.speedMBps }
        return ActiveDownloadSummary(count = activeIds.size, avgPercent = avgPct, totalSpeedMBps = totalSpeed)
    }

    fun updatePlaybackProgress(itemId: String, positionMs: Long, durationMs: Long) {
        val current = _downloads.value
        val existing = current.firstOrNull { it.itemId == itemId } ?: return
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = if (durationMs > 0L) durationMs else existing.durationMs
        val updated = current.map {
            if (it.itemId == itemId) it.copy(lastPositionMs = safePos, durationMs = safeDur, pendingSync = true) else it
        }
        persist(updated)
    }

    suspend fun syncPendingProgress(repository: com.carlos.jellyfinclient.data.repository.JellyfinRepository) {
        val pending = _downloads.value.filter { it.pendingSync && it.lastPositionMs > 0L }
        if (pending.isEmpty()) return
        val syncedIds = mutableSetOf<String>()
        pending.forEach { entry ->
            val ok = runCatching {
                repository.reportPlaybackStopped(entry.itemId, null, entry.lastPositionMs)
                true
            }.getOrDefault(false)
            if (ok) syncedIds.add(entry.itemId)
        }
        if (syncedIds.isNotEmpty()) {
            persist(_downloads.value.map { if (it.itemId in syncedIds) it.copy(pendingSync = false) else it })
        }
        syncPendingActions(repository)
    }

    private fun loadPendingActions(): List<PendingUserAction> = synchronized(lock) {
        if (!actionsFile.exists()) return emptyList()
        runCatching {
            json.decodeFromString<List<PendingUserAction>>(actionsFile.readText())
        }.getOrDefault(emptyList())
    }

    private fun savePendingActions(list: List<PendingUserAction>) = synchronized(lock) {
        runCatching {
            val tmp = File(actionsFile.parentFile, "${actionsFile.name}.tmp")
            tmp.writeText(json.encodeToString(list))
            if (!tmp.renameTo(actionsFile)) {
                tmp.copyTo(actionsFile, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun queueUserAction(itemId: String, type: String, value: Boolean) {
        val current = loadPendingActions().filterNot { it.itemId == itemId && it.type == type }
        savePendingActions(current + PendingUserAction(itemId = itemId, type = type, value = value))
    }

    suspend fun syncPendingActions(repository: com.carlos.jellyfinclient.data.repository.JellyfinRepository) {
        val pending = loadPendingActions()
        if (pending.isEmpty()) return
        val remaining = mutableListOf<PendingUserAction>()
        pending.forEach { action ->
            val result = when (action.type) {
                "played" -> repository.setPlayed(action.itemId, action.value)
                "favorite" -> repository.setFavorite(action.itemId, action.value)
                else -> Result.success(true)
            }
            if (result.isFailure) remaining.add(action)
        }
        savePendingActions(remaining)
    }

    fun deleteDownload(itemId: String) {
        activeJobs.remove(itemId)?.cancel()
        liveStatuses.remove(itemId)
        val current = _downloads.value
        val target = current.firstOrNull { it.itemId == itemId }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
            runCatching { File("${target.filePath}.part").delete() }
            target.subtitles.forEach { sub ->
                runCatching { File(sub.filePath).delete() }
            }
            if (target.downloadId >= 0L) {
                runCatching {
                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    dm.remove(target.downloadId)
                }
            }
        }
        persist(current.filterNot { it.itemId == itemId })
    }

    fun formatSizeBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) "%.1f GB".format(mb / 1024.0) else "%.0f MB".format(mb)
    }
}
