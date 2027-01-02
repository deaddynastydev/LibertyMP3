# LibertyMP3 for iOS

LibertyMP3 now ships a native **SwiftUI** app for **iOS 16 and newer**. It mirrors the Android experience: free music from the Internet Archive, the animated Sound Wave recommender, Search, Library (favorites + offline downloads), internet radio from radio-vibe.com, built-in third-party sources (Zaycev.net, Hitmo.net, Hitmos.fm), streaming services as official web players and Settings with four languages.

The IPA published on GitHub Releases is **unsigned**. That is intentional: **AltStore** and **SideStore** sign it on your device with your own Apple ID, so no Apple Developer account or provisioning profile is needed from the developer.

---

## Install with AltStore or SideStore (recommended)

1. Install **AltStore** (from altstore.io, with AltServer on a PC/Mac) or **SideStore** on your iPhone or iPad.
2. Add the LibertyMP3 source:
   - Source URL: `https://deaddynastydev.github.io/LibertyMP3/altstore-source.json`
   - AltStore: **My Apps → + (top-left) → paste the URL → Add Source**.
   - SideStore: **Sources → + → paste the URL**.
3. Open **LibertyMP3** in the source and tap **Get**. AltStore/SideStore downloads `LibertyMP3-v0.6.0-unsigned.ipa` from GitHub Releases and re-signs it with your Apple ID.
4. AltStore/SideStore refreshes the app in the background before the 7-day free-provisioning profile expires. Keep AltServer running on the same Wi-Fi (AltStore) or use a WireGuard/local VPN pair (SideStore) so refreshes work.

> Free Apple IDs allow 3 active sideloaded apps and 10 app IDs per week. LibertyMP3 uses the bundle identifier `com.libertymp3.player`.

## Install the IPA manually (Sideloadly, AltStore "My Apps → +", Apple Configurator)

