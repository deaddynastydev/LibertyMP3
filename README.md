# LibertyMP3

**Free and legal music streaming for Android and iOS, powered by the Internet Archive.**

**Languages:** English | [Русский](README.ru.md) | [Português (Brasil)](README.pt-BR.md) | [简体中文](README.zh-CN.md)

**Version:** 0.6.0

> **Android compatibility:** LibertyMP3 works on **Android 8.0 Oreo (API 26) and newer**.
> It is built with `compileSdk 36` / `targetSdk 36` and has been tested on **Android 16 (API 36)**.
> It supports phones, tablets and foldables, portrait and landscape layouts.
> **iOS 16+:** native SwiftUI app distributed as an unsigned IPA for AltStore/SideStore. Add the source `https://deaddynastydev.github.io/LibertyMP3/altstore-source.json` or follow the [iOS guide](docs/IOS.md).

[Download the latest APK](https://github.com/deaddynastydev/LibertyMP3/releases/latest) · [Share landing page](https://deaddynastydev.github.io/LibertyMP3/share/) · [Project page](https://deaddynastydev.github.io/LibertyMP3/) · [iOS IPA (unsigned)](https://github.com/deaddynastydev/LibertyMP3/releases/latest) · [iOS install guide](docs/IOS.md)

---

## Features

- **Free streaming from the Internet Archive** — Creative Commons netlabel releases, Live Music Archive concerts and public-domain 78 rpm records. No API keys, no account, no subscription, no ads.
- **24 categories** — Featured, Live concerts, Vintage 78s, Jazz, Electronic, Classical, Ambient, Rock, Blues, Folk, Hip-hop, Pop, Soul, Funk, Reggae, Metal, Punk, Indie, Country, Latin, Lo-fi, Soundtrack, Gospel, Instrumental.
- **Two separate actions on every track** — the **heart** adds a track to Favorites *without downloading it*; the **download** icon saves the audio for offline listening.
- **Offline downloads** — tracks are saved to app-specific storage (`Android/data/com.libertymp3.player/files/Music/downloads`). Downloaded tracks play without an internet connection, show their progress while downloading and can be deleted from **Library → Downloads**.
- **Personal mix “For you”** — a Yandex Music–style recommender that builds a taste profile from your **favorites** (weight 1.0), **downloads** (stronger signal, weight 1.35) and recent listening history (light signal, weight 0.45). It scores unseen tracks from a multi-genre pool by artist, genre, album and keyword affinity, limits repeats of the same artist/album, and weaves in ~25% exploration picks from less-listened genres. Everything runs on-device — no server, no tracking. With no signals yet it shows a balanced cross-genre selection.
- **Share tracks with a link** — tapping **Share** sends a link like `https://deaddynastydev.github.io/LibertyMP3/share/?t=…`.
  - If LibertyMP3 is installed, the landing page immediately launches the app via `libertymp3://track?t=…` (deep link) and opens the shared track in the player.
  - If the app is not installed, the page redirects to [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest) so the person can download it.
- **Additional third-party sources: Zaycev.net, Hitmo.net and Hitmos.fm** — charts and search on each source, right from the “More music sources” card on Home. Before any of these sources can be opened, a blocking warning screen explains that LibertyMP3 is not affiliated with those websites and that **the user bears personal responsibility** for listening to and using their music. Acceptance is stored on the device; the warning can be reopened from Settings or from the banner on each source screen.
- **Live loading beyond 25 tracks** — panels, card grids and track lists on Zaycev.net, Hitmo.net and Hitmos.fm load the next page automatically as you scroll (infinite scroll with a “Load more” fallback).
- **Panels on external sources** — Genres, Top charts, Rated tracks, Collections, Top albums, Popular artists and New releases; cards open into playable track lists with pagination.
- **Adaptive custom music sites** — add any site link with the “Add site” chip shown to the right of the built-in sources. The app analyses the site once and adapts it like the built-in sources: the same 7 panels (Genres, Top charts, Rated tracks, Collections, Top albums, Popular artists, New releases), cards that open into track lists, search, pagination and infinite scroll. It understands HTML track lists, `<audio>`/direct links, JSON-LD (MusicRecording / MusicAlbum / MusicPlaylist), embedded JSON payloads (Next.js/RSC, `data-*` attributes), RSS/Atom feeds and podcast feeds; when a site has no genre/artist navigation the app still groups tracks by genres, artists and albums automatically. If nothing playable can be found the site opens in an embedded WebView. Custom sites are saved on the device and can be deleted from the add dialog or the source screen; playback uses browser-like headers so hotlink-protected sites work. The responsibility warning applies to them too.
- **Streaming services section** — a separate section on Home opens the official web players of Yandex Music, Zvuk (SberZvuk), Apple Music, VK Music, YouTube Music, Spotify, Deezer and SoundCloud inside the app. VK Music and Yandex Music load their full desktop web player, so playlists, charts, collections, genre mixes and search work instead of a cut-down mobile page; every service has an in-app search bar with its official search URL, and links opened via `window.open`/`target="_blank"` are routed back into the player. Every entry starts with a blocking responsibility warning: LibertyMP3 is not affiliated with these services, does not host their music and does not bypass DRM, logins, subscriptions or paid restrictions — listening is available only on each service’s own terms.
- **In-app updates from GitHub** — on launch the app checks the latest GitHub release and offers to update when a newer version is published. The APK is downloaded inside the app with progress, verified against the release SHA-256 digest and the app’s signing certificate, then installed through Android’s package installer (with the required “Install unknown apps” permission flow). Settings → App updates shows the current version, any available update and a manual “Check for updates” button.
- **Sound Wave (formerly “For you”)** — the personal recommendation tab is now an animated Sound Wave: a gradient hero with a live waveform, a single “Start the wave” button, the list of wave sources and a counter of third-party picks. The wave mixes the Internet Archive with Zaycev.net, Hitmo.net, Hitmos.fm and up to three user-added sites; at least ~35% of the 30-track stream comes from third-party sources while personal picks stay at the top. External tracks play, can be favorited and downloaded like any other track; liking/downloading retunes the wave.
- **Unlimited search loading on built-in sources** — search results keep loading while you scroll until the site runs out: Hitmo.net now uses the site’s Next.js pagination action and loads every page (e.g., all 300 “linkin park” tracks instead of stopping at 60), Zaycev.net pages through the whole API result, and Hitmos.fm loads all results its backend provides.
- **Search inputs fixed in every panel** — typing in Archive Search, Radio, built-in third-party sources (Zaycev.net, Hitmo.net, Hitmos.fm) and the in-app search of streaming services no longer resets the caret or drops spaces. Each search field keeps its own text state (caret and IME composition survive) and the debounced request uses a trimmed copy while the raw typed text stays untouched, so “rock fm” or “linkin park” can be typed at any speed.
- **iOS app (SwiftUI, iOS 16+)** — a native port with Home, the animated Sound Wave, Search, Library (favorites + offline downloads), Radio, built-in third-party sources, streaming services as official web players in WKWebView, background playback with lock-screen controls, Settings (appearance, 4 languages, update check) and the same search-input fix. It ships as an **unsigned IPA** that AltStore/SideStore/Sideloadly re-sign on device with your Apple ID; the AltStore source is `docs/altstore-source.json`. See the [iOS guide](docs/IOS.md).
- **Radio** — a dedicated Radio tab powered by radio-vibe.com: Popular, Rating, Genres and Countries, station search and infinite loading of station lists. MP3 and HLS (`.m3u8`) streams play in the background player (includes a lightweight HLS module).
- **6 themes** — Device (follows system dark/light mode and wallpaper colors / Material You on Android 12+), Light, Dark, Soft cream, Azure blue, Deep space blue.
- **4 languages** — English, Русский, Português, 简体中文, plus “System default”. The language can be changed in Settings and is also exposed to Android 13+ per-app language settings.
- **Full-featured player** — play/pause, next/previous, seek, shuffle, repeat (off/all/one), queue, favorites, downloads, background playback with a media notification, audio focus, noisy-headphone handling, automatic skip of unavailable tracks.
- **Search** — artists, albums and genres from the Internet Archive with suggestions and debouncing.
- **Adaptive layout** — edge-to-edge UI, dynamic system bars, a two-column player in landscape and a responsive grid on tablets.

## Screenshots

| | |
|---|---|
| ![Home](screenshots/01_home_english_device.png) | ![For you](screenshots/02_for_you_english.png) |
| ![Player](screenshots/03_player_english.png) | ![Soft cream theme](screenshots/05_home_soft_cream.png) |
| ![Deep space theme](screenshots/06_home_space.png) | ![Russian home](screenshots/08_home_russian_space.png) |
| ![Portuguese home](screenshots/12_home_portuguese.png) | ![Chinese home](screenshots/14_home_chinese.png) |
| ![More music sources](screenshots/18_home_sources_card.png) | ![Responsibility warning](screenshots/19_warning_english.png) |
| ![Zaycev.net source](screenshots/20_zaycev_net.png) | ![Hitmo.net source](screenshots/21_hitmo_net.png) |
| ![Hitmos.fm source](screenshots/22_hitmos_fm.png) | ![Russian warning](screenshots/23_warning_russian.png) |
| ![Radio](screenshots/24_radio_popular.png) | ![Radio genres](screenshots/25_radio_genres.png) |
| ![Zaycev.net panels](screenshots/26_zaycev_collections.png) | ![Custom site on Home](screenshots/27_home_custom_site.png) |
| ![Add music site](screenshots/28_add_music_site.png) | ![Custom source screen](screenshots/29_custom_source.png) |
| ![Radio in Russian](screenshots/30_radio_russian.png) | ![Custom site warning](screenshots/31_warning_custom_site.png) |
| ![Hitmos.fm charts](screenshots/32_hitmos_top_charts.png) | ![Hitmo.net albums](screenshots/33_hitmo_albums.png) |
| ![Home in Russian](screenshots/34_home_russian.png) | ![Home](screenshots/35_home_english.png) |
| ![Custom sites on Home](screenshots/36_home_custom_sites.png) | ![Custom Bandcamp site](screenshots/37_custom_bandcamp_top.png) |
| ![Bandcamp genre detail](screenshots/38_custom_bandcamp_genre.png) | ![FreeStock top charts](screenshots/39_custom_freestock_top.png) |
| ![FreeStock genres](screenshots/40_custom_freestock_genres.png) | ![FreeStock artists](screenshots/41_custom_freestock_artists.png) |
| ![FreeStock search](screenshots/42_custom_freestock_search.png) | ![Ambientblog custom site](screenshots/43_custom_ambientblog_top.png) |
| ![Ambientblog genres](screenshots/44_custom_ambientblog_genres.png) | ![WebView fallback](screenshots/45_custom_web_fallback.png) |
| ![Streaming services on Home](screenshots/46_home_streaming.png) | ![Streaming responsibility warning](screenshots/47_streaming_warning.png) |
| ![Streaming services list](screenshots/48_streaming_services.png) | ![Yandex Music web player](screenshots/49_streaming_yandex.png) |
| ![Apple Music web player](screenshots/50_streaming_apple.png) | ![VK Music web player](screenshots/51_streaming_vk.png) |
| ![SoundCloud load error with browser fallback](screenshots/52_streaming_error.png) | ![Update available](screenshots/53_update_available.png) |
| ![Downloading update](screenshots/54_update_downloading.png) | ![Ready to install](screenshots/55_update_ready.png) |
| ![System installer](screenshots/56_update_installer.png) | ![App updates in Settings](screenshots/57_settings_updates.png) |
| ![VK Music desktop web player](screenshots/58_streaming_vk_desktop.png) | ![VK Music playlist with playback](screenshots/59_streaming_vk_playlist.png) |
| ![In-app search in a streaming service](screenshots/60_streaming_search_dialog.png) | ![Yandex Music search results](screenshots/61_streaming_yandex_search.png) |
| ![Yandex Music playlist](screenshots/62_streaming_yandex_playlist.png) | ![Apple Music search results](screenshots/63_streaming_apple_search.png) |
| ![VK Music sign-in prompt for search](screenshots/64_streaming_vk_login.png) | |
| ![Sound Wave](screenshots/65_sound_wave.png) | ![Sound Wave with third-party tracks](screenshots/66_sound_wave_tracks.png) |
| ![Sound Wave playing a Hitmo.net track](screenshots/67_sound_wave_playing.png) | ![Hitmo.net search loaded to the end (300 tracks)](screenshots/68_hitmo_search_300.png) |
| ![Search keeps the space in "rock fm"](screenshots/69_search_rock_space_fm.png) | ![Radio search "rock fm"](screenshots/70_radio_rock_fm.png) |
| ![Hitmo.net search "linkin park"](screenshots/71_hitmo_linkin_park.png) | ![Streaming search dialog "linkin park"](screenshots/72_streaming_search_space.png) |

More screenshots are in the [`screenshots/`](screenshots) folder.

## Installation

1. Open [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest) and download `LibertyMP3-v0.6.0.apk`.
2. Allow installation from unknown sources on your Android device and install the APK.
3. Or install via ADB:

```bash
adb install -r LibertyMP3-v0.6.0.apk
```

Minimum requirements: **Android 8.0 (API 26)**, an internet connection for streaming and downloads.

### iOS 16+ (unsigned IPA)

1. Install **AltStore** (with AltServer) or **SideStore**, then add the source `https://deaddynastydev.github.io/LibertyMP3/altstore-source.json`.
2. Open **LibertyMP3** in the source and tap **Get** — AltStore/SideStore downloads `LibertyMP3-v0.6.0-unsigned.ipa` from GitHub Releases and signs it with your Apple ID.
3. Or sideload `LibertyMP3-v0.6.0-unsigned.ipa` manually with Sideloadly/AltStore, trust your Apple ID certificate in Settings → General → VPN & Device Management and enable Developer Mode if asked.

Full instructions, limitations and build steps: [docs/IOS.md](docs/IOS.md).

## How the recommendation algorithm works

The “For you” mix is computed entirely on the device in `RecommendationEngine`:

1. **Taste profile** — favorites, downloads and the last 20 played tracks contribute weighted tokens (titles, artists, albums, archive identifiers), an artist-affinity map, a genre/category-affinity map and an album-affinity map.
2. **Scoring** — every unseen candidate from a pool of 15 diverse genres is scored by artist affinity (×3.2), genre affinity (×2.4), album affinity (×1.6) and capped keyword overlap (×0.9).
3. **Diversity** — top picks are selected greedily with penalties for repeated artists/albums and hard caps (max 3 tracks per artist, max 2 per album in the main part).
4. **Exploration** — about 25% of the mix is filled round-robin from genres with fewer signals and from artists/albums not yet present, so the mix keeps discovering new music.
5. **Cold start** — with no favorites/downloads/history the screen shows a balanced round-robin selection across genres and invites you to like or download a few tracks.
6. Tracks already in favorites, downloads or history are never recommended again.

## Sharing — technical details

- Share links are generated in `ShareLinks.kt` and encode the track as a URL-safe Base64 JSON payload: `https://deaddynastydev.github.io/LibertyMP3/share/?t=<payload>`.
- The static landing page lives in [`docs/share/index.html`](docs/share/index.html) and is hosted on GitHub Pages.
- The app registers the `libertymp3://track` deep-link scheme. When the landing page opens, it tries the deep link twice and — if the page stays visible (app not installed) — redirects to GitHub Releases.
- Deep links are handled on fresh launch and in `onNewIntent`; recreating the activity (theme/language change, rotation) does not replay an old shared track.

## External sources and responsibility

- **Zaycev.net** — public JSON API `zaycev.net/api/external` (top, new releases, search, genres, music collections, artists); playback hashes via `track/filezmeta` and a temporary signed stream URL via `track/play/{hash}`.
- **Hitmo.net** — public pages of `music.hitmo.net` (top 100, search, genres, collections, albums, artists, the home “Новинки музыки” collection); stream URLs are direct MP3 links from `p1.hitmo.net`.
- **Hitmos.fm** — public pages of `i.hitmos.fm` (redirects to `rus.hitmos.fm`: top charts, rated tracks, new releases, genres, collections, albums, artists, search); stream URLs are direct MP3 links from `pl1/pl2.hitmos.fm`.
- **Panels and live loading:** every source exposes the panels Genres, Top charts, Rated tracks, Collections, Top albums, Popular artists and New releases (unavailable sections fall back to the closest equivalent). Card grids open into track lists; lists and grids load the next page automatically when you scroll (with a “Load more” fallback) instead of stopping at 25 tracks.
- **Custom sites:** user-added links appear to the right of the built-in sources and are adapted with the same 7 panels, cards, search and pagination as built-in sources. The repository crawls the site once: it discovers genre/artist/album/collection/chart/new sections from navigation, reads HTML track lists, `<audio>`/direct links, JSON-LD, embedded JSON (Next.js/RSC, `data-*` JSON attributes), RSS/Atom and podcast feeds, and synthesizes genres, artists and albums from track metadata when no navigation exists. Card pages are loaded on demand with pagination; if no audio can be extracted at all the site opens in an embedded WebView. Custom sites can be added or deleted in the “Add music site” dialog and on the source screen. Playback and downloads send a browser User-Agent and a same-origin Referer so hotlink-protected sites work.
- **Radio:** the separate **Radio** tab uses the public pages of `radio-vibe.com` (Popular, Rating, Genres, Countries, search, paginated station lists). Stations play as background streams; both MP3/HTTP(S) and HLS `.m3u8` are supported (`media3-exoplayer-hls`, cleartext allowed for legacy HTTP streams).
- **Streaming services:** the Streaming services section on Home lists Yandex Music (`music.yandex.ru`), Zvuk / SberZvuk (`zvuk.com`), Apple Music (`music.apple.com`), VK Music (`vk.com/audio`), YouTube Music, Spotify, Deezer and SoundCloud. They open in an embedded WebView with cookies, DOM storage, media playback and an “Open in browser” fallback. For VK Music and Yandex Music the app requests the full desktop web player: VK receives a desktop User-Agent (`vk.com/audio` → public desktop `vk.ru/audio` with working playlists, charts, collections and playback); Yandex Music’s main document is fetched with desktop `Sec-CH-UA` client hints and shared WebView cookies, which returns its full web app (search, tabs, playlists) instead of the mobile promo landing. A native “Search in …” bar in every service screen opens the official search URL for that service (VK Music music search requires signing in to VK; the app offers a sign-in prompt and button). Pop-ups from `window.open()`/`target="_blank"` are forwarded into the same WebView, non-HTTP app schemes stay in-app (with `intent://` browser fallback support), and SPA history changes update the URL header. The app does not extract audio, bypass DRM or unlock paid features; free tiers, accounts and subscriptions are governed by each service. A blocking warning about personal responsibility is shown on every entry before the section opens.
- **GitHub updates:** the app checks `api.github.com/repos/deaddynastydev/LibertyMP3/releases/latest` on launch (errors are silent) and offers newer versions in a dialog; “Later” remembers the dismissed version, while Settings → App updates always offers a manual check. The APK is downloaded to app-private storage (`files/updates`), checked against the GitHub release `digest` (SHA-256) or the `.sha256` asset, and its signing certificate is compared with the installed app before Android’s package installer is launched.
- **Sound Wave sources:** the Sound Wave tab builds a 30-track stream from the Internet Archive pool, one popular/new panel from each built-in third-party source (Zaycev.net, Hitmo.net, Hitmos.fm) and up to three user-added sites. Catalogues load in parallel with per-source timeouts and error isolation (Zaycev.net 10 tracks, Hitmo.net and Hitmos.fm 15 each, custom sites 10 each; 12 s / 7 s timeouts) and are cached until the wave is refreshed. The recommender guarantees at least ~35% third-party tracks, replacing only the tail/exploration part so personal picks stay on top, ignores the source-name album placeholder of external tracks for album diversity/affinity, and takes every third cold-start position from a third-party source.
- **Search pagination:** external search keeps loading while the site has more results. Hitmo.net search now calls the site’s Next.js `getSearchTrackList` server action directly (the Next-Action id is read from the page chunks and rediscovered automatically if the site is redeployed; a plain HTML fallback still parses 100 tracks) and follows `paginationInfo.lastPage`, so e.g. “linkin park” loads all 300 tracks (12 pages × 25) and stops at the end. Zaycev.net uses its API `pagesCount` (120 pages × 25 for the same query). Hitmos.fm returns every result its backend provides (the site reports `totalItems: 50, lastPage: 1` for these queries, so 50 is the site’s own end); results with `image: null` are no longer skipped.
- Tracks from these sources can be played, favorited and downloaded offline like any other track in the app.
- **Warning screen:** before the first opening of any third-party source (built-in or custom), the app shows a blocking warning screen. It states that LibertyMP3 is not affiliated with those websites, only plays/downloads audio that they publicly provide, and that **by listening to or using music from these resources the user bears personal responsibility for complying with copyright law, licenses and the rules of those websites**. The user must press “I understand and accept responsibility”; “Cancel” keeps the source closed. Acceptance is stored locally (`external_disclaimer_accepted`) and can be reviewed again from Settings → “Disclaimer about external sources” or from the banner at the top of each source screen.
- Legal note: the content of these third-party websites may be protected by copyright. LibertyMP3 does not host or distribute it; you use those sources at your own responsibility.

## Data source and legality

- Search API: `https://archive.org/advancedsearch.php`
- Metadata API: `https://archive.org/metadata/{identifier}`
- Audio stream / download: `https://archive.org/download/{identifier}/{file}` (MP3/Ogg/FLAC)
- Artwork: `https://archive.org/services/img/{identifier}`

The app does not host or redistribute music itself: everything is streamed or downloaded directly from the Internet Archive under the license chosen by the uploader (Creative Commons, public domain, Live Music Archive terms). The player includes a link to the source page on archive.org for attribution.

## Tech stack

- Kotlin, Jetpack Compose (BOM 2026.05.01, Material 3 1.4.0), AGP 9.0.1 with built-in Kotlin, compose compiler plugin 2.4.10, Gradle 9.1.0
- Media3 ExoPlayer / MediaSession / HLS (`media3-exoplayer-hls`) 1.11.2
- OkHttp 4.12, Gson 2.11, Coil 2.7, Jsoup 1.18.3
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`
- iOS: SwiftUI (iOS 16+), AVFoundation / MediaPlayer (background audio, lock-screen controls), WKWebView for streaming services, SwiftPM core package `LibertyMP3Core`, XcodeGen (`ios/project.yml`), built on macOS via GitHub Actions (`.github/workflows/ios.yml`)

## Project structure

```
app/src/main/java/com/libertymp3/player/
├── HarmoniaApp.kt              Application + AppContainer (HTTP clients, stores)
├── MainActivity.kt             AppCompatActivity, edge-to-edge, deep-link entry point
├── data/
│   ├── Models.kt               Track, FeedCategory, FeedCatalog (24 categories)
│   ├── ArchiveParser.kt        archive.org JSON / duration / URL parsing
│   ├── ArchiveApi.kt           OkHttp API client
│   ├── ArchiveRepository.kt    feeds, search, recommendation pool
│   ├── RecommendationEngine.kt Sound Wave recommendation engine
│   ├── DownloadStore.kt        offline downloads + progress + persistence
│   ├── FavoritesStore.kt       favorites (JSON in SharedPreferences)
│   ├── ListeningHistoryStore.kt recently played tracks
│   ├── ShareLinks.kt           share link encode/decode
│   ├── SettingsStore.kt        theme + per-app language manager
│   ├── ExternalSources.kt      built-in sources, panels, cards, custom source model
│   ├── ExternalParsers.kt      Zaycev JSON + Hitmo/Hitmos HTML/RSC parsers, pagination
│   ├── ExternalMusicRepository.kt paged loading and search pagination for built-in sources
│   ├── CustomSiteModels.kt     models for the adaptive custom-site crawler
│   ├── CustomSiteParser.kt     generic HTML / JSON-LD / embedded JSON / RSS / podcast parser
│   ├── CustomSiteRepository.kt adaptive crawler: panels, details, search, pagination
│   ├── CustomSourceStore.kt    saved custom sites (SharedPreferences)
│   ├── RadioParsers.kt         radio-vibe.com station, genre and country parsers
│   └── RadioRepository.kt      radio: popular, genres, countries, rating, search
│   ├── StreamingServices.kt    streaming catalogue: web-player URLs, desktop mode, search URLs
│   ├── AppUpdate.kt           GitHub release parsing, version comparison, SHA-256 helpers
│   ├── UpdateRepository.kt    update check + verified APK download
│   └── UpdateInstaller.kt     package installer / “install unknown apps” helpers
├── playback/PlaybackService.kt MediaSessionService + ExoPlayer
└── ui/                         ViewModel, theme, components, screens
docs/share/index.html           GitHub Pages share landing page
screenshots/                    app screenshots
ios/LibertyMP3/                 native SwiftUI app (Core, Views, Resources: icon + en/ru/pt-BR/zh-Hans)
ios/Tests/CoreTests.swift       SwiftPM unit tests for the shared core (parsers, recommender, sources)
ios/project.yml                 XcodeGen spec (bundle com.libertymp3.player, iOS 16.0, 0.6.0 / build 8)
docs/altstore-source.json       AltStore/SideStore source pointing at the release IPA
docs/IOS.md, docs/ios.html      iOS installation, limitations and build guide
```

## Build from source

Requirements: JDK 17+ (tested with Zulu JDK 21), Android SDK Platform 36, Build-Tools 36.1.0.

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
# Windows: gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

Android unit tests (55): archive parsing, MP3/Ogg/FLAC selection and private-file filtering, URL encoding, share-link round-trips, 6 recommendation-engine tests (cold start, artist/album boost, downloads outweighing favorites, diversity caps, history signals, known-track exclusion), 5 tests for the Zaycev / Hitmo / Hitmos parsers, 6 tests for collections/artists, cards, pagination limits, radio-vibe.com parsers and custom site extraction, 6 tests for the adaptive custom-site parser (HTML containers, iTunes feeds, JSON-LD + data-tralbum, RSC escaped JSON, JSON API payloads, URL classification, pagination styles and durations), and 10 tests for GitHub updates (version parsing and comparison, APK/checksum asset selection, release digest formats, draft/prerelease rejection and malformed JSON), plus 4 tests for the streaming-service catalogue (desktop web-player selection, User-Agent selection, official search URL templates and query encoding, blank query handling), plus 6 tests for Hitmo/Hitmos search parsing and pagination (Next-Action id discovery, action JSON body, RSC response/pagination parsing, title dedupe, optional artwork) and 4 tests for Sound Wave recommendations (cold-start third-party mix, source album placeholder, personalized third-party share, album-affinity neutrality). iOS port: 18 Swift core unit tests (`swift test` in `ios/`) cover the Internet Archive parser, the 24-category feed catalogue, the Sound Wave recommender (including third-party share) and the Zaycev / Hitmo / Hitmos / radio-vibe parsers; the SwiftUI app is compiled and packaged into the unsigned IPA by the `iOS build` GitHub Actions workflow (`.github/workflows/ios.yml`).

## Privacy and permissions

- No accounts, analytics or ads; all personalization happens locally.
- Permissions: `INTERNET`, `ACCESS_NETWORK_STATE` (streaming/downloads), `WAKE_LOCK` + `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (background playback), `POST_NOTIFICATIONS` (media notification on Android 13+), `REQUEST_INSTALL_PACKAGES` (in-app APK updates from GitHub; every install is confirmed by the user in Android’s package installer). Cleartext HTTP traffic is enabled only so legacy internet-radio streams can play.
- Network requests go to archive.org (music, metadata, artwork), the third-party sources you open (zaycev.net, music.hitmo.net, rus.hitmos.fm, radio-vibe.com), user-added sites you open or refresh, GitHub Pages (share landing page), GitHub API (api.github.com — update checks) and github.com (release page, APK download), as well as the streaming-service websites you open in the Streaming services section (music.yandex.ru, zvuk.com, music.apple.com, vk.com, music.youtube.com, open.spotify.com, deezer.com, soundcloud.com and their CDNs).

## Version 0.6.0

- **Search fix everywhere:** Archive Search, Radio, built-in third-party sources and the streaming-services search dialog now use stateful search fields that keep the caret and IME composition while typing, and the debounced search no longer overwrites the raw query with its trimmed copy. Verified on an Android 16 emulator: “rock” → wait → space → wait → “fm” stays “rock fm” in Search, Radio and third-party sources, and “linkin park” works in the Hitmo.net search and the SoundCloud in-app search.
- **iOS port (SwiftUI, iOS 16+):** native app with Home (24 Internet Archive categories), Sound Wave (35% third-party picks from Zaycev.net, Hitmo.net and Hitmos.fm), Search, Library (favorites + offline downloads), Radio (radio-vibe.com Popular/Genres/Rating/Countries/search), built-in third-party sources, streaming services as official web players in WKWebView with a responsibility warning gate, background audio with lock-screen controls and remote commands, Settings (System/Light/Dark, 4 languages, GitHub update check, disclaimer, about) and share links.
- **iOS distribution:** unsigned `LibertyMP3-v0.6.0-unsigned.ipa` on GitHub Releases (built and tested by the new `iOS build` GitHub Actions workflow on macOS: 18 Swift core unit tests + `xcodebuild`), plus an AltStore/SideStore source at `docs/altstore-source.json` and an install/build guide in [docs/IOS.md](docs/IOS.md). AltStore/SideStore/Sideloadly sign the IPA on device with the user's Apple ID.
- **iOS limitations:** the Android custom-site crawler (“Add site”) is not part of the iOS release; audio playback relies on AVPlayer-supported formats (MP3 is preferred when parsing archive items); the iOS UI was compiled and structurally checked in CI but was not interactively tested on a physical iPhone in this environment.
- 4 new Android screenshots for the search fix (69–72); Android unit tests remain 55, all passing.

## Version 0.5.0

- **Sound Wave instead of “For you”:** the recommendation tab is now an animated Sound Wave with a live waveform hero, one “Start the wave” button, wave-source chips (Internet Archive + third-party catalogues) and a note showing how many of the wave tracks come from third-party sources.
- **Third-party recommendations:** the wave pool merges the Internet Archive with Zaycev.net, Hitmo.net, Hitmos.fm and up to three user-added sites; at least ~35% of the 30-track wave comes from third-party sources while personal picks stay at the top; external tracks play, can be favorited and downloaded like any other track.
- **Unlimited search loading:** Hitmo.net search now uses the site’s Next.js pagination action and loads page after page until the last page (e.g., all 300 “linkin park” tracks instead of stopping at 60); Zaycev.net pages through the whole API result; Hitmos.fm loads every result its backend returns (50 for the tested queries — the site’s own total).
- Fixed duplicate version labels on Hitmo (e.g., “War (Instrumental) (Instrumental)”) and Hitmos results without artwork (`image: null`) being skipped.
- 10 new unit tests (55 total); new strings translated into English, Russian, Portuguese and Chinese.

## Version 0.4.1

- **VK Music fixed:** the service now opens its full desktop web player (`vk.com/audio` → `vk.ru/audio`) with working playlists, charts, collections, genre mixes and playback even before signing in; the broken “VK Mix” screen and “Playlist not loading” errors are gone.
- **Yandex Music fixed:** the app requests Yandex Music with desktop `Sec-CH-UA` client hints and shared WebView cookies, so the full web app (search, tabs, playlists) loads instead of the mobile Plus promo landing.
- **In-app search on every streaming screen:** a “Search in …” bar opens a dialog and navigates to the service’s official search URL (Yandex Music `/search?text=`, VK Music `/audio?q=`, Apple Music `/search?term=`, Zvuk `/search?q=`, YouTube Music, Spotify, Deezer, SoundCloud). VK Music music search requires a VK account — the app shows a clear sign-in prompt and opens the VK sign-in flow.
- **Reliable navigation:** `window.open()` / `target="_blank"` pop-ups (playlists, tracks, login flows) are forwarded into the same WebView; non-HTTP app schemes no longer kick the user out to another app (`intent://` browser fallback is supported); SPA route changes update the URL header.
- 4 new unit tests for the streaming catalogue (45 total); new strings translated into English, Russian, Portuguese and Chinese.

## Version 0.4.0

- **Streaming services section:** a separate Home section with an embedded browser for Yandex Music, Zvuk (SberZvuk), Apple Music, VK Music, YouTube Music, Spotify, Deezer and SoundCloud.
- **Mandatory responsibility warning:** shown every time the user enters the section; explains that LibertyMP3 is not affiliated with these services, does not bypass DRM, subscriptions or paid restrictions, and that listening is available only on each service’s own terms.
- **Web player controls:** cookies and sessions, browser-like User-Agent, refresh, “Open in browser”, back through WebView history, loading progress and an error screen with retry; the native player pauses when a web player opens.
- **In-app GitHub updates:** launch check for the latest release, update dialog with download progress, SHA-256 + signing-certificate verification, Android package installer with the “Install unknown apps” flow, dismiss/Later memory and manual check in Settings → App updates.
- Added `REQUEST_INSTALL_PACKAGES` permission and a FileProvider for update APKs; 10 new unit tests for the updater (41 total); all new strings translated into English, Russian, Portuguese and Chinese.

## Version 0.3.1

- **Adaptive custom sites:** user-added sites now work like the built-in sources — the same 7 panels (Genres, Top charts, Rated tracks, Collections, Top albums, Popular artists, New releases), cards with track lists, search, pagination and infinite scroll.
- **Generic site crawler:** discovers genre/artist/album/collection/chart/new sections from the site navigation, parses HTML track lists, `<audio>`/direct links, JSON-LD, embedded JSON (Next.js/RSC, `data-*` payloads), RSS/Atom and podcast feeds; synthesizes genres, artists and albums from track metadata when the site has no navigation for them.
- **WebView fallback preserved** for sites with no extractable audio; custom sites remain saved on the device and can be removed in the add dialog or on the source screen.
- **Hotlink-protected sites play:** the player and downloader send a browser User-Agent and a same-origin Referer for custom-site audio.
- Added Jsoup 1.18.3 for HTML parsing; 6 new unit tests for the custom-site parser (31 total); new strings translated into English, Russian, Portuguese and Chinese.


## Version 0.3.0

- **Panels on external sources:** Genres, Top charts, Rated tracks, Collections, Top albums, Popular artists and New releases on Zaycev.net, Hitmo.net and Hitmos.fm, with cards opening into track lists.
- **Pagination / infinite scroll:** external sources and radio now load far beyond 25 tracks (automatic next-page loading plus a “Load more” fallback).
- **Custom music sites:** add, use and delete your own site links shown to the right of the built-in sources; automatic audio discovery (direct audio, HTML/`<audio>`, RSS/Atom) with an embedded WebView fallback.
- **Radio tab:** radio-vibe.com stations — Popular, Rating, Genres, Countries, search and paginated station lists; MP3 and HLS playback.
- **6-tab bottom navigation** (Home, For you, Search, Library, Radio, Settings) and a Radio banner on Home.
- The blocking third-party responsibility warning now also covers custom sites.
- 6 new unit tests (25 total); all new strings translated into English, Russian, Portuguese and Chinese.


## Version 0.2.0

- Added third-party music sources: **Zaycev.net**, **Hitmo.net** and **Hitmos.fm** (charts + search, playback, favorites, offline downloads).
- Added the blocking **responsibility warning screen** shown before opening these sources, with acceptance persisted on the device; the warning can be reopened from Settings.
- Added a “More music sources” card on Home and a third-party notice banner on source screens.
- All new strings translated into English, Russian, Portuguese and Chinese; updated About text.
- 5 new unit tests for external parsers (19 total).

## Version 0.1.0

First public release: Internet Archive streaming, 24 categories, search, favorites and offline downloads as separate actions, personal “For you” mix, link sharing with deep link + GitHub fallback, 6 themes, 4 languages (English, Russian, Portuguese, Chinese), background playback.

## License

App code: [MIT](LICENSE). Music content belongs to its authors and is distributed by the Internet Archive under the respective licenses.
