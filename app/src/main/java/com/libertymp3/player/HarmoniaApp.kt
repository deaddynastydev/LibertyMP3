package com.libertymp3.player

import android.app.Application
import android.content.Context
import android.webkit.WebView
import com.google.gson.Gson
import com.libertymp3.player.data.ArchiveApi
import com.libertymp3.player.data.ArchiveRepository
import com.libertymp3.player.data.CustomSiteRepository
import com.libertymp3.player.data.CustomSourceStore
import com.libertymp3.player.data.DownloadStore
import com.libertymp3.player.data.ExternalMusicRepository
import com.libertymp3.player.data.FavoritesStore
import com.libertymp3.player.data.ListeningHistoryStore
import com.libertymp3.player.data.RadioRepository
import com.libertymp3.player.data.SettingsStore
import com.libertymp3.player.data.UpdateRepository
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class HarmoniaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            // Allows inspecting the embedded streaming WebViews via chrome://inspect in debug builds.
            WebView.setWebContentsDebuggingEnabled(true)
        }
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val gson: Gson = Gson()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .cache(Cache(File(appContext.cacheDir, "archive_http_cache"), 24L * 1024 * 1024))
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "LibertyMP3/0.6.0 (Android; free music player)")
                .build()
            chain.proceed(request)
        }
        .build()

    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "LibertyMP3/0.6.0 (Android; offline cache)")
                .build()
            chain.proceed(request)
        }
        .build()

    private val externalClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val updateClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "LibertyMP3/0.6.0 (Android)")
                .build()
            chain.proceed(request)
        }
        .build()

    val archiveRepository: ArchiveRepository = ArchiveRepository(ArchiveApi(httpClient))
    val externalMusicRepository: ExternalMusicRepository = ExternalMusicRepository(externalClient)
    val customSiteRepository: CustomSiteRepository = CustomSiteRepository(externalClient)
    val radioRepository: RadioRepository = RadioRepository(externalClient)
    val customSourceStore: CustomSourceStore = CustomSourceStore(appContext, gson)
    val settingsStore: SettingsStore = SettingsStore(appContext)
    val favoritesStore: FavoritesStore = FavoritesStore(appContext, gson)
    val downloadStore: DownloadStore = DownloadStore(appContext, gson, downloadClient)
    val historyStore: ListeningHistoryStore = ListeningHistoryStore(appContext, gson)
    val updateRepository: UpdateRepository = UpdateRepository(
        apiClient = updateClient,
        downloadClient = downloadClient,
        gson = gson,
        appContext = appContext
    )
}
