package com.smartreader.app.ui.screens.reader

import android.app.Activity
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.smartreader.app.domain.pdf.PdfEngine
import com.smartreader.app.ui.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Leitor de PDF com renderização fiel (PdfRenderer), zoom, pesquisa
 * via OCR, marca-página e progresso por página.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    vm: LibraryViewModel,
    bookId: Long,
    onBack: () -> Unit,
    onOpenAnnotations: () -> Unit,
    onStartTtsPage: (pageIndex: Int) -> Unit,
) {
    val book by vm.library.observeById(bookId).collectAsState(initial = null)
    val settings by vm.settings.settings.collectAsState(
        initial = com.smartreader.app.data.prefs.SettingsDataStore.Settings()
    )
    val bookmarks by vm.bookmarksFor(bookId).collectAsState(initial = emptyList())
    val context = LocalContext.current
    val view = LocalView.current

    // `book` chega de forma assíncrona: a chave precisa ser o arquivo,
    // senão o engine ficaria null para sempre (tela em branco).
    val engine = remember(book?.storagePath) {
        book?.let { PdfEngine(File(vm.library.documentsDir, it.storagePath)) }
    }
    var pageCount by remember { mutableStateOf(0) }
    LaunchedEffect(engine) {
        pageCount = withContext(Dispatchers.IO) { engine?.pageCount ?: 0 }
    }
    DisposableEffect(engine) {
        onDispose { engine?.close() }
    }

    val pagerState = rememberPagerState(initialPage = 0) { pageCount.coerceAtLeast(1) }

    // Retomada: "page=N"
    var resumed by remember { mutableStateOf(false) }
    LaunchedEffect(pageCount, book?.positionKey, resumed) {
        if (pageCount <= 0 || resumed) return@LaunchedEffect
        val key = book?.positionKey
        val page = key?.substringAfter("page=", "")?.toIntOrNull() ?: 0
        if (page in 0 until pageCount) pagerState.scrollToPage(page)
        resumed = true
    }

    // Renderização da página atual
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pagerState.currentPage, pageCount, engine) {
        val e = engine ?: return@LaunchedEffect
        if (pageCount <= 0) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            e.render(pagerState.currentPage, 1600, 2200)
        }
    }

    // Zoom
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(pagerState.currentPage) {
        scale = 1f; offsetX = 0f; offsetY = 0f
    }

    // Barras
    var barsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(barsVisible, pageCount) {
        if (barsVisible && pageCount > 0) {
            delay(4500)
            barsVisible = false
        }
    }

    // Brilho
    LaunchedEffect(settings.brightness) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val attrs = activity.window.attributes
        attrs.screenBrightness = settings.brightness.takeIf { it in 0.01f..1f } ?: -1f
        activity.window.attributes = attrs
    }
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    // Progresso
    LaunchedEffect(pagerState.currentPage, pageCount) {
        if (pageCount > 0 && resumed) {
            val progress = (pagerState.currentPage + 1).toFloat() / pageCount
            vm.saveProgress(
                bookId, progress,
                "page=${pagerState.currentPage}", progress >= 0.999f,
            )
        }
    }

    // Pesquisa (OCR)
    var showSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf(listOf<Int>()) }
    var searching by remember { mutableStateOf(false) }

    val currentKey = "page=${pagerState.currentPage}"
    val bookmarked = bookmarks.any { it.positionKey == currentKey }

    Scaffold(
        containerColor = Color(0xFF1E1E1E),
        topBar = {
            if (barsVisible) {
                TopAppBar(
                    title = {
                        Text(book?.title ?: "PDF", maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurface)
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar", tint = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showSearch = true }) {
                            Icon(Icons.Filled.Search, contentDescription = "Pesquisar",
                                tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = {
                            vm.toggleBookmark(bookId, currentKey, book?.title ?: "PDF")
                        }) {
                            Icon(
                                if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "Marca-página",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = onOpenAnnotations) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = "Narração",
                                tint = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF121212)),
                )
            }
        },
        bottomBar = {
            if (barsVisible && pageCount > 0) {
                Column(Modifier.background(Color(0xE6121212)).padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Slider(
                        value = (pagerState.currentPage + 1).toFloat(),
                        onValueChange = { value ->
                            val page = (value - 1).roundToInt().coerceIn(0, pageCount - 1)
                            runBlocking { pagerState.scrollToPage(page) }
                        },
                        valueRange = 1f..pageCount.toFloat(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Página ${pagerState.currentPage + 1} de $pageCount",
                            color = Color.White, style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { onStartTtsPage(pagerState.currentPage) }) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = Color.White)
                            Text("  Ouvir página", color = Color.White)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color(0xFF1E1E1E))
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { barsVisible = !barsVisible })
                },
            contentAlignment = Alignment.Center,
        ) {
            if (pageCount == 0) {
                Text("Carregando PDF…", color = Color.White)
            } else {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Página ${pagerState.currentPage + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(pagerState.currentPage) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 5f)
                                    if (scale <= 1f) {
                                        offsetX = 0f; offsetY = 0f
                                    } else {
                                        offsetX += pan.x
                                        offsetY += pan.y
                                    }
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            },
                    )
                }
            }

            // Indicador de página discreto
            if (!barsVisible && pageCount > 0) {
                Text(
                    "${pagerState.currentPage + 1}/$pageCount",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }

    if (showSearch) {
        AlertDialog(
            onDismissRequest = { showSearch = false },
            title = { Text("Pesquisar no PDF (OCR)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(query, { query = it }, label = { Text("Termo") }, singleLine = true)
                    when {
                        searching -> Text("Analisando páginas com OCR…")
                        hits.isNotEmpty() -> Text("${hits.size} página(s) com “$query”")
                        query.length >= 2 -> Text("Nenhuma página encontrada")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    searching = true
                    hits = emptyList()
                    MainScope().launch {
                        val e = engine
                        if (e != null) {
                            val found = mutableListOf<Int>()
                            for (p in 0 until pageCount.coerceAtMost(40)) {
                                val text = e.textForPage(p, context)
                                if (text.contains(query, ignoreCase = true)) found.add(p)
                            }
                            hits = found
                        }
                        searching = false
                    }
                }) { Text("Buscar") }
            },
            dismissButton = {
                Row {
                    if (hits.isNotEmpty()) {
                        TextButton(onClick = {
                            val next = hits.filter { it > pagerState.currentPage }.firstOrNull()
                                ?: hits.first()
                            MainScope().launch { pagerState.animateScrollToPage(next) }
                        }) { Text("Próxima") }
                    }
                    TextButton(onClick = { showSearch = false }) { Text("Fechar") }
                }
            },
        )
    }
}
