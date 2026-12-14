# Pesquisa comparativa — Aplicativos de leitura digital

**Data:** 14 de dezembro de 2026
**Projeto:** Smart Reader
**Autor:** Pesquisa de referência de produto (subagente)

## Método

Pesquisa realizada na internet (buscas via `websearch` e leitura de resultados via `webfetch`/snippet) em **dezembro de 2026**, com 8 buscas cobrindo: Kindle, Google Play Livros, ReadEra, Moon+ Reader, Librera Reader, PocketBook Reader, @Voice Aloud Reader, NaturalReader e Speechify (incluindo comparações diretas entre eles).

**Fontes utilizadas:** páginas de ajuda/oficiais (Amazon/Kindle, Google Play Suporte, Hyperionics, NaturalReader Help Center, PocketBook), listagens das lojas (Google Play), e sites especializados de avaliação (Android Authority, bestappsforandroid, merge-json-files, eBookJunkies, aurorareader, paper2audio, Audeus, marketingupgrade, Knowara, iTechGuides, vectaai, bookbeam, peepstune, entre outros). URLs completas na seção **Fontes**.

**Ressalvas de método:**
- Preços, contagens de vozes e limites de planos mudam com frequência; os valores abaixo são os observados nas fontes em 2026 e devem ser reconfirmados antes de decisões de produto.
- Quando não foi possível confirmar um dado em fonte confiável, o item está marcado como **não confirmado**.
- Nada aqui reproduz código, identidade visual ou conteúdo protegido de terceiros; as recomendações são de funcionalidades genéricas, implementáveis de forma independente e legal.

---

## 1. Visão geral dos apps

### Kindle (Amazon)
O ecossistema de leitura mais ancorado em loja. O app é gratuito e gratuito de anúncios, mas gira em torno da compra na Amazon. Permite enviar PDFs, EPUB, Word, TXT e imagens para a biblioteca pelo serviço **Send to Kindle** (até 200 MB por arquivo). Oferece personalização profunda no menu **Aa**: fonte (incluindo OpenDyslexic), tamanho, espaçamento, cor da página (branco/sépia/verde/preto), modo noturno, rolagem contínua, margens, alinhamento e **temas personalizados nomeados** (presets: Compact, Standard, Large, Low Vision). Recursos exclusivos fortes: **Leitura Assistiva** (TTS com destaque de palavra em tempo real, pausa automática ao abrir menus/anotações, retrocesso de 30 s), **Régua de leitura** colorida, **Word Wise** (definições e sinônimos inline), dicionário/tradução por toque, coleções, exportação de notas e leitura assistiva com Audible. No Windows, suporta Narrator, NVDA e JAWS. **Limitações:** formato da loja (livros comprados/emprestados/compartilhados; a Leitura Assistiva exige Tipografia aprimorada e idioma suportado pelo TTS do dispositivo — no Kindle e-reader, apenas inglês, espanhol, francês, alemão e italiano), suporte limitado a formatos externos e forte dependência do ecossistema Amazon.

### Google Play Livros
Leitor e loja do Google, com forte diferencial de **upload dos próprios arquivos**: aceita **PDF e EPUB** (PDF exige ativar "Ativar upload de PDF"), disponíveis em qualquer dispositivo com login; também é possível enviar por e-mail (Gmail) ou pela web. Marcadores, destaques e notas sincronizam entre dispositivos — para PDFs enviados **a partir de 20 de janeiro de 2026** — e podem ser gravados numa pasta do Google Drive ("Play Books Notes"). Recursos: prateleiras personalizadas, audiolivros, **Bubble Zoom** para HQ/manga, leitura com o Google Assistente (mãos livres), prévia antes da compra, Play Points, ferramentas de leitura infantil (Prática de leitura apenas em inglês) e personalização básica (fonte, tamanho, brilho). **Limitações:** só PDF e EPUB nos uploads (não aceita DOC/HTML), voz de leitura em voz alta criticada por usuários como artificial e sem controle fino de velocidade/vozes, catálogo preso à loja Google, conteúdo armazenado na nuvem do Google. Nota: avaliações de usuários em 2026 pedem controle de velocidade do TTS (não confirmado se implementado).

