package com.smartreader.app.ui.screens.reader

import android.app.Activity
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartreader.app.data.db.AnnotationEntity
import com.smartreader.app.domain.parser.DocumentContent
import com.smartreader.app.domain.parser.ParserRegistry
import com.smartreader.app.domain.parser.Position
import com.smartreader.app.audio.tts.TtsService
import com.smartreader.app.audio.tts.TtsStart
import com.smartreader.app.audio.tts.TtsSync
import com.smartreader.app.ui.LibraryViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** Item achatado do leitor (capítulos + parágrafos em uma lista só). */
private sealed interface FlatItem {
    val chapterIndex: Int
    data class Head(override val chapterIndex: Int, val title: String) : FlatItem
    data class Para(
        override val chapterIndex: Int,
        val paraIndex: Int,
        val text: String,
        val style: com.smartreader.app.domain.parser.ParagraphStyle,
        val image: String? = null,
    ) : FlatItem
}

private val READER_THEMES = listOf("light", "dark", "sepia")

private data class ReaderColors(val bg: Color, val fg: Color, val accent: Color)

private fun colorsFor(theme: String): ReaderColors = when (theme) {
    "dark" -> ReaderColors(Color(0xFF121212), Color(0xFFCCCCCC), Color(0xFF90CAF9))
    "sepia" -> ReaderColors(Color(0xFFF4E8D1), Color(0xFF5B4636), Color(0xFFB07D2B))
    else -> ReaderColors(Color(0xFFFAFAF7), Color(0xFF1A1A1A), Color(0xFF1B3A5C))
}