1. Download `LibertyMP3-v0.6.0-unsigned.ipa` and `LibertyMP3-v0.6.0-unsigned.ipa.sha256` from the [v0.6.0 release](https://github.com/deaddynastydev/LibertyMP3/releases/tag/v0.6.0).
2. Verify the file (optional):
   - Windows: `certutil -hashfile LibertyMP3-v0.6.0-unsigned.ipa SHA256`
   - macOS/Linux: `shasum -a 256 LibertyMP3-v0.6.0-unsigned.ipa`
3. Sideload with one of:
   - **Sideloadly** (Windows/macOS): drag the IPA in, enter your Apple ID, click Start.
   - **AltStore**: **My Apps → +** and pick the downloaded IPA.
4. On the iPhone/iPad: **Settings → General → VPN & Device Management → Developer App → trust your Apple ID certificate**. On iOS 16+, enable **Developer Mode** if prompted (**Settings → Privacy & Security → Developer Mode → On**, then restart).
5. Open LibertyMP3.

## What is in the iOS app

- **Home** — hero card with “Play featured”, Radio banner, Streaming services banner, “More music sources” (Zaycev.net, Hitmo.net, Hitmos.fm), 24 Internet Archive categories and infinite scrolling.
- **Sound Wave** — animated waveform hero, personal recommendation engine (favorites, downloads, listening history), third-party share of at least ~35% from Zaycev.net, Hitmo.net and Hitmos.fm, taste insights (top artists/genres/sources).
- **Search** — Internet Archive search with suggestions, debounce and pagination.
- **Library** — favorites and offline downloads (stored in the app's Documents/downloads folder; downloaded tracks play without internet).
- **Radio** — radio-vibe.com: Popular, Genres, Rating, Countries, station search, infinite loading, background audio.
- **More music sources** — Zaycev.net, Hitmo.net and Hitmos.fm with top charts, new releases and search; third-party responsibility banner and warning.
- **Streaming services** — a mandatory responsibility warning gate, then Yandex Music, Zvuk, Apple Music, VK Music, YouTube Music, Spotify, Deezer and SoundCloud in an embedded `WKWebView` (desktop web player for Yandex Music and VK Music), in-app search bar, back/forward, reload and “Open in browser”. LibertyMP3 does not host their content, bypass DRM or unlock paid features.
- **Player** — background audio (`AVAudioSession`), lock-screen / Control Center metadata and remote commands, queue, shuffle, repeat, seek, artwork, share link.
- **Settings** (gear icon on Home) — appearance (System / Light / Dark), language (System default, English, Русский, Português (Brasil), 简体中文), update check against GitHub Releases, external-sources disclaimer, about section.
- **Updates on iOS** — AltStore/SideStore update the app from the source above; Settings also checks GitHub Releases and links to the release page.

### Differences from Android

- The IPA is unsigned and must be signed by AltStore/SideStore/Sideloadly with your Apple ID.
- The Android **custom music site crawler** (“Add site”) is not included in the iOS release; built-in sources and the streaming-services section are included.
- Audio formats are limited by AVPlayer (MP3, M4A/AAC, WAV and other Apple-supported formats). Archive tracks in Ogg/FLAC are skipped unless the archive item also offers an MP3 (the parser prefers MP3, then Ogg, then FLAC).
- HLS radio streams are played through AVPlayer's native HLS support.

## Build and test from source

The iOS app cannot be compiled on Windows; it is built on macOS with Xcode 15+ or in GitHub Actions (`.github/workflows/ios.yml`, `macos-15` runner).

### Core tests (Swift Package Manager)

```bash
cd ios
swift test --parallel
```

The `LibertyMP3Core` SwiftPM target contains the Foundation-only logic shared with the app: models, Internet Archive parser, Sound Wave recommendation engine, third-party parsers (Zaycev, Hitmo, Hitmos, radio-vibe) and their unit tests in `ios/Tests/CoreTests.swift`.

### Build the app

```bash
cd ios
brew install xcodegen        # once
xcodegen generate            # creates LibertyMP3.xcodeproj from project.yml
xcodebuild -project LibertyMP3.xcodeproj -scheme LibertyMP3 -configuration Release \
  -sdk iphoneos -derivedDataPath build \
  CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY="" build
```

Package the unsigned IPA:

```bash
cd ios
rm -rf build/Payload && mkdir -p build/Payload
cp -R build/Build/Products/Release-iphoneos/LibertyMP3.app build/Payload/
(cd build && zip -qry ../LibertyMP3-unsigned.ipa Payload)
```

The GitHub Actions workflow **iOS build** runs `swift test --parallel`, builds the app with `xcodebuild`, packages `LibertyMP3-unsigned.ipa` and uploads it as the `LibertyMP3-unsigned-ipa` artifact.

### Project layout

| Path | Purpose |
|---|---|
| `ios/Package.swift` | SwiftPM package `LibertyMP3Core` (Core + Tests) |
| `ios/LibertyMP3/Core/` | Foundation-only models, parsers, recommendation engine |
| `ios/Tests/CoreTests.swift` | Unit tests for the core |
| `ios/LibertyMP3/LibertyMP3App.swift`, `RootView.swift` | SwiftUI app entry and 5-tab shell with mini player |
| `ios/LibertyMP3/AppModel.swift` | Observable app state (Home, Search, Sound Wave, Library, Radio, sources, updates) |
| `ios/LibertyMP3/PlayerController.swift` | AVPlayer playback, queue, lock-screen / remote commands |
| `ios/LibertyMP3/Services.swift` | Internet Archive, Zaycev/Hitmo/Hitmos and radio-vibe networking |
| `ios/LibertyMP3/Views/` | Home, Sound Wave, Search, Library, Radio, External source, Streaming (WKWebView), Settings |
| `ios/LibertyMP3/Resources/` | Asset catalog (icon, accent color) and `en`, `ru`, `pt-BR`, `zh-Hans` localizations |
| `ios/project.yml` | XcodeGen specification (bundle id `com.libertymp3.player`, iOS 16.0, version 0.6.0 / build 8) |
| `docs/altstore-source.json` | AltStore/SideStore source pointing at the release IPA |

## AltStore source

- Source URL: `https://deaddynastydev.github.io/LibertyMP3/altstore-source.json`
- The source JSON lists version `0.6.0` with `minOSVersion` `16.0` and `downloadURL` pointing to `LibertyMP3-v0.6.0-unsigned.ipa` on the v0.6.0 GitHub release.
- For a new release, update `docs/altstore-source.json` (version, date, description, size, downloadURL) so AltStore/SideStore offers the update.
