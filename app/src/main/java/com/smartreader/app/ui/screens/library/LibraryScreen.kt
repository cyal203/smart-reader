package com.smartreader.app.ui.screens.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.ui.LibraryViewModel
import com.smartreader.app.ui.components.BookGridCard
import com.smartreader.app.ui.components.BookListRow
import kotlinx.coroutines.flow.Flow
import java.io.File

private enum class LibraryFilter(val label: String) {
    ALL("Todos"), FAVORITES("Favoritos"), IN_PROGRESS("Em andamento"), FINISHED("Concluídos")
}

/**
 * Biblioteca: pesquisa por título/autor, filtros, ordenação, grade ou lista,
 * identificação de duplicados (bloqueada na importação) e importação via SAF.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    vm: LibraryViewModel,
    onOpenBook: (BookEntity) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    var sortMenu by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf("recent") }
    var viewModeValue by remember { mutableStateOf("grid") }

    // Ajusta view/sort vindos das configurações uma única vez
    val settings by vm.settings.settings.collectAsState(initial = null)
    LaunchedEffect(settings) {
        settings?.let {
            viewModeValue = it.libraryViewMode
            sort = it.librarySort
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> vm.importUris(uris) }

    val importStatus by vm.importStatus.collectAsState()

    // Fonte de dados: pesquisa ou lista completa
    val booksFlow: Flow<List<BookEntity>> = if (query.isBlank()) vm.books else vm.search(query)
    val allBooks by booksFlow.collectAsState(initial = emptyList())

    val filtered = when (filter) {
        LibraryFilter.ALL -> allBooks
        LibraryFilter.FAVORITES -> allBooks.filter { it.favorite }
        LibraryFilter.IN_PROGRESS -> allBooks.filter { it.status == 1 }
        LibraryFilter.FINISHED -> allBooks.filter { it.status == 2 }
    }
    val sorted = when (sort) {
        "title" -> filtered.sortedBy { it.title.lowercase() }
        "author" -> filtered.sortedBy { (it.author ?: "\uFFFF").lowercase() }
        "added" -> filtered.sortedByDescending { it.dateAdded }
        else -> filtered.sortedByDescending { it.lastReadAt ?: it.dateAdded }
    }

    val coversDir = remember { File(vm.library.appContext.filesDir, "covers") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Biblioteca") },
                actions = {
                    IconButton(onClick = { sortMenu = !sortMenu }) {
                        Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = "Ordenar")
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        DropdownMenuItem(text = { Text("Última leitura") },
                            onClick = { sort = "recent"; sortMenu = false; vm.setSort("recent") })
                        DropdownMenuItem(text = { Text("Título") },
                            onClick = { sort = "title"; sortMenu = false; vm.setSort("title") })
                        DropdownMenuItem(text = { Text("Autor") },
                            onClick = { sort = "author"; sortMenu = false; vm.setSort("author") })
                        DropdownMenuItem(text = { Text("Data de importação") },
                            onClick = { sort = "added"; sortMenu = false; vm.setSort("added") })
                    }
                    IconButton(onClick = {
                        viewModeValue = if (viewModeValue == "grid") "list" else "grid"
                        vm.setViewMode(viewModeValue)
                    }) {
                        Icon(
                            if (viewModeValue == "grid") Icons.AutoMirrored.Filled.ViewList
                            else Icons.Filled.GridView,
                            contentDescription = "Alternar visualização",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                Icon(Icons.Filled.Add, contentDescription = "Importar arquivos")
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = { Text("Pesquisar por título ou autor") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Limpar")
                        }
                    }
                },
                singleLine = true,
            )

            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    // Sem scroll o chip "Concluídos" era espremido na borda
                    // e o texto quebrava letra por letra na vertical.
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                    )
                }
            }

            if (importStatus.message != null) {
                Text(
                    text = importStatus.message ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            if (sorted.isEmpty()) {
                Text(
                    text = if (query.isBlank()) "Nenhum livro encontrado. Toque em + para importar."
                    else "Nada corresponde a “$query”.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            } else if (viewModeValue == "grid") {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(sorted, key = { it.id }) { book ->
                        BookGridCard(
                            book = book,
                            coverFile = File(coversDir, "${book.id}.jpg"),
                            onClick = { onOpenBook(book) },
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(sorted, key = { it.id }) { book ->
                        BookListRow(
                            book = book,
                            coverFile = File(coversDir, "${book.id}.jpg"),
                            onClick = { onOpenBook(book) },
                        )
                    }
                }
            }
        }
    }
}
