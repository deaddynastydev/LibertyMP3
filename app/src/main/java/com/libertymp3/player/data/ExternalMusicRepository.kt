package com.libertymp3.player.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder

/**
 * Loads charts and search results from the third-party sources:
 *  - Zaycev.net: public JSON API (`/api/external/...`), playback URL requires a two-step
 *    hash lookup (track/filezmeta -> track/play/{hash}).
 *  - Hitmo.net: public pages of music.hitmo.net, stream URLs are direct MP3 links.
 *  - Hitmos.fm: public pages of i.hitmos.fm (redirects to rus.hitmos.fm), direct MP3 links.
 */
class ExternalMusicRepository(
    private val client: OkHttpClient,
) {
    private val browserHeaders = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        "Accept-Language" to "ru-RU,ru;q=0.9,en;q=0.8",
    )

    private val zaycevHeaders = browserHeaders + mapOf(
        "Accept" to "application/json",
        "Referer" to "https://zaycev.net/",
    )

    suspend fun loadTop(source: ExternalSource, limit: Int = 25): List<Track> = when (source) {
        ExternalSource.ZAYCEV -> loadZaycev(
            "https://zaycev.net/api/external/pages/index/top?page=1&limit=$limit",
            limit,
        )
        ExternalSource.HITMO -> ExternalParsers.parseHitmoTracks(
            fetchText("https://music.hitmo.net/top", browserHeaders + mapOf("Accept" to "text/html")),
            limit,
        )
        ExternalSource.HITMOS -> ExternalParsers.parseHitmosTracks(
            fetchText("https://i.hitmos.fm/", browserHeaders + mapOf("Accept" to "text/html")),
            limit,
        )
    }

    suspend fun search(source: ExternalSource, query: String, limit: Int = 25): List<Track> {
        val q = query.trim()
        if (q.isEmpty()) return loadTop(source, limit)
        return when (source) {
            ExternalSource.ZAYCEV -> {
                val url = "https://zaycev.net/api/external/pages/search/tracks".toHttpUrl().newBuilder()
                    .addQueryParameter("q", q)
                    .addQueryParameter("page", "1")
                    .addQueryParameter("limit", limit.toString())
                    .build()
                    .toString()
                loadZaycev(url, limit)
            }
            ExternalSource.HITMO -> ExternalParsers.parseHitmoTracks(
                fetchText(
                    "https://music.hitmo.net/search/${encodeSegment(q)}",
                    browserHeaders + mapOf("Accept" to "text/html"),
                ),
                limit,
            )
            ExternalSource.HITMOS -> {
                val url = "https://i.hitmos.fm/search".toHttpUrl().newBuilder()
                    .addQueryParameter("q", q)
                    .build()
                    .toString()
                ExternalParsers.parseHitmosTracks(
                    fetchText(url, browserHeaders + mapOf("Accept" to "text/html")),
                    limit,
                )
            }
        }
    }

    /** Refreshes the temporary signed Zaycev stream URL (used when opening shared tracks). */
    suspend fun refreshZaycevTrack(track: Track): Track? {
        val token = track.playToken?.takeIf { it.isNotBlank() } ?: return null
        val url = try {
            resolveZaycevPlayUrl(token)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null
        return track.copy(streamUrl = url)
    }

    private suspend fun loadZaycev(listUrl: String, limit: Int): List<Track> {
        val listJson = fetchText(listUrl, zaycevHeaders)
        val infos = ExternalParsers.parseZaycevTrackList(listJson, limit)
        if (infos.isEmpty()) return emptyList()
        val body = "{\"trackIds\":[${infos.joinToString(",") { it.id.toString() }}],\"subscription\":null}"
        val hashesJson = postJson(
            "https://zaycev.net/api/external/track/filezmeta",
            body,
            zaycevHeaders + mapOf("Content-Type" to "application/json"),
        )
        val hashes = ExternalParsers.parseZaycevPlayHashes(hashesJson)
        if (hashes.isEmpty()) throw IOException("Zaycev.net did not return playback hashes")

        val semaphore = Semaphore(8)
        return coroutineScope {
            infos.map { info ->
                async(Dispatchers.IO) {
                    val hash = hashes[info.id] ?: return@async null
                    val url = try {
                        semaphore.withPermit { resolveZaycevPlayUrl(hash) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    } ?: return@async null
                    ExternalParsers.buildZaycevTrack(info, url, hash)
                }
            }.awaitAll().filterNotNull()
        }
    }

    private suspend fun resolveZaycevPlayUrl(hash: String): String? {
        val json = fetchText(
            "https://zaycev.net/api/external/track/play/$hash",
            zaycevHeaders,
        )
        return ExternalParsers.parseZaycevPlayUrl(json)
    }

    private suspend fun fetchText(url: String, headers: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url)
            headers.forEach { (key, value) -> builder.header(key, value) }
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
                response.body?.string() ?: ""
            }
        }

    private suspend fun postJson(url: String, body: String, headers: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url)
            headers.forEach { (key, value) ->
                if (!key.equals("Content-Type", ignoreCase = true)) builder.header(key, value)
            }
            val requestBody = body.toRequestBody("application/json; charset=utf-8".toMediaType())
            client.newCall(builder.post(requestBody).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
                response.body?.string() ?: ""
            }
        }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
