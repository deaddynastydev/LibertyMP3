# LibertyMP3

**基于 Internet Archive 的 Android 与 iOS 免费正版音乐流媒体应用。**

**语言：** [English](README.md) | [Русский](README.ru.md) | [Português (Brasil)](README.pt-BR.md) | 简体中文

**版本：** 0.6.0

> **Android 兼容性：** LibertyMP3 支持 **Android 8.0 Oreo（API 26）及以上版本**。
> 使用 `compileSdk 36` / `targetSdk 36` 构建，并已在 **Android 16（API 36）** 上测试。
> 支持手机、平板和折叠屏，以及竖屏和横屏布局。
> **iOS 16+：** 原生 SwiftUI 应用，以未签名 IPA 形式发布，供 AltStore/SideStore 重签名。请添加源 `https://deaddynastydev.github.io/LibertyMP3/altstore-source.json` 或参阅 [iOS 指南](docs/IOS.md)。

[下载最新 APK](https://github.com/deaddynastydev/LibertyMP3/releases/latest) · [分享落地页](https://deaddynastydev.github.io/LibertyMP3/share/) · [项目主页](https://deaddynastydev.github.io/LibertyMP3/) · [iOS IPA（未签名）](https://github.com/deaddynastydev/LibertyMP3/releases/latest) · [iOS 安装指南](docs/IOS.md)

---

## 功能

- **来自 Internet Archive 的免费流媒体** — Creative Commons 网络厂牌发行、Live Music Archive 现场演出以及公有领域 78 转老唱片。无需 API 密钥、无需账号、没有订阅和广告。
- **24 个分类** — 精选、现场演出、78转老唱片、爵士、电子、古典、氛围、摇滚、布鲁斯、民谣、嘻哈、流行、灵魂乐、放克、雷鬼、金属、朋克、独立、乡村、拉丁、Lo-fi、原声带、福音、器乐。
- **每首曲目两个独立按钮** — **爱心**将曲目加入收藏（*不下载*）；**下载图标**将音频保存到设备以便离线收听。
- **离线下载** — 曲目保存在应用专属存储（`Android/data/com.libertymp3.player/files/Music/downloads`），显示下载进度，可在无网络时播放，并可在 **资料库 → 下载** 中删除。
- **个性化推荐「为你推荐」** — 类似 Yandex Music 的推荐算法：根据**收藏**（权重 1.0）、**下载**（更强信号，权重 1.35）和最近播放历史（弱信号，权重 0.45）构建口味画像。从多流派候选池中按艺人、流派、专辑和关键词亲和度给未听过的曲目打分；限制同一艺人/专辑的重复，并混入约 25% 来自较少收听流派的探索曲目。所有计算都在设备本地完成，无服务器、无追踪。没有任何信号时，会展示跨流派的均衡精选。
- **通过链接分享曲目** — 点击**分享**会发送形如 `https://deaddynastydev.github.io/LibertyMP3/share/?t=…` 的链接。
  - 如果对方已安装 LibertyMP3，落地页会立即通过 `libertymp3://track?t=…` 深链打开应用，并在播放器中播放分享的曲目。
  - 如果未安装，页面会跳转到 [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest) 供对方下载。
- **更多第三方来源：Zaycev.net、Hitmo.net 和 Hitmos.fm** — 可在首页「更多音乐来源」卡片中查看各来源的榜单与搜索。首次打开任一第三方来源前，会显示阻断式警告页面：LibertyMP3 与这些网站没有任何关联，**用户需对收听和使用其音乐承担个人责任**。同意状态保存在设备本地；可随时在设置或来源页面顶部的提示条中重新查看警告。
- **突破 25 首的持续加载** — Zaycev.net、Hitmo.net 和 Hitmos.fm 的栏目、卡片网格和曲目列表会在滚动时自动加载下一页（无限滚动，并提供「加载更多」按钮作为后备）。
- **外部来源栏目** — 曲风、热门榜单、高评分歌曲、精选歌单、热门专辑、热门歌手和新歌发行；点击卡片可进入可分页加载的曲目列表。
- **自适应自定义音乐网站** — 通过内置来源右侧的「添加网站」按钮添加任意网站链接。应用会分析网站一次，并像内置来源一样进行适配：相同的 7 个栏目（曲风、热门榜单、高评分歌曲、精选歌单、热门专辑、热门歌手、新歌发行）、可进入曲目列表的卡片、搜索、分页与无限滚动。它支持 HTML 曲目列表、`<audio>`/直接链接、JSON-LD（MusicRecording / MusicAlbum / MusicPlaylist）、内嵌 JSON（Next.js/RSC、`data-*` 属性）、RSS/Atom 订阅源与播客订阅源；当网站没有曲风/歌手导航时，应用仍会自动按曲风、歌手和专辑分组。若找不到可播放的音频，则在内置 WebView 中打开该网站。自定义网站保存在设备本地，可在添加对话框或来源页面中删除；播放时使用浏览器请求头，因此支持防盗链网站。同样适用第三方责任警告。
- **流媒体服务栏目** — 首页上的独立栏目可在应用内打开 Yandex Music、Zvuk（SberZvuk）、Apple Music、VK Music、YouTube Music、Spotify、Deezer 和 SoundCloud 的官方网页播放器。VK Music 与 Yandex Music 会加载完整的桌面网页播放器，因此播放列表、榜单、精选歌单、曲风混音与搜索都能正常使用，而不是被精简的移动页面；每个服务页面都有带官方搜索 URL 的应用内搜索栏，通过 `window.open`/`target="_blank"` 打开的链接会被转回同一播放器。每次进入都会先显示强制责任提示：LibertyMP3 与这些服务无关联，不托管其音乐，也不绕过 DRM、登录、订阅或付费限制——收听仅限各服务自身条款允许的范围。
- **从 GitHub 更新应用** — 启动时应用会检查 GitHub 最新版本，如有新版本则提示更新。APK 在应用内下载并显示进度，使用发布版的 SHA-256 摘要和应用签名证书进行校验，然后通过 Android 系统安装程序安装（包含必要的「安装未知应用」权限流程）。设置 →「应用更新」显示当前版本、可用更新以及手动「检查更新」按钮。
- **声波（原「为你推荐」）** — 推荐标签页升级为动画「声波」：渐变头部配实时声波条、单一「开启声波」按钮、声波来源列表以及第三方曲目计数。声波将 Internet Archive 与 Zaycev.net、Hitmo.net、Hitmos.fm 以及最多三个用户添加的网站混合；30 首曲目的音乐流中至少约 35% 来自第三方来源，同时个人推荐仍排在最前。外部曲目可像其他曲目一样播放、收藏和下载；收藏或下载会重新调校声波。
- **内置来源搜索无限加载** — 搜索结果会随滚动持续加载，直到网站没有更多曲目：Hitmo.net 现使用网站自身的 Next.js 分页操作并加载全部页面（例如搜索 “linkin park” 会加载全部 300 首，而不是停在 60 首），Zaycev.net 遍历 API 的全部页面，Hitmos.fm 则加载其后端提供的所有结果。
- **修复所有搜索框的输入问题** — 在 Archive 搜索、电台、内置第三方来源（Zaycev.net、Hitmo.net、Hitmos.fm）以及流媒体服务的应用内搜索中输入时，光标不再被重置，单词间的空格也不再丢失。每个搜索框都维护自己的文本状态（保留光标与输入法组合状态），防抖请求使用去除首尾空白的副本，而原始输入文本保持不变，因此可以按任意速度输入 “rock fm” 或 “linkin park”。
- **iOS 应用（SwiftUI，iOS 16+）** — 原生移植版，包含首页、动画声波、搜索、资料库（收藏 + 离线下载）、电台、内置第三方来源、在 WKWebView 中作为官方网页播放器打开的流媒体服务、带锁屏控制的背景播放、设置（外观、4 种语言、更新检查）以及同样的搜索输入修复。以**未签名 IPA** 形式发布，由 AltStore/SideStore/Sideloadly 在设备上使用你的 Apple ID 重签名；AltStore 源为 `docs/altstore-source.json`。详见 [iOS 指南](docs/IOS.md)。
- **电台** — 由 radio-vibe.com 提供支持的独立「电台」标签页：热门、评分榜、曲风和国家/地区、电台搜索以及电台列表无限加载；MP3 与 HLS（`.m3u8`）流可在后台播放器中播放（内置轻量 HLS 模块）。
- **6 套主题** — 跟随设备（跟随系统深浅色模式与壁纸取色，Android 12+ Material You）、浅色、深色、柔和奶油、蔚蓝晴空、深蓝太空。
- **4 种语言** — English、Русский、Português、简体中文，以及「跟随系统」。可在设置中切换语言，并接入 Android 13+ 的系统按应用语言设置。
- **完整播放器** — 播放/暂停、上一首/下一首、拖动进度、随机播放、循环播放（关闭/列表/单曲）、播放队列、收藏、下载、带媒体通知的后台播放、音频焦点、耳机拔出处理以及不可用曲目自动跳过。
- **搜索** — 搜索 Internet Archive 的艺人、专辑和流派，带搜索建议与防抖。
- **自适应布局** — edge-to-edge 界面、动态系统栏、横屏双栏播放器以及平板响应式网格。

## 截图

| | |
|---|---|
| ![首页](screenshots/01_home_english_device.png) | ![为你推荐](screenshots/02_for_you_english.png) |
| ![播放器](screenshots/03_player_english.png) | ![柔和奶油主题](screenshots/05_home_soft_cream.png) |
| ![深蓝太空主题](screenshots/06_home_space.png) | ![俄语首页](screenshots/08_home_russian_space.png) |
| ![葡萄牙语首页](screenshots/12_home_portuguese.png) | ![中文首页](screenshots/14_home_chinese.png) |
| ![更多音乐来源](screenshots/18_home_sources_card.png) | ![责任警告页面](screenshots/19_warning_english.png) |
| ![Zaycev.net 来源](screenshots/20_zaycev_net.png) | ![Hitmo.net 来源](screenshots/21_hitmo_net.png) |
| ![Hitmos.fm 来源](screenshots/22_hitmos_fm.png) | ![俄语警告页面](screenshots/23_warning_russian.png) |
| ![电台](screenshots/24_radio_popular.png) | ![电台曲风](screenshots/25_radio_genres.png) |
| ![Zaycev.net 栏目](screenshots/26_zaycev_collections.png) | ![首页上的自定义网站](screenshots/27_home_custom_site.png) |
| ![添加音乐网站](screenshots/28_add_music_site.png) | ![自定义来源页面](screenshots/29_custom_source.png) |
| ![俄语电台](screenshots/30_radio_russian.png) | ![自定义网站警告](screenshots/31_warning_custom_site.png) |
| ![Hitmos.fm 榜单](screenshots/32_hitmos_top_charts.png) | ![Hitmo.net 专辑](screenshots/33_hitmo_albums.png) |
| ![俄语首页](screenshots/34_home_russian.png) | ![首页](screenshots/35_home_english.png) |
| ![首页上的自定义网站](screenshots/36_home_custom_sites.png) | ![自定义 Bandcamp 网站](screenshots/37_custom_bandcamp_top.png) |
| ![Bandcamp 曲风详情](screenshots/38_custom_bandcamp_genre.png) | ![FreeStock 热门榜单](screenshots/39_custom_freestock_top.png) |
| ![FreeStock 曲风](screenshots/40_custom_freestock_genres.png) | ![FreeStock 歌手](screenshots/41_custom_freestock_artists.png) |
| ![FreeStock 搜索](screenshots/42_custom_freestock_search.png) | ![自定义 Ambientblog 网站](screenshots/43_custom_ambientblog_top.png) |
| ![Ambientblog 曲风](screenshots/44_custom_ambientblog_genres.png) | ![WebView 回退](screenshots/45_custom_web_fallback.png) |
| ![首页上的流媒体服务](screenshots/46_home_streaming.png) | ![流媒体责任提示](screenshots/47_streaming_warning.png) |
| ![流媒体服务列表](screenshots/48_streaming_services.png) | ![Yandex Music 网页播放器](screenshots/49_streaming_yandex.png) |
| ![Apple Music 网页播放器](screenshots/50_streaming_apple.png) | ![VK Music 网页播放器](screenshots/51_streaming_vk.png) |
| ![SoundCloud 加载错误及在浏览器中打开](screenshots/52_streaming_error.png) | ![有可用更新](screenshots/53_update_available.png) |
| ![正在下载更新](screenshots/54_update_downloading.png) | ![就绪可安装](screenshots/55_update_ready.png) |
| ![系统安装程序](screenshots/56_update_installer.png) | ![设置中的应用更新](screenshots/57_settings_updates.png) |
| ![VK Music 完整桌面网页播放器](screenshots/58_streaming_vk_desktop.png) | ![VK Music 播放列表与播放](screenshots/59_streaming_vk_playlist.png) |
| ![流媒体服务内的应用内搜索](screenshots/60_streaming_search_dialog.png) | ![Yandex Music 搜索结果](screenshots/61_streaming_yandex_search.png) |
| ![Yandex Music 播放列表](screenshots/62_streaming_yandex_playlist.png) | ![Apple Music 搜索结果](screenshots/63_streaming_apple_search.png) |
| ![VK Music 搜索登录提示](screenshots/64_streaming_vk_login.png) | |
| ![声波](screenshots/65_sound_wave.png) | ![包含第三方曲目的声波](screenshots/66_sound_wave_tracks.png) |
| ![声波正在播放 Hitmo.net 曲目](screenshots/67_sound_wave_playing.png) | ![Hitmo.net 搜索加载到末尾（300 首）](screenshots/68_hitmo_search_300.png) |
| ![搜索保留 "rock fm" 中的空格](screenshots/69_search_rock_space_fm.png) | ![电台搜索 "rock fm"](screenshots/70_radio_rock_fm.png) |
| ![Hitmo.net 搜索 "linkin park"](screenshots/71_hitmo_linkin_park.png) | ![流媒体搜索对话框 "linkin park"](screenshots/72_streaming_search_space.png) |

更多截图见 [`screenshots/`](screenshots) 文件夹。

## 安装

1. 打开 [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest)，下载 `LibertyMP3-v0.6.0.apk`。
2. 在设备上允许「安装未知来源应用」，然后安装 APK。
3. 或通过 ADB 安装：

```bash
adb install -r LibertyMP3-v0.6.0.apk
```

最低要求：**Android 8.0（API 26）**，流媒体播放与下载需要网络连接。

### iOS 16+（未签名 IPA）

1. 安装 **AltStore**（配合 AltServer）或 **SideStore**，然后添加源 `https://deaddynastydev.github.io/LibertyMP3/altstore-source.json`。
2. 在源中打开 **LibertyMP3** 并点击 **Get** — AltStore/SideStore 会从 GitHub Releases 下载 `LibertyMP3-v0.6.0-unsigned.ipa` 并使用你的 Apple ID 签名。
3. 也可以使用 Sideloadly/AltStore 手动侧载 `LibertyMP3-v0.6.0-unsigned.ipa`，在「设置 → 通用 → VPN 与设备管理」中信任你的 Apple ID 证书，并按提示开启开发者模式。

完整说明、限制与构建步骤：[docs/IOS.md](docs/IOS.md)。

## 推荐算法说明

「为你推荐」完全由设备本地的 `RecommendationEngine` 计算：

1. **口味画像** — 收藏、下载和最近 20 首播放过的曲目共同生成加权词元（标题、艺人、专辑、archive.org 标识符），以及艺人亲和度、流派/分类亲和度和专辑亲和度映射。
2. **打分** — 来自 15 个不同流派候选池的每首未听曲目，按艺人亲和度（×3.2）、流派亲和度（×2.4）、专辑亲和度（×1.6）和封顶的关键词重合度（×0.9）计分。
3. **多样性** — 通过贪心策略挑选最高分曲目，对重复的艺人/专辑施加惩罚并设置硬性上限（主体部分同一艺人最多 3 首、同一专辑最多 2 首）。
4. **探索** — 约 25% 的推荐按轮转方式来自信号较少的流派以及尚未出现的艺人/专辑，持续发现新音乐。
5. **冷启动** — 没有收藏、下载或历史时，展示跨流派的均衡轮转精选，并提示用户收藏或下载一些曲目。
6. 已在收藏、下载或历史中的曲目不会被再次推荐。

## 分享 — 技术细节

- 分享链接由 `ShareLinks.kt` 生成：曲目被编码为 URL 安全的 Base64 JSON — `https://deaddynastydev.github.io/LibertyMP3/share/?t=<payload>`。
- 静态落地页位于 [`docs/share/index.html`](docs/share/index.html)，托管在 GitHub Pages 上。
- 应用注册了 `libertymp3://track` 深链协议。落地页会尝试打开深链两次；如果页面仍然可见（未安装应用），则跳转到 GitHub Releases。
- 冷启动时和 `onNewIntent` 中都会处理深链；Activity 重建（切换主题/语言、旋转屏幕）不会重复播放旧的分享曲目。

## 第三方来源与责任声明

- **Zaycev.net** — `zaycev.net/api/external` 公开 JSON API（榜单、新歌、搜索、曲风、精选歌单、歌手）；通过 `track/filezmeta` 获取播放哈希，再通过 `track/play/{hash}` 获取临时签名音频地址。
- **Hitmo.net** — `music.hitmo.net` 的公开页面（Top 100、搜索、曲风、精选歌单、专辑、歌手以及首页「Новинки музыки」歌单）；音频地址为 `p1.hitmo.net` 的直接 MP3 链接。
- **Hitmos.fm** — `i.hitmos.fm` 的公开页面（重定向到 `rus.hitmos.fm`：热门榜单、高评分歌曲、新歌发行、曲风、歌单、专辑、歌手、搜索）；音频地址为 `pl1/pl2.hitmos.fm` 的直接 MP3 链接。
- **栏目与持续加载：** 每个来源均提供曲风、热门榜单、高评分歌曲、精选歌单、热门专辑、热门歌手和新歌发行栏目（缺失的栏目会回退到最接近的分类）。卡片网格可进入曲目列表；列表与网格在滚动时会自动加载下一页（同时提供「加载更多」按钮），不再停留在 25 首。
- **自定义网站：** 用户添加的链接显示在内置来源右侧，并与内置来源一样拥有相同的 7 个栏目、卡片、搜索与分页。仓库会对网站进行一次抓取：从导航中发现曲风、歌手、专辑、歌单、榜单和新歌等分区，读取 HTML 曲目列表、`<audio>`/直接链接、JSON-LD、内嵌 JSON（Next.js/RSC、`data-*` 属性中的 JSON）、RSS/Atom 与播客订阅源，并在没有导航时根据曲目元数据自动按曲风、歌手和专辑分组。卡片页面按需加载并支持分页；若完全无法提取音频，则在内置 WebView 中打开网站。可在「添加音乐网站」对话框和来源页面中添加或删除自定义网站。播放器和下载器会发送浏览器 User-Agent 与同源 Referer，因此支持防盗链网站。
- **电台：** 独立的**电台**标签页使用 `radio-vibe.com` 的公开页面（热门、评分榜、曲风、国家/地区、搜索以及分页电台列表）。电台以后台流形式播放，支持 MP3/HTTP(S) 与 HLS `.m3u8`（引入 `media3-exoplayer-hls`，并允许旧式 HTTP 流的明文传输）。
- **流媒体服务：**首页的「流媒体服务」栏目会在内置 WebView 中打开 Yandex Music（`music.yandex.ru`）、Zvuk / SberZvuk（`zvuk.com`）、Apple Music（`music.apple.com`）、VK Music（`vk.com/audio`）、YouTube Music、Spotify、Deezer 和 SoundCloud，启用 Cookie、DOM 存储、媒体播放，并提供「在浏览器中打开」。对于 VK Music 与 Yandex Music，应用会请求完整的桌面网页播放器：VK 使用桌面 User-Agent（`vk.com/audio` → 公共桌面版 `vk.ru/audio`，播放列表、榜单、精选歌单与播放均可正常使用）；Yandex Music 的主文档使用桌面 `Sec-CH-UA` 提示并共享 WebView Cookie 获取，从而返回完整网页应用（搜索、标签页、歌单），而不是移动端促销落地页。每个服务页面的「在 … 中搜索」栏会打开官方搜索 URL（VK 音乐搜索需要登录 VK 账号——应用会显示提示和登录按钮）。`window.open()`/`target="_blank"` 弹窗会被转回同一 WebView，非 HTTP 应用 scheme 会留在应用内（支持 `intent://` 浏览器回退），SPA 历史变化会更新顶部 URL。应用不会提取音频、绕过 DRM 或解锁付费功能；免费版、账号和订阅均由各服务自行决定。每次进入栏目之前都会显示强制的个人责任提示。
- **GitHub 更新：**应用启动时会检查 `api.github.com/repos/deaddynastydev/LibertyMP3/releases/latest`（失败时静默处理），并在对话框中提示新版本；「稍后」会记住被忽略的版本，而设置 →「应用更新」始终可以手动检查。APK 下载到应用私有存储（`files/updates`），使用 GitHub 发布版的 `digest`（SHA-256）或 `.sha256` 文件校验，并在启动 Android 系统安装程序前将签名证书与已安装应用进行比对。
- **声波来源：**「声波」标签页从 Internet Archive 曲库、每个内置第三方来源（Zaycev.net、Hitmo.net、Hitmos.fm）的一个热门/新歌栏目以及最多三个用户添加的网站中组合出 30 首曲目的音乐流。各曲库并行加载，并具有独立超时与错误隔离（Zaycev.net 10 首，Hitmo.net 与 Hitmos.fm 各 15 首，自定义网站各 10 首；超时 12 秒 / 7 秒），并缓存到刷新声波为止。推荐器保证至少约 35% 的第三方曲目，只替换尾部/探索部分以保留靠前的个人推荐；外部曲目的来源名称占位专辑不会影响专辑相似度与多样性；冷启动时每第三个位置取自第三方来源。
- **搜索分页：**外部搜索会在网站还有更多结果时持续加载。Hitmo.net 搜索现直接调用网站自己的 Next.js `getSearchTrackList` 服务器操作（Next-Action id 从页面 JS 分块中读取，网站重新部署后会自动重新发现；HTML 回退仍可解析 100 首），并遵循 `paginationInfo.lastPage`，因此 “linkin park” 会加载全部 300 首（12 页 × 25）并在末尾停止。Zaycev.net 使用 API 的 `pagesCount`（同一查询为 120 页 × 25）。Hitmos.fm 返回其后端提供的所有结果（这些查询下网站报告 `totalItems: 50, lastPage: 1`，即 50 是网站自身的上限）；`image: null` 的结果不再被跳过。
- 这些来源的曲目与普通曲目一样可以播放、收藏和离线下载。
- **警告页面：** 首次打开任一第三方来源（内置或自定义）前，应用会显示阻断式警告页面，说明 LibertyMP3 与这些网站没有任何关联，仅播放和下载它们公开提供的音频，并且**收听或使用这些资源中的音乐即表示用户对遵守版权法、许可协议及这些网站的规定承担个人责任**。用户必须点击「我理解并承担个人责任」才能继续；点击「取消」则保持关闭。同意状态保存在本地（`external_disclaimer_accepted`），可在设置 →「关于第三方来源的免责声明」或每个来源页面顶部的提示条中重新查看。
- 法律说明：这些第三方网站的内容可能受版权保护。LibertyMP3 不托管也不分发这些内容；使用这些来源的风险由您自行承担。

## 数据来源与合法性

- 搜索：`https://archive.org/advancedsearch.php`
- 元数据：`https://archive.org/metadata/{identifier}`
- 音频流/下载：`https://archive.org/download/{identifier}/{file}`（MP3/Ogg/FLAC）
- 封面：`https://archive.org/services/img/{identifier}`

应用本身不托管或再分发音乐：所有内容都直接从 Internet Archive 流式播放或下载，遵循上传者选择的许可（Creative Commons、公有领域、Live Music Archive 条款等）。播放器内提供 archive.org 来源页面链接以便署名。

## 技术栈

- Kotlin、Jetpack Compose（BOM 2026.05.01，Material 3 1.4.0）、AGP 9.0.1（内置 Kotlin）、Compose 编译器插件 2.4.10、Gradle 9.1.0
- Media3 ExoPlayer / MediaSession / HLS (`media3-exoplayer-hls`) 1.11.2
- OkHttp 4.12、Gson 2.11、Coil 2.7, Jsoup 1.18.3
- `compileSdk = 36`、`targetSdk = 36`、`minSdk = 26`
- iOS：SwiftUI（iOS 16+）、AVFoundation / MediaPlayer（后台音频、锁屏控制）、用于流媒体服务的 WKWebView、SwiftPM 核心包 `LibertyMP3Core`、XcodeGen（`ios/project.yml`），通过 GitHub Actions 在 macOS 上构建（`.github/workflows/ios.yml`）

## 项目结构

```
app/src/main/java/com/libertymp3/player/
├── HarmoniaApp.kt              Application + AppContainer（HTTP 客户端、存储）
├── MainActivity.kt             AppCompatActivity、edge-to-edge、深链入口
├── data/
│   ├── Models.kt               Track、FeedCategory、FeedCatalog（24 个分类）
│   ├── ArchiveParser.kt        archive.org JSON、时长与 URL 解析
│   ├── ArchiveApi.kt           OkHttp API 客户端
│   ├── ArchiveRepository.kt    信息流、搜索、推荐候选池
│   ├── RecommendationEngine.kt 声波推荐引擎
│   ├── DownloadStore.kt        离线下载、进度与持久化
│   ├── FavoritesStore.kt       收藏（SharedPreferences 中的 JSON）
│   ├── ListeningHistoryStore.kt 最近播放历史
│   ├── ShareLinks.kt           分享链接编解码
│   ├── SettingsStore.kt        主题与应用内语言管理
│   ├── ExternalSources.kt      内置来源、栏目、卡片与自定义网站模型
│   ├── ExternalParsers.kt      Zaycev JSON 与 Hitmo/Hitmos HTML/RSC 解析、分页
│   ├── ExternalMusicRepository.kt 内置来源的分页加载与搜索分页
│   ├── CustomSiteModels.kt     自适应自定义网站爬虫的数据模型
│   ├── CustomSiteParser.kt     通用 HTML / JSON-LD / 内嵌 JSON / RSS / 播客解析器
│   ├── CustomSiteRepository.kt 自适应爬虫：栏目、详情、搜索、分页
│   ├── CustomSourceStore.kt    已保存的自定义网站（SharedPreferences）
│   ├── RadioParsers.kt         radio-vibe.com 电台、曲风与国家解析
│   └── RadioRepository.kt      电台：热门、曲风、国家、评分、搜索
│   ├── StreamingServices.kt    流媒体目录：网页播放器 URL、桌面模式、搜索 URL
│   ├── AppUpdate.kt           GitHub 发布解析、版本比较、SHA-256 辅助
│   ├── UpdateRepository.kt    更新检查与校验后的 APK 下载
│   └── UpdateInstaller.kt     系统安装程序 /「安装未知应用」辅助
├── playback/PlaybackService.kt MediaSessionService + ExoPlayer
└── ui/                         ViewModel、主题、组件、页面
docs/share/index.html           分享落地页（GitHub Pages）
screenshots/                    应用截图
ios/LibertyMP3/                 native SwiftUI app (Core, Views, Resources: icon + en/ru/pt-BR/zh-Hans)
ios/Tests/CoreTests.swift       SwiftPM unit tests for the shared core (parsers, recommender, sources)
ios/project.yml                 XcodeGen spec (bundle com.libertymp3.player, iOS 16.0, 0.6.0 / build 8)
docs/altstore-source.json       AltStore/SideStore source pointing at the release IPA
docs/IOS.md, docs/ios.html      iOS installation, limitations and build guide
```

## 从源码构建

要求：JDK 17+（已用 Zulu JDK 21 测试）、Android SDK Platform 36、Build-Tools 36.1.0。

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
# Windows: gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Debug APK：`app/build/outputs/apk/debug/app-debug.apk`。

Android 单元测试（55 项）：archive.org 解析、MP3/Ogg/FLAC 选择与私有文件过滤、URL 编码、分享链接往返、6 项推荐引擎测试（冷启动、艺人/专辑加权、下载优于收藏、多样性上限、历史信号、排除已知曲目）、5 项 Zaycev / Hitmo / Hitmos 解析测试、6 项歌单/歌手、卡片、分页上限、radio-vibe.com 解析和自定义网站提取测试、6 项自适应自定义网站解析测试（HTML 容器、iTunes 订阅源、JSON-LD + data-tralbum、转义 RSC JSON、JSON API、URL 分类、分页样式与时长），以及 10 项 GitHub 更新测试（版本解析/比较、APK/校验文件选择、发布摘要格式、拒绝草稿/预发布版本以及格式错误的 JSON），以及 4 项流媒体服务目录测试（完整网页播放器选择、User-Agent 选择、官方搜索 URL 模板与查询编码、空查询处理），以及 6 项 Hitmo/Hitmos 搜索解析与分页测试（Next-Action id 发现、操作 JSON 请求体、RSC 响应/分页解析、标题去重、可选封面）和 4 项声波推荐测试（冷启动第三方混合、来源占位专辑、个性化第三方占比、专辑相似度中立）。 iOS 移植版：18 项 Swift 核心单元测试（在 `ios/` 中运行 `swift test`）覆盖 Internet Archive 解析器、24 个分类的目录、声波推荐引擎（含第三方占比）以及 Zaycev / Hitmo / Hitmos / radio-vibe 解析器；SwiftUI 应用由 GitHub Actions 的「iOS build」工作流（`.github/workflows/ios.yml`）编译并打包为未签名 IPA。

## 隐私与权限

- 无账号、无统计、无广告；所有个性化均在本地完成。
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`（流媒体/下载）、`WAKE_LOCK` + `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK`（后台播放）、`POST_NOTIFICATIONS`（Android 13+ 媒体通知）、`REQUEST_INSTALL_PACKAGES`（从 GitHub 在应用内更新 APK；每次安装都由用户在 Android 系统安装程序中确认）。仅允许明文 HTTP 流量，以便播放旧式网络电台流。
- 网络请求会访问 archive.org（音乐、元数据、封面）、您打开的第三方来源（zaycev.net、music.hitmo.net、rus.hitmos.fm、radio-vibe.com）、您添加的网站、GitHub Pages（分享落地页）、GitHub API（api.github.com — 检查更新）以及 github.com（发布页面、下载 APK），以及在「流媒体服务」栏目中打开的服务网站（music.yandex.ru、zvuk.com、music.apple.com、vk.com、music.youtube.com、open.spotify.com、deezer.com、soundcloud.com 及其 CDN）。

## 版本 0.6.0

- **全面修复搜索框：** Archive 搜索、电台、内置第三方来源和流媒体服务搜索对话框现在使用有状态搜索框，在输入时保留光标和输入法组合状态，防抖搜索也不再使用去除首尾空白的副本覆盖原始查询。已在 Android 16 模拟器上验证：「rock」→ 等待 → 空格 → 等待 →「fm」在搜索、电台和第三方来源中均保持为「rock fm」，「linkin park」在 Hitmo.net 搜索和 SoundCloud 应用内搜索中也可正常输入。
- **iOS 移植版（SwiftUI，iOS 16+）：** 原生应用，包含首页（24 个 Internet Archive 分类）、声波（35% 曲目来自 Zaycev.net、Hitmo.net 和 Hitmos.fm）、搜索、资料库（收藏 + 离线下载）、电台（radio-vibe.com 的热门/流派/评分/国家/搜索）、内置第三方来源、在 WKWebView 中作为官方网页播放器打开并带责任提示的流媒体服务、带锁屏控制和远程控制的后台音频、设置（跟随系统/浅色/深色、4 种语言、GitHub 更新检查、免责声明、关于）以及分享链接。
- **iOS 分发：** GitHub Releases 提供未签名的 `LibertyMP3-v0.6.0-unsigned.ipa`（由新增的 GitHub Actions「iOS build」工作流在 macOS 上构建和测试：18 项 Swift 核心单元测试 + `xcodebuild`），并在 `docs/altstore-source.json` 提供 AltStore/SideStore 源，在 [docs/IOS.md](docs/IOS.md) 提供安装和构建指南。AltStore/SideStore/Sideloadly 会在设备上使用用户的 Apple ID 为 IPA 签名。
- **iOS 限制：** Android 版的自定义网站爬虫（「添加网站」）未包含在 iOS 版本中；音频播放依赖 AVPlayer 支持的格式（解析 archive 条目时优先选择 MP3）；iOS 界面已在 CI 中完成编译和结构检查，但在本环境中未在真机 iPhone 上进行交互测试。
- 新增 4 张 Android 搜索修复截图（69–72）；Android 单元测试仍为 55 项，全部通过。

## 版本 0.5.0

- **「声波」取代「为你推荐」：**推荐标签页升级为动画「声波」，包含实时声波头部、单一「开启声波」按钮、声波来源标签（Internet Archive 与第三方曲库），以及显示声波中有多少曲目来自第三方来源的提示。
- **第三方推荐：**声波曲库将 Internet Archive 与 Zaycev.net、Hitmo.net、Hitmos.fm 以及最多三个用户添加的网站合并；30 首曲目的声波中至少约 35% 来自第三方来源，同时个人推荐仍位于最前；外部曲目可像其他曲目一样播放、收藏和下载。
- **搜索无限加载：**Hitmo.net 搜索现使用网站自身的 Next.js 分页操作，一页接一页加载到最后一页（例如搜索 “linkin park” 会加载全部 300 首，而不是停在 60 首）；Zaycev.net 遍历 API 的全部结果；Hitmos.fm 加载其后端返回的所有结果（测试查询为 50 首——网站自身的上限）。
- 修复了 Hitmo 重复的版本标签（如 “War (Instrumental) (Instrumental)”）以及 Hitmos 无封面结果（`image: null`）被跳过的问题。
- 新增 10 项单元测试（共 55 项）；新界面文字已翻译为英语、俄语、葡萄牙语和中文。

## 版本 0.4.1

- **修复 VK Music：**服务现在打开完整的桌面网页播放器（`vk.com/audio` → `vk.ru/audio`），即使未登录也能正常打开播放列表、榜单、精选歌单、曲风混音并播放；损坏的「VK Mix」页面和「Playlist not loading」错误不再出现。
- **修复 Yandex Music：**应用使用桌面端 `Sec-CH-UA` 客户端提示并共享 WebView Cookie 请求 Yandex Music，从而加载完整网页应用（搜索、标签页、歌单），而不是移动端 Plus 促销落地页。
- **每个流媒体页面内的搜索：**「在 … 中搜索」栏会打开对话框并跳转到该服务的官方搜索 URL（Yandex Music `/search?text=`、VK Music `/audio?q=`、Apple Music `/search?term=`、Zvuk `/search?q=`、YouTube Music、Spotify、Deezer、SoundCloud）。VK 音乐搜索需要 VK 账号——应用会显示清晰的登录提示并打开 VK 登录流程。
- **可靠的导航：**`window.open()` / `target="_blank"` 弹窗（歌单、曲目、登录流程）会被转回同一个 WebView；非 HTTP 应用 scheme 不再把用户带出应用（支持 `intent://` 浏览器回退）；SPA 路由变化会更新顶部 URL。
- 新增 4 项流媒体服务目录单元测试（共 45 项）；新界面文字已翻译为英语、俄语、葡萄牙语和中文。

## 版本 0.4.0

- **流媒体服务栏目：**首页上的独立栏目，内置浏览器打开 Yandex Music、Zvuk（SberZvuk）、Apple Music、VK Music、YouTube Music、Spotify、Deezer 和 SoundCloud。
- **强制责任提示：**每次进入栏目时都会显示；说明 LibertyMP3 与这些服务无关联，不绕过 DRM、订阅或付费限制，收听仅限各服务自身条款允许的范围。
- **网页播放器控制：**Cookie 与会话、浏览器 User-Agent、刷新、「在浏览器中打开」、按 WebView 历史返回、加载进度以及带重试的错误页面；打开网页播放器时原生播放器会暂停。
- **GitHub 应用内更新：**启动时检查最新版本、带下载进度的更新对话框、SHA-256 与签名证书校验、带「安装未知应用」流程的 Android 系统安装程序、「稍后」记忆以及设置 →「应用更新」中的手动检查。
- 新增 `REQUEST_INSTALL_PACKAGES` 权限和用于更新 APK 的 FileProvider；新增 10 项更新器单元测试（共 41 项）；新界面文字已翻译为英语、俄语、葡萄牙语和中文。

## 版本 0.3.1

- **自适应自定义网站：** 用户添加的网站现在与内置来源一样工作——相同的 7 个栏目（曲风、热门榜单、高评分歌曲、精选歌单、热门专辑、热门歌手、新歌发行）、可进入曲目列表的卡片、搜索、分页与无限滚动。
- **通用网站爬虫：** 从网站导航中发现曲风、歌手、专辑、歌单、榜单和新歌等分区；解析 HTML 曲目列表、`<audio>`/直接链接、JSON-LD、内嵌 JSON（Next.js/RSC、`data-*` 属性）、RSS/Atom 与播客订阅源；当网站没有现成导航时，会根据曲目元数据自动按曲风、歌手和专辑分组。
- **保留 WebView 回退：** 对于无法提取音频的网站，仍在内置 WebView 中打开；自定义网站依旧保存在设备本地，可在添加对话框或来源页面中删除。
- **支持防盗链网站播放：** 播放器和下载器会为自定义网站音频发送浏览器 User-Agent 和同源 Referer。
- 新增 Jsoup 1.18.3 用于 HTML 解析；新增 6 项自定义网站解析单元测试（共 31 项）；新界面文字已翻译为英语、俄语、葡萄牙语和中文。


## 版本 0.3.0

- **外部来源栏目：** Zaycev.net、Hitmo.net 和 Hitmos.fm 现提供曲风、热门榜单、高评分歌曲、精选歌单、热门专辑、热门歌手和新歌发行，点击卡片可进入曲目列表。
- **分页与无限加载：** 外部来源和电台不再局限于 25 首（滚动自动加载下一页，并提供「加载更多」按钮）。
- **自定义音乐网站：** 可添加、使用和删除显示在内置来源右侧的自定义网站链接；自动发现音频（直接链接、HTML/`<audio>`、RSS/Atom），无法提取时回退到内置 WebView。
- **电台标签页：** 来自 radio-vibe.com 的电台——热门、评分榜、曲风、国家/地区、搜索以及分页电台列表；支持 MP3 与 HLS 播放。
- **6 标签底部导航**（首页、为你推荐、搜索、资料库、电台、设置）以及首页的电台横幅。
- 第三方责任警告现在同样涵盖自定义网站。
- 新增 6 项单元测试（共 25 项）；所有新界面文字均已翻译为英语、俄语、葡萄牙语和中文。


## 版本 0.2.0

- 新增第三方音乐来源：**Zaycev.net**、**Hitmo.net** 和 **Hitmos.fm**（榜单与搜索、播放、收藏、离线下载）。
- 新增打开这些来源前显示的阻断式**责任警告页面**，同意状态保存在设备本地；可在设置中重新查看警告。
- 首页新增「更多音乐来源」卡片，来源页面顶部新增第三方提示条。
- 所有新增文案均已翻译为英语、俄语、葡萄牙语和中文；更新「关于」文本。
- 新增 5 项外部解析器单元测试（共 19 项）。

## 版本 0.1.0

首个公开版本：Internet Archive 流媒体、24 个分类、搜索、收藏与离线下载分离按钮、个性化「为你推荐」、带深链与 GitHub 回退的链接分享、6 套主题、4 种语言（English、Русский、Português、简体中文）以及后台播放。

## 许可证

应用代码：[MIT](LICENSE)。音乐内容归其作者所有，由 Internet Archive 依据相应许可进行分发。
