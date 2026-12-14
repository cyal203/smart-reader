# Lista de funcionalidades — Smart Reader

## Biblioteca digital
- [x] Importação de arquivos via SAF (seletor nativo, múltiplos arquivos)
- [x] Identificação automática de formato por magic bytes + estrutura ZIP
- [x] Detecção de duplicados (SHA-256 do conteúdo)
- [x] Capa automática (imagem de capa do EPUB; placeholder por formato)
- [x] Metadados automáticos: título, autor, gênero/quando disponível
- [x] Edição de título/autor/gênero pelo usuário
- [x] Busca por título/autor
- [x] Filtros: todos, favoritos, em andamento, concluídos
- [x] Ordenação: última leitura, título, autor, data de importação
- [x] Visualização em grade ou lista
- [x] Coleções personalizadas
- [x] Exclusão da biblioteca (arquivo original do celular preservado)
- [x] Índice de conteúdo para busca global (cache de texto por livro)

## Leitor de texto (EPUB, TXT, DOCX, ODT, RTF, HTML, MOBI, AZW/AZW3, DOC/PPT/XLS legados)
- [x] Renderização em capítulos com LazyColumn eficiente
- [x] Temas: claro, escuro, sépia
- [x] Tamanho de fonte (12–30sp) e família (serifada, sem serifa, monoespaçada)
- [x] Espaçamento de linha e margens ajustáveis
- [x] Brilho do leitor e "manter tela ligada"
- [x] Sumário navegável (EPUB: NCX/nav)
- [x] Pesquisa interna com destaques e navegação anterior/próximo
- [x] Marca-página persistido
- [x] Destaque (marca-texto) e anotação por parágrafo
- [x] Retomada automática da posição de leitura
- [x] Salva progresso ao trocar de tela

## Leitor de PDF
- [x] Renderização fiel via PdfRenderer nativo
- [x] Zoom por pinça (1x–5x) com deslocamento
- [x] Navegação por slider de páginas + swipes
- [x] Pesquisa por OCR (ML Kit) — inclui PDF digitalizado
- [x] Progresso por página, retomada

## Narração (TTS)
- [x] Voz pt-BR, frase a frase
- [x] Serviço de primeiro plano com notificação (pausar, próxima, parar)
- [x] Funciona com tela bloqueada
- [x] Velocidade ajustável (0.5x–3.0x)
- [x] Modos: texto e PDF (avanço automático de página via OCR)
- [x] Sincronização palavra a palavra (barramento interno)
- [x] Barra de progresso no leitor: slider de frases + anterior/pausar/próxima/parar
- [x] Destaque da palavra narrada no texto do leitor + auto-scroll do parágrafo

## Música ambiente
- [x] Um arquivo de áudio por livro (escolhido pelo usuário)
- [x] Busca de trilha na internet com licença livre (Internet Archive, CC/domínio público)
- [x] Volume independente por livro + volume padrão global
- [x] Loop infinito durante a leitura
- [x] Tocar/parar pela aba Música e pela notificação
- [x] Mix com a narração TTS

## Leitura dinâmica
- [x] Frase atual em destaque
- [x] Palavra sendo falada realçada em tempo real
- [x] Controles completos de narração + velocidade
- [x] Suporte a PDF (texto do OCR)

## Integrações
- [x] Google Drive: conexão OAuth, listagem e importação de arquivos
- [x] Atualizações via GitHub Releases (comparação semver, download, instalação confirmada pelo usuário)
- [x] Backup/restauração local em JSON (metadados, anotações, marca-páginas)

## Outros
- [x] Histórico de leitura (aberturas, progresso, narração, música)
- [x] Pesquisa global (título/autor + conteúdo dos livros)
- [x] Interface 100% em português (pt-BR)
- [x] Tema do aplicativo (claro/escuro/sistema)
- [x] Sem rastreamento, sem anúncios, sem servidores próprios