/**
 * Leitor de documentos de texto (EPUB, TXT, DOCX, ODT, RTF, HTML, MOBI,
 * PPTX, XLSX e visualização compatível de DOC/PPT/XLS).
 *
 * Recursos: temas claro/escuro/sépia, fonte, espaçamento, margens,
 * brilho, sumário, pesquisa, marca-página, marca-texto, anotações,
 * retomada de leitura e envio para narração/leitura dinâmica.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    vm: LibraryViewModel,
    bookId: Long,
    onBack: () -> Unit,
    onOpenAnnotations: () -> Unit,
    onOpenDynamic: () -> Unit,
    onStartTts: (chapterIndex: Int, paraIndex: Int, charOffset: Int) -> Unit,
) {
    val book by vm.library.observeById(bookId).collectAsState(initial = null)
    val settings by vm.settings.settings.collectAsState(
        initial = com.smartreader.app.data.prefs.SettingsDataStore.Settings()
    )
    val annotations by vm.annotationsFor(bookId).collectAsState(initial = emptyList())
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    // Conteúdo do documento
    var content by remember { mutableStateOf<DocumentContent?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    // A chave inclui storagePath: `book` chega de forma assíncrona, então o
    // efeito precisa (re)executar quando o livro for carregado do banco.
    LaunchedEffect(bookId, book?.storagePath) {
        val b = book ?: return@LaunchedEffect
        content = null
        loadError = null
        try {
            val parsed = withContext(Dispatchers.IO) {
                ParserRegistry.parseCached(
                    bookId,
                    File(vm.library.documentsDir, b.storagePath),
                    com.smartreader.app.domain.format.Format.valueOf(b.format),
                    vm.library.imagesDirFor(bookId),
                )
            }
            content = parsed
            if (parsed == null) loadError = "Formato não suportado pelo leitor de texto."
        } catch (e: Exception) {
            loadError = "Falha ao abrir o documento: ${e.message}"
        }
    }

    // Itens achatados
    val flat: List<FlatItem> = remember(content) {
        buildList {
            content?.chapters?.forEachIndexed { ci, ch ->
                add(FlatItem.Head(ci, ch.title))
                ch.paragraphs.forEachIndexed { pi, p ->
                    add(FlatItem.Para(ci, pi, p.text, p.style, p.image))
                }
            }
        }
    }
    val chapterStartIndex = remember(content) {
        flat.mapIndexedNotNull { idx, item -> if (item is FlatItem.Head) item.chapterIndex to idx else null }
            .toMap()
    }

    // Estado de rolagem + retomada
    val listState = rememberLazyListState()
    var resumed by remember { mutableStateOf(false) }
    LaunchedEffect(flat, book?.positionKey, resumed) {
        if (flat.isEmpty() || resumed) return@LaunchedEffect
        val key = book?.positionKey
        if (key != null) {
            val ci = Position.chapterIndex(key)
            val pi = Position.paragraphIndex(key)
            val headIdx = chapterStartIndex[ci] ?: 0
            // Avança até o parágrafo salvo dentro do capítulo
            var target = headIdx
            for (i in headIdx until flat.size) {
                val item = flat[i]
                if (item is FlatItem.Head && i > headIdx) break
                if (item is FlatItem.Para && item.chapterIndex == ci && item.paraIndex >= pi) {
                    target = i
                    break
                }
            }
            listState.scrollToItem(target)
        }
        resumed = true
    }

    // Tema do leitor + cores
    var themeIdx by remember(settings.readingTheme) {
        mutableIntStateOf(READER_THEMES.indexOf(settings.readingTheme).coerceAtLeast(0))
    }
    val colors = colorsFor(READER_THEMES[themeIdx])

    // Barras de controle
    var barsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(barsVisible, content) {
        if (barsVisible && content != null) {
            delay(4500)
            barsVisible = false
        }
    }

    // Sumário
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    // Pesquisa
    var showSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf(listOf<Int>()) }
    var hitIndex by remember { mutableIntStateOf(0) }
    // Anotação do parágrafo tocado
    var tappedPara by remember { mutableStateOf<FlatItem.Para?>(null) }
    // Offset (chars) da palavra tocada dentro do parágrafo (para narrar dali)
    var tappedWordOffset by remember { mutableIntStateOf(-1) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }
    // Marca-página (persistida)
    val bookmarks by vm.bookmarksFor(bookId).collectAsState(initial = emptyList())
    val firstVisible = flat.getOrNull(listState.firstVisibleItemIndex)
    val currentKey = firstVisible?.let {
        Position.of(it.chapterIndex, (it as? FlatItem.Para)?.paraIndex ?: 0)
    }
    val bookmarked = currentKey != null && bookmarks.any { it.positionKey == currentKey }

    // Conjunto de chaves destacadas (marca-texto)
    val highlightKeys = remember(annotations) {
        annotations.filter { it.type == "HIGHLIGHT" }.map { it.positionKey }.toSet()
    }
    val noteKeys = remember(annotations) {
        annotations.filter { it.type == "NOTE" }.associate { it.positionKey to it.note }
    }

    // Narração TTS deste livro: barra de progresso + palavra atual no texto
    val ttsSync by TtsSync.state.collectAsState()
    val ttsPlaying by TtsService.playing.collectAsState()
    val ttsPosition by TtsService.position.collectAsState()
    val narration = ttsSync?.takeIf { it.bookId == bookId }

    // Acompanha a narração: rola até o parágrafo sendo lido
    LaunchedEffect(narration?.chapterIndex, narration?.paragraphIndex) {
        val n = narration ?: return@LaunchedEffect
        val target = flat.indexOfFirst {
            it is FlatItem.Para &&
                it.chapterIndex == n.chapterIndex &&
                it.paraIndex == n.paragraphIndex
        }
        if (target >= 0) listState.animateScrollToItem(target)
    }

    // Salvar progresso
    LaunchedEffect(listState, flat.size) {
        if (flat.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx ->
                if (idx in flat.indices && resumed) {
                    val item = flat[idx]
                    val ci = item.chapterIndex
                    val pi = (item as? FlatItem.Para)?.paraIndex ?: 0
                    val progress = idx.toFloat() / flat.size.coerceAtLeast(1)
                    vm.saveProgress(bookId, progress, Position.of(ci, pi), false)
                }
            }
    }

    // Brilho
    LaunchedEffect(settings.brightness) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val attrs = activity.window.attributes
        attrs.screenBrightness = settings.brightness.takeIf { it in 0.01f..1f } ?: -1f
        activity.window.attributes = attrs
    }

    // Tela sempre ligada
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Text(
                    "Sumário",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp),
                )
                HorizontalDivider()
                LazyColumn {
                    itemsIndexed(content?.toc ?: emptyList()) { _, toc ->
                        Text(
                            toc.title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val idx = chapterStartIndex[toc.chapterIndex] ?: 0
                                    scope.launchScroll(listState, idx)
                                    barsVisible = false
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        },
    ) {
        Scaffold(
            containerColor = colors.bg,
            topBar = {
                if (barsVisible) {
                    TopAppBar(
                        title = {
                            Text(
                                book?.title ?: "",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = colors.fg,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar", tint = colors.fg)
                            }
                        },
                        actions = {
                            IconButton(onClick = { showSearch = true }) {
                                Icon(Icons.Filled.Search, contentDescription = "Pesquisar no documento",
                                    tint = colors.fg)
                            }
                            IconButton(onClick = { barsVisible = false; scope.launch { drawerState.open() } }) {
                                Icon(Icons.Filled.MenuBook, contentDescription = "Sumário",
                                    tint = colors.fg)
                            }
                            IconButton(onClick = {
                                val key = currentKey ?: return@IconButton
                                vm.toggleBookmark(bookId, key, book?.title ?: "Marca-página")
                            }) {
                                Icon(
                                    if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = "Marca-página", tint = colors.fg,
                                )
                            }
                            IconButton(onClick = onOpenAnnotations) {
                                Icon(Icons.Filled.TextFields, contentDescription = "Anotações",
                                    tint = colors.fg)
                            }
                            IconButton(onClick = onOpenDynamic) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = "Leitura dinâmica",
                                    tint = colors.fg)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
                    )
                }
            },
            bottomBar = {
                Column {
                    if (narration != null && ttsPosition.second > 0) {
                        NarrationBar(
                            colors = colors,
                            playing = ttsPlaying,
                            current = ttsPosition.first,
                            total = ttsPosition.second,
                            onSeek = { idx ->
                                context.startService(
                                    android.content.Intent(context, TtsService::class.java)
                                        .setAction(TtsService.ACTION_SEEK)
                                        .putExtra(TtsService.EXTRA_INDEX, idx)
                                )
                            },
                            onTogglePlay = {
                                if (ttsPlaying) TtsService.pause(context)
                                else TtsService.resume(context)
                            },
                            onPrev = {
                                context.startService(
                                    android.content.Intent(context, TtsService::class.java)
                                        .setAction(TtsService.ACTION_PREV)
                                )
                            },
                            onNext = {
                                context.startService(
                                    android.content.Intent(context, TtsService::class.java)
                                        .setAction(TtsService.ACTION_NEXT)
                                )
                            },
                            onStop = { TtsService.stop(context) },
                        )
                    }
                    if (barsVisible) {
                        ReaderControlsBar(
                            colors = colors,
                            fontSize = settings.fontSizeSp,
                            onFontSize = { vm.setFontSize(it) },
                            themeName = READER_THEMES[themeIdx],
                            onCycleTheme = {
                                themeIdx = (themeIdx + 1) % READER_THEMES.size
                                vm.setReadingTheme(READER_THEMES[themeIdx])
                            },
                            fontFamily = settings.fontFamily,
                            onCycleFont = {
                                val order = listOf("serif", "sans", "monospace")
                                vm.setFontFamily(order[(order.indexOf(settings.fontFamily) + 1) % order.size])
                            },
                            lineSpacing = settings.lineSpacing,
                            onLineSpacing = { vm.setLineSpacing(it) },
                            margin = settings.marginDp,
                            onMargin = { vm.setMargin(it) },
                            onListen = {
                                val narratingThisBook = narration != null
                                if (narratingThisBook) {
                                    // Narração ativa neste livro: alterna pausar/retomar
                                    // (o botão "Narrar daqui" no toque de palavra faz o salto explícito).
                                    if (ttsPlaying) TtsService.pause(context)
                                    else TtsService.resume(context)
                                } else {
                                    val item = flat.getOrNull(listState.firstVisibleItemIndex)
                                    onStartTts(
                                        item?.chapterIndex ?: 0,
                                        (item as? FlatItem.Para)?.paraIndex ?: 0,
                                        0,
                                    )
                                }
                            },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when {
                    loadError != null -> Centered(colors, loadError!!)
                    content == null -> Centered(colors, "Carregando…")
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { barsVisible = !barsVisible })
                            },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = settings.marginDp.dp,
                            vertical = 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(flat) { idx, item ->
                            when (item) {
                                is FlatItem.Head -> Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.accent,
                                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
                                )
                                is FlatItem.Para -> {
                                    val key = Position.of(item.chapterIndex, item.paraIndex)
                                    val isHighlighted = key in highlightKeys
                                    val note = noteKeys[key]
                                    if (item.image != null) {
                                        InlineImage(
                                            path = item.image,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    if (item.text.isNotBlank() || item.image == null) {
                                        val narratingHere = narration != null &&
                                            narration.chapterIndex == item.chapterIndex &&
                                            narration.paragraphIndex == item.paraIndex &&
                                            narration.isSpeaking
                                        ParagraphText(
                                            item = item,
                                            colors = colors,
                                            fontSize = settings.fontSizeSp,
                                            lineSpacing = settings.lineSpacing,
                                            fontFamily = when (settings.fontFamily) {
                                                "monospace" -> FontFamily.Monospace
                                                "sans" -> FontFamily.SansSerif
                                                else -> FontFamily.Serif
                                            },
                                            highlighted = isHighlighted,
                                            hasNote = note != null,
                                            searchActive = query.isNotBlank(),
                                            query = query,
                                            // Palavra sendo narrada agora (offsets do parágrafo)
                                            narrationWordStart =
                                                if (narratingHere) narration.wordStart else -1,
                                            narrationWordEnd =
                                                if (narratingHere) narration.wordEnd else -1,
                                            onTap = { charOffset ->
                                                tappedPara = item
                                                tappedWordOffset = charOffset
                                                barsVisible = true
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Indicador de pesquisa
                if (searchHits.isNotEmpty() && query.isNotBlank()) {
                    Text(
                        "${hitIndex + 1}/${searchHits.size}",
                        color = colors.fg,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 72.dp)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    // ---- Diálogo de pesquisa ----
    if (showSearch) {
        AlertDialog(
            onDismissRequest = { showSearch = false },
            title = { Text("Pesquisar no documento") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Termo") },
                        singleLine = true,
                    )
                    if (searchHits.isNotEmpty()) {
                        Text("${searchHits.size} resultado(s) — ${hitIndex + 1}º")
                    } else if (query.length >= 2) {
                        Text("Nenhum resultado")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    searchHits = if (query.isBlank()) emptyList()
                    else flat.mapIndexedNotNull { idx, item ->
                        val text = when (item) {
                            is FlatItem.Para -> item.text
                            is FlatItem.Head -> item.title
                        }
                        if (text.contains(query, ignoreCase = true)) idx else null
                    }
                    hitIndex = 0
                    searchHits.firstOrNull()?.let { scope.launchScroll(listState, it) }
                }) { Text("Buscar") }
            },
            dismissButton = {
                Row {
                    if (searchHits.size > 1) {
                        TextButton(onClick = {
                            hitIndex = (hitIndex - 1 + searchHits.size) % searchHits.size
                            scope.launchScroll(listState, searchHits[hitIndex])
                        }) { Text("Anterior") }
                        TextButton(onClick = {
                            hitIndex = (hitIndex + 1) % searchHits.size
                            scope.launchScroll(listState, searchHits[hitIndex])
                        }) { Text("Próximo") }
                    }
                    TextButton(onClick = { showSearch = false }) { Text("Fechar") }
                }
            },
        )
    }

    // ---- Diálogo de anotação do parágrafo ----
    val tapped = tappedPara
    if (tapped != null) {
        // Palavra exata onde o usuário tocou (para começar a narração ali)
        val tappedWord = remember(tapped, tappedWordOffset) {
            if (tappedWordOffset >= 0) TtsStart.wordAt(tapped.text, tappedWordOffset) else ""
        }
        AlertDialog(
            onDismissRequest = { tappedPara = null; tappedWordOffset = -1; showNoteDialog = false },
            title = { Text("Parágrafo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tapped.text.take(300) + if (tapped.text.length > 300) "…" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (tappedWord.isNotBlank()) {
                        Text(
                            "Narração começa em: “$tappedWord”",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accent,
                        )
                    }
                    if (showNoteDialog) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("Sua nota") },
                        )
                    }
                    Row {
                        TextButton(onClick = {
                            vm.toggleHighlight(
                                bookId,
                                Position.of(tapped.chapterIndex, tapped.paraIndex),
                                tapped.text,
                            )
                            tappedPara = null
                            tappedWordOffset = -1
                        }) { Text("Destacar") }
                        TextButton(onClick = {
                            if (showNoteDialog) {
                                vm.addNote(
                                    bookId,
                                    Position.of(tapped.chapterIndex, tapped.paraIndex),
                                    tapped.text,
                                    noteText,
                                )
                                noteText = ""
                                showNoteDialog = false
                                tappedPara = null
                                tappedWordOffset = -1
                            } else {
                                showNoteDialog = true
                            }
                        }) { Text(if (showNoteDialog) "Salvar nota" else "Anotar") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = tapped
                    val offset = tappedWordOffset
                    tappedPara = null
                    tappedWordOffset = -1
                    if (t != null && offset >= 0) {
                        onStartTts(t.chapterIndex, t.paraIndex, offset)
                    }
                }) { Text("Narrar daqui") }
            },
            dismissButton = {
                TextButton(onClick = { tappedPara = null; tappedWordOffset = -1; showNoteDialog = false }) {
                    Text("Fechar")
                }
            },
        )
    }
}

@Composable
private fun Centered(colors: ReaderColors, text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = colors.fg)
    }
}

/** Imagem embutida no documento (EPUB/MOBI), decodificada com limite de memória. */
@Composable
private fun InlineImage(path: String, modifier: Modifier = Modifier) {
    val bitmap = remember(path) {
        runCatching {
            val file = File(path)
            if (!file.exists() || file.length() == 0L) return@runCatching null
            // Descobre o tamanho sem decodificar tudo (evita OOM)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 1600 || bounds.outHeight / (sample * 2) >= 1600) {
                sample *= 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = modifier.padding(vertical = 8.dp),
        )
    }
}

