package com.libertymp3.player.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.libertymp3.player.R
import com.libertymp3.player.data.StreamingService
import com.libertymp3.player.data.UpdateInstaller
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit

private enum class StreamingStep { WARNING, LIST, SERVICE }

/**
 * Full flow of the streaming section:
 * 1) mandatory responsibility warning on every entry,
 * 2) list of official third-party web players,
 * 3) embedded WebView with the selected service.
 */
@Composable
fun StreamingFlow(
    onExit: () -> Unit,
    onBeforeOpenService: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var stepName by rememberSaveable { mutableStateOf(StreamingStep.WARNING.name) }
    val step = runCatching { StreamingStep.valueOf(stepName) }.getOrDefault(StreamingStep.WARNING)
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = StreamingService.byKey(selectedKey)

    if (step == StreamingStep.SERVICE && selected == null) {
        LaunchedEffect(Unit) {
            selectedKey = null
            stepName = StreamingStep.LIST.name
        }
    }

    when (step) {
        StreamingStep.WARNING -> {
            BackHandler { onExit() }
            StreamingWarningGate(
                onAccept = { stepName = StreamingStep.LIST.name },
                onDecline = onExit,
                modifier = modifier,
            )
        }

        StreamingStep.LIST -> {
            BackHandler { onExit() }
            StreamingServicesList(
                onBack = onExit,
                onOpenService = { service ->
                    onBeforeOpenService()
                    selectedKey = service.key
                    stepName = StreamingStep.SERVICE.name
                },
                modifier = modifier,
            )
        }

        StreamingStep.SERVICE -> {
            if (selected != null) {
                StreamingServiceWebScreen(
                    service = selected,
                    onBackToList = {
                        selectedKey = null
                        stepName = StreamingStep.LIST.name
                    },
                    modifier = modifier,
                )
            }
        }
    }
}

@Composable
private fun StreamingWarningGate(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.tertiaryContainer,
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.onTertiaryContainer,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.streaming_warning_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.streaming_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primary,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.streaming_warning_text_1),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.streaming_warning_text_2),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onAccept,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.streaming_warning_accept),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = onDecline,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.warning_decline))
                }
            }
        }
    }
}

