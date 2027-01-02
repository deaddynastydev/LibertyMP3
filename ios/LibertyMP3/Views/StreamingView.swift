import SwiftUI
import WebKit

// MARK: - Streaming service catalogue (official web players only)

struct StreamingServiceItem: Identifiable {
    let id: String
    let nameKey: String
    let descKey: String
    let url: String
    let monogram: String
    let accent: Color
    let desktopUA: Bool
    let searchTemplate: String?
    let searchRequiresVKLogin: Bool

    func searchURL(query: String) -> URL? {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, let template = searchTemplate else { return nil }
        let allowed = CharacterSet.urlQueryAllowed.subtracting(CharacterSet(charactersIn: "&+=?#"))
        let encoded = trimmed.addingPercentEncoding(withAllowedCharacters: allowed) ?? trimmed
        return URL(string: template.replacingOccurrences(of: "%s", with: encoded))
    }

    static let desktopUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    static let all: [StreamingServiceItem] = [
        StreamingServiceItem(
            id: "yandex_music", nameKey: "streaming_service_yandex", descKey: "streaming_service_yandex_desc",
            url: "https://music.yandex.ru/", monogram: "Я", accent: Color(red: 1.0, green: 0.8, blue: 0.0),
            desktopUA: true, searchTemplate: "https://music.yandex.ru/search?text=%s", searchRequiresVKLogin: false
        ),
        StreamingServiceItem(
            id: "zvuk", nameKey: "streaming_service_zvuk", descKey: "streaming_service_zvuk_desc",
            url: "https://zvuk.com/", monogram: "З", accent: Color(red: 0.48, green: 0.17, blue: 1.0),
            desktopUA: false, searchTemplate: "https://zvuk.com/search?q=%s", searchRequiresVKLogin: false
        ),
        StreamingServiceItem(
            id: "apple_music", nameKey: "streaming_service_apple", descKey: "streaming_service_apple_desc",
            url: "https://music.apple.com/", monogram: "AM", accent: Color(red: 0.98, green: 0.18, blue: 0.28),
            desktopUA: false, searchTemplate: "https://music.apple.com/search?term=%s", searchRequiresVKLogin: false
        ),
        StreamingServiceItem(
            id: "vk_music", nameKey: "streaming_service_vk", descKey: "streaming_service_vk_desc",
            url: "https://vk.com/audio", monogram: "VK", accent: Color(red: 0.0, green: 0.47, blue: 1.0),
            desktopUA: true, searchTemplate: "https://vk.com/audio?q=%s", searchRequiresVKLogin: true
        ),
        StreamingServiceItem(
            id: "youtube_music", nameKey: "streaming_service_youtube", descKey: "streaming_service_youtube_desc",
            url: "https://music.youtube.com/", monogram: "YT", accent: Color(red: 1.0, green: 0.0, blue: 0.2),
            desktopUA: false, searchTemplate: "https://music.youtube.com/search?q=%s", searchRequiresVKLogin: false
        ),
        StreamingServiceItem(
            id: "spotify", nameKey: "streaming_service_spotify", descKey: "streaming_service_spotify_desc",
            url: "https://open.spotify.com/", monogram: "S", accent: Color(red: 0.11, green: 0.73, blue: 0.33),
            desktopUA: false, searchTemplate: "https://open.spotify.com/search/%s", searchRequiresVKLogin: false
        ),
        StreamingServiceItem(
            id: "deezer", nameKey: "streaming_service_deezer", descKey: "streaming_service_deezer_desc",
            url: "https://www.deezer.com/", monogram: "D", accent: Color(red: 0.64, green: 0.22, blue: 1.0),
            desktopUA: false, searchTemplate: "https://www.deezer.com/search/%s", searchRequiresVKLogin: false
        ),
        StreamingServiceItem(
            id: "soundcloud", nameKey: "streaming_service_soundcloud", descKey: "streaming_service_soundcloud_desc",
            url: "https://m.soundcloud.com/", monogram: "SC", accent: Color(red: 1.0, green: 0.33, blue: 0.0),
            desktopUA: false, searchTemplate: "https://m.soundcloud.com/search?q=%s", searchRequiresVKLogin: false
        )
    ]
}

// MARK: - Flow: warning gate -> services list -> embedded web player

private enum StreamingStep {
    case warning
    case list
    case service
}

struct StreamingFlowView: View {
    let onExit: () -> Void
    @State private var step: StreamingStep = .warning
    @State private var selected: StreamingServiceItem?

