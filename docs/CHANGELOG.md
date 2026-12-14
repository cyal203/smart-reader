# Changelog — Smart Reader

Todas as datas no formato AAAA-MM-DD. O projeto segue SemVer
(`versionName` no `app/build.gradle.kts`).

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