@Composable
private fun StreamingServicesList(
    onBack: () -> Unit,
    onOpenService: (StreamingService) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var showWarning by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.streaming_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.streaming_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "warning") {
                StreamingBanner(onClick = { showWarning = true })
            }
            item(key = "info") {
                StreamingInfoCard()
            }
            items(
                count = (StreamingService.entries.size + 1) / 2,
                key = { index -> "streaming_row_$index" },
            ) { rowIndex ->
                val row = StreamingService.entries.drop(rowIndex * 2).take(2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { service ->
                        StreamingServiceCard(
                            service = service,
                            onClick = { onOpenService(service) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                    if (row.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showWarning) {
        StreamingWarningDialog(onDismiss = { showWarning = false })
    }
}

@Composable
private fun StreamingBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.tertiaryContainer.copy(alpha = if (style.isDark) 0.75f else 0.85f),
        contentColor = colors.onTertiaryContainer,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.streaming_warning_banner),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StreamingInfoCard(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = CircleShape,
                color = colors.secondaryContainer,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.streaming_info_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.streaming_info_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StreamingServiceCard(
    service: StreamingService,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val accent = Color(service.accentArgb)
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF1B1B1B) else Color.White

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = service.monogram,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = onAccent,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(service.nameRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(service.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.streaming_open_service),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun StreamingWarningDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
            )
        },
        title = { Text(stringResource(R.string.streaming_warning_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.streaming_warning_text_1),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.streaming_warning_text_2),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.streaming_close))
            }
        },
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StreamingServiceWebScreen(
    service: StreamingService,
    onBackToList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val context = LocalContext.current

    var webView by remember(service.key) { mutableStateOf<WebView?>(null) }
    var loading by remember(service.key) { mutableStateOf(true) }
    var progress by remember(service.key) { mutableIntStateOf(0) }
    var currentUrl by remember(service.key) { mutableStateOf(service.url) }
    var webError by remember(service.key) { mutableStateOf(false) }
    var showWarning by remember(service.key) { mutableStateOf(false) }
    var showSearch by remember(service.key) { mutableStateOf(false) }
    var showVkLoginPrompt by remember(service.key) { mutableStateOf(false) }
    var searchUnavailable by remember(service.key) { mutableStateOf(false) }

    fun isHttpUrl(url: String?): Boolean =
        url != null && (url.startsWith("http://") || url.startsWith("https://"))

    fun loadInView(view: WebView, url: String) {
        webError = false
        loading = true
        progress = 0
        currentUrl = url
        view.loadUrl(url)
    }

    fun goBack() {
        val view = webView
        if (view != null && view.canGoBack()) {
            view.goBack()
        } else {
            onBackToList()
        }
    }

    fun reload() {
        val view = webView ?: return
        val hadError = webError
        if (hadError) {
            loadInView(view, if (isHttpUrl(currentUrl)) currentUrl else service.url)
        } else {
            webError = false
            loading = true
            progress = 0
            view.reload()
        }
    }

    fun retry() {
        val view = webView ?: return
        loadInView(view, if (isHttpUrl(currentUrl)) currentUrl else service.url)
    }

    fun openInBrowser() {
        val target = if (isHttpUrl(currentUrl)) currentUrl else service.url
        UpdateInstaller.openUrl(context, target)
    }

    fun submitSearch(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        val target = service.searchUrl(query)
        val view = webView
        if (target == null || view == null) {
            searchUnavailable = true
            return
        }
        showSearch = false
        if (service.searchRequiresVkLogin) {
            view.evaluateJavascript(VK_LOGGED_IN_CHECK_JS) { result ->
                if (result?.trim() == "true") {
                    loadInView(view, target)
                } else {
                    showVkLoginPrompt = true
                }
            }
        } else {
            loadInView(view, target)
        }
    }

    fun openVkSignIn() {
        val view = webView ?: return
        view.evaluateJavascript(VK_CLICK_SIGN_IN_JS) { result ->
            if (result?.contains("clicked") != true) {
                loadInView(view, VK_LOGIN_URL)
            }
        }
    }

    BackHandler { goBack() }

    DisposableEffect(service.key) {
        onDispose {
            webView?.let { view ->
                view.stopLoading()
                view.removeAllViews()
                view.destroy()
            }
            webView = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { goBack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(service.nameRes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = currentUrl.removePrefix("https://").removePrefix("http://"),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { reload() }) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.external_refresh),
                )
            }
            IconButton(onClick = { openInBrowser() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.streaming_open_in_browser),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        StreamingBanner(onClick = { showWarning = true })
        Spacer(Modifier.height(8.dp))
        StreamingSearchBar(
            service = service,
            onClick = { showSearch = true },
        )
        Spacer(Modifier.height(8.dp))

        if (loading && !webError) {
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 12.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
            tonalElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.setSupportMultipleWindows(true)
                            // Some services only expose working search/playlists to their full web
                            // player; use the service-specific browser identity for those.
                            val defaultUserAgent = settings.userAgentString
                            settings.userAgentString = service.userAgentString(defaultUserAgent)

                            val cookies = CookieManager.getInstance()
                            cookies.setAcceptCookie(true)
                            cookies.setAcceptThirdPartyCookies(this, true)

                            fun handleUri(targetView: WebView, uri: Uri): Boolean {
                                val scheme = uri.scheme?.lowercase()
                                if (scheme == "http" || scheme == "https") return false
                                if (scheme == "intent") {
                                    try {
                                        val intent = Intent.parseUri(
                                            uri.toString(),
                                            Intent.URI_INTENT_SCHEME,
                                        )
                                        val fallback = intent.getStringExtra("browser_fallback_url")
                                        if (fallback != null && isHttpUrl(fallback)) {
                                            loadInView(targetView, fallback)
                                        }
                                    } catch (_: Exception) {
                                        // Malformed intent URL: stay on the current page.
                                    }
                                }
                                // Never hand the user off to a third-party app (vk://, yandexmusic://,
                                // itms://, ...) from inside the player: keep navigation in-app.
                                return true
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): Boolean = handleUri(view, request.url)

                                override fun shouldInterceptRequest(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): WebResourceResponse? {
                                    // Android WebView always advertises mobile client hints
                                    // (sec-ch-ua-mobile: ?1) even with a desktop User-Agent.
                                    // Yandex Music uses them to decide between its full web app
                                    // (search, tabs, playlists) and a promo landing, so its main
                                    // document is fetched with real desktop client hints.
                                    if (service.desktopDocumentHeaders &&
                                        request.isForMainFrame &&
                                        request.method.equals("GET", ignoreCase = true) &&
                                        request.url.host.equals("music.yandex.ru", ignoreCase = true)
                                    ) {
                                        return fetchDesktopDocument(request.url.toString())
                                    }
                                    return null
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView,
                                    url: String?,
                                    isReload: Boolean,
                                ) {
                                    if (isHttpUrl(url)) currentUrl = url!!
                                }

                                override fun onPageStarted(
                                    view: WebView,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    loading = true
                                    webError = false
                                    if (isHttpUrl(url)) currentUrl = url!!
                                }

                                override fun onPageFinished(view: WebView, url: String?) {
                                    loading = false
                                    progress = 100
                                    if (isHttpUrl(url)) currentUrl = url!!
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    error: WebResourceError,
                                ) {
                                    if (request.isForMainFrame) {
                                        webError = true
                                        loading = false
                                    }
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) {
                                    progress = newProgress
                                    if (newProgress >= 100) loading = false
                                }

                                override fun onCreateWindow(
                                    view: WebView,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: Message,
                                ): Boolean {
                                    val transport = resultMsg.obj as? WebView.WebViewTransport
                                        ?: return false
                                    // Sites often open playlists, tracks and login flows via
                                    // target="_blank" or window.open(). Route that navigation back
                                    // into our single WebView instead of silently dropping it.
                                    val popup = WebView(view.context)
                                    popup.settings.javaScriptEnabled = true
                                    popup.settings.domStorageEnabled = true
                                    popup.settings.userAgentString = view.settings.userAgentString
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(popup, true)
                                    popup.webViewClient = object : WebViewClient() {
                                        private var forwarded = false

                                        private fun forward(target: String?): Boolean {
                                            if (forwarded) return true
                                            if (!isHttpUrl(target)) return false
                                            forwarded = true
                                            popup.stopLoading()
                                            loadInView(view, target!!)
                                            popup.post { runCatching { popup.destroy() } }
                                            return true
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            p: WebView,
                                            request: WebResourceRequest,
                                        ): Boolean {
                                            val uri = request.url
                                            val scheme = uri.scheme?.lowercase()
                                            if (scheme == "http" || scheme == "https") {
                                                return forward(uri.toString())
                                            }
                                            forwarded = true
                                            popup.post { runCatching { popup.destroy() } }
                                            return true
                                        }

                                        override fun onPageStarted(
                                            p: WebView,
                                            url: String?,
                                            favicon: Bitmap?,
                                        ) {
                                            if (url != null && url != "about:blank" && forward(url)) {
                                                return
                                            }
                                            super.onPageStarted(p, url, favicon)
                                        }
                                    }
                                    popup.webChromeClient = WebChromeClient()
                                    transport.webView = popup
                                    resultMsg.sendToTarget()
                                    return true
                                }
                            }
                            loadUrl(service.url)
                            webView = this
                        }
                    },
                )

                if (loading && progress < 100 && !webError) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surfaceContainer.copy(alpha = 0.94f),
                            contentColor = colors.onSurface,
                            border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
                            tonalElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(
                                        R.string.streaming_web_loading,
                                        stringResource(service.nameRes),
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }

                if (webError) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = colors.surfaceContainer.copy(alpha = 0.97f),
                        contentColor = colors.onSurface,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = colors.tertiary,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.streaming_web_error_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.streaming_web_error_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { retry() },
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                            TextButton(onClick = { openInBrowser() }) {
                                Text(stringResource(R.string.streaming_open_in_browser))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWarning) {
        StreamingWarningDialog(onDismiss = { showWarning = false })
    }
    if (showSearch) {
        StreamingSearchDialog(
            service = service,
            onDismiss = { showSearch = false },
            onSearch = { query -> submitSearch(query) },
        )
    }
    if (showVkLoginPrompt) {
        AlertDialog(
            onDismissRequest = { showVkLoginPrompt = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text(stringResource(R.string.streaming_vk_login_title)) },
            text = { Text(stringResource(R.string.streaming_vk_login_text)) },
            confirmButton = {
                Button(
                    onClick = {
                        showVkLoginPrompt = false
                        openVkSignIn()
                    },
                ) {
                    Text(stringResource(R.string.streaming_vk_sign_in))
                }
            },
            dismissButton = {
                TextButton(onClick = { showVkLoginPrompt = false }) {
                    Text(stringResource(R.string.warning_decline))
                }
            },
        )
    }
    if (searchUnavailable) {
        AlertDialog(
            onDismissRequest = { searchUnavailable = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text(stringResource(R.string.streaming_search_title)) },
            text = { Text(stringResource(R.string.streaming_search_unavailable)) },
            confirmButton = {
                TextButton(onClick = { searchUnavailable = false }) {
                    Text(stringResource(R.string.streaming_close))
                }
            },
        )
    }
}

