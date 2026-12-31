package com.libertymp3.player.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.libertymp3.player.MainActivity

/**
 * Hosts the ExoPlayer instance and its MediaSession so playback keeps running
 * in the background with a media notification and system media controls.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()
        // Browser-like HTTP stack: user-added sites often require a browser User-Agent and a
        // same-origin Referer for their audio files (hotlink protection), while local files and
        // HLS streams keep working through DefaultDataSource.
        val httpFactory = object : DataSource.Factory {
            override fun createDataSource(): DataSource = BrowserLikeHttpDataSource(applicationContext)
        }
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory)
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}

/**
 * HTTP data source that sends a desktop browser User-Agent and a Referer derived from the
 * requested host, so hotlink-protected audio from custom sites can be streamed.
 */
@OptIn(UnstableApi::class)
private class BrowserLikeHttpDataSource(private val context: Context) : DataSource {

    private val listeners = ArrayList<TransferListener>()
    private var current: DefaultHttpDataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        if (!listeners.contains(transferListener)) listeners.add(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        closeCurrent()
        val uri = dataSpec.uri
        val scheme = uri.scheme?.lowercase()?.ifBlank { "https" } ?: "https"
        val host = uri.host.orEmpty()
        val referer = when {
            host.endsWith("zaycev.net", ignoreCase = true) -> "https://zaycev.net/"
            host.isBlank() -> ""
            else -> "$scheme://$host/"
        }
        val headers = LinkedHashMap<String, String>()
        headers["Accept-Language"] = "ru-RU,ru;q=0.9,en;q=0.8"
        headers["Accept"] = "*/*"
        if (referer.isNotBlank()) headers["Referer"] = referer
        val factory = DefaultHttpDataSource.Factory()
            .setUserAgent(BROWSER_USER_AGENT)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(headers)
        val dataSource = factory.createDataSource()
        listeners.forEach { dataSource.addTransferListener(it) }
        current = dataSource
        return dataSource.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        current?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = current?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = current?.responseHeaders ?: emptyMap()

    override fun close() {
        closeCurrent()
    }

    private fun closeCurrent() {
        runCatching { current?.close() }
        current = null
    }

    companion object {
        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
