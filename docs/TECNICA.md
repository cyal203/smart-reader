# Documentação técnica — Smart Reader

## 1. Visão geral da arquitetura

Aplicativo **single-module** (`:app`), **single-activity**, interface 100%
Jetpack Compose (Material 3), arquitetura em camadas com injeção de
dependência manual (`AppContainer`).

```
MainActivity (single-activity, edge-to-edge)
 └── AppNavGraph (Navigation-Compose, barra inferior em rotas de nível superior)
      ├── HomeScreen / LibraryScreen / MusicScreen / DriveScreen / SettingsScreen
      ├── BookDetailScreen / AnnotationsScreen / HistoryScreen / SearchScreen
      ├── ReaderScreen (texto) / PdfReaderScreen (PDF)
      └── DynamicReadingScreen (leitura dinâmica)
```

### Camadas

| Camada | Pacote | Conteúdo |
|---|---|---|
| Dados | `data.db` | Room: `BookEntity`, `BookmarkEntity`, `AnnotationEntity`, `CollectionEntity`, `PlaylistEntity`, `TrackEntity`, `ReadingEventEntity` (v1, `exportSchema=false`) |
| Dados | `data.prefs` | `SettingsDataStore` (Preferences DataStore) com tipo `Settings` |
| Dados | `data.repo` | `LibraryRepository` (importação SAF, SHA-256, capa, cache de texto), `BackupManager` (JSON) |
| Dados | `data.drive` | `DriveManager` (Google Sign-In + Drive REST API) |
| Domínio | `domain.format` | `Format`, `FormatDetector` (magic bytes + ZIP) |
| Domínio | `domain.parser` | `ParserRegistry` (cache LRU) + parsers por formato |
| Domínio | `domain.pdf` | `PdfEngine` (PdfRenderer + OCR ML Kit) |
| Domínio | `domain.update` | `UpdateChecker` (GitHub Releases, semver) |
| Áudio | `audio.tts` | `TtsManager`, `TtsService` (foreground), `TtsSync` (barramento de sincronização), `TtsStart` (início exato na palavra tocada) |
| Áudio | `audio.music` | `MusicService` (Media3/ExoPlayer, foreground), `MusicController` |
| UI | `ui` | `LibraryViewModel` (compartilhado pela Activity), componentes, telas |
| Navegação | `navigation` | `Routes` (tipos de rota + builders), `AppNavGraph` |

## 2. Pipeline de importação (SAF)

```
OpenMultipleDocuments (SAF)
  → LibraryRepository.importFromUri(uri)
      1. copia para filesDir/documents/<uuid>.<ext> (streaming)
      2. SHA-256 do conteúdo → findByHash (duplicado → descarta)
      3. FormatDetector.detectStream (magic bytes > extensão)
      4. ParserRegistry.parse → metadados (título/autor/gênero) + capa
      5. texto completo gravado em filesDir/textcache/<id>.txt (busca global)
      6. BookEntity.insert com progresso=0, status=0
```

O arquivo original **nunca** é modificado nem removido.

## 3. Detecção de formato

1. **Magic bytes**: `%PDF`, `{\rtf`, assinatura OLE (`D0 CF 11 E0...`),
   PalmDB (`BOOKMOBI`/`TEXtMOBI` no offset 60), ZIP (`PK\x03\x04`), HTML.
2. **ZIP aberto** (`confirmWithZip`): `mimetype`+`META-INF/container.xml` → EPUB,
   `word/document.xml` → DOCX, `content.xml` → ODT, `ppt/...` → PPTX,
   `xl/workbook.xml` → XLSX.
3. **Fallback**: extensão via `Format.fromExtension`.

## 4. Parsers (`domain.parser`)

| Parser | Formatos | Observações |
|---|---|---|
| `TxtParser` | TXT | Charset via juniversalchardet + validação UTF-8 + fallback Windows-1252 |
| `HtmlParser` | HTML/HTM | jsoup, `HtmlToParagraphs` com `BLOCK_TAGS` |
| `EpubParser` | EPUB | DOM nativo (não javax) para OPF/NCX; nav EPUB3; capa; TOC |
| `OfficeParsers` | DOCX, ODT | `getElementsByTagNameNS("*", ...)` com cast para `org.w3c.dom.Element` |
| `RtfParser` | RTF | controle de grupos/simbolos |
| `MobiParser` | MOBI/AZW/AZW3 | descompressor **PalmDOC** próprio + extração de HTML; fallback strings |
| `OfficePresentations` | PPTX, XLSX | slides/planilhas → parágrafos |
| `StringsExtractor` | DOC, PPT, XLS (OLE) | extração genérica (visualização compatível) |

`ParserRegistry.parseCached(bookId, file, format)` mantém cache LRU em memória;
o texto extraído também é cacheado em disco (`textcache/`) para a pesquisa
global.

> **Nota Android:** `org.w3c.dom.Node` no android.jar **não** expõe
> `getElementsByTagNameNS` — só `Document` e `Element`. Por isso todos os
> acessos fazem `as? org.w3c.dom.Element`.

## 5. Leitor de texto (`ReaderScreen`)

- Conteúdo achatado em `FlatItem` (`Head` + `Para`) para uma única `LazyColumn`
  (renderização eficiente de milhares de parágrafos).
- **Retomada**: `Position.of(chapter, paragraph)` → chave `ch=N;p=N`; scroll
  inicial calculado no primeiro composition.