@Composable
private fun StreamingSearchBar(
    service: StreamingService,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(
                    R.string.streaming_search_hint,
                    stringResource(service.nameRes),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StreamingSearchDialog(
    service: StreamingService,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
) {
    var query by remember(service.key) { mutableStateOf(TextFieldValue("")) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme

    fun submit() {
        if (query.text.isNotBlank()) {
            focusManager.clearFocus()
            onSearch(query.text)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.primary,
            )
        },
        title = {
            Text(
                text = stringResource(
                    R.string.streaming_search_hint,
                    stringResource(service.nameRes),
                ),
            )
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    placeholder = { Text(stringResource(R.string.streaming_search_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                enabled = query.text.isNotBlank(),
            ) {
                Text(stringResource(R.string.streaming_search_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.warning_decline))
            }
        },
    )
}

private const val VK_LOGGED_IN_CHECK_JS =
    "(function(){try{return !!(window.vk && Number(window.vk.id) > 0);}catch(e){return false;}})()"

private const val VK_CLICK_SIGN_IN_JS =
    "(function(){try{var re=/^(sign in|sign in to vk|войти|войти в vk)$/i;" +
        "var els=Array.prototype.slice.call(document.querySelectorAll('button,a'));" +
        "var el=els.find(function(e){return re.test((e.innerText||'').trim());});" +
        "if(el){el.click();return 'clicked';}return 'none';}catch(e){return 'none';}})()"

private const val VK_LOGIN_URL = "https://vk.com/login"

private val streamingDocumentClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}

/**
 * Fetches a main-frame HTML document with desktop User-Agent and desktop client hints while
 * sharing the WebView cookie jar, so services that branch on Sec-CH-UA headers serve their
 * full web player. Returns null on any failure so WebView can fall back to a normal request.
 */
private fun fetchDesktopDocument(url: String): WebResourceResponse? {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null
    return try {
        val cookieManager = CookieManager.getInstance()
        val cookies = cookieManager.getCookie(url)
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", StreamingService.DESKTOP_USER_AGENT)
            .header(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
            )
            .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
            .header(
                "sec-ch-ua",
                "\"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\", \"Google Chrome\";v=\"131\"",
            )
            .header("sec-ch-ua-mobile", "?0")
            .header("sec-ch-ua-platform", "\"Windows\"")
            .header("Upgrade-Insecure-Requests", "1")
        if (!cookies.isNullOrBlank()) {
            requestBuilder.header("Cookie", cookies)
        }
        streamingDocumentClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) return null
            response.headers("Set-Cookie").forEach { cookie ->
                cookieManager.setCookie(url, cookie)
            }
            cookieManager.flush()
            val body = response.body?.bytes() ?: return null
            val contentType = response.header("Content-Type") ?: "text/html; charset=utf-8"
            val mimeType = contentType.substringBefore(";").trim().ifEmpty { "text/html" }
            val charset = Regex("charset=([^;]+)", RegexOption.IGNORE_CASE)
                .find(contentType)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                ?.trim('"')
                ?: "utf-8"
            val headers = mutableMapOf<String, String>()
            response.header("Cache-Control")?.let { headers["Cache-Control"] = it }
            response.header("Content-Language")?.let { headers["Content-Language"] = it }
            WebResourceResponse(
                mimeType,
                charset,
                response.code,
                response.message.ifBlank { "OK" },
                headers,
                ByteArrayInputStream(body),
            )
        }
    } catch (_: Exception) {
        null
    }
}
