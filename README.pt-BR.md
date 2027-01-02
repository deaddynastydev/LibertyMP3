# LibertyMP3

**Streaming de música grátis e legal para Android e iOS, com o poder do Internet Archive.**

**Idiomas:** [English](README.md) | [Русский](README.ru.md) | Português (Brasil) | [简体中文](README.zh-CN.md)

**Versão:** 0.6.0

> **Compatibilidade com Android:** o LibertyMP3 funciona no **Android 8.0 Oreo (API 26) ou superior**.
> Compilado com `compileSdk 36` / `targetSdk 36` e testado no **Android 16 (API 36)**.
> Suporta celulares, tablets e dobráveis, em retrato e paisagem.
> **iOS 16+:** app nativo em SwiftUI distribuído como IPA sem assinatura para AltStore/SideStore. Adicione a fonte `https://deaddynastydev.github.io/LibertyMP3/altstore-source.json` ou siga o [guia do iOS](docs/IOS.md).

[Baixar o APK mais recente](https://github.com/deaddynastydev/LibertyMP3/releases/latest) · [Página de compartilhamento](https://deaddynastydev.github.io/LibertyMP3/share/) · [Página do projeto](https://deaddynastydev.github.io/LibertyMP3/) · [IPA iOS (sem assinatura)](https://github.com/deaddynastydev/LibertyMP3/releases/latest) · [Instalação no iOS](docs/IOS.md)

---

## Recursos

- **Streaming grátis do Internet Archive** — lançamentos de netlabels Creative Commons, shows do Live Music Archive e gravações de 78 rpm em domínio público. Sem chaves de API, sem conta, sem assinatura e sem anúncios.
- **24 categorias** — Destaques, Shows ao vivo, Clássicos 78 rpm, Jazz, Eletrônica, Clássica, Ambient, Rock, Blues, Folk, Hip-hop, Pop, Soul, Funk, Reggae, Metal, Punk, Indie, Country, Latino, Lo-fi, Trilhas sonoras, Gospel, Instrumental.
- **Duas ações separadas em cada faixa** — o **coração** adiciona aos Favoritos *sem baixar*; o **ícone de download** salva o áudio para ouvir offline.
- **Downloads offline** — as faixas são salvas no armazenamento do app (`Android/data/com.libertymp3.player/files/Music/downloads`), mostram o progresso do download, tocam sem internet e podem ser excluídas em **Biblioteca → Downloads**.
- **Mix pessoal “Para você”** — recomendador no estilo Yandex Music: monta o perfil de gosto a partir dos **favoritos** (peso 1.0), **downloads** (sinal mais forte, peso 1.35) e histórico recente (sinal leve, peso 0.45). Faixas desconhecidas de um pool multi-gênero são pontuadas por artista, gênero, álbum e palavras-chave; repetições do mesmo artista/álbum são limitadas e cerca de 25% do mix são descobertas de gêneros menos ouvidos. Tudo roda no dispositivo — sem servidor e sem rastreamento. Sem sinais ainda, mostra uma seleção equilibrada de vários gêneros.
- **Compartilhar faixas por link** — o botão **Compartilhar** envia um link como `https://deaddynastydev.github.io/LibertyMP3/share/?t=…`.
  - Se o LibertyMP3 estiver instalado, a página abre o app imediatamente via deep link `libertymp3://track?t=…` e reproduz a faixa compartilhada.
  - Se o app não estiver instalado, a página redireciona para o [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest) para baixá-lo.
- **Fontes adicionais de terceiros: Zaycev.net, Hitmo.net e Hitmos.fm** — paradas e busca em cada fonte, direto do cartão “Mais fontes de música” na tela inicial. Antes de abrir qualquer uma dessas fontes, uma tela de aviso bloqueante explica que o LibertyMP3 não tem vínculo com esses sites e que **o usuário assume responsabilidade pessoal** por ouvir e usar suas músicas. O aceite fica salvo no dispositivo; o aviso pode ser reaberto em Configurações ou pelo banner de cada fonte.
- **Carregamento contínuo além de 25 faixas** — painéis, grades de cartões e listas de faixas do Zaycev.net, Hitmo.net e Hitmos.fm carregam automaticamente a próxima página ao rolar (rolagem infinita com botão “Carregar mais”).
- **Painéis nas fontes externas** — Gêneros, Top paradas, Mais bem avaliadas, Coleções, Top álbuns, Artistas populares e Lançamentos; os cartões abrem listas de faixas tocáveis com paginação.
- **Sites de música personalizados adaptativos** — adicione o link de qualquer site pelo botão “Adicionar site” à direita das fontes integradas. O app analisa o site uma vez e o adapta como as fontes integradas: os mesmos 7 painéis (Gêneros, Top paradas, Mais bem avaliadas, Coleções, Top álbuns, Artistas populares, Lançamentos), cartões que abrem listas de faixas, busca, paginação e rolagem infinita. Entende listas HTML de faixas, `<audio>`/links diretos, JSON-LD (MusicRecording / MusicAlbum / MusicPlaylist), JSON incorporado (Next.js/RSC, atributos `data-*`), feeds RSS/Atom e feeds de podcast; quando o site não tem navegação por gênero/artista, o app ainda agrupa faixas por gêneros, artistas e álbuns automaticamente. Se nada reproduzível for encontrado, o site abre em uma WebView integrada. Os sites personalizados ficam salvos no aparelho e podem ser excluídos na janela de adição ou na tela da fonte; a reprodução usa cabeçalhos de navegador para funcionar em sites com proteção de hotlink. O aviso de responsabilidade também se aplica a eles.
- **Seção de serviços de streaming** — uma seção separada na tela inicial abre os players web oficiais do Yandex Music, Zvuk (SberZvuk), Apple Music, VK Music, YouTube Music, Spotify, Deezer e SoundCloud dentro do app. VK Music e Yandex Music carregam o player web desktop completo, então playlists, paradas, coleções, mixes por gênero e busca funcionam em vez de uma página mobile reduzida; todo serviço tem uma barra de busca no app com sua URL oficial de busca, e links abertos por `window.open`/`target="_blank"` são encaminhados de volta ao player. Toda entrada começa com um aviso obrigatório de responsabilidade: o LibertyMP3 não é afiliado a esses serviços, não hospeda suas músicas e não contorna DRM, login, assinaturas ou restrições pagas — a audição está disponível apenas nos termos de cada serviço.
- **Atualizações do app pelo GitHub** — ao iniciar, o app verifica a versão mais recente no GitHub e oferece atualizar quando uma nova versão é publicada. O APK é baixado dentro do app com progresso, verificado pelo digest SHA-256 da versão e pelo certificado de assinatura do app e instalado pelo instalador do Android (com o fluxo da permissão “Instalar apps desconhecidos”). Configurações → “Atualizações do app” mostra a versão atual, qualquer atualização disponível e um botão manual “Verificar atualizações”.
- **Onda sonora (antigo “Para você”)** — a aba de recomendações agora é a Onda sonora animada: cabeçalho em gradiente com onda sonora viva, um botão “Iniciar a onda”, a lista de fontes da onda e um contador de faixas de terceiros. A onda mistura o Internet Archive com Zaycev.net, Hitmo.net, Hitmos.fm e até três sites adicionados pelo usuário; pelo menos ~35% do fluxo de 30 faixas vem de fontes de terceiros, mantendo as escolhas pessoais no topo. Faixas externas tocam, podem ser favorited e baixadas como qualquer outra; curtidas e downloads reajustam a onda.
- **Carregamento infinito da busca nas fontes integradas** — os resultados continuam carregando ao rolar até o site acabar: o Hitmo.net agora usa a ação de paginação Next.js do próprio site e carrega todas as páginas (por exemplo, todas as 300 faixas de “linkin park” em vez de parar em 60), o Zaycev.net percorre todo o resultado da API e o Hitmos.fm carrega todos os resultados que seu backend fornece.
- **Campos de busca corrigidos em todos os painéis** — digitar na Busca do Archive, no Rádio, nas fontes integradas de terceiros (Zaycev.net, Hitmo.net, Hitmos.fm) e na busca interna dos serviços de streaming não reinicia mais o cursor nem perde espaços. Cada campo mantém o próprio estado de texto (cursor e composição do IME preservados) e a busca com debounce usa uma cópia sem espaços nas pontas, sem alterar o texto digitado; assim “rock fm” ou “linkin park” podem ser digitados em qualquer ritmo.
- **App para iOS (SwiftUI, iOS 16+)** — port nativo com Início, Onda sonora animada, Busca, Biblioteca (favoritos + downloads offline), Rádio, fontes integradas de terceiros, serviços de streaming como players web oficiais em WKWebView, reprodução em segundo plano com controles na tela de bloqueio, Configurações (aparência, 4 idiomas, verificação de atualizações) e a mesma correção da busca. É distribuído como **IPA sem assinatura**, que AltStore/SideStore/Sideloadly assinam no aparelho com o seu Apple ID; a fonte AltStore é `docs/altstore-source.json`. Veja o [guia do iOS](docs/IOS.md).
- **Rádio** — aba dedicada “Rádio” com radio-vibe.com: Populares, Avaliação, Gêneros e Países, busca de estações e carregamento contínuo das listas. Streams MP3 e HLS (`.m3u8`) tocam no player em segundo plano (inclui módulo HLS leve).
- **6 temas** — Dispositivo (segue o modo claro/escuro do sistema e as cores do papel de parede / Material You no Android 12+), Claro, Escuro, Creme suave, Azul celeste, Azul espacial profundo.
- **4 idiomas** — English, Русский, Português, 简体中文 + “Padrão do sistema”. O idioma pode ser alterado em Configurações e também aparece nas configurações de idioma por app do Android 13+.
- **Player completo** — play/pause, próxima/anterior, busca na faixa, aleatório, repetir (off/all/one), fila, favoritos, downloads, reprodução em segundo plano com notificação de mídia, foco de áudio, tratamento de fones desconectados e pulo automático de faixas indisponíveis.
- **Busca** — artistas, álbuns e gêneros do Internet Archive com sugestões e debounce.
- **Layout adaptativo** — interface edge-to-edge, barras do sistema dinâmicas, player em duas colunas no modo paisagem e grade responsiva em tablets.

## Capturas de tela

| | |
|---|---|
| ![Início](screenshots/01_home_english_device.png) | ![Para você](screenshots/02_for_you_english.png) |
| ![Player](screenshots/03_player_english.png) | ![Creme suave](screenshots/05_home_soft_cream.png) |
| ![Azul espacial](screenshots/06_home_space.png) | ![Início em russo](screenshots/08_home_russian_space.png) |
| ![Início em português](screenshots/12_home_portuguese.png) | ![Início em chinês](screenshots/14_home_chinese.png) |
| ![Mais fontes de música](screenshots/18_home_sources_card.png) | ![Aviso de responsabilidade](screenshots/19_warning_english.png) |
| ![Fonte Zaycev.net](screenshots/20_zaycev_net.png) | ![Fonte Hitmo.net](screenshots/21_hitmo_net.png) |
| ![Fonte Hitmos.fm](screenshots/22_hitmos_fm.png) | ![Aviso em russo](screenshots/23_warning_russian.png) |
| ![Rádio](screenshots/24_radio_popular.png) | ![Gêneros de rádio](screenshots/25_radio_genres.png) |
| ![Painéis do Zaycev.net](screenshots/26_zaycev_collections.png) | ![Site próprio na tela inicial](screenshots/27_home_custom_site.png) |
| ![Adicionar site de música](screenshots/28_add_music_site.png) | ![Tela do site próprio](screenshots/29_custom_source.png) |
| ![Rádio em russo](screenshots/30_radio_russian.png) | ![Aviso para site próprio](screenshots/31_warning_custom_site.png) |
| ![Paradas do Hitmos.fm](screenshots/32_hitmos_top_charts.png) | ![Álbuns do Hitmo.net](screenshots/33_hitmo_albums.png) |
| ![Início em russo](screenshots/34_home_russian.png) | ![Início](screenshots/35_home_english.png) |
| ![Sites próprios na tela inicial](screenshots/36_home_custom_sites.png) | ![Site próprio Bandcamp](screenshots/37_custom_bandcamp_top.png) |
| ![Gênero no Bandcamp](screenshots/38_custom_bandcamp_genre.png) | ![Top paradas do FreeStock](screenshots/39_custom_freestock_top.png) |
| ![Gêneros do FreeStock](screenshots/40_custom_freestock_genres.png) | ![Artistas do FreeStock](screenshots/41_custom_freestock_artists.png) |
| ![Busca no FreeStock](screenshots/42_custom_freestock_search.png) | ![Site próprio Ambientblog](screenshots/43_custom_ambientblog_top.png) |
| ![Gêneros do Ambientblog](screenshots/44_custom_ambientblog_genres.png) | ![Fallback em WebView](screenshots/45_custom_web_fallback.png) |
| ![Serviços de streaming na tela inicial](screenshots/46_home_streaming.png) | ![Aviso de responsabilidade dos streamings](screenshots/47_streaming_warning.png) |
| ![Lista de serviços de streaming](screenshots/48_streaming_services.png) | ![Player web do Yandex Music](screenshots/49_streaming_yandex.png) |
| ![Player web do Apple Music](screenshots/50_streaming_apple.png) | ![Player web do VK Music](screenshots/51_streaming_vk.png) |
| ![Erro ao carregar o SoundCloud e abrir no navegador](screenshots/52_streaming_error.png) | ![Atualização disponível](screenshots/53_update_available.png) |
| ![Baixando atualização](screenshots/54_update_downloading.png) | ![Pronto para instalar](screenshots/55_update_ready.png) |
| ![Instalador do sistema](screenshots/56_update_installer.png) | ![Atualizações do app nas configurações](screenshots/57_settings_updates.png) |
| ![VK Music: player web desktop completo](screenshots/58_streaming_vk_desktop.png) | ![VK Music: playlist com reprodução](screenshots/59_streaming_vk_playlist.png) |
| ![Busca dentro de um serviço de streaming](screenshots/60_streaming_search_dialog.png) | ![Resultados de busca no Yandex Music](screenshots/61_streaming_yandex_search.png) |
| ![Playlist no Yandex Music](screenshots/62_streaming_yandex_playlist.png) | ![Resultados de busca no Apple Music](screenshots/63_streaming_apple_search.png) |
| ![Aviso de login para buscar no VK Music](screenshots/64_streaming_vk_login.png) | |
| ![Onda sonora](screenshots/65_sound_wave.png) | ![Onda sonora com faixas de terceiros](screenshots/66_sound_wave_tracks.png) |
| ![Onda sonora tocando uma faixa do Hitmo.net](screenshots/67_sound_wave_playing.png) | ![Busca do Hitmo.net carregada até o fim (300 faixas)](screenshots/68_hitmo_search_300.png) |
| ![Busca mantém o espaço em "rock fm"](screenshots/69_search_rock_space_fm.png) | ![Busca de rádio "rock fm"](screenshots/70_radio_rock_fm.png) |
| ![Busca do Hitmo.net "linkin park"](screenshots/71_hitmo_linkin_park.png) | ![Diálogo de busca do streaming "linkin park"](screenshots/72_streaming_search_space.png) |

Mais capturas na pasta [`screenshots/`](screenshots).

## Instalação

1. Abra o [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest) e baixe `LibertyMP3-v0.6.0.apk`.
2. Permita a instalação de fontes desconhecidas no aparelho e instale o APK.
3. Ou instale via ADB:

```bash
adb install -r LibertyMP3-v0.6.0.apk
```

Requisitos mínimos: **Android 8.0 (API 26)** e conexão com a internet para streaming e downloads.

### iOS 16+ (IPA sem assinatura)

1. Instale o **AltStore** (com AltServer) ou o **SideStore** e adicione a fonte `https://deaddynastydev.github.io/LibertyMP3/altstore-source.json`.
2. Abra **LibertyMP3** na fonte e toque em **Get** — o AltStore/SideStore baixa `LibertyMP3-v0.6.0-unsigned.ipa` do GitHub Releases e assina com o seu Apple ID.
3. Ou instale `LibertyMP3-v0.6.0-unsigned.ipa` manualmente com Sideloadly/AltStore, confie no certificado do Apple ID em Ajustes → Geral → VPN e Gerenciamento de Dispositivos e ative o Modo de Desenvolvedor se solicitado.

Instruções completas, limitações e passos de compilação: [docs/IOS.md](docs/IOS.md).

## Como funciona o algoritmo de recomendação

O mix “Para você” é calculado inteiramente no dispositivo em `RecommendationEngine`:

1. **Perfil de gosto** — favoritos, downloads e as últimas 20 faixas tocadas geram tokens ponderados (títulos, artistas, álbuns, identificadores do archive.org), mapa de afinidade de artistas, mapa de gêneros/categorias e mapa de álbuns.
2. **Pontuação** — cada candidato desconhecido de um pool de 15 gêneros recebe pontos por artista (×3.2), gênero (×2.4), álbum (×1.6) e sobreposição limitada de palavras-chave (×0.9).
3. **Diversidade** — as melhores faixas são escolhidas de forma gulosa com penalidades para artistas/álbuns repetidos e limites rígidos (até 3 faixas por artista e 2 por álbum na parte principal).
4. **Exploração** — cerca de 25% do mix é preenchido em rodízio com gêneros de menor afinidade e artistas/álbuns ainda ausentes.
5. **Início a frio** — sem favoritos, downloads ou histórico, o app mostra uma seleção equilibrada entre gêneros e convida a curtir ou baixar algumas faixas.
6. Faixas já presentes em favoritos, downloads ou histórico nunca são recomendadas novamente.

## Compartilhamento — detalhes técnicos

- Os links são gerados em `ShareLinks.kt`: a faixa é codificada em JSON Base64 URL-safe — `https://deaddynastydev.github.io/LibertyMP3/share/?t=<payload>`.
- A página estática está em [`docs/share/index.html`](docs/share/index.html) e é hospedada no GitHub Pages.
- O app registra o esquema `libertymp3://track`. A página tenta abrir o deep link duas vezes e, se continuar visível (app não instalado), redireciona para o GitHub Releases.
- Deep links são tratados na abertura inicial e em `onNewIntent`; recriar a Activity (mudança de tema/idioma, rotação) não reproduz a faixa compartilhada antiga.

## Fontes de terceiros e responsabilidade

- **Zaycev.net** — API pública JSON `zaycev.net/api/external` (top, lançamentos, busca, gêneros, coleções musicais, artistas); hashes de reprodução via `track/filezmeta` e URL temporária assinada via `track/play/{hash}`.
- **Hitmo.net** — páginas públicas de `music.hitmo.net` (top 100, busca, gêneros, coleções, álbuns, artistas, a coleção “Новинки музыки” da página inicial); URLs de stream são links MP3 diretos de `p1.hitmo.net`.
- **Hitmos.fm** — páginas públicas de `i.hitmos.fm` (redireciona para `rus.hitmos.fm`: top charts, mais bem avaliadas, lançamentos, gêneros, coleções, álbuns, artistas, busca); URLs de stream são links MP3 diretos de `pl1/pl2.hitmos.fm`.
- **Painéis e carregamento contínuo:** cada fonte oferece os painéis Gêneros, Top paradas, Mais bem avaliadas, Coleções, Top álbuns, Artistas populares e Lançamentos (seções indisponíveis usam o equivalente mais próximo). Grades de cartões abrem listas de faixas; listas e grades carregam automaticamente a próxima página ao rolar (com botão “Carregar mais”), sem parar em 25 faixas.
- **Sites personalizados:** links adicionados pelo usuário aparecem à direita das fontes integradas e são adaptados com os mesmos 7 painéis, cartões, busca e paginação das fontes integradas. O repositório rastreia o site uma vez: descobre seções de gêneros, artistas, álbuns, coleções, paradas e lançamentos na navegação, lê listas HTML de faixas, `<audio>`/links diretos, JSON-LD, JSON incorporado (Next.js/RSC, atributos `data-*`), RSS/Atom e feeds de podcast, e agrupa faixas por gênero, artista e álbum quando não há navegação. Páginas de cartões são carregadas sob demanda com paginação; se nenhum áudio puder ser extraído, o site abre em uma WebView integrada. Os sites podem ser adicionados ou removidos na janela “Adicionar site de música” e na tela da fonte. O player e o download enviam User-Agent de navegador e Referer da mesma origem para funcionar em sites com proteção de hotlink.
- **Rádio:** a aba separada **Rádio** usa as páginas públicas do `radio-vibe.com` (Populares, Avaliação, Gêneros, Países, busca, listas paginadas de estações). As estações tocam como streams em segundo plano; há suporte a MP3/HTTP(S) e HLS `.m3u8` (`media3-exoplayer-hls`, tráfego cleartext permitido para streams HTTP antigos).
- **Serviços de streaming:** a seção “Serviços de streaming” na tela inicial abre Yandex Music (`music.yandex.ru`), Zvuk / SberZvuk (`zvuk.com`), Apple Music (`music.apple.com`), VK Music (`vk.com/audio`), YouTube Music, Spotify, Deezer e SoundCloud em uma WebView integrada com cookies, armazenamento DOM, reprodução de mídia e a ação “Abrir no navegador”. Para VK Music e Yandex Music o app solicita o player web desktop completo: o VK recebe User-Agent desktop (`vk.com/audio` → versão desktop pública `vk.ru/audio` com playlists, paradas, coleções e reprodução funcionando); o documento principal do Yandex Music é buscado com cabeçalhos desktop `Sec-CH-UA` e os cookies compartilhados da WebView, retornando o web app completo (busca, abas, playlists) em vez da landing promocional mobile. A barra “Buscar em …” em cada tela de serviço abre a URL oficial de busca (a busca de música do VK exige entrar na conta VK — o app mostra um aviso e um botão de login). Pop-ups de `window.open()`/`target="_blank"` são encaminhados para a mesma WebView, esquemas de apps não HTTP permanecem no app (com fallback de navegador para `intent://`) e mudanças de histórico SPA atualizam a URL no cabeçalho. O app não extrai áudio, não contorna DRM nem desbloqueia recursos pagos; planos gratuitos, contas e assinaturas são definidos por cada serviço. Um aviso obrigatório de responsabilidade pessoal é exibido a cada entrada antes de abrir a seção.
- **Atualizações pelo GitHub:** o app verifica `api.github.com/repos/deaddynastydev/LibertyMP3/releases/latest` ao iniciar (erros são silenciosos) e oferece versões mais recentes em um diálogo; “Depois” memoriza a versão dispensada, enquanto Configurações → Atualizações do app sempre oferece uma verificação manual. O APK é baixado no armazenamento privado do app (`files/updates`), conferido com o `digest` (SHA-256) da versão do GitHub ou com o arquivo `.sha256`, e seu certificado de assinatura é comparado com o do app instalado antes de abrir o instalador do Android.
- **Fontes da Onda sonora:** a aba Onda sonora monta um fluxo de 30 faixas a partir do pool do Internet Archive, de um painel popular/novo de cada fonte integrada de terceiros (Zaycev.net, Hitmo.net, Hitmos.fm) e de até três sites adicionados pelo usuário. Os catálogos carregam em paralelo com timeouts e isolamento de erros por fonte (Zaycev.net 10 faixas, Hitmo.net e Hitmos.fm 15 cada, sites próprios 10 cada; timeouts de 12 s / 7 s) e ficam em cache até a onda ser atualizada. O recomendador garante pelo menos ~35% de faixas de terceiros, substituindo apenas o final/parte de exploração para manter as escolhas pessoais no topo, ignora o álbum-placeholder com o nome da fonte na afinidade/diversidade de álbuns e usa uma fonte de terceiros a cada terceira posição no início a frio.
- **Paginação da busca:** a busca externa continua carregando enquanto o site tiver mais resultados. A busca do Hitmo.net agora chama diretamente a server action Next.js `getSearchTrackList` do site (o id Next-Action é lido dos chunks da página e redescoberto automaticamente se o site for reimplantado; o fallback HTML ainda analisa 100 faixas) e segue `paginationInfo.lastPage`, então “linkin park” carrega todas as 300 faixas (12 páginas × 25) e para no fim. O Zaycev.net usa `pagesCount` da API (120 páginas × 25 para a mesma consulta). O Hitmos.fm retorna todos os resultados que seu backend fornece (o site informa `totalItems: 50, lastPage: 1` para essas consultas, então 50 é o limite do próprio site); resultados com `image: null` não são mais ignorados.
- Faixas dessas fontes podem ser tocadas, favoritadas e baixadas offline como qualquer outra faixa do app.
- **Tela de aviso:** antes da primeira abertura de qualquer fonte de terceiros (integrada ou personalizada), o app mostra uma tela de aviso bloqueante. Ela informa que o LibertyMP3 não tem vínculo com esses sites, apenas reproduz/baixa áudios que eles disponibilizam publicamente, e que **ao ouvir ou usar músicas desses recursos o usuário assume responsabilidade pessoal por cumprir as leis de direitos autorais, licenças e regras desses sites**. O usuário precisa tocar em “Entendo e aceito a responsabilidade”; “Cancelar” mantém a fonte fechada. O aceite é salvo localmente (`external_disclaimer_accepted`) e pode ser revisto em Configurações → “Aviso sobre fontes externas” ou no banner no topo de cada fonte.
- Nota legal: o conteúdo desses sites de terceiros pode estar protegido por direitos autorais. O LibertyMP3 não hospeda nem distribui esse conteúdo; você usa essas fontes por sua conta e risco.

## Fonte dos dados e legalidade

- Busca: `https://archive.org/advancedsearch.php`
- Metadados: `https://archive.org/metadata/{identifier}`
- Stream / download: `https://archive.org/download/{identifier}/{file}` (MP3/Ogg/FLAC)
- Capas: `https://archive.org/services/img/{identifier}`

O app não hospeda nem redistribui música: tudo é transmitido ou baixado diretamente do Internet Archive sob a licença escolhida por quem enviou (Creative Commons, domínio público, termos do Live Music Archive). O player inclui um link para a página de origem no archive.org para atribuição.

## Tecnologias

- Kotlin, Jetpack Compose (BOM 2026.05.01, Material 3 1.4.0), AGP 9.0.1 com Kotlin integrado, plugin do compilador Compose 2.4.10, Gradle 9.1.0
- Media3 ExoPlayer / MediaSession / HLS (`media3-exoplayer-hls`) 1.11.2
- OkHttp 4.12, Gson 2.11, Coil 2.7, Jsoup 1.18.3
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`
- iOS: SwiftUI (iOS 16+), AVFoundation / MediaPlayer (áudio em segundo plano, tela de bloqueio), WKWebView para serviços de streaming, pacote SwiftPM do núcleo `LibertyMP3Core`, XcodeGen (`ios/project.yml`), compilado no macOS via GitHub Actions (`.github/workflows/ios.yml`)

## Estrutura do projeto

```
app/src/main/java/com/libertymp3/player/
├── HarmoniaApp.kt              Application + AppContainer (clientes HTTP, stores)
├── MainActivity.kt             AppCompatActivity, edge-to-edge, entrada de deep links
├── data/
│   ├── Models.kt               Track, FeedCategory, FeedCatalog (24 categorias)
│   ├── ArchiveParser.kt        parsing de JSON, durações e URLs do archive.org
│   ├── ArchiveApi.kt           cliente OkHttp da API
│   ├── ArchiveRepository.kt    feeds, busca, pool de recomendações
│   ├── RecommendationEngine.kt motor de recomendações da Onda sonora
│   ├── DownloadStore.kt        downloads offline + progresso + persistência
│   ├── FavoritesStore.kt       favoritos (JSON em SharedPreferences)
│   ├── ListeningHistoryStore.kt histórico recente
│   ├── ShareLinks.kt           codificação/decodificação de links
│   ├── SettingsStore.kt        tema + gerenciador de idioma por app
│   ├── ExternalSources.kt      fontes integradas, painéis, cartões, modelo de site próprio
│   ├── ExternalParsers.kt      parsers Zaycev JSON + Hitmo/Hitmos HTML/RSC, paginação
│   ├── ExternalMusicRepository.kt carregamento paginado e paginação de busca das fontes integradas
│   ├── CustomSiteModels.kt     modelos do rastreador adaptativo de sites próprios
│   ├── CustomSiteParser.kt     parser genérico HTML / JSON-LD / JSON incorporado / RSS / podcast
│   ├── CustomSiteRepository.kt rastreador adaptativo: painéis, detalhes, busca, paginação
│   ├── CustomSourceStore.kt    sites próprios salvos (SharedPreferences)
│   ├── RadioParsers.kt         parsers de estações, gêneros e países do radio-vibe.com
│   └── RadioRepository.kt      rádio: populares, gêneros, países, avaliação, busca
│   ├── StreamingServices.kt    catálogo de streaming: URLs dos players, modo desktop, URLs de busca
│   ├── AppUpdate.kt           parsing de versões do GitHub, comparação de versões, helpers SHA-256
│   ├── UpdateRepository.kt    verificação de atualizações + download verificado do APK
│   └── UpdateInstaller.kt     helpers do instalador de pacotes / “instalar apps desconhecidos”
├── playback/PlaybackService.kt MediaSessionService + ExoPlayer
└── ui/                         ViewModel, tema, componentes, telas
docs/share/index.html           landing page de compartilhamento (GitHub Pages)
screenshots/                    capturas de tela
ios/LibertyMP3/                 native SwiftUI app (Core, Views, Resources: icon + en/ru/pt-BR/zh-Hans)
ios/Tests/CoreTests.swift       SwiftPM unit tests for the shared core (parsers, recommender, sources)
ios/project.yml                 XcodeGen spec (bundle com.libertymp3.player, iOS 16.0, 0.6.0 / build 8)
docs/altstore-source.json       AltStore/SideStore source pointing at the release IPA
docs/IOS.md, docs/ios.html      iOS installation, limitations and build guide
```

## Compilar do código-fonte

Requisitos: JDK 17+ (testado com Zulu JDK 21), Android SDK Platform 36, Build-Tools 36.1.0.

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
# Windows: gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

APK de debug: `app/build/outputs/apk/debug/app-debug.apk`.

Testes unitários Android (55): parsing do archive.org, seleção MP3/Ogg/FLAC e filtro de arquivos privados, codificação de URL, ida e volta de links de compartilhamento, 6 testes do motor de recomendação (início a frio, bônus de artista/álbum, downloads acima de favoritos, limites de diversidade, sinais de histórico, exclusão de faixas conhecidas), 5 testes dos parsers Zaycev / Hitmo / Hitmos, 6 testes de coleções/artistas, cartões, limites de paginação, parsers do radio-vibe.com e extração de áudio de sites próprios, 6 testes do parser adaptativo de sites próprios (contêineres HTML, feeds iTunes, JSON-LD + data-tralbum, JSON RSC escapado, JSON API, classificação de URLs, estilos de paginação e durações), além de 10 testes de atualizações pelo GitHub (parsing/comparação de versões, seleção de APK e arquivo de checksum, formatos de digest, rejeição de rascunhos/pré-lançamentos e JSON inválido), além de 4 testes do catálogo de serviços de streaming (seleção do player web completo, seleção de User-Agent, modelos oficiais de URL de busca e codificação de consultas, tratamento de consulta vazia), além de 6 testes de parsing e paginação da busca Hitmo/Hitmos (descoberta do id Next-Action, corpo JSON da action, parsing da resposta RSC/paginação, deduplicação de título, capa opcional) e 4 testes das recomendações da Onda sonora (mix de terceiros no início a frio, álbum-placeholder da fonte, cota de terceiros na onda personalizada, neutralidade da afinidade de álbum). Port iOS: 18 testes unitários do núcleo Swift (`swift test` em `ios/`) cobrem o parser do Internet Archive, o catálogo de 24 categorias, o motor da Onda sonora (incluindo a cota de terceiros) e os parsers de Zaycev / Hitmo / Hitmos / radio-vibe; o app SwiftUI é compilado e empacotado no IPA sem assinatura pelo workflow `iOS build` do GitHub Actions (`.github/workflows/ios.yml`).

## Privacidade e permissões

- Sem contas, análises ou anúncios; toda a personalização acontece localmente.
- Permissões: `INTERNET`, `ACCESS_NETWORK_STATE` (streaming/downloads), `WAKE_LOCK` + `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (reprodução em segundo plano), `POST_NOTIFICATIONS` (notificação de mídia no Android 13+), `REQUEST_INSTALL_PACKAGES` (atualizações do APK pelo app a partir do GitHub; cada instalação é confirmada pelo usuário no instalador do Android). O tráfego HTTP sem criptografia é permitido apenas para rádios antigas.
- As requisições de rede vão para archive.org (música, metadados, capas), as fontes de terceiros que você abre (zaycev.net, music.hitmo.net, rus.hitmos.fm, radio-vibe.com), sites adicionados por você, GitHub Pages (página de compartilhamento), GitHub API (api.github.com — verificação de atualizações) e github.com (página da versão, download do APK), além dos sites dos serviços de streaming abertos na seção “Serviços de streaming” (music.yandex.ru, zvuk.com, music.apple.com, vk.com, music.youtube.com, open.spotify.com, deezer.com, soundcloud.com e seus CDNs).

## Versão 0.6.0

- **Correção da busca em todos os painéis:** a Busca do Archive, o Rádio, as fontes integradas de terceiros e o diálogo de busca dos serviços de streaming agora usam campos com estado próprio que preservam o cursor e a composição do IME ao digitar, e a busca com debounce não sobrescreve mais a consulta digitada com a versão sem espaços. Verificado em emulador Android 16: “rock” → pausa → espaço → pausa → “fm” continua “rock fm” na Busca, no Rádio e nas fontes de terceiros, e “linkin park” funciona na busca do Hitmo.net e na busca interna do SoundCloud.
- **Port para iOS (SwiftUI, iOS 16+):** app nativo com Início (24 categorias do Internet Archive), Onda sonora (35% de faixas de terceiros de Zaycev.net, Hitmo.net e Hitmos.fm), Busca, Biblioteca (favoritos + downloads offline), Rádio (radio-vibe.com Popular/Genres/Rating/Countries/busca), fontes integradas de terceiros, serviços de streaming como players web oficiais em WKWebView com aviso obrigatório de responsabilidade, áudio em segundo plano com tela de bloqueio e controles remotos, Configurações (System/Light/Dark, 4 idiomas, verificação de atualizações no GitHub, aviso legal, sobre) e compartilhamento.
- **Distribuição iOS:** `LibertyMP3-v0.6.0-unsigned.ipa` sem assinatura no GitHub Releases (compilado e testado pelo novo workflow `iOS build` no GitHub Actions com macOS: 18 testes unitários do núcleo Swift + `xcodebuild`), além da fonte AltStore/SideStore em `docs/altstore-source.json` e do guia de instalação/compilação em [docs/IOS.md](docs/IOS.md). AltStore/SideStore/Sideloadly assinam o IPA no aparelho com o Apple ID do usuário.
- **Limitações do iOS:** o crawler de sites personalizados do Android (“Add site”) não faz parte da versão iOS; a reprodução depende dos formatos suportados pelo AVPlayer (MP3 é preferido ao analisar itens do archive); a interface iOS foi compilada e verificada estruturalmente na CI, mas não foi testada interativamente em um iPhone físico neste ambiente.
- 4 novas capturas Android da correção de busca (69–72); os testes unitários Android continuam 55, todos passando.

## Versão 0.5.0

- **Onda sonora em vez de “Para você”:** a aba de recomendações agora é a Onda sonora animada, com uma onda sonora viva no cabeçalho, um botão “Iniciar a onda”, chips das fontes da onda (Internet Archive + catálogos de terceiros) e uma nota mostrando quantas faixas da onda vêm de fontes de terceiros.
- **Recomendações de terceiros:** o pool da onda une o Internet Archive ao Zaycev.net, Hitmo.net, Hitmos.fm e até três sites adicionados pelo usuário; pelo menos ~35% das 30 faixas da onda vêm de fontes de terceiros, mantendo as escolhas pessoais no topo; faixas externas tocam, podem ser favorited e baixadas como qualquer outra.
- **Carregamento infinito da busca:** a busca do Hitmo.net agora usa a ação de paginação Next.js do site e carrega página após página até a última (por exemplo, todas as 300 faixas de “linkin park” em vez de parar em 60); o Zaycev.net percorre todo o resultado da API; o Hitmos.fm carrega todos os resultados que seu backend retorna (50 para as consultas testadas — o limite do próprio site).
- Corrigidos rótulos duplicados de versão no Hitmo (ex.: “War (Instrumental) (Instrumental)”) e resultados do Hitmos sem capa (`image: null`) sendo ignorados.
- 10 novos testes unitários (55 no total); novas strings traduzidas para inglês, russo, português e chinês.

## Versão 0.4.1

- **VK Music corrigido:** o serviço agora abre o player web desktop completo (`vk.com/audio` → `vk.ru/audio`) com playlists, paradas, coleções, mixes por gênero e reprodução funcionando mesmo antes de entrar na conta; a tela quebrada “VK Mix” e os erros “Playlist not loading” desapareceram.
- **Yandex Music corrigido:** o app solicita o Yandex Music com cabeçalhos desktop `Sec-CH-UA` e compartilha os cookies da WebView, então o web app completo (busca, abas, playlists) carrega em vez da landing promocional mobile do Plus.
- **Busca dentro de cada streaming:** a barra “Buscar em …” abre um diálogo e navega para a URL oficial de busca do serviço (Yandex Music `/search?text=`, VK Music `/audio?q=`, Apple Music `/search?term=`, Zvuk `/search?q=`, YouTube Music, Spotify, Deezer, SoundCloud). A busca de música do VK exige conta VK — o app mostra um aviso claro e abre o fluxo de login do VK.
- **Navegação confiável:** pop-ups de `window.open()` / `target="_blank"` (playlists, faixas, login) são encaminhados para a mesma WebView; esquemas de apps não HTTP não tiram mais o usuário do app (com suporte a fallback de navegador `intent://`); mudanças de rota SPA atualizam a URL no cabeçalho.
- 4 novos testes unitários do catálogo de streaming (45 no total); novas strings traduzidas para inglês, russo, português e chinês.

## Versão 0.4.0

- **Seção de serviços de streaming:** seção separada na tela inicial com navegador integrado para Yandex Music, Zvuk (SberZvuk), Apple Music, VK Music, YouTube Music, Spotify, Deezer e SoundCloud.
- **Aviso obrigatório de responsabilidade:** exibido todas as vezes que o usuário entra na seção; explica que o LibertyMP3 não é afiliado aos serviços, não contorna DRM, assinaturas ou restrições pagas, e que a audição está disponível apenas nos termos de cada serviço.
- **Controles do player web:** cookies e sessões, User-Agent de navegador, atualizar, “Abrir no navegador”, voltar pelo histórico da WebView, progresso de carregamento e tela de erro com nova tentativa; o player nativo pausa quando um player web é aberto.
- **Atualizações do app pelo GitHub:** verificação da versão mais recente ao iniciar, diálogo de atualização com progresso de download, verificação de SHA-256 e certificado de assinatura, instalador do Android com o fluxo “Instalar apps desconhecidos”, memória de “Depois” e verificação manual em Configurações → Atualizações do app.
- Adicionadas a permissão `REQUEST_INSTALL_PACKAGES` e o FileProvider para APKs de atualização; 10 novos testes unitários do atualizador (41 no total); novas strings traduzidas para inglês, russo, português e chinês.

## Versão 0.3.1

- **Sites personalizados adaptativos:** os sites adicionados pelo usuário agora funcionam como as fontes integradas — os mesmos 7 painéis (Gêneros, Top paradas, Mais bem avaliadas, Coleções, Top álbuns, Artistas populares, Lançamentos), cartões com listas de faixas, busca, paginação e rolagem infinita.
- **Rastreador genérico de sites:** descobre seções de gêneros, artistas, álbuns, coleções, paradas e lançamentos na navegação do site; interpreta listas HTML de faixas, `<audio>`/links diretos, JSON-LD, JSON incorporado (Next.js/RSC, atributos `data-*`), RSS/Atom e feeds de podcast; agrupa faixas por gênero, artista e álbum automaticamente quando o site não oferece navegação para isso.
- **Fallback em WebView mantido** para sites sem áudio extraível; os sites personalizados continuam salvos no aparelho e podem ser removidos na janela de adição ou na tela da fonte.
- **Sites com proteção de hotlink funcionam:** o player e o download enviam User-Agent de navegador e Referer da mesma origem para os áudios de sites personalizados.
- Adicionado Jsoup 1.18.3 para análise de HTML; 6 novos testes unitários do parser de sites personalizados (31 no total); novas strings traduzidas para inglês, russo, português e chinês.


## Versão 0.3.0

- **Painéis nas fontes externas:** Gêneros, Top paradas, Mais bem avaliadas, Coleções, Top álbuns, Artistas populares e Lançamentos no Zaycev.net, Hitmo.net e Hitmos.fm; os cartões abrem listas de faixas.
- **Paginação e rolagem infinita:** fontes externas e rádio agora carregam muito além de 25 faixas (carregamento automático da próxima página + botão “Carregar mais”).
- **Sites de música personalizados:** adicione, use e exclua seus próprios links à direita das fontes integradas; descoberta automática de áudio (links diretos, HTML/`<audio>`, RSS/Atom) com fallback para WebView integrada.
- **Aba Rádio:** estações do radio-vibe.com — Populares, Avaliação, Gêneros, Países, busca e listas paginadas; reprodução de MP3 e HLS.
- **Navegação inferior com 6 abas** (Início, Para você, Buscar, Biblioteca, Rádio, Ajustes) e banner de Rádio na tela inicial.
- O aviso bloqueante de responsabilidade de terceiros agora também cobre sites personalizados.
- 6 novos testes unitários (25 no total); todas as novas strings traduzidas para inglês, russo, português e chinês.


## Versão 0.2.0

- Adicionadas fontes de terceiros: **Zaycev.net**, **Hitmo.net** e **Hitmos.fm** (paradas + busca, reprodução, favoritos, downloads offline).
- Adicionada a **tela de aviso de responsabilidade** bloqueante exibida antes de abrir essas fontes, com aceite salvo no dispositivo; o aviso pode ser reaberto em Configurações.
- Novo cartão “Mais fontes de música” na tela inicial e banner de aviso nas telas das fontes.
- Todas as novas strings traduzidas para inglês, russo, português e chinês; texto “Sobre” atualizado.
- 5 novos testes unitários dos parsers externos (19 no total).

## Versão 0.1.0

Primeiro lançamento público: streaming do Internet Archive, 24 categorias, busca, favoritos e downloads offline como ações separadas, mix pessoal “Para você”, compartilhamento por links com deep link + fallback para o GitHub, 6 temas, 4 idiomas (English, Русский, Português, 简体中文) e reprodução em segundo plano.

## Licença

Código do app: [MIT](LICENSE). O conteúdo musical pertence aos seus autores e é distribuído pelo Internet Archive sob as respectivas licenças.
