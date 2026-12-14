package com.smartreader.app.ui.screens.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.ui.LibraryViewModel
import com.smartreader.app.ui.components.BookCover
import com.smartreader.app.ui.components.BookGridCard
import java.io.File

/**
 * Tela inicial: continuar lendo, recentes, favoritos, categorias,
 * concluídos e importações recentes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: LibraryViewModel,
    onOpenBook: (BookEntity) -> Unit,
    onContinueReading: (BookEntity) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val books by vm.books.collectAsState(initial = emptyList())
    val importStatus by vm.importStatus.collectAsState()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> vm.importUris(uris) }

    val coversDir = remember { File(vm.library.appContext.filesDir, "covers") }

    val continueReading = books.filter { it.lastReadAt != null && it.status == 1 }
        .maxByOrNull { it.lastReadAt ?: 0L }
    val recent = books.sortedByDescending { it.lastReadAt ?: 0L }.take(12)
    val favorites = books.filter { it.favorite }.take(12)
    val finished = books.filter { it.status == 2 }.take(12)
    val inProgress = books.filter { it.status == 1 && it.id != continueReading?.id }.take(12)
    val categories = books.mapNotNull { it.genre }.distinct().take(10)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TopAppBar(
                title = { Text("Smart Reader", style = MaterialTheme.typography.headlineMedium) },
                actions = {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Filled.Search, contentDescription = "Pesquisar")
                    }
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Filled.History, contentDescription = "Histórico")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Configurações")
                    }
                },
            )
        }

        // Importar
        item {
            FilledTonalButton(
                onClick = {
                    importLauncher.launch(arrayOf("*/*"))
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(
                    if (importStatus.running) "Importando…" else "  Importar arquivos",
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        if (books.isEmpty()) {
            item {
                EmptyLibrary(onImport = { importLauncher.launch(arrayOf("*/*")) })
            }
        }

        // Continuar lendo
        if (continueReading != null) {
            item {
                ContinueReadingCard(
                    book = continueReading,
                    coverFile = File(coversDir, "${continueReading.id}.jpg"),
                    onClick = { onContinueReading(continueReading) },
                )
            }
        }

        // Favoritos
        if (favorites.isNotEmpty()) {
            item { SectionTitle("Favoritos") }
            item {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(favorites, key = { it.id }) { book ->
                        BookGridCard(
                            book = book,
                            coverFile = File(coversDir, "${book.id}.jpg"),
                            onClick = { onOpenBook(book) },
                            modifier = Modifier.width(130.dp),
                        )
                    }
                }
            }
        }

        // Em andamento
        if (inProgress.isNotEmpty()) {
            item { SectionTitle("Em andamento") }
            item {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(inProgress, key = { it.id }) { book ->
                        BookGridCard(
                            book = book,
                            coverFile = File(coversDir, "${book.id}.jpg"),
                            onClick = { onOpenBook(book) },
                            modifier = Modifier.width(130.dp),
                        )
                    }
                }
            }
        }

        // Recentes
        if (recent.isNotEmpty()) {
            item { SectionTitle("Livros recentes") }
            item {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(recent, key = { "r${it.id}" }) { book ->
                        BookGridCard(
                            book = book,
                            coverFile = File(coversDir, "${book.id}.jpg"),
                            onClick = { onOpenBook(book) },
                            modifier = Modifier.width(130.dp),
                        )
                    }
                }
            }
        }

        // Categorias
        if (categories.isNotEmpty()) {
            item { SectionTitle("Categorias") }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { genre ->
                        FilledTonalButton(onClick = onOpenLibrary) {
                            Text(genre)
                        }
                    }
                }
            }
        }

        // Concluídos
        if (finished.isNotEmpty()) {
            item { SectionTitle("Concluídos") }
            item {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(finished, key = { "f${it.id}" }) { book ->
                        BookGridCard(
                            book = book,
                            coverFile = File(coversDir, "${book.id}.jpg"),
                            onClick = { onOpenBook(book) },
                            modifier = Modifier.width(130.dp),
                        )
                    }
                }
            }
        }

        // Atalhos
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(onClick = onOpenLibrary, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
                    Text("  Biblioteca")
                }
                FilledTonalButton(onClick = onOpenHistory, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.History, contentDescription = null)
                    Text("  Histórico")
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun ContinueReadingCard(book: BookEntity, coverFile: File, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCover(book = book, coverFile = coverFile, modifier = Modifier.width(52.dp).height(72.dp))
            Column(Modifier.weight(1f)) {
                Text("Continuar lendo", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary)
                Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                book.author?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LinearProgressIndicator(
                    progress = { book.progress },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(4.dp),
                )
                Text(
                    "${(book.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun EmptyLibrary(onImport: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Sua biblioteca está vazia", style = MaterialTheme.typography.titleMedium)
            Text(
                "Importe PDF, EPUB, DOCX, TXT e outros formatos para começar a ler.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onImport) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("  Importar arquivos")
            }
        }
    }
}
