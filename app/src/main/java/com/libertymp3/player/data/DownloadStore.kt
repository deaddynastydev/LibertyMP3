package com.libertymp3.player.data

import android.content.Context
import android.os.Environment
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class DownloadedTrack(
    val track: Track,
    val filePath: String,
    val downloadedAt: Long,
)

sealed interface DownloadState {
    data class Downloading(val progress: Float) : DownloadState
    data object Failed : DownloadState
}

/**
 * Saves tracks to app-specific external storage (Android/data/<pkg>/files/Music/downloads)
 * so they can be played offline and counted as strong taste signals for recommendations.
 */
class DownloadStore(
    context: Context,
    private val gson: Gson,
    private val client: OkHttpClient,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("libertymp3_downloads", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()

    private val _downloads = MutableStateFlow(loadInitial())
    val downloads: StateFlow<List<DownloadedTrack>> = _downloads.asStateFlow()

    private val _active = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val active: StateFlow<Map<String, DownloadState>> = _active.asStateFlow()

    init {
        cleanupStaleParts()
    }

    private fun cleanupStaleParts() {
        runCatching {
            val dir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: appContext.filesDir, "downloads")
            dir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
        }
    }

    fun localFile(trackId: String): File? {
        val path = _downloads.value.firstOrNull { it.track.id == trackId }?.filePath ?: return null
        return File(path).takeIf { it.exists() && it.length() > 0L }
    }

    fun download(track: Track) {
        if (_downloads.value.any { it.track.id == track.id }) return
        if (jobs[track.id]?.isActive == true) return
        TrackRegistry.register(track)
        _active.update { it - track.id }
        jobs[track.id] = scope.launch { runDownload(track) }
    }

    fun cancel(trackId: String) {
        jobs.remove(trackId)?.cancel()
        _active.update { it - trackId }
    }

    fun delete(trackId: String) {
        jobs.remove(trackId)?.cancel()
        val existing = _downloads.value.firstOrNull { it.track.id == trackId }
        if (existing != null) {
            runCatching { File(existing.filePath).delete() }
            _downloads.update { list -> list.filterNot { it.track.id == trackId } }
            persist()
        }
        _active.update { it - trackId }
    }

    private suspend fun runDownload(track: Track) {
        _active.update { it + (track.id to DownloadState.Downloading(0f)) }
        val baseDir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: appContext.filesDir, "downloads")
        if (!baseDir.exists()) baseDir.mkdirs()
        val extension = track.fileName.substringAfterLast('.', "mp3").lowercase()
            .takeIf { it in setOf("mp3", "ogg", "opus", "flac") } ?: "mp3"
        val safeIdentifier = track.identifier.ifBlank { "shared" }.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60)
        val fileName = "${safeIdentifier}_${abs(track.id.hashCode())}.$extension"
        val target = File(baseDir, fileName)
        val part = File(baseDir, "$fileName.part")

        try {
            val isCustomSite = track.identifier.startsWith("custom_")
            val userAgent = if (isCustomSite) {
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            } else {
                "LibertyMP3/0.6.0 (Android; offline cache)"
            }
            val requestBuilder = Request.Builder()
                .url(track.streamUrl)
                .header("User-Agent", userAgent)
                .header("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.8")
            if (track.source == ExternalSource.ZAYCEV.displayName) {
                requestBuilder.header("Referer", "https://zaycev.net/")
            } else if (isCustomSite) {
                // Hotlink-protected custom sites expect a same-origin Referer for their audio files.
                val referer = runCatching {
                    val uri = java.net.URI(track.pageUrl)
                    val host = uri.host
                    if (!host.isNullOrBlank()) "${uri.scheme ?: "https"}://$host/" else null
                }.getOrNull()
                if (referer != null) requestBuilder.header("Referer", referer)
            }
            val request = requestBuilder.build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body ?: throw IOException("Empty response body")
                val total = body.contentLength()
                var written = 0L
                var lastReported = -1
                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            written += read
                            if (total > 0L) {
                                val percent = ((written * 100L) / total).toInt().coerceIn(0, 99)
                                if (percent != lastReported) {
                                    lastReported = percent
                                    _active.update {
                                        it + (track.id to DownloadState.Downloading(percent / 100f))
                                    }
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }
            if (part.length() == 0L) throw IOException("Empty file")
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            val item = DownloadedTrack(track = track, filePath = target.absolutePath, downloadedAt = System.currentTimeMillis())
            _downloads.update { current ->
                listOf(item) + current.filterNot { it.track.id == track.id }
            }
            persist()
            _active.update { it - track.id }
        } catch (e: CancellationException) {
            part.delete()
            _active.update { it - track.id }
            throw e
        } catch (_: Exception) {
            part.delete()
            _active.update { it + (track.id to DownloadState.Failed) }
        } finally {
            jobs.remove(track.id)
        }
    }

    private fun loadInitial(): List<DownloadedTrack> {
        val json = prefs.getString(KEY_DOWNLOADS, null) ?: return emptyList()
        val loaded = try {
            val type = object : TypeToken<List<DownloadedTrack>>() {}.type
            gson.fromJson<List<DownloadedTrack>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val valid = loaded.filter { item ->
            item.filePath.isNotBlank() && File(item.filePath).let { it.exists() && it.length() > 0L }
        }
        TrackRegistry.register(valid.map { it.track })
        return valid
    }

    private fun persist() {
        prefs.edit().putString(KEY_DOWNLOADS, gson.toJson(_downloads.value)).apply()
    }

    private companion object {
        const val KEY_DOWNLOADS = "downloads"
    }
}
