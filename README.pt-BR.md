# LibertyMP3

**Streaming de música grátis e legal para Android, com o poder do Internet Archive.**

**Idiomas:** [English](README.md) | [Русский](README.ru.md) | Português (Brasil) | [简体中文](README.zh-CN.md)

**Versão:** 0.2.0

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

Mais capturas na pasta [`screenshots/`](screenshots).

## Instalação

1. Abra o [GitHub Releases](https://github.com/deaddynastydev/LibertyMP3/releases/latest) e baixe `LibertyMP3-v0.2.0.apk`.
2. Permita a instalação de fontes desconhecidas no aparelho e instale o APK.
3. Ou instale via ADB:

```bash
adb install -r LibertyMP3-v0.2.0.apk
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

- **Zaycev.net** — API pública JSON de paradas e busca (`/api/external/pages/index/top`, `/pages/search/tracks`), hashes de reprodução via `track/filezmeta` e URL temporária assinada via `track/play/{hash}`.
- **Hitmo.net** — páginas públicas de `music.hitmo.net` (`/top`, `/search/{query}`); URLs de stream são links MP3 diretos de `p1.hitmo.net`.
- **Hitmos.fm** — páginas públicas de `i.hitmos.fm` (redireciona para `rus.hitmos.fm`; `/` e `/search?q=…`); URLs de stream são links MP3 diretos de `pl1/pl2.hitmos.fm`.
- Faixas dessas fontes podem ser tocadas, favoritadas e baixadas para ouvir offline como qualquer outra faixa do app.
- **Tela de aviso:** antes da primeira abertura de qualquer fonte de terceiros, o app mostra uma tela de aviso bloqueante. Ela informa que o LibertyMP3 não tem vínculo com Zaycev.net, Hitmo.net ou Hitmos.fm, apenas reproduz/baixa o áudio que esses sites disponibilizam publicamente, e que **ao ouvir ou usar músicas desses recursos o usuário assume responsabilidade pessoal por cumprir as leis de direitos autorais, licenças e regras desses sites**. É preciso tocar em “Entendo e assumo a responsabilidade”; “Cancelar” mantém as fontes fechadas. O aceite é salvo localmente (`external_disclaimer_accepted`) e o aviso pode ser revisto em Configurações → “Aviso sobre fontes externas” ou pelo banner no topo de cada fonte.
- Nota legal: o conteúdo desses sites de terceiros pode ser protegido por direitos autorais. O LibertyMP3 não hospeda nem distribui esse conteúdo; você usa essas fontes sob sua própria responsabilidade.

## Fonte dos dados e legalidade

- Busca: `https://archive.org/advancedsearch.php`
- Metadados: `https://archive.org/metadata/{identifier}`
- Stream / download: `https://archive.org/download/{identifier}/{file}` (MP3/Ogg/FLAC)
- Capas: `https://archive.org/services/img/{identifier}`

O app não hospeda nem redistribui música: tudo é transmitido ou baixado diretamente do Internet Archive sob a licença escolhida por quem enviou (Creative Commons, domínio público, termos do Live Music Archive). O player inclui um link para a página de origem no archive.org para atribuição.

## Tecnologias

- Kotlin, Jetpack Compose (BOM 2026.05.01, Material 3 1.4.0), AGP 9.0.1 com Kotlin integrado, plugin do compilador Compose 2.4.10, Gradle 9.1.0
- Media3 ExoPlayer / MediaSession 1.11.2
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
│   └── SettingsStore.kt        tema + gerenciador de idioma por app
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

Testes unitários (19): parsing do archive.org, seleção MP3/Ogg/FLAC e filtro de arquivos privados, codificação de URL, ida e volta de links de compartilhamento, 6 testes do motor de recomendação (início a frio, bônus de artista/álbum, downloads acima de favoritos, limites de diversidade, sinais de histórico, exclusão de faixas conhecidas) e 5 testes dos parsers de Zaycev / Hitmo / Hitmos.

## Privacidade e permissões

- Sem contas, analytics ou anúncios; toda a personalização é local.
- Permissões: `INTERNET`, `ACCESS_NETWORK_STATE` (streaming/downloads), `WAKE_LOCK` + `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (reprodução em segundo plano), `POST_NOTIFICATIONS` (notificação de mídia no Android 13+).
- As requisições vão para archive.org (música, metadados, capas), GitHub Pages (landing page de compartilhamento) e github.com (somente ao abrir o link do GitHub ou um link de faixa sem o app instalado).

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
