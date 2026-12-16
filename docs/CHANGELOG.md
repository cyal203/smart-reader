# Changelog — Smart Reader

Todas as datas no formato AAAA-MM-DD. O projeto segue SemVer
(`versionName` no `app/build.gradle.kts`).

## [1.0.7] — 2026-12-16

### Corrigido
- **Botão "Ouvir" reiniciava a narração**: ao tocar "Ouvir" com a narração
  já ativa, a leitura voltava ao início do parágrafo visível em vez de
  retomar. Agora "Ouvir" alterna pausar/retomar quando a narração está
  ativa no livro; iniciar em um ponto explícito fica a cargo de **Narrar
  daqui** (toque na palavra) ou de "Ouvir" quando não há narração ativa.
  (A retomada pela notificação/barra já funcionava e continua igual.)
- **Toque no recuo de listas** não abria o diálogo do parágrafo — a
  detecção de toque passou a cobrir a área inteira do parágrafo (incluindo
  o recuo de itens de lista), mantendo o mapeamento exato da palavra.
- **Palavras com hífen/apóstrofo** (ex.: "Meia-Elfa") agora são
  reconhecidas como uma palavra só ao tocar; toque em espaço/pontuação
  seleciona a palavra seguinte (mais natural).

### Técnico
- `EXTRA_EXPLICIT_START` separa início explícito (toque/"Ouvir") da
  retomada (notificação) no `TtsService`.
- `TtsStart.trimToWord` extraído e coberto por testes (recorte da 1ª
  frase preservando `offsetInPara`).
- 21 testes em `TtsStartTest` (50 no total).

## [1.0.6] — 2026-12-14

### Adicionado
- **Narração a partir da palavra tocada**: ao tocar em um parágrafo do
  leitor, o diálogo agora mostra a palavra exata detectada
  ("Narração começa em: “…”") e o botão **Narrar daqui** — a narração
  inicia justamente naquela palavra (a primeira frase é recortada no
  ponto tocado) e continua normalmente. Funciona tanto com a narração
  parada quanto em andamento (salta para a nova palavra na hora).
- Novas funções puras `TtsStart` (`wordStartIn`, `wordAt`,
  `startIndexFor`) com 15 testes de unidade cobrindo offsets, palavras
  com acento e seleção da frase inicial.

### Verificado no emulador (Pixel 3a, API 34)
- Toque na palavra "estranha" → diálogo → **Narrar daqui** →
  `speak[3282]: estranha escultura de madeira…` (início exato) e barra
  "Frase 3283/6526".
- Com narração já rodando, toque em "entraram" → salto imediato:
  `speak[3294]: entraram primeiro no「Gate」.` e avanço normal.

## [1.0.5] — 2026-12-14

### Corrigido
- **Atualização baixava mas não atualizava a versão**: o APK de cada Release
  era assinado com a chave de debug **efêmera** gerada no runner do GitHub
  Actions (uma diferente por build) — o Android recusa instalar um APK por
  cima de outro com assinatura diferente. O CI agora usa o segredo
  `ANDROID_KEYSTORE_B64` (o `debug.keystore` local, igual ao App Amigo
  Secreto), garantindo a MESMA assinatura em todas as versões; o workflow
  também foi corrigido para exportar `ANDROID_KEYSTORE_PATH` (as flags
  `-PRELEASE_STORE_FILE` antigas nunca eram lidas pelo `build.gradle.kts`).
- **Download da atualização frágil**: o APK era baixado em `cacheDir` dentro
  do processo — se o app fosse para segundo plano o download morria. Agora
  usa o `DownloadManager` do Android (barra de notificações, sobrevive à
  morte do processo) e um `BroadcastReceiver` abre o instalador ao concluir,
  exatamente como no App Amigo Secreto.

### Adicionado
- **Diálogo automático de atualização**: ao abrir o app, se houver versão
  mais nova aparece o diálogo "Nova versão disponível" com as novidades da
  Release e os botões **Atualizar** / **Agora não**.
- **Fallback Atom na verificação**: se a API JSON do GitHub responder
  403/429 (cota de 60 req/hora por IP), o app consulta o feed
  `releases.atom`, que não tem limite — várias redes/celulares não esgotam
  a cota.

### Verificado no emulador (Pixel 3a, API 34)
- Build 1.0.4 (código novo) instalada → detectada a Release 1.0.5 →
  download via notificação → instalador → versão atualizada para 1.0.5.

## [1.0.4] — 2026-12-14

### Corrigido
- **Música ambiente não tocava**: o `MusicService` recebia a URI e o volume
  pelo intent, mas nunca lia os extras — com o serviço recém-criado o player
  era `null` e o ramo `player?.play()` era inalcançável. O `ACTION_PLAY` agora
  cria o player com a URI recebida; notificação de pausa/retomada funciona.
- **Filtro "Concluídos" espremido na biblioteca**: a linha de chips não
  rolava horizontalmente e o chip era esmagado (letras empilhadas na
  vertical). A fila agora tem `horizontalScroll`.

### Adicionado
- **Barra de progresso da narração**: no leitor, durante a narração aparece
  uma barra com slider (frase atual/total), botões frase anterior,
  pausar/retomar, próxima frase e parar — o slider permite avançar e
  retroceder para qualquer frase (`ACTION_SEEK` no `TtsService`).
- **Palavra atual destacada no texto**: a palavra sendo narrada aparece em
  destaque (fundo âmbar + negrito) dentro do parágrafo, e o leitor rola
  automaticamente até o parágrafo em narração.
