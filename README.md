# Smart Reader

Leitor de livros e documentos completo para Android — interface 100% em português (pt-BR),
construído com Kotlin e Jetpack Compose.

## O que é

O Smart Reader reúne leitura, organização e áudio em um só aplicativo:

- **Biblioteca digital** com importação de arquivos do celular (SAF), identificação
  automática de formato, detecção de duplicados, capas, coleções, favoritos e busca.
- **Leitor avançado** de texto (EPUB, TXT, DOCX, ODT, RTF, HTML, MOBI, AZW/AZW3 e
  visualização compatível de DOC/PPT/XLS) com temas claro/escuro/sépia, fonte,
  espaçamento, margens, brilho, sumário, pesquisa interna, marca-página e retomada.
- **Leitor de PDF** com renderização fiel (PdfRenderer), zoom, navegação por página,
  pesquisa via OCR (ML Kit) e progresso por página.
- **Música ambiente por livro**: associe um áudio a cada título (arquivo do
  celular ou trilha CC/domínio público buscada na internet), com volume próprio.
- **Narração (TTS)** em voz pt-BR com controle pela notificação/lock screen e
  barra de progresso no leitor (slider de frases, avançar/retroceder/pausar),
  com a palavra sendo narrada destacada no texto — toque em qualquer palavra
  e escolha **Narrar daqui** para a leitura começar exatamente nela.
- **Leitura dinâmica**: destaque da frase e da palavra sendo falada, sincronizado
  em tempo real com a narração — inclusive em PDFs digitalizados (via OCR).
- **Google Drive**: conecte sua conta e importe livros da nuvem.
- **Atualizações via GitHub Releases** com diálogo automático ao abrir o app,
  download pela notificação (DownloadManager) e o mecanismo de instalação do
  Android (o usuário confirma cada instalação; nada é instalado silenciosamente).
- **Backup/restauração** local em JSON (progresso, favoritos, anotações e marca-páginas).

## Formatos suportados

| Formato | Como é lido |
|---|---|
| PDF | Renderização nativa + OCR ML Kit para texto |
| EPUB | Parser próprio (OPF/NCX/nav EPUB3), capa e sumário |
| DOCX, ODT | Extração de parágrafos e estilos do XML |
| TXT | Detecção automática de charset (UTF-8, Latin-1, Windows-1252...) |
| RTF | Parser próprio |
| HTML/HTM | jsoup → parágrafos |
| MOBI, AZW, AZW3 | Descompressor PalmDOC próprio + fallback de strings |
| PPTX, XLSX | Conversão para texto estruturado (visualização) |
| DOC, PPT, XLS (legados) | Extração de strings (visualização compatível, original preservado) |

O arquivo original nunca é modificado: o Smart Reader trabalha sobre uma cópia
interna e mantém o original intacto no celular.

## Instalação

1. Baixe o APK (`smart-reader-debug.apk` ou a release mais recente).
2. Toque no arquivo → Android pedirá permissão para instalar apps de fontes
   desconhecidas → confirme.
3. Abra o Smart Reader e toque em **Importar arquivos**.

Guia completo: [docs/INSTALACAO.md](docs/INSTALACAO.md)

## Documentação

- [Instalação](docs/INSTALACAO.md)
- [Manual do usuário](docs/MANUAL.md)
- [Documentação técnica](docs/TECNICA.md)
- [Pesquisa comparativa (11 apps)](docs/PESQUISA.md)
- [Lista de funcionalidades](docs/FUNCIONALIDADES.md)
- [Changelog](docs/CHANGELOG.md)

## Desenvolvimento

```powershell
# Build de debug
.\gradlew.bat :app:assembleDebug

# Testes unitários
.\gradlew.bat :app:testDebugUnitTest

# APK de release (requer keystore)
.\gradlew.bat :app:assembleRelease
```

Requisitos: JDK 17, Android SDK 36, Gradle 8.13 (wrapper incluído).

Integrações externas (Google Drive OAuth, assinatura de release) exigem
credenciais próprias — instruções em `docs/INSTALACAO.md`.

## Estrutura

```
app/src/main/java/com/smartreader/app/
├── data/          # Room (entidades, DAOs), DataStore, repositório, backup, Drive
├── domain/        # format (detecção), parser (todos os formatos), pdf (OCR), update
├── audio/         # TTS (serviço) e música ambiente (Media3/ExoPlayer)
├── ui/            # ViewModel, componentes e telas Compose
└── navigation/    # Rotas e grafo de navegação
```

## Licença e direitos

Código original. Nenhuma música com direitos autorais é incluída: a música
ambiente é sempre um arquivo de áudio escolhido pelo próprio usuário.