### ReadEra
Leitor universal **gratuito, sem anúncios, sem cadastro e sem compras internas** — um dos mais bem avaliados (≈4,9★; +10 milhões de downloads). Formatos: PDF, EPUB, Word (DOC/DOCX/RTF), Kindle (MOBI/AZW3), DjVu, FB2, TXT, ODT, CHM, inclusive **dentro de arquivos ZIP** sem descompactar. Biblioteca com **autodeteção** de arquivos, agrupamento por autor e série, coleções múltiplas (o mesmo livro em várias listas: Para ler, Lidos, Favoritos), detecção de duplicatas e **não clona arquivos** (trabalha no original). Ferramentas de PDF: recorte de margens, modo coluna única para páginas duplas digitalizadas, zoom fluido. Notas de rodapé exibidas no rodapé em EPUB/MOBI/DOCX/FB2. Temas dia/noite/sépia/console, modo split-screen (multi-documento), barra de progresso com páginas por capítulo, retomada automática (mesmo que o arquivo mude de pasta), integração com Calibre no fluxo de trabalho. **Leitura em voz alta:** versão Premium oferece TTS (mecanismo do dispositivo); detalhes do TTS na versão gratuita **não confirmados**. Versão premium única (~USD 8, preço histórico — **não confirmado** o valor atual). **Limitações:** sem nuvem/sincronização nativa (não confirmado), sem loja, foco em Android (também iOS), algumas opções avançadas (nuvem, OPDS) ficam para o Premium segundo fontes.

### Moon+ Reader
Veterano personalizador do Android (≈3,5★ na Play em 2026 — menor nota entre os comparados, mas base de 10M+ instalações). Formatos declarados pelo desenvolvedor: **a maior lista do grupo** — TXT, HTML, EPUB, PDF, DjVu, MOBI, AZW/AZW3, FB2, PRC, DOCX, ODT, RTF, UMD, CHM, CBR, CBZ, Markdown, MHTML e arquivos **ZIP/RAR**, além de catálogos **OPDS**. Recursos: biblioteca com capas estilo streaming, **sistema de destaque/annotation** rico (sublinhado, tachado, cor, nota), temas (10+), animação de virada de página, **virar página inclinando o aparelho**, zonas de toque e gestos personalizáveis, rolagem automática, estatísticas de leitura, modo saúde ocular, brilho por deslizar na borda, leitura em 40+ idiomas, backup e **sincronização de posição via Dropbox/WebDAV**, TTS ("agitar para falar" na Pro). **Modelo:** grátis com anúncios; Pro é app separado, compra única (preços citados variam: ~USD 0,99–10 — **não confirmado**). **Limitações:** interface densa, curva de aprendizado, anúncios na versão gratuita, suporte a leitor de tela inconsistente (relato GeekChamp), sem conversão nativa de MOBI, apenas Android.

