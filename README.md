# LibertyMP3

**Free and legal music streaming for Android, powered by the Internet Archive.**

**Languages:** English | [Русский](README.ru.md) | [Português (Brasil)](README.pt-BR.md) | [简体中文](README.zh-CN.md)

**Version:** 0.1.0

> **Android compatibility:** LibertyMP3 works on **Android 8.0 Oreo (API 26) and newer**.
> It is built with `compileSdk 36` / `targetSdk 36` and has been tested on **Android 16 (API 36)**.
> It supports phones, tablets and foldables, portrait and landscape layouts.

[Download the latest APK](https://github.com/deaddynastydev/LibertyMP3/releases/latest) · [Share landing page](https://deaddynastydev.github.io/LibertyMP3/share/) · [Project page](https://deaddynastydev.github.io/LibertyMP3/)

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

More screenshots are in the [`screenshots/`](screenshots) folder.

## Installation

1. Open [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest) and download `LibertyMP3-v0.1.0.apk`.
2. Allow installation from unknown sources on your Android device and install the APK.
3. Or install via ADB:

```bash
adb install -r LibertyMP3-v0.1.0.apk
```

Minimum requirements: **Android 8.0 (API 26)**, an internet connection for streaming and downloads.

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

## Data source and legality

- Search API: `https://archive.org/advancedsearch.php`
- Metadata API: `https://archive.org/metadata/{identifier}`
- Audio stream / download: `https://archive.org/download/{identifier}/{file}` (MP3/Ogg/FLAC)
- Artwork: `https://archive.org/services/img/{identifier}`

The app does not host or redistribute music itself: everything is streamed or downloaded directly from the Internet Archive under the license chosen by the uploader (Creative Commons, public domain, Live Music Archive terms). The player includes a link to the source page on archive.org for attribution.

## Tech stack

- Kotlin, Jetpack Compose (BOM 2026.05.01, Material 3 1.4.0), AGP 9.0.1 with built-in Kotlin, compose compiler plugin 2.4.10, Gradle 9.1.0
- Media3 ExoPlayer / MediaSession 1.11.2
- OkHttp 4.12, Gson 2.11, Coil 2.7
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`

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
│   ├── RecommendationEngine.kt personal mix algorithm
│   ├── DownloadStore.kt        offline downloads + progress + persistence
│   ├── FavoritesStore.kt       favorites (JSON in SharedPreferences)
│   ├── ListeningHistoryStore.kt recently played tracks
│   ├── ShareLinks.kt           share link encode/decode
│   └── SettingsStore.kt        theme + per-app language manager
├── playback/PlaybackService.kt MediaSessionService + ExoPlayer
└── ui/                         ViewModel, theme, components, screens
docs/share/index.html           GitHub Pages share landing page
screenshots/                    app screenshots
```

## Build from source

Requirements: JDK 17+ (tested with Zulu JDK 21), Android SDK Platform 36, Build-Tools 36.1.0.

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
# Windows: gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

Unit tests (14): archive parsing, MP3/Ogg/FLAC selection and private-file filtering, URL encoding, share-link round-trips, and 6 recommendation-engine tests (cold start, artist/album boost, downloads outweighing favorites, diversity caps, history signals, known-track exclusion).

## Privacy and permissions

- No accounts, analytics or ads; all personalization happens locally.
- Permissions: `INTERNET`, `ACCESS_NETWORK_STATE` (streaming/downloads), `WAKE_LOCK` + `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (background playback), `POST_NOTIFICATIONS` (media notification on Android 13+).
- Network requests go to archive.org (music, metadata, artwork), GitHub Pages (share landing page) and github.com (only when you open the GitHub link or a share link when the app is not installed).

## Version 0.1.0

First public release: Internet Archive streaming, 24 categories, search, favorites and offline downloads as separate actions, personal “For you” mix, link sharing with deep link + GitHub fallback, 6 themes, 4 languages (English, Russian, Portuguese, Chinese), background playback.

## License

App code: [MIT](LICENSE). Music content belongs to its authors and is distributed by the Internet Archive under the respective licenses.
