# LibertyMP3

**Streaming de música grátis e legal para Android, com o poder do Internet Archive.**

**Idiomas:** [English](README.md) | [Русский](README.ru.md) | Português (Brasil) | [简体中文](README.zh-CN.md)

**Versão:** 0.3.0

> **Compatibilidade com Android:** o LibertyMP3 funciona no **Android 8.0 Oreo (API 26) ou superior**.
> Compilado com `compileSdk 36` / `targetSdk 36` e testado no **Android 16 (API 36)**.
> Suporta celulares, tablets e dobráveis, em retrato e paisagem.

[Baixar o APK mais recente](https://github.com/deaddynastydev/LibertyMP3/releases/latest) · [Página de compartilhamento](https://deaddynastydev.github.io/LibertyMP3/share/) · [Página do projeto](https://deaddynastydev.github.io/LibertyMP3/)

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
- **Seus próprios sites de música** — adicione o link de qualquer site pelo botão “Adicionar site” à direita das fontes integradas. O app encontra links diretos de áudio, `<audio>`/links HTML de áudio e feeds RSS/Atom; se nada for extraído, o site abre em uma WebView integrada. Os sites personalizados ficam salvos no aparelho e podem ser excluídos na janela de adição ou na tela da fonte. O aviso de responsabilidade também se aplica a eles.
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

Mais capturas na pasta [`screenshots/`](screenshots).

## Instalação

1. Abra o [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest) e baixe `LibertyMP3-v0.3.0.apk`.
2. Permita a instalação de fontes desconhecidas no aparelho e instale o APK.
3. Ou instale via ADB:

```bash
adb install -r LibertyMP3-v0.3.0.apk
```

Requisitos mínimos: **Android 8.0 (API 26)** e conexão com a internet para streaming e downloads.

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
- **Sites personalizados:** links adicionados pelo usuário aparecem à direita das fontes integradas e podem ser adicionados ou removidos na janela “Adicionar site de música” (e na tela da fonte). O `CustomSiteParser` extrai links diretos de áudio, `<audio>`/links HTML e feeds RSS/Atom; se nada for extraído, o site abre em uma WebView integrada. Links `.m3u8` ao vivo tocam diretamente como HLS.
- **Rádio:** a aba separada **Rádio** usa as páginas públicas do `radio-vibe.com` (Populares, Avaliação, Gêneros, Países, busca, listas paginadas de estações). As estações tocam como streams em segundo plano; há suporte a MP3/HTTP(S) e HLS `.m3u8` (`media3-exoplayer-hls`, tráfego cleartext permitido para streams HTTP antigos).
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
- OkHttp 4.12, Gson 2.11, Coil 2.7
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`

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
│   ├── RecommendationEngine.kt algoritmo do mix pessoal
│   ├── DownloadStore.kt        downloads offline + progresso + persistência
│   ├── FavoritesStore.kt       favoritos (JSON em SharedPreferences)
│   ├── ListeningHistoryStore.kt histórico recente
│   ├── ShareLinks.kt           codificação/decodificação de links
│   ├── SettingsStore.kt        tema + gerenciador de idioma por app
│   ├── ExternalSources.kt      fontes integradas, painéis, cartões, modelo de site próprio
│   ├── ExternalParsers.kt      parsers Zaycev JSON + Hitmo/Hitmos HTML/RSC, paginação
│   ├── ExternalMusicRepository.kt carregamento paginado de fontes e sites próprios
│   ├── CustomSiteParser.kt     extração de áudio/HTML/RSS para sites próprios
│   ├── CustomSourceStore.kt    sites próprios salvos (SharedPreferences)
│   ├── RadioParsers.kt         parsers de estações, gêneros e países do radio-vibe.com
│   └── RadioRepository.kt      rádio: populares, gêneros, países, avaliação, busca
├── playback/PlaybackService.kt MediaSessionService + ExoPlayer
└── ui/                         ViewModel, tema, componentes, telas
docs/share/index.html           landing page de compartilhamento (GitHub Pages)
screenshots/                    capturas de tela
```

## Compilar do código-fonte

Requisitos: JDK 17+ (testado com Zulu JDK 21), Android SDK Platform 36, Build-Tools 36.1.0.

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
# Windows: gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

APK de debug: `app/build/outputs/apk/debug/app-debug.apk`.

Testes unitários (25): parsing do archive.org, seleção MP3/Ogg/FLAC e filtro de arquivos privados, codificação de URL, ida e volta de links de compartilhamento, 6 testes do motor de recomendação (início a frio, bônus de artista/álbum, downloads acima de favoritos, limites de diversidade, sinais de histórico, exclusão de faixas conhecidas), 5 testes dos parsers Zaycev / Hitmo / Hitmos e 6 testes de coleções/artistas do Zaycev, cartões Hitmo/Hitmos, limites de paginação, parsers do radio-vibe.com e extração de áudio de sites próprios.

## Privacidade e permissões

- Sem contas, análises ou anúncios; toda a personalização acontece localmente.
- Permissões: `INTERNET`, `ACCESS_NETWORK_STATE` (streaming/downloads), `WAKE_LOCK` + `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (reprodução em segundo plano), `POST_NOTIFICATIONS` (notificação de mídia no Android 13+). O tráfego HTTP sem criptografia é permitido apenas para que streams antigos de rádio online possam tocar.
- As requisições de rede vão para archive.org (música, metadados, capas), as fontes de terceiros que você abre (zaycev.net, music.hitmo.net, rus.hitmos.fm, radio-vibe.com), sites adicionados por você, GitHub Pages (página de compartilhamento) e github.com (somente ao abrir o link do GitHub ou um link de compartilhamento sem o app instalado).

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