@Composable
private fun ParagraphText(
    item: FlatItem.Para,
    colors: ReaderColors,
    fontSize: Int,
    lineSpacing: Float,
    fontFamily: FontFamily,
    highlighted: Boolean,
    hasNote: Boolean,
    searchActive: Boolean,
    query: String,
    narrationWordStart: Int = -1,
    narrationWordEnd: Int = -1,
    onTap: (charOffset: Int) -> Unit,
) {
    val baseModifier = Modifier.fillMaxWidth()
    // Layout do texto: usado para converter o ponto tocado no offset exato do char
    var layoutResult by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    var textTopLeft by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    val annotated = remember(
        item.text, query, searchActive, highlighted, colors,
        narrationWordStart, narrationWordEnd,
    ) {
        buildAnnotatedString {
            append(item.text)

            // Busca no documento (fundo amarelo)
            if (searchActive && query.isNotBlank() && item.text.contains(query, ignoreCase = true)) {
                val lower = item.text.lowercase()
                val q = query.lowercase()
                var start = 0
                while (true) {
                    val idx = lower.indexOf(q, start)
                    if (idx < 0) break
                    addStyle(
                        SpanStyle(background = Color(0x66FFD54F)),
                        idx, idx + q.length,
                    )
                    start = idx + q.length
                }
            }

            // Palavra sendo narrada (destaque forte, por cima)
            if (narrationWordStart in 0 until item.text.length &&
                narrationWordEnd > narrationWordStart &&
                narrationWordEnd <= item.text.length
            ) {
                addStyle(
                    SpanStyle(
                        background = Color(0xCCF5B942),
                        fontWeight = FontWeight.Bold,
                    ),
                    narrationWordStart, narrationWordEnd,
                )
            }
        }
    }

    val style = when (item.style) {
        com.smartreader.app.domain.parser.ParagraphStyle.HEADING1 ->
            MaterialTheme.typography.headlineMedium.copy(fontSize = (fontSize + 6).sp, color = colors.accent)
        com.smartreader.app.domain.parser.ParagraphStyle.HEADING2 ->
            MaterialTheme.typography.titleLarge.copy(fontSize = (fontSize + 3).sp, color = colors.accent)
        com.smartreader.app.domain.parser.ParagraphStyle.HEADING3 ->
            MaterialTheme.typography.titleMedium.copy(fontSize = (fontSize + 1).sp, color = colors.accent)
        com.smartreader.app.domain.parser.ParagraphStyle.QUOTE ->
            MaterialTheme.typography.bodyLarge.copy(
                fontSize = fontSize.sp, color = colors.fg.copy(alpha = 0.85f),
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            )
        com.smartreader.app.domain.parser.ParagraphStyle.CODE ->
            MaterialTheme.typography.bodyMedium.copy(
                fontSize = (fontSize - 2).sp, fontFamily = FontFamily.Monospace, color = colors.fg,
            )
        com.smartreader.app.domain.parser.ParagraphStyle.LIST_ITEM ->
            MaterialTheme.typography.bodyLarge.copy(fontSize = fontSize.sp, color = colors.fg)
        else -> MaterialTheme.typography.bodyLarge.copy(fontSize = fontSize.sp, color = colors.fg)
    }

    val bg = when {
        highlighted -> Color(0x33F5B942)
        else -> Color.Transparent
    }

    val indent = if (item.style == com.smartreader.app.domain.parser.ParagraphStyle.LIST_ITEM) 12.dp else 0.dp

    Box(
        modifier = baseModifier
            .then(if (bg != Color.Transparent) Modifier.background(bg, RoundedCornerShape(4.dp)) else Modifier)
            // Taps em toda a área do parágrafo (inclui recuo de listas).
            .pointerInput(item.text) {
                detectTapGestures(onTap = { pos ->
                    val r = layoutResult
                    val local = pos - textTopLeft
                    val raw = if (r != null) {
                        r.getOffsetForPosition(local).coerceIn(0, item.text.length)
                    } else {
                        0
                    }
                    onTap(TtsStart.wordStartIn(item.text, raw))
                })
            }
            .padding(start = indent),
    ) {
        Text(
            text = annotated,
            style = style,
            lineHeight = (fontSize * lineSpacing).sp,
            onTextLayout = { layoutResult = it },
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { textTopLeft = it.positionInParent() },
        )
        if (hasNote) {
            Icon(
                imageVector = Icons.Filled.Bookmark,
                contentDescription = "Com nota",
                tint = Color(0xFFE5484D),
                modifier = Modifier.align(Alignment.TopEnd).size(12.dp),
            )
        }
    }
}