### Librera Reader
Leitor **código aberto (GPL v3)**, com publicações na Play e F-Droid (build sem serviços Google nem sincronização Google Drive). Formatos: EPUB, PDF, MOBI, DjVu, FB2, AZW/AZW3, TXT, RTF, HTML, ODT, XPS, CBZ, CBR, PDB, MHT e outros, inclusive **ZIP**. Recursos: varredura de pastas locais com filtros por tipo de arquivo, sumário, anotações, **TTS customizável com player integrado**, dicionário, OPDS, modo noturno, corte/divisão de páginas, integração com Google Drive na edição da Play. Exclusivo: **modo Músico** (Musician's mode) com rolagem automática de partitura — que também serve para rolagem de textos longos; menu de contexto com busca na web/dicionário/compartilhamento de trecho. Versões grátis (com anúncios na Play) e PRO (~€5,49 — **não confirmado** o valor atual). **Limitações:** interface datada, muitas opções, anúncios na versão gratuita, desenvolvimento "congelado por tempo indeterminado" segundo a página do GitHub (build do F-Droid ainda atualizado em nov/2026 — **não confirmado** o status real do roadmap), sincronização depende da edição.

### PocketBook Reader
App **gratuito e sem anúncios na leitura** (compras internas de livros), de um fabricante de e-readers. Suporta **26 formatos** (Android) / 19 (iOS): EPUB, PDF, DjVu, FB2/FB2.zip, MOBI, DOCX, RTF, TXT, CHM, HTML básico, CBZ/CBR/CBT, e áudio MP3/M4B. Diferencial exclusivo: **Adobe DRM** (EPUB/PDF protegidos) e suporte a Readium LCP, além de **OPDS**. **PocketBook Cloud** (redesenhanado em dez/2026) sincroniza **posição de leitura, notas, marcadores, coleções e biblioteca** entre e-reader, smartphone, tablet e WebReader (navegador), com login por QR code, busca/filtro por idioma, gênero e formato, coleções personalizadas (mesmo título em várias), fusão de contas e gerenciamento de múltiplos Adobe IDs. Recursos de leitura: fonte, tamanho, entrelinha, margens, cores, tema escuro, **reflow de PDF**, dicionário integrado, tradução, **TTS**, audiolivros com player próprio, coleções. **Limitações:** algumas funções exigem conta; disponibilidade varia por plataforma/região; leitura local não protegida funciona sem cadastro, mas o ecossistema é menos "local" que ReadEra.

### @Voice Aloud Reader
App Android (Hyperionics) feito **para ouvir**, não para ler visualmente. Recebe texto por **compartilhamento (share sheet) de qualquer app**, colagem, ou abre PDF, EPUB, MOBI/FB2, AZW3, DOC, HTML, TXT e páginas web (remove anúncios/menus de artigos). Usa **as vozes TTS já instaladas no aparelho** (Google TTS, Samsung TTS, etc.) — sem assinatura de vozes; permite vozes em nuvem opcionais (Google WaveNet, Amazon Polly, Microsoft Azure) com chave própria e cobrança do provedor. Recursos exclusivos/fortes: **regras de pronúncia personalizadas**, **vozes alternadas para narrador e personagens** (detecção de diálogo), listas de audição contínuas, **gravação em MP3/OGG/WAV**, temporizador de sono, controles de fone com/cabo e Bluetooth, destaque da frase atual (e palavra, em engines compatíveis), **OCR** quando o PDF não tem camada de texto, leitura de livros **LCP**, tradução/visão bilíngue com Google Translate, envio de texto para ChatGPT/Claude/Gemini com prompt salvo (resumo), plugin Android Auto e extensão desktop (@Voice Connector) via Dropbox. **Limitações:** interface densa, qualidade da voz depende do motor do aparelho, versão gratuita com anúncios (Premium **uma única vez** — site do desenvolvedor lista USD 15–20, **não confirmado** o preço na Play), somente Android, não é um leitor visual prazeroso.

### NaturalReader
Plataforma de TTS pessoal (web + Windows/Mac + iOS/Android + extensão Chrome), fundada em 2006. Aceita **20+ formatos** (PDF, Word, PPT, EPUB sem DRM, RTF, TXT, HTML, imagens, planilhas, Keynote, números etc.). Recursos: **1000+ vozes IA em 100+ idiomas/dialeto** (catálogo varia por plano/plataforma), velocidade 50–900 wpm, **realce palavra a palavra/frase a frase** com cor configurável, **Closed Captions** (texto ampliado), **fonte amigável para dislexia**, modo escuro, **Text View** (extrai texto bruto para aumentar fonte/entrelinha), autoscroll, "Return to Text", retomada de leitura, sumário, marcadores, anotações/destaques, **OCR** (PDFs digitalizados e fotos; câmera scanner; lotes de até 50 páginas), **filtro de texto por IA** (pula números de página, tabelas, URLs, cabeçalhos) e margens manuais, editor de pronúncia, conversão para **MP3** (limites de caracteres/mês), biblioteca na nuvem (login), extensão de navegador, ferramentas de estudo (AskAI, podcast, quiz — planos pagos) e **voice cloning**. **Licença:** os planos pessoais são para **uso pessoal apenas**; redistribuição exige NaturalReader Commercial. **Preços (2026):** Free com vozes básicas ilimitadas + cotas diárias; Lite ~USD 13,90/mês (USD 79/ano), Plus USD 20,90/mês (USD 119/ano), Pro USD 25,90/mês (USD 159/ano) — valores podem variar. **Limitações:** sem DRM (livros Kindle/iBooks não carregam), recursos avançados atrás de assinatura, offline recai para vozes do dispositivo, uso pessoal apenas.

### Speechify
App de leitura assistida com foco em voz natural e produtividade (fundado em 2017, Miami). Aceita PDF (até 300 MB), EPUB, documentos, páginas, newsletters e integrações **Google Drive, Dropbox e OneDrive**. Diferenciais: **1000+ vozes em 60+ idiomas** (versões da fonte variam: 200+ neurais, vozes de celebridade licenciadas, **clonagem de voz**), reprodução até **5x** (plano gratuito: 10 vozes básicas, até 1.5x), **realce sincronizado palavra a palavra**, **OCR/scanning**, e kit de foco exclusivo: **screen masking (máscara de tela), régua de leitura, Bionic Reading**, estatísticas (sequências de leitura, palavras lidas, tempo economizado). Extras de IA: resumos, chat sobre o conteúdo, ditado, podcasts por IA. **Reconhecimento:** Apple Design Award 2025 de Inclusividade (Dynamic Type, VoiceOver). **Preços (2026):** Free limitado; Premium USD 29/mês ou USD 139/ano (teste de 3 dias com cartão, renovação automática); distribuição comercial exige **Speechify Studio** (plano separado). **Limitações:** caro, offline degrada para vozes do sistema, trial de 3 dias cobra o plano anual no 3º dia, dependência de nuvem para contas, uso de áudio comercial não incluso no Reader.

---

## 2. Matriz comparativa

| Nome | Principais funcionalidades | Recursos exclusivos | Pontos positivos | Limitações | Funcionalidades aproveitáveis no Smart Reader |
|---|---|---|---|---|---|
| **Kindle** | Loja + biblioteca, envio de PDF/EPUB/TXT/DOC via Send to Kindle (200 MB), temas personalizados, dicionário/tradução, coleções, exportar notas, Audible | Leitura Assistiva com destaque em tempo real; Régua de leitura; Word Wise (defs/sinônimos inline) | Personalização visual profunda, acessibilidade (OpenDyslexic, NVDA/JAWS/VoiceOver/TalkBack), sem anúncios, sincronização de posição | Preso ao ecossistema Amazon, TTS limitado a livros "Tipografia aprimorada" e idiomas do motor, formato externo limitado | Temas nomeados personalizáveis; régua de leitura; destaque sincronizado com TTS; dicionário inline; exportação de notas |
| **Google Play Livros** | Upload de PDF/EPUB, sincronização por conta Google, marcadores/destaques/notas, prateleiras, audiolivros, Bubble Zoom, Assistente | Notas gravadas no Google Drive ("Play Books Notes"); Bubble Zoom para HQ/manga | Multiplataforma com uma conta, sem assinatura obrigatória, upload fácil por Gmail/web | Só PDF/EPUB, voz TTS artificial e com poucos controles (reclamação de usuários 2026), preso à nuvem Google | Upload+biblioteca na nuvem; sincronização de notas/marcadores; prateleiras; modo HQ com zoom por balão |
| **ReadEra** | Leitor universal gratuito (sem anúncios/cadastro), autodeteção de arquivos, coleções múltiplas, PDF com recorte de margens/coluna única, temas, split-screen | Abre FB2/PDF/DOC dentro de ZIP; indicador de páginas por capítulo; "console" de alto contraste | Extremamente limpo, rápido, offline, retomada de progresso mesmo movendo arquivos, 4,9★ | Sem nuvem/sincronização nativa (**não confirmado**), sem OPDS/TTS na versão básica (detalhe **não confirmado**), foco Android | Autodeteção e organização da biblioteca; recorte/coluna única em PDF; rodapés inline; retomada resiliente; temas de alto contraste |
| **Moon+ Reader** | ~20 formatos + ZIP/RAR + OPDS, gestos/zonas de toque, destaque com notas, estatísticas, rolagem automática, sync Dropbox/WebDAV | Virar página inclinando o aparelho ("tilt-to-turn"); "shake to talk"; 10+ temas texturizados | A customização mais profunda do Android, biblioteca visual bonita, anotações ricas | Menor nota da Play (3,5★), interface densa, anúncios no free, TTS na Pro, só Android | Gestos e zonas de toque configuráveis; estatísticas de leitura; sincronização via WebDAV/Dropbox; sistema de anotação com cores |
| **Librera Reader** | Código aberto GPL v3, muitos formatos + ZIP, varredura de pastas com filtros, TTS com player, dicionário, OPDS, Google Drive (edição Play) | **Modo Músico** com rolagem automática de partitura | Gratuito, privacidade (F-Droid sem Google), TTS incluso, filtros por tipo de arquivo | Interface datada, anúncios no free, roadmap congelado (**não confirmado**), builds divergentes entre lojas | Modo de rolagem contínua programável (útil para estudo/música); filtros de biblioteca por tipo; TTS integrado sem custo |
| **PocketBook Reader** | 26 formatos (Android), Adobe DRM + LCP, OPDS, TTS, audiolivros MP3/M4B, dicionário/tradução, reflow de PDF | **Adobe DRM/Readium LCP**; PocketBook Cloud multi-dispositivo (e-reader ↔ app ↔ WebReader) | Sem anúncios na leitura, ecossistema completo de nuvem com QR login, coleções múltiplas | Exige conta para nuvem, recursos variam por SO/região, loja própria | Sincronização de posição/notas/marcadores entre dispositivos; login por QR; filtros (idioma/gênero/formato); coleções múltiplas |
| **@Voice Aloud Reader** | TTS com vozes do aparelho, recebe texto por share, listas de audição, OCR, gravação MP3/OGG/WAV, controles de fone, sleep timer | **Regras de pronúncia** e **vozes distintas para narrador/personagens**; gravação de áudio do TTS; extensão desktop via Dropbox | Grátis sem assinatura (Premium único USD 15–20), sem conta, muito flexível, suporta LCP | Só Android, interface densa, qualidade depende do motor TTS, anúncios no free | Editor de pronúncia; fila/lista de audição; gravar leitura em MP3; OCR de PDFs escaneados; controles de headset/sleep timer |
| **NaturalReader** | TTS web/desktop/mobile/extensão, 20+ formatos, OCR, MP3, realce palavra a palavra, sumário/marcadores/anotações, biblioteca na nuvem, filtros por IA | **Filtro de texto por IA** (pula números/tabelas/URLs) + margens manuais de leitura; fonte para dislexia + Closed Captions | Plano free generoso (vozes básicas ilimitadas), 90+ idiomas, forte acessibilidade, EDU com biblioteca compartilhada | Sem DRM, avançado atrás de assinatura, offline limitado, uso pessoal apenas | Realce palavra/frase configurável; OCR + scanner de câmera; filtro de texto (remover cabeçalhos/rodapés); MP3 offline; fonte dislexia |
| **Speechify** | TTS neural (60+ idiomas, até 5x), OCR, importação de nuvem (Drive/Dropbox/OneDrive), resumos/chat, podcasts IA, estatísticas | **Screen masking, régua de leitura, Bionic Reading**; estatísticas de leitura (streak, palavras, tempo economizado); Apple Design Award 2025 (Inclusividade) | Vozes muito naturais, foco em TDAH/dislexia/baixa visão, multiplataforma | Caro (USD 29/mês), trial cobra anual no 3º dia, offline degrada, áudio comercial exige Studio | Máscara de tela e Bionic Reading; estatísticas/gamificação de leitura; sync de progresso multiplataforma; importação da nuvem |

---

## 3. Análise cruzada

**Padrões comuns a todos (ou quase todos):**
1. **Retomada automática da posição de leitura** é o piso do mercado — todos têm, muitos sincronizam entre dispositivos.
2. **Personalização visual** (tamanho/fonte/cor/margens/modo noturno) é obrigatória; o que diferencia são **temas salvos**, fontes acessíveis (OpenDyslexic, fonte dislexia) e opções de entrelinha.
3. **Marcações persistentes** (destaques, notas, marcadores) com alguma forma de exportação/sincronização.
4. **TTS/leitura em voz alta** virou expectativa padrão: ou nativo (Kindle Assistive, PocketBook, Librera, Moon+ Pro), ou via motor do sistema (@Voice, ReadEra Premium), ou via vozes neurais pagas (Speechify, NaturalReader).
5. **Realce sincronizado com a fala** (palavra/frase) é o que separa uma boa experiência de TTS de uma ruim — Kindle, NaturalReader e Speechify destacam esse detalhe.
6. **Modelo de receita**: freemium é regra — grátis com anúncios (Moon+, Librera, @Voice) ou grátis com recursos de nuvem/TTS no pago (ReadEra, Speechify, NaturalReader). Quase ninguém cobra assinatura pelo leitor "puro" (exceção: Speechify).
7. **Acessibilidade** é diferencial competitivo real e reconhecido (prêmio da Apple a Speechify; OpenDyslexic/Word Wise/Régua no Kindle; fonte dislexia + CC no NaturalReader).

**O que os melhores fazem:**
- **Kindle** transforma ajuste em hábito: temas nomeados, presets de baixa visão e recursos de foco (régua) integrados ao fluxo normal de leitura.
- **ReadEra** prova que **zero fricção** vence: sem anúncios, sem cadastro, sem clonar arquivos, detecção automática — a biblioteca "se organiza sozinha".
- **PocketBook** entende que leitura é **continuidade entre dispositivos** (nuvem própria com QR, coleções, notas sincronizadas) e assume a realidade do mercado com DRM aberto (Adobe/LCP).
- **@Voice** e **NaturalReader** dominam o caso de uso "ouvir": fila de audição, OCR, gravação para MP3, editor de pronúncia — detalhes que leitores tradicionais ignoram.
- **Speechify** monetiza **foco e qualidade de voz** (máscara, Bionic Reading, estatísticas, vozes neurais) em vez de formatos.
- **Moon+** e **Librera** mostram o valor do **controle total** para usuários avançados: gestos, OPDS, WebDAV, códigos abertos.

**Lições de produto:** o mercado se divide em três eixos — (a) **biblioteca/local** (ReadEra, Librera), (b) **ecossistema/nuvem** (Kindle, Google, PocketBook), (c) **voz/acessibilidade** (Speechify, NaturalReader, @Voice). Um app que combine (a) com bons elementos de (b) e (c) cobre o gap percebido: leitura local sem fricção **com** sincronização opcional e TTS de qualidade com realce.

---

## 4. Lista de funcionalidades adicionais recomendadas para o Smart Reader

> Sugestões originais e genéricas, implementáveis legalmente por conta própria (sem copiar código, marca, layout ou conteúdo de terceiros). Prioridade: **Alta** = alto impacto/relativo baixo esforço; **Média** = bom impacto, esforço médio; **Baixa** = niche ou maior complexidade.

### Alta prioridade
1. **Leitura em voz alta (TTS) com realce sincronizado palavra a palavra** — usar os TTS do sistema (Android/iOS/Windows); pausar automaticamente ao abrir menus/fazer anotações. *(Base do Kindle Assistive, NaturalReader, @Voice.)*
2. **Personalização visual completa + temas personalizáveis salvos** — fonte, tamanho, entrelinha, margens, alinhamento, cor da página (branco/sépia/verde/preto), modo noturno, rolagem contínua, presets "Compact / Padrão / Grãnde / Baixa visão".
3. **Biblioteca com autodeteção e organização automática** — detectar arquivos, agrupar por autor/série, coleções múltiplas (Para ler / Lidos / Favoritos), detecção de duplicatas, **sem clonar** os arquivos do usuário.
4. **Marcações persistentes e exportáveis** — destaques com cores, notas, marcadores e **exportação** (Markdown/CSV/TXT) das anotações.
5. **Retomada de leitura resiliente** — salvar posição mesmo que o arquivo seja movido/renomeado (identificação por hash/metadados), como o ReadEra.
6. **Modo escuro + fonte amigável para dislexia (ex.: OpenDyslexic, de licença aberta) + régua de leitura** — pacote de acessibilidade de baixo custo e alto diferencial.

### Média prioridade
7. **OCR opcional para PDFs escaneados** — integração com bibliotecas de código aberto de OCR (ex.: Tesseract, licença Apache) para ler documentos sem camada de texto; nunca processar conteúdo protegido de terceiros sem direito.
8. **Fila/lista de audição + gravação da leitura em MP3/OGG** — continuar ouvindo em fila e exportar áudio **para uso pessoal do usuário** (avisar na UI que áudios derivados de livros comprados têm restrições de licença).
9. **Editor de regras de pronúncia** — mapa usuário→pronúncia (nomes, siglas, termos técnicos) aplicado ao TTS.
10. **Sincronização de posição/notas opcional via nuvem própria ou WebDAV/Dropbox/Google Drive** — usuário escolhe o provedor; sem exigir conta para uso local (modelo PocketBook/ Moon+).
11. **Estatísticas e gamificação de leitura** — tempo lido, palavras, sequência de dias, meta diária (modelo Speechify/Moon+).
12. **Recorte de margens e modo coluna única para PDF** (páginas duplas digitalizadas) — qualidade de vida enorme para PDFs escaneados.
13. **Gestos e zonas de toque configuráveis** — o que faz na tela, toque dupla, botões físicos, inclinação (opcional).

### Baixa prioridade
14. **Máscara de tela (screen masking) e modo Bionic Reading** — redução de distração para TDAH/leitura rápida.
15. **Catálogos OPDS** — adicionar bibliotecas públicas/bibliotecas digitais abertas e acervos próprios do usuário.
16. **Importação de arquivos ZIP/RAR sem descompactar** e suporte amplo de formatos (FB2, DjVu, CBR/CBZ) — só se o esforço couber no escopo.
17. **Resumo automático por IA do capítulo** — apenas com API do usuário (chave própria) e conteúdo que o usuário tem direito de processar; sem treinar modelos com o conteúdo.
18. **Modo rolagem contínua programável** (velocidade fixa/automática, útil para estudo e partituras — ideia do "modo músico" do Librera, implementada de forma independente).
19. **Compartilhar trecho como imagem/citação** — geração própria de imagem de citação com atribuição (não copiar identidade visual de apps existentes).

---

## 5. Fontes

1. Amazon — Opções de ajuste visual dos aplicativos Kindle: https://www.amazon.com.br/gp/help/customer/display.html?nodeId=TABlJ4ot69emTO8jJG
2. Amazon — Como usar a leitura assistiva nos apps Kindle: https://www.amazon.com.br/gp/help/customer/display.html?nodeId=TqLHvK6eo6O7DJVQoZ
3. Amazon — Assistive Reader no Kindle (TTS): https://www.amazon.com/gp/help/customer/display.html?nodeId=TdHCSXXqsdhaVKt3Tc
4. Amazon — Kindle accessibility features (Assistive Reader, Reading Ruler, Word Wise): https://www.aboutamazon.com/news/books-and-authors/kindle-accessibility-features-for-all-readers
5. Amazon — Informações de acessibilidade dos livros Kindle: https://www.amazon.com/gp/help/customer/display.html?nodeId=TzZzGnAX8N8zL1qWfT
6. Amazon — Kindle for Windows accessibility (Narrator/NVDA/JAWS): https://www.amazon.com/gp/help/customer/display.html?nodeId=G74WVD3PVFJ8N3KL
7. TechTudo — Kindle para celular: 10 funções (Send to Kindle, temas, régua, exportar notas): https://www.techtudo.com.br/listas/2026/08/kindle-para-celular-10-funcoes-escondidas-que-facilitam-a-sua-leitura-edapps.ghtml
8. Google Play Suporte — Upload de PDF e EPUB para a biblioteca: https://support.google.com/googleplay/answer/11012086?hl=pt-BR
9. Google Play Suporte — Diretrizes de arquivos de livros (EPUB/PDF): https://support.google.com/books/partner/answer/3424254?hl=pt-BR
10. Google Play — Listagem do app Google Play Livros (funcionalidades, prateleiras, Bubble Zoom): https://play.google.com/store/apps/details?hl=pt-PT&id=com.google.android.apps.books
11. Readwyn — Upload de EPUB no Google Play Books e notas sincronizadas: https://readwyn.com/blog/upload-epub-to-google-play-books
12. AndroidGuias — ReadEra: organização da biblioteca e formatos: https://pt.androidguias.com/readera-organiza-tu-biblioteca-de-ebooks-con-categorias-personalizadas
13. AndroidSis — ReadEra: biblioteca, navegação e temas: https://en.androidsis.com/Readera-masters-the-organization-of-your-digital-library
14. PCGuia — App do Dia: ReadEra: https://www.pcguia.pt/2025/08/app-do-dia-readera
15. Android Authority — Best e-book reader apps (ReadEra, Moon+ Reader, Librera): https://www.androidauthority.com/best-ebook-reader-apps-3581520
16. BestAppsForAndroid — Best Free Ebook Reader Apps for Android (2026): https://bestappsforandroid.com/best-ebook-reader-apps-for-android
17. Merge JSON — Best MOBI Readers for Android (2026): https://www.merge-json-files.com/blog/best-mobi-reader-for-android
18. Merge JSON — Best EPUB Readers for Android (2026): https://www.merge-json-files.com/blog/best-epub-reader-for-android
19. AndroidSis — Librera vs Moon Reader vs ReadEra: https://en.androidsis.com/librera-vs-moon-reader-vs-readera-cual-es-la-mejor-app-para-leer-en-android/
20. Aurora Reader — Best ebook reader apps for Android (2026): https://aurorareader.com/blog/best-ebook-reader-android
21. BHT News — Best Ebook Reader App for Android in 2026 (Librera "frozen", Moon+): https://bhtnews.com/best-ebook-reader-app-for-android
22. eBookJunkies — eBook Readers for Android: 12 Apps Compared: https://ebookjunkies.org/en/guides/ebook-reader-software-android
23. PocketBook — PocketBook Reader app (formatos, TTS, OPDS, Adobe DRM): https://pocketbook.ch/en-ch/app
24. PocketBook — PocketBook Cloud (sincronização): https://cloud.pocketbook.digital/browser/en/about_pocketbook_cloud
25. PocketBook — Novo PocketBook Cloud (dez/2026): https://pocketbook.ch/en-ch/news/new-cloud-ch
26. PocketBook FAQ — formatos e Adobe ID: https://pocketbook.de/en/faq-ebooks-hoerbuchdownloads
27. GeekHow — PocketBook Reader (parâmetros, formatos, nuvem): https://geekhow.ru/software/pocketbook-reader
28. Peepstune — 10 Best EPUB Reader Apps for Android and iOS in 2026: https://www.peepstune.com/10-best-epub-reader-apps-for-android-and-ios-2026
29. Hyperionics — @Voice Aloud Reader (funcionalidades): http://www.hyperionics.com/atVoice
30. Hyperionics — Preços do @Voice: https://hyperionics.com/atVoice/pricing.asp
31. BestAppsForAndroid — Best Text to Speech Apps (2026) (@Voice, Speechify): https://bestappsforandroid.com/best-text-to-speech-apps-to-read-articles-aloud-on-android
32. iTechGuides — 8 Best TTS Apps for Android (2026): https://www.itechguides.com/the-8-best-text-to-speech-apps-to-read-articles-aloud-for-android
33. BookBeam — Best TTS e-book readers for Android (2026): https://www.bookbeam.tools/blog/text-to-speech-ebook-reader-android/
34. VectaAI — Text to speech app for Android (2026): https://vectaai.com/ai-tools/best-text-to-speech-app-android
35. NaturalReader Help Center — Features (Personal Version): https://help.naturalreaders.com/en/articles/8823808-what-features-are-available-in-naturalreader-ai-text-to-speech-personal-version
36. NaturalReader Help Center — Reading and Listening Options (OCR, filtros): https://help.naturalreaders.com/en/articles/11511024-reading-and-listening-options-personal-version
37. NaturalReader Help Center — Introduction (formatos suportados): https://help.naturalreaders.com/en/articles/8584530-what-is-naturalreader-ai-text-to-speech-personal-version
38. NaturalReader — página inicial (vozes, dislexia, MP3): https://www.naturalreaders.com/
39. NaturalReader — página de dislexia: https://www.naturalreaders.com/usecase/dyslexia.html
40. Google Play — Listagem do NaturalReader: https://play.google.com/store/apps/details?id=com.naturalsoft.personalweb
41. Paper2Audio — Speechify vs NaturalReader (2026): https://www.paper2audio.com/compare/speechify-vs-naturalreader
42. Audeus — NaturalReader vs Speechify (2026): https://www.audeus.com/product-reviews/naturalreader-vs-speechify
43. MarketingUpgrade — Speechify vs NaturalReader (26/10/2026): https://www.marketingupgrade.pro/blog/speechify-vs-naturalreader
44. Knowara — Speechify vs NaturalReader 2026: https://knowara.com/ai-tools/voice/speechify-vs-naturalreader
45. Review Galore — NaturalReader vs Speechify (2026): https://reviewgalore.com/compare/naturalreader-vs-speechify
46. Speechify — Preços: https://speechify.com/pricing/
47. Omidsaffari — Best Text to Speech 2026: https://omidsaffari.com/blog/best-text-to-speech

**Total de fontes: 47**