    var body: some View {
        ZStack {
            AppBackground()
            switch step {
            case .warning:
                StreamingWarningGate(
                    onAccept: { step = .list },
                    onDecline: onExit
                )
            case .list:
                StreamingServicesList(
                    onBack: onExit,
                    onOpen: { service in
                        selected = service
                        step = .service
                    }
                )
            case .service:
                if let service = selected {
                    StreamingWebScreen(
                        service: service,
                        onBackToList: {
                            selected = nil
                            step = .list
                        }
                    )
                } else {
                    Color.clear.onAppear {
                        selected = nil
                        step = .list
                    }
                }
            }
        }
    }
}

private struct StreamingWarningGate: View {
    let onAccept: () -> Void
    let onDecline: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack(spacing: 10) {
                    ZStack {
                        Circle().fill(Color.orange.opacity(0.2)).frame(width: 44, height: 44)
                        Image(systemName: "exclamationmark.triangle.fill")
                            .foregroundColor(.orange)
                            .font(.system(size: 20))
                    }
                    Text(L("streaming_warning_title"))
                        .font(.title2.weight(.bold))
                }
                Text(L("streaming_warning_text_1"))
                    .font(.subheadline)
                    .fixedSize(horizontal: false, vertical: true)
                Text(L("streaming_warning_text_2"))
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                Button(action: onAccept) {
                    Text(L("streaming_warning_accept"))
                        .font(.subheadline.weight(.semibold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                }
                .buttonStyle(.borderedProminent)
                .tint(.harmoniaPrimary)
                .padding(.top, 4)
                Button(action: onDecline) {
                    Text(L("warning_decline"))
                        .font(.subheadline.weight(.semibold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 11)
                }
                .buttonStyle(.bordered)
            }
            .padding(20)
            .harmoniaCard(cornerRadius: 28)
            .padding(.horizontal, 18)
            .padding(.vertical, 24)
        }
    }
}

private struct StreamingServicesList: View {
    let onBack: () -> Void
    let onOpen: (StreamingServiceItem) -> Void
    @State private var query = ""

    private var filtered: [StreamingServiceItem] {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if trimmed.isEmpty { return StreamingServiceItem.all }
        return StreamingServiceItem.all.filter { item in
            L(item.nameKey).lowercased().contains(trimmed) || item.id.contains(trimmed)
        }
    }

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                HStack(spacing: 10) {
                    Button(action: onBack) {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 15, weight: .bold))
                            .frame(width: 38, height: 38)
                            .background(Circle().fill(Color.harmoniaCard))
                            .overlay(Circle().stroke(Color.harmoniaCardBorder, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(L("back"))
                    VStack(alignment: .leading, spacing: 1) {
                        Text(L("streaming_title"))
                            .font(.title2.weight(.heavy))
                        Text(L("streaming_subtitle"))
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    Spacer()
                }
                HStack(spacing: 8) {
                    Image(systemName: "exclamationmark.triangle.fill")
                        .foregroundColor(.orange)
                        .font(.footnote)
                    Text(L("streaming_warning_banner"))
                        .font(.caption)
                        .foregroundColor(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 9)
                .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color.orange.opacity(0.12)))

                HarmoniaSearchField(placeholder: L("search_hint"), text: $query)

                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 7) {
                        Image(systemName: "info.circle.fill")
                            .foregroundColor(.harmoniaPrimary)
                        Text(L("streaming_info_title"))
                            .font(.subheadline.weight(.semibold))
                    }
                    Text(L("streaming_info_text"))
                        .font(.footnote)
                        .foregroundColor(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .harmoniaCard(cornerRadius: 20)

                ForEach(filtered) { service in
                    Button(action: { onOpen(service) }) {
                        HStack(spacing: 12) {
                            ZStack {
                                Circle().fill(service.accent.opacity(0.18)).frame(width: 46, height: 46)
                                Text(service.monogram)
                                    .font(.system(size: 15, weight: .heavy))
                                    .foregroundColor(service.accent)
                            }
                            VStack(alignment: .leading, spacing: 2) {
                                Text(L(service.nameKey))
                                    .font(.body.weight(.semibold))
                                    .foregroundColor(.primary)
                                    .lineLimit(1)
                                Text(L(service.descKey))
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                                    .lineLimit(2)
                                    .multilineTextAlignment(.leading)
                            }
                            Spacer(minLength: 4)
                            Text(L("streaming_open_service"))
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(.harmoniaPrimary)
                            Image(systemName: "chevron.right")
                                .font(.footnote.weight(.semibold))
                                .foregroundColor(.harmoniaPrimary)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 11)
                        .harmoniaCard(cornerRadius: 20)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 16)
        }
        .scrollDismissesKeyboard(.immediately)
    }
}

