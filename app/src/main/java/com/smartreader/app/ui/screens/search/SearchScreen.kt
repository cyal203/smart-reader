package com.smartreader.app.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.ui.ContentHit
import com.smartreader.app.ui.LibraryViewModel
import kotlinx.coroutines.delay

/**
 * Pesquisa global: título, autor e conteúdo dos livros importados
 * (metadados + texto extraído).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    vm: LibraryViewModel,
    onOpenBook: (BookEntity) -> Unit,
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val results by (if (query.isBlank()) vm.books else vm.search(query))
        .collectAsState(initial = emptyList())

    // Busca em conteúdo: roda fora da UI com debounce (não trava a tela)
    val contentHits by produceState<List<ContentHit>>(
        initialValue = emptyList(),
        query,
    ) {
        if (query.isBlank()) {
            value = emptyList()
            return@produceState
        }
        delay(300) // debounce: espera o usuário parar de digitar
        value = vm.searchContent(query)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pesquisar") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                placeholder = { Text("Título, autor ou palavra do conteúdo") },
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

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (results.isNotEmpty()) {
                    item {
                        Text(
                            "Livros (${results.size})",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(results, key = { "m${it.id}" }) { book ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenBook(book) },
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(book.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    book.author ?: "Autor desconhecido",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (contentHits.isNotEmpty()) {
                    item {
                        Text(
                            "No conteúdo (${contentHits.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    items(contentHits) { hit ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenBook(hit.book) },
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    hit.book.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    "…${hit.snippet}…",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }

                if (query.isNotBlank() && results.isEmpty() && contentHits.isEmpty()) {
                    item {
                        Text(
                            "Nada encontrado para “$query”.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