- **Progresso**: `snapshotFlow { firstVisibleItemIndex }` → `saveProgress`.
- Temas (claro/escuro/sépia), fonte 12–30sp, espaçamento, margem, brilho
  (`window.attributes.screenBrightness`), `keepScreenOn`.
- Sumário em `ModalDrawerSheet`, pesquisa com destaques e navegação de
  resultados, marca-página persistida, marca-texto/nota por parágrafo.

## 6. Leitor de PDF (`PdfEngine` + `PdfReaderScreen`)

- `PdfRenderer` nativo: renderização fiel com escala calculada para a tela.
- `HorizontalPager` + `detectTransformGestures` (zoom 1x–5x com pan).
- **OCR**: ML Kit `TextRecognition` (latin) por página, cacheado em
  `pdftext_<nome>/<page>.txt` — usado na pesquisa e na narração.
- Progresso por página (`page=N` na `positionKey`).

## 7. Áudio

### Narração (`audio.tts`)
- `TtsManager`: Android TTS, voz pt-BR, fala **frase a frase**
  (`QUEUE_FLUSH` por frase) para permitir sincronização; `onRangeStart` emite
  a posição da palavra.
- `TtsService`: serviço foreground (`foregroundServiceType="mediaPlayback"`),
  notificação com ações (pausar/próxima/parar), divide o documento em frases
  (`splitSentences` respeitando pontuação PT-BR e abreviações) e avança
  automaticamente; no modo PDF avança de página via OCR. Aceita
  `EXTRA_CHAR_OFFSET` + `EXTRA_EXPLICIT_START=true` para iniciar em um
  ponto exato (toque em palavra / botão "Ouvir"): o início explícito é
  distinto da retomada da notificação (ACTION_PLAY sem o extra), que só
  continua de onde parou.
- `TtsStart`: regras puras e testadas para o início exato —
  `wordStartIn`/`wordAt` resolvem a palavra tocada (offset do char,
  incluindo hífen/apóstrofo; toque em espaço seleciona a palavra seguinte),
  `startIndexFor` escolhe a frase inicial e `trimToWord` recorta a 1ª frase
  para a fala começar na palavra desejada, preservando `offsetInPara`
  (destaque de palavra coerente).
- `TtsSync`: `StateFlow<SyncState?>` compartilhado no processo — alimenta o
  destaque da leitura dinâmica.

### Música ambiente (`audio.music`)
- `MusicService`: foreground com Media3/ExoPlayer, loop infinito, volume
  independente (mix de áudio do Android permite TTS + música juntos).
- Um arquivo de áudio **por livro** (`musicTrackUri`, `musicVolume`),
  persistido com `takePersistableUriPermission`.
- `InternetMusicSearch`: busca na API `advancedsearch.php` da Internet
  Archive com filtro de licença na query (`licenseurl:*creativecommons*` /
  `*publicdomain*`); prioriza itens musicais relacionados ao título, com
  fallback para música CC genérica; streaming direto via
  `https://archive.org/download/...` (sem cópia local).

## 8. Leitura dinâmica

`DynamicReadingScreen` observa `TtsSync.state`:
- frase atual exibida em destaque;
- palavra em falada realçada via `SpanStyle` usando `wordStart/wordEnd`
  (offsets convertidos para o parágrafo original);
- controles de narração + velocidade + música ambiente.

## 9. Atualizações (GitHub Releases)

`UpdateChecker`:
1. `GET https://api.github.com/repos/<BuildConfig.UPDATE_REPO>/releases/latest`;
2. compara `tag_name` com `BuildConfig.VERSION_NAME` (semver por componente);
3. localiza o asset `.apk`;
4. baixa para `cacheDir/updates/` e abre `ACTION_VIEW` com
   `FileProvider` (`application/vnd.android.package-archive`).

A instalação é **sempre confirmada pelo usuário** (mecanismo nativo do
Android; `REQUEST_INSTALL_PACKAGES`).

## 10. Persistência

- **Room v1**: livros, marca-páginas, anotações, coleções (+ cross-ref),
  playlists/tracks, eventos de leitura. Deletes em cascata por `bookId`.
- **DataStore**: preferências tipadas (`Settings`).
- **Backup**: `BackupManager.exportTo/importFrom` serializa metadados,
  anotações e marca-páginas em JSON (arquivos não — continuam no SAF/celular).

## 11. Permissões

| Permissão | Uso |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | GitHub Releases, Google Drive |
| `POST_NOTIFICATIONS` | notificações de narração/música/atualização |
| `FOREGROUND_SERVICE` + `_MEDIA_PLAYBACK` | TTS e música em segundo plano |
| `WAKE_LOCK` | leitura com tela bloqueada |
| `REQUEST_INSTALL_PACKAGES` | instalar atualização baixada (com confirmação) |

## 12. Build e CI

- Gradle 8.13 (wrapper) · AGP 8.13.2 · Kotlin 2.3.21 · Compose BOM 2025.12.01
  · KSP 2.3.15 · Room 2.8.5 · JDK 17 (`jvmTarget` via `compilerOptions`).
- `local.properties` com `sdk.dir` (não versionado).
- GitHub Actions (`.github/workflows/ci.yml`): testes → APK debug → release
  em tag `v*` (assina com o segredo `ANDROID_KEYSTORE_B64` — o
  `debug.keystore` local em base64 — para todas as builds terem a mesma
  assinatura e as atualizações serem aceitas pelo Android).
- Testes: `FormatDetectorTest` (10), `TxtParserTest` (7), `SemverTest` (5)
  — 22 testes unitários.
