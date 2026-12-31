package com.libertymp3.player.data

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ArchiveApi(
    private val client: OkHttpClient,
) {
    private val searchBase: HttpUrl = "https://archive.org/advancedsearch.php".toHttpUrl()
    private val metadataBase: HttpUrl = "https://archive.org/metadata/".toHttpUrl()

    suspend fun searchItems(query: String, sort: String, rows: Int, page: Int): List<ArchiveItem> {
        val url = searchBase.newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("fl[]", "identifier")
            .addQueryParameter("fl[]", "title")
            .addQueryParameter("fl[]", "creator")
            .addQueryParameter("fl[]", "year")
            .addQueryParameter("fl[]", "downloads")
            .addQueryParameter("sort[]", sort)
            .addQueryParameter("rows", rows.toString())
            .addQueryParameter("page", page.toString())
            .addQueryParameter("output", "json")
            .build()
        return ArchiveParser.parseSearch(get(url))
    }

    suspend fun fetchMetadata(identifier: String): String {
        val url = metadataBase.newBuilder()
            .addPathSegment(identifier)
            .build()
        return get(url)
    }

    private suspend fun get(url: HttpUrl): String = suspendCancellableCoroutine { cont ->
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { r ->
                    if (!r.isSuccessful) {
                        if (cont.isActive) {
                            cont.resumeWithException(IOException("HTTP ${r.code} for ${url.encodedPath}"))
                        }
                        return
                    }
                    val body = try {
                        r.body?.string().orEmpty()
                    } catch (e: IOException) {
                        if (cont.isActive) cont.resumeWithException(e)
                        return
                    }
                    if (cont.isActive) cont.resume(body)
                }
            }
        })
    }
}
