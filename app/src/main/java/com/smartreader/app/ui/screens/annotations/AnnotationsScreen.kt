package com.smartreader.app.ui.screens.annotations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Note
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartreader.app.ui.LibraryViewModel
import com.smartreader.app.ui.components.formatDate

/**
 * Tela de anotações do livro: marca-páginas, destaques (marca-texto) e notas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationsScreen(
    vm: LibraryViewModel,
    bookId: Long,
    onBack: () -> Unit,
) {
    val bookmarks by vm.bookmarksFor(bookId).collectAsState(initial = emptyList())
    val annotations by vm.annotationsFor(bookId).collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Marca-páginas e anotações") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (bookmarks.isEmpty() && annotations.isEmpty()) {
                item {
                    Text(
                    "Nenhuma marca ou anotação ainda. Toque em um parágrafo no leitor para destacar ou anotar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (bookmarks.isNotEmpty()) {
                item {
                    Text("Marca-páginas", style = MaterialTheme.typography.titleMedium)
                }
                items(bookmarks, key = { "b${it.id}" }) { bookmark ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Bookmark, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Posição: ${bookmark.positionKey} • ${formatDate(bookmark.createdAt)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { vm.deleteBookmark(bookmark) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Excluir")
                            }
                        }
                    }
                }
            }

            if (annotations.isNotEmpty()) {
                item {
                    Text("Anotações e destaques", style = MaterialTheme.typography.titleMedium)
                }
                items(annotations, key = { "a${it.id}" }) { annotation ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                if (annotation.type == "NOTE") Icons.Filled.Note
                                else Icons.Filled.Highlight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "“${annotation.selectedText.take(200)}${if (annotation.selectedText.length > 200) "…" else ""}”",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (!annotation.note.isNullOrBlank()) {
                                    Text(
                                        "Nota: ${annotation.note}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    formatDate(annotation.createdAt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { vm.deleteAnnotation(annotation) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Excluir")
                            }
                        }
                    }
                }
            }
        }
    }
}