- **Trilha sonora da internet**: em Detalhes → Música ambiente, o botão
  "Buscar trilha na internet" pesquisa a Internet Archive por áudios com
  licença livre (Creative Commons/domínio público — sem música com direitos
  autorais) usando o título do livro; tocar em um resultado resolve a URL de
  streaming e associa a trilha ao livro.

### Verificado no emulador (Pixel 3a, API 34)
- Chip "Concluídos" renderizado na horizontal, igual aos demais filtros.
- Barra de narração com slider/controles e palavra destacada durante o TTS.
- Busca de trilha CC na Internet Archive e reprodução em loop com volume
  independente da narração.

## [1.0.3] — 2026-12-14

### Corrigido
- **Crash ao iniciar a narração** (`ForegroundServiceDidNotStartInTimeException`):
  o serviço chamava `startForeground()` só depois de parsear o livro inteiro
  e o sistema derrubava o app antes disso. Agora a notificação é publicada
  imediatamente no `onStartCommand`, com o texto real atualizado em seguida;
  falhas de parse caem em `try/catch` e encerram o serviço sem crashar.
- **Notificações bloqueadas no Android 13+**: `POST_NOTIFICATIONS` estava
  apenas no manifesto e nunca era pedida em runtime — sem isso o sistema
  bloqueava a notificação da narração e da música (o serviço rodava " às
  cegas", sem controles na barra de status). O pedido agora é feito na
  primeira abertura.
- **Botão "Ouvir" cortado pela borda**: a barra de controles do leitor não
  cabia em telas estreitas (8 itens sem scroll) e o último — o "Ouvir" —
  ficava fora da tela. A barra agora rola horizontalmente e o "Ouvir" passou
  a ser o primeiro item, sempre acessível.

### Verificado no emulador (Pixel 3a, API 34)
- MOBI real (Overlord Vol. 15) importado, capa embutida extraída, texto
  renderizado com acentos corretos, sem HTML cru.
- Narração TTS em pt-BR: 6526 frases segmentadas, síntese Google
  `pt-br-x-afs`, notificação com ações Pausar/Próxima/Parar funcionando.

## [1.0.2] — 2026-12-14

### Corrigido
- **Texto desconfigurado em MOBI/AZW**: o HTML embutido no arquivo era
  exibido com as tags cruas na tela. O parser agora converte o HTML interno
  em parágrafos com estilo (como o calibre), incluindo detecção de
  codificação UTF-8 e leitura correta dos registros PalmDB.
- **Narração TTS não iniciava**: o primeiro toque em "Ouvir" enviava
  `ACTION_PLAY`, mas o serviço só agia se as frases já estivessem
  carregadas — que nunca estavam na primeira chamada. Agora a primeira
  chamada carrega o capítulo e inicia a leitura; o motor TTS também fala
  a frase pendente quando termina de inicializar.
- **Lentidão**: a busca no conteúdo usava `runBlocking` na thread da UI;
  agora roda em IO com debounce de 300 ms. A busca de capa online (timeout
  de 15 s) bloqueava cada importação — agora roda em background após o
  import, com timeout de 5/8 s.

### Adicionado
- Imagens embutidas no leitor (EPUB e MOBI/AZW via `recindex`, HTML local
  via `src`), decodificadas com limite de memória.
- Cache de texto na importação (pesquisa global sem reparse) e cache LRU
  de parse com diretório de imagens na chave.
- Capa do MOBI pela referência EXTH 201 com fallback para a primeira
  imagem embutida (mesma heurística do calibre).

## [1.0.1] — 2026-12-14

### Corrigido
- Leitor de PDF e leitor de texto não abriam: os efeitos de carregamento
  rodavam antes do livro ser carregado do banco e nunca re-executavam
  (tela em branco até forçar o reabertura).

### Adicionado
- Capas automáticas na importação, nesta prioridade: capa embutida no
  arquivo → imagem com o mesmo nome junto ao livro (local e Google Drive)
  → busca online (Google Books). Troca manual em Detalhes (web ou galeria).

## [1.0.0] — 2026-12-14

### Adicionado
- Biblioteca digital completa: importação SAF, identificação automática de
  formato, detecção de duplicados (SHA-256), capa, metadados, busca, filtros,
  ordenação, grade/lista, coleções e favoritos.
- Leitor de texto com temas (claro/escuro/sépia), fonte, espaçamento, margem,
  brilho, sumário, pesquisa interna, marca-página, marca-texto, anotação por
  parágrafo e retomada automática.
- Leitor de PDF com PdfRenderer, zoom por pinça, slider de páginas e pesquisa
  via OCR (ML Kit) para PDFs digitalizados.
- Parsers próprios para EPUB, DOCX, ODT, RTF, MOBI/AZW/AZW3 (PalmDOC),
  PPTX, XLSX; extração de strings para DOC/PPT/XLS legados; TXT com detecção
  automática de charset; HTML via jsoup.
- Narração TTS em serviço de primeiro plano com notificação, velocidade
  ajustável e modo PDF.
- Música ambiente por livro (um arquivo por título, volume próprio, loop).
- Leitura dinâmica sincronizada palavra a palavra com a narração.
- Integração Google Drive (OAuth + importação de arquivos da nuvem).
- Atualizações via GitHub Releases com instalação sempre confirmada pelo
  usuário (mecanismo nativo do Android).
- Backup/restauração local em JSON (metadados, anotações, marca-páginas).
- Histórico de leitura e pesquisa global (título/autor + conteúdo).
- Interface 100% em português (pt-BR), Material 3, tema do app configurável.
- 22 testes unitários (detecção de formato, parsers TXT, comparação semver).
- CI/CD GitHub Actions: testes, APK de debug e release assinado por tag.