/** Barra de narração: progresso em frases + avançar/retroceder/pausar/parar. */
@Composable
private fun NarrationBar(
    colors: ReaderColors,
    playing: Boolean,
    current: Int,
    total: Int,
    onSeek: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
) {
    // Durante o arraste guarda o alvo local; volta ao valor real ao soltar
    var dragging by remember { mutableStateOf<Float?>(null) }
    val sliderValue = dragging ?: current.toFloat()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bg.copy(alpha = 0.97f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Slider(
            value = sliderValue.coerceIn(0f, (total - 1).coerceAtLeast(0).toFloat()),
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { onSeek(it.toInt().coerceIn(0, (total - 1).coerceAtLeast(0))) }
                dragging = null
            },
            valueRange = 0f..(total - 1).coerceAtLeast(0).toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Frase anterior",
                        tint = colors.fg)
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playing) "Pausar" else "Retomar",
                        tint = colors.accent,
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Próxima frase",
                        tint = colors.fg)
                }
                IconButton(onClick = onStop, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Stop, contentDescription = "Parar narração",
                        tint = colors.fg)
                }
            }
            Text(
                "Frase ${current + 1}/$total",
                color = colors.fg,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ReaderControlsBar(
    colors: ReaderColors,
    fontSize: Int,
    onFontSize: (Int) -> Unit,
    themeName: String,
    onCycleTheme: () -> Unit,
    fontFamily: String,
    onCycleFont: () -> Unit,
    lineSpacing: Float,
    onLineSpacing: (Float) -> Unit,
    margin: Int,
    onMargin: (Int) -> Unit,
    onListen: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Em telas estreitas os 8 controles não cabem (o "Ouvir" era
            // cortado pela borda); o scroll garante que tudo seja acessível.
            .horizontalScroll(rememberScrollState())
            .background(colors.bg.copy(alpha = 0.97f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // "Ouvir" em primeiro: em telas estreitas ele era o item cortado
        // pela borda e a narração ficava inalcançável.
        IconButton(onClick = onListen) {
            Icon(Icons.Filled.GraphicEq, contentDescription = "Ouvir", tint = colors.accent)
        }
        IconButton(onClick = { onFontSize((fontSize - 1).coerceAtLeast(12)) }) {
            Icon(Icons.Filled.FormatSize, contentDescription = "Diminuir fonte", tint = colors.fg)
        }
        Text("$fontSize", color = colors.fg, style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = { onFontSize((fontSize + 1).coerceAtMost(30)) }) {
            Icon(Icons.Filled.FormatSize, contentDescription = "Aumentar fonte", tint = colors.fg)
        }
        TextButton(
            onClick = onCycleTheme,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(
                when (themeName) { "dark" -> "Escuro"; "sepia" -> "Sépia"; else -> "Claro" },
                color = colors.fg,
            )
        }
        TextButton(
            onClick = onCycleFont,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(
                when (fontFamily) { "sans" -> "Sans"; "monospace" -> "Mono"; else -> "Serif" },
                color = colors.fg,
            )
        }
        TextButton(
            onClick = { onLineSpacing(if (lineSpacing >= 2.0f) 1.2f else (lineSpacing + 0.3f)) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text("Espaço", color = colors.fg)
        }
        TextButton(
            onClick = { onMargin(if (margin >= 40) 8 else margin + 8) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text("Margem", color = colors.fg)
        }
    }
}

// ---- helpers de escopo ----
private fun CoroutineScope.launchScroll(state: LazyListState, index: Int) {
    launch { state.animateScrollToItem(index.coerceAtLeast(0)) }
}