private struct StreamingWebScreen: View {
    let service: StreamingServiceItem
    let onBackToList: () -> Void

    @State private var targetURL: URL
    @State private var searchText = ""
    @State private var reloadToken = 0
    @State private var isLoading = true
    @State private var progress: Double = 0
    @State private var canGoBack = false
    @State private var canGoForward = false
    @State private var pageTitle = ""
    @State private var failed = false
    @State private var showVKLoginAlert = false
    @State private var showUnavailableAlert = false

    init(service: StreamingServiceItem, onBackToList: @escaping () -> Void) {
        self.service = service
        self.onBackToList = onBackToList
        _targetURL = State(initialValue: URL(string: service.url) ?? URL(string: "https://example.com")!)
    }

    var body: some View {
        VStack(spacing: 0) {
            topBar
            HarmoniaSearchField(
                placeholder: L("streaming_search_hint", L(service.nameKey)),
                text: $searchText,
                onSubmit: { performSearch() }
            )
            .padding(.horizontal, 12)
            .padding(.bottom, 8)
            if isLoading {
                ProgressView(value: min(max(progress, 0.05), 1.0))
                    .tint(.harmoniaPrimary)
            } else {
                Divider().opacity(0.4)
            }
            ZStack {
                WebView(
                    url: targetURL,
                    userAgent: service.desktopUA ? StreamingServiceItem.desktopUserAgent : nil,
                    reloadToken: reloadToken,
                    isLoading: $isLoading,
                    progress: $progress,
                    canGoBack: $canGoBack,
                    canGoForward: $canGoForward,
                    pageTitle: $pageTitle,
                    failed: $failed
                )
                if failed {
                    VStack(spacing: 12) {
                        ErrorStateView(
                            title: L("streaming_web_error_title"),
                            subtitle: L("streaming_web_error_subtitle"),
                            retryTitle: L("retry"),
                            onRetry: {
                                failed = false
                                reloadToken += 1
                            }
                        )
                        Button(action: openInBrowser) {
                            Label(L("streaming_open_in_browser"), systemImage: "safari")
                                .font(.subheadline.weight(.semibold))
                        }
                        .buttonStyle(.bordered)
                        .tint(.harmoniaPrimary)
                    }
                    .padding(16)
                    .harmoniaCard(cornerRadius: 24)
                    .padding(.horizontal, 20)
                }
            }
            bottomBar
        }
        .background(AppBackground())
        .alert(L("streaming_vk_login_title"), isPresented: $showVKLoginAlert) {
            Button(L("streaming_vk_sign_in")) {
                if let url = URL(string: service.url) {
                    targetURL = url
                    reloadToken += 1
                }
            }
            Button(L("warning_decline"), role: .cancel) {}
        } message: {
            Text(L("streaming_vk_login_text"))
        }
        .alert(L("streaming_search_title"), isPresented: $showUnavailableAlert) {
            Button(L("update_ok"), role: .cancel) {}
        } message: {
            Text(L("streaming_search_unavailable"))
        }
    }

