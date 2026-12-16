# Manual do usuário — Smart Reader

## 1. Biblioteca (aba **Início** e **Biblioteca**)

### Importar
- **Início → Importar arquivos** ou **Biblioteca → +**: abre o seletor do
  Android. Selecione vários arquivos de uma vez.
- O formato é identificado automaticamente (mesmo com extensão errada).
- Arquivos repetidos (mesmo conteúdo) não entram duas vezes.
- Título, autor e capa são extraídos quando disponíveis; depois você pode
  editar em **Detalhes → ✎**.
- **Capa automática**: na importação o app procura, nesta ordem — capa
  embutida no arquivo → **imagem com o mesmo nome** junto ao livro
  (ex.: `livro.epub` + `livro.jpg`, local ou no Google Drive) → busca na
  web (Google Books).
- Para trocar a capa: **Detalhes → Buscar capa** (web) ou **Escolher
  imagem** (galeria do celular).

### Organizar
- **Busca** por título ou autor (lupa na Biblioteca ou aba de pesquisa global).
- **Filtros**: Todos, Favoritos, Em andamento, Concluídos.
- **Ordenação**: última leitura, título, autor, data de importação.
- **Grade ou lista**: ícone no canto superior direito.
- **Coleções**: em Detalhes → **Coleções** (criar e alternar).
- **Excluir**: Detalhes → 🗑 (remove só da biblioteca; o arquivo original do
  celular não é tocado).

## 2. Leitor de texto (EPUB, TXT, DOCX, HTML, MOBI...)

- **Toque no meio da tela** mostra/oculta as barras (somem sozinhas).
- **Sumário** (ícone 📖) para navegar entre capítulos.
- **Aa / barra inferior**: tamanho da fonte, tema (claro/escuro/sépia),
  família da fonte (serifada, sem serifa, monoespaçada), espaçamento e margem.
- **Pesquisa** (lupa): encontra termos no documento com navegação
  anterior/próximo.
- **Marcador** salva a posição atual (ver em Detalhes → Anotações).
- **Toque em um parágrafo** → **Destacar** (marca-texto), **Anotar** ou
  **Narrar daqui** (a narração começa exatamente na palavra tocada).
- A posição de leitura é salva automaticamente; reabrir retoma de onde parou.

## 3. Leitor de PDF

- Navegue deslizando; **pinça para zoom**; arraste para mover com zoom ativo.
- **Toque no meio** mostra/oculta as barras; o slider pula páginas.
- **Pesquisa**: usa OCR (reconhecimento de imagem) — funciona também em PDF
  digitalizado; analyze até 40 páginas por busca.
- **Ouvir página**: narra o texto reconhecido da página atual.
- O progresso é salvo por página.

## 4. Narração (TTS)

- No leitor, toque no ícone **ondas** para ouvir (ou Leitura dinâmica → ▶).
  Se a narração já estiver ativa, o botão alterna **pausar/retomar** (sem
  perder a posição).
- **Narração a partir de uma palavra**: toque em qualquer palavra do
  texto e escolha **Narrar daqui** — a leitura em voz alta começa
  naquela palavra (mesmo com a narração já em andamento, ela salta
  para o ponto tocado). O diálogo também mostra qual palavra foi
  detectada.
- A narração corre em serviço de primeiro plano: notificação com
  **Pausar/Retomar, Próxima, Parar** — funciona com a tela bloqueada.
- Velocidade: 0.5x a 3.0x (por livro em Detalhes, ou global em Configurações).

## 5. Música ambiente

- **Detalhes do livro → Música ambiente → Selecionar música**: escolha um
  áudio do celular (um arquivo por título).
- **Buscar trilha na internet (CC/domínio público)**: pesquisa a Internet
  Archive por música com licença livre usando o título do livro (com
  sugestões musicais genéricas como fallback) — o projeto nunca usa música
  com direitos autorais. Tocando num resultado, a trilha é associada ao livro.
- Volume próprio por livro (0–100%) + volume padrão em Configurações.
- A música toca junto com a leitura/narração (mix de áudio do Android).
- Aba **Música**: tocar/parar agora, ver livros com música e trocar.

## 6. Leitura dinâmica

Acesse pelo leitor (ícone ondas) ou Detalhes.

- Mostra a frase atual com a **palavra sendo falada em destaque**.
- Controles: anterior, pausar, próxima, parar, velocidade.
- No PDF, exibe a página e o texto do OCR.
- Funciona com qualquer formato de texto e com PDF.

## 7. Google Drive (aba **Drive**)

- **Conectar** → escolha a conta Google (requer OAuth configurado, veja
  INSTALACAO.md).
- **Sincronizar** lista PDFs/EPUBs/DOCXs etc. da nuvem.
- **Importar** baixa o arquivo e o adiciona à biblioteca.

## 8. Histórico

- **Início → Histórico**: cada abertura, progresso, narração e música com
  data/hora. Toque em um evento para abrir o livro.

## 9. Pesquisa global

- **Início → lupa**: busca por **título/autor** e por **conteúdo** (trecho
  onde a palavra aparece no texto do livro).

## 10. Configurações

| Seção | Opções |
|---|---|
| Aparência | Tema do app (claro/escuro/sistema), tema do leitor |
| Leitura | Fonte, espaçamento, brilho, manter tela ligada |
| Narração | Velocidade, tom de voz, pular numeração de página |
| Música | Volume padrão, tocar ao abrir o leitor |
| Biblioteca | Visualização padrão (grade/lista) |
| Nuvem e backup | Drive, exportar/importar backup JSON |
| Atualizações | Verificar agora, verificar ao abrir |

## 11. Atualizações

- O app verifica novas versões ao abrir (Configurações → Atualizações) e
  também manualmente (Configurações → Verificar).
- Se houver atualização, um diálogo **Nova versão disponível** aparece com
  as novidades da Release. Tocando em **Atualizar**, o APK é baixado pelo
  DownloadManager (visível na barra de notificações) e, ao terminar, o
  Android pede confirmação para instalar. **Nada é instalado
  automaticamente.**

## 12. Privacidade

- Seus arquivos, anotações e progresso ficam **apenas no seu celular**.
- Única exceção: quando você usa o Google Drive (com sua conta e permissão).
- Sem rastreamento, sem servidores próprios, sem anúncios.
