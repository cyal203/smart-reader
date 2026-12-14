package com.smartreader.app.ui.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.ui.LibraryViewModel
import com.smartreader.app.ui.components.BookCover
import com.smartreader.app.ui.components.formatDate
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Histórico de leitura: eventos por livro (abrir, página, narração,
 * música) com marcação de tempo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    vm: LibraryViewModel,
    onOpenBook: (BookEntity) -> Unit,
    onBack: () -> Unit,
) {
    val events by vm.history.collectAsState(initial = emptyList())
    val books by vm.books.collectAsState(initial = emptyList())
    val coversDir = remember { File(vm.library.appContext.filesDir, "covers") }
    val bookById = remember(books) { books.associateBy { it.id } }
    val timeFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Histórico") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { padding ->
        if (events.isEmpty()) {
            Text(
                "Nenhuma atividade registrada ainda. Abra um livro para começar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(padding).padding(24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(events, key = { it.id }) { event ->
                    val book = bookById[event.bookId]
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { book?.let(onOpenBook) },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (book != null) {
                                BookCover(
                                    book = book,
                                    coverFile = File(coversDir, "${book.id}.jpg"),
                                    modifier = Modifier.width(36.dp),
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    book?.title ?: "Livro removido",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                )
                                Text(
                                    eventLabel(event.type) + (event.detail?.let {
                                        " • ${it.take(40)}"
                                    } ?: ""),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            Text(
                                timeFormat.format(Date(event.createdAt)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (book != null && book.progress in 0.01f..0.999f) {
                            LinearProgressIndicator(
                                progress = { book.progress },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun eventLabel(type: String): String = when (type) {
    "OPEN" -> "Abriu o livro"
    "PROGRESS" -> "Atualizou o progresso"
    "FINISH" -> "Concluiu a leitura"
    "TTS" -> "Ouviu a narração"
    "MUSIC" -> "Música ambiente"
    "IMPORT" -> "Importou"
    "DELETE" -> "Excluiu"
    else -> type
}