    private var topBar: some View {
        HStack(spacing: 8) {
            Button(action: onBackToList) {
                Image(systemName: "chevron.left")
                    .font(.system(size: 15, weight: .bold))
                    .frame(width: 36, height: 36)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L("back"))
            VStack(alignment: .leading, spacing: 0) {
                Text(L(service.nameKey))
                    .font(.subheadline.weight(.bold))
                    .lineLimit(1)
                if !pageTitle.isEmpty {
                    Text(pageTitle)
                        .font(.caption2)
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
            }
            Spacer()
            Button(action: {
                failed = false
                NotificationCenter.default.post(name: .webViewReload, object: nil)
            }) {
                Image(systemName: "arrow.clockwise")
                    .font(.system(size: 15, weight: .semibold))
                    .frame(width: 36, height: 36)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L("external_refresh"))
            Button(action: {
                hideKeyboard()
                onBackToList()
            }) {
                Image(systemName: "xmark")
                    .font(.system(size: 14, weight: .bold))
                    .frame(width: 36, height: 36)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L("streaming_close"))
        }
        .padding(.horizontal, 10)
        .padding(.top, 4)
        .padding(.bottom, 4)
    }

    private var bottomBar: some View {
        HStack(spacing: 18) {
            Button(action: {
                NotificationCenter.default.post(name: .webViewGoBack, object: nil)
            }) {
                Image(systemName: "chevron.left")
                    .font(.system(size: 17, weight: .semibold))
                    .frame(width: 40, height: 36)
            }
            .buttonStyle(.plain)
            .disabled(!canGoBack)
            .opacity(canGoBack ? 1 : 0.35)
            .accessibilityLabel(L("back"))
            Button(action: {
                NotificationCenter.default.post(name: .webViewGoForward, object: nil)
            }) {
                Image(systemName: "chevron.right")
                    .font(.system(size: 17, weight: .semibold))
                    .frame(width: 40, height: 36)
            }
            .buttonStyle(.plain)
            .disabled(!canGoForward)
            .opacity(canGoForward ? 1 : 0.35)
            Spacer()
            Button(action: openInBrowser) {
                HStack(spacing: 6) {
                    Image(systemName: "safari")
                    Text(L("streaming_open_in_browser"))
                }
                .font(.footnote.weight(.semibold))
                .foregroundColor(.harmoniaPrimary)
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(.ultraThinMaterial)
    }

    private func openInBrowser() {
        if let url = URL(string: service.url) {
            UIApplication.shared.open(url)
        }
    }

    private func performSearch() {
        let trimmed = searchText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        guard let url = service.searchURL(query: trimmed) else {
            showUnavailableAlert = true
            return
        }
        if service.searchRequiresVKLogin {
            WKWebsiteDataStore.default().httpCookieStore.getAllCookies { cookies in
                let signedIn = cookies.contains { cookie in
                    (cookie.name == "remixsid" || cookie.name == "remixsid6") && !cookie.value.isEmpty
                }
                DispatchQueue.main.async {
                    if signedIn {
                        openSearchURL(url)
                    } else {
                        showVKLoginAlert = true
                    }
                }
            }
            return
        }
        openSearchURL(url)
    }

    private func openSearchURL(_ url: URL) {
        hideKeyboard()
        failed = false
        targetURL = url
        reloadToken += 1
    }
}

extension Notification.Name {
    static let webViewGoBack = Notification.Name("LibertyMP3.webViewGoBack")
    static let webViewGoForward = Notification.Name("LibertyMP3.webViewGoForward")
    static let webViewReload = Notification.Name("LibertyMP3.webViewReload")
}

// MARK: - WKWebView wrapper

struct WebView: UIViewRepresentable {
    let url: URL
    let userAgent: String?
    let reloadToken: Int
    @Binding var isLoading: Bool
    @Binding var progress: Double
    @Binding var canGoBack: Bool
    @Binding var canGoForward: Bool
    @Binding var pageTitle: String
    @Binding var failed: Bool

    func makeCoordinator() -> Coordinator {
        Coordinator(self)
    }

    func makeUIView(context: Context) -> WKWebView {
        let configuration = WKWebViewConfiguration()
        configuration.allowsInlineMediaPlayback = true
        configuration.mediaTypesRequiringUserActionForPlayback = []
        configuration.websiteDataStore = .default()
        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.navigationDelegate = context.coordinator
        webView.uiDelegate = context.coordinator
        webView.allowsBackForwardNavigationGestures = true
        context.coordinator.webView = webView
        context.coordinator.observe(webView)
        context.coordinator.startObservingNotifications()
        context.coordinator.load(url: url, userAgent: userAgent, reloadToken: reloadToken)
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {
        context.coordinator.parent = self
        if context.coordinator.lastReloadToken != reloadToken || context.coordinator.lastURL != url.absoluteString {
            context.coordinator.load(url: url, userAgent: userAgent, reloadToken: reloadToken)
        }
    }

    static func dismantleUIView(_ uiView: WKWebView, coordinator: Coordinator) {
        coordinator.stopObservingNotifications()
        uiView.stopLoading()
        uiView.navigationDelegate = nil
        uiView.uiDelegate = nil
    }

    final class Coordinator: NSObject, WKNavigationDelegate, WKUIDelegate {
        var parent: WebView
        weak var webView: WKWebView?
        var lastURL = ""
        var lastReloadToken = -1
        private var observations: [NSKeyValueObservation] = []
        private var notificationTokens: [NSObjectProtocol] = []

        init(_ parent: WebView) {
            self.parent = parent
        }

        func startObservingNotifications() {
            let center = NotificationCenter.default
            notificationTokens.append(center.addObserver(forName: .webViewGoBack, object: nil, queue: .main) { [weak self] _ in
                self?.webView?.goBack()
            })
            notificationTokens.append(center.addObserver(forName: .webViewGoForward, object: nil, queue: .main) { [weak self] _ in
                self?.webView?.goForward()
            })
            notificationTokens.append(center.addObserver(forName: .webViewReload, object: nil, queue: .main) { [weak self] _ in
                guard let self = self, let webView = self.webView else { return }
                if webView.url != nil {
                    webView.reload()
                } else {
                    self.load(url: self.parent.url, userAgent: self.parent.userAgent, reloadToken: self.parent.reloadToken)
                }
            })
        }

        func stopObservingNotifications() {
            let center = NotificationCenter.default
            notificationTokens.forEach { center.removeObserver($0) }
            notificationTokens.removeAll()
        }

        func observe(_ webView: WKWebView) {
            observations.append(webView.observe(\.estimatedProgress, options: [.new]) { [weak self] wv, _ in
                let value = wv.estimatedProgress
                DispatchQueue.main.async { self?.parent.progress = value }
            })
            observations.append(webView.observe(\.isLoading, options: [.new]) { [weak self] wv, _ in
                let value = wv.isLoading
                DispatchQueue.main.async { self?.parent.isLoading = value }
            })
            observations.append(webView.observe(\.canGoBack, options: [.new]) { [weak self] wv, _ in
                let value = wv.canGoBack
                DispatchQueue.main.async { self?.parent.canGoBack = value }
            })
            observations.append(webView.observe(\.canGoForward, options: [.new]) { [weak self] wv, _ in
                let value = wv.canGoForward
                DispatchQueue.main.async { self?.parent.canGoForward = value }
            })
            observations.append(webView.observe(\.title, options: [.new]) { [weak self] wv, _ in
                let value = wv.title ?? ""
                DispatchQueue.main.async { self?.parent.pageTitle = value }
            })
        }

        func load(url: URL, userAgent: String?, reloadToken: Int) {
            lastURL = url.absoluteString
            lastReloadToken = reloadToken
            guard let webView = webView else { return }
            if let userAgent = userAgent {
                webView.customUserAgent = userAgent
            }
            DispatchQueue.main.async { [weak self] in
                self?.parent.failed = false
                self?.parent.isLoading = true
            }
            webView.load(URLRequest(url: url))
        }

        func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
            DispatchQueue.main.async {
                self.parent.failed = false
                self.parent.isLoading = true
            }
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            DispatchQueue.main.async {
                self.parent.isLoading = false
                self.parent.progress = 1.0
                self.parent.failed = false
                self.parent.canGoBack = webView.canGoBack
                self.parent.canGoForward = webView.canGoForward
                self.parent.pageTitle = webView.title ?? ""
            }
        }

        func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
            handleFailure(error)
        }

        func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
            handleFailure(error)
        }

        private func handleFailure(_ error: Error) {
            let nsError = error as NSError
            if nsError.domain == NSURLErrorDomain && nsError.code == NSURLErrorCancelled { return }
            if nsError.domain == "WebKitErrorDomain" && nsError.code == 102 { return } // frame load interrupted
            DispatchQueue.main.async {
                self.parent.isLoading = false
                self.parent.failed = true
            }
        }

        func webView(
            _ webView: WKWebView,
            decidePolicyFor navigationAction: WKNavigationAction,
            decisionHandler: @escaping (WKNavigationActionPolicy) -> Void
        ) {
            guard let url = navigationAction.request.url else {
                decisionHandler(.allow)
                return
            }
            let scheme = url.scheme?.lowercased() ?? ""
            if scheme == "http" || scheme == "https" || scheme == "about" || scheme == "blob" || scheme == "data" {
                decisionHandler(.allow)
                return
            }
            if UIApplication.shared.canOpenURL(url) {
                UIApplication.shared.open(url)
            }
            decisionHandler(.cancel)
        }

        func webView(
            _ webView: WKWebView,
            createWebViewWith configuration: WKWebViewConfiguration,
            for navigationAction: WKNavigationAction,
            windowFeatures: WKWindowFeatures
        ) -> WKWebView? {
            if navigationAction.targetFrame == nil, let url = navigationAction.request.url {
                webView.load(URLRequest(url: url))
            }
            return nil
        }
    }
}
