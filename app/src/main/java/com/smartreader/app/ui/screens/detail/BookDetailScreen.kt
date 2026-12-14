package com.smartreader.app.ui.screens.detail

import android.content.Context
import android.content.Intent
import android.content.UriPermission
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smartreader.app.audio.music.InternetMusicSearch
import com.smartreader.app.audio.music.OnlineTrack
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.domain.format.Format
import com.smartreader.app.ui.LibraryViewModel
import com.smartreader.app.ui.components.BookCover
import com.smartreader.app.ui.components.formatDate
import java.io.File
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Página individual do livro: informações, progresso, configurações de
 * áudio (música ambiente por título), personalização e ações.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    vm: LibraryViewModel,
    bookId: Long,
    onBack: () -> Unit,
    onOpenReader: (BookEntity) -> Unit,
    onOpenAnnotations: (Long) -> Unit,
) {
    val book by vm.library.observeById(bookId).collectAsState(initial = null)
    val context = LocalContext.current
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showCollection by remember { mutableStateOf(false) }

    val musicLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vm.attachMusic(bookId, uri) }

    // Busca de trilha com licença livre na Internet Archive
    val scope = rememberCoroutineScope()
    var searchingOnline by remember { mutableStateOf(false) }
    var onlineSearched by remember { mutableStateOf(false) }
    var onlineResults by remember { mutableStateOf<List<OnlineTrack>>(emptyList()) }
    var pickingTrack by remember { mutableStateOf<String?>(null) }
    var pickFailed by remember { mutableStateOf(false) }

    // Seletor de imagem para definir a capa do livro
    val coverLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) vm.pickCover(bookId, uri) }

    val importStatus by vm.importStatus.collectAsState()
    // Some com o feedback da capa depois de alguns segundos
    LaunchedEffect(importStatus.message, importStatus.running) {
        if (importStatus.message != null && !importStatus.running) {
            kotlinx.coroutines.delay(4000)
            vm.consumeImportStatus()
        }
    }

    val current = book ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalhes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = { showEdit = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Editar informações")
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Excluir")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Cabeçalho
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                BookCover(
                    book = current,
                    coverFile = File(vm.library.appContext.filesDir, "covers/${current.id}.jpg"),
                    modifier = Modifier.width(110.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(current.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        current.author ?: "Autor desconhecido",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${current.format} • Importado em ${formatDate(current.dateAdded)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (current.pageCount != null) {
                        Text("${current.pageCount} páginas", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (current.wordCount > 0) {
                        Text(
                            String.format(Locale("pt", "BR"), "%.1f mil palavras", current.wordCount / 1000.0),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            // Capa: buscar automaticamente na web ou escolher uma imagem
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { vm.fetchOnlineCover(current) },
                    modifier = Modifier.weight(1f),
                    enabled = importStatus.running.not(),
                ) {
                    Icon(
                        Icons.Filled.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.width(18.dp),
                    )
                    Text("  Buscar capa")
                }
                OutlinedButton(
                    onClick = { coverLauncher.launch("image/*") },
                    modifier = Modifier.weight(1f),
                    enabled = importStatus.running.not(),
                ) {
                    Icon(
                        Icons.Filled.Image,
                        contentDescription = null,
                        modifier = Modifier.width(18.dp),
                    )
                    Text("  Escolher imagem")
                }
            }
            if (importStatus.message != null) {
                Text(
                    importStatus.message!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // Progresso
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            when (current.status) {
                                2 -> "Concluído"
                                1 -> "Em andamento"
                                else -> "Não iniciado"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text("${(current.progress * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
                    }
                    LinearProgressIndicator(progress = { current.progress }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onOpenReader(current) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text(
                            "  " + if (current.status == 0) "Começar a ler" else "Continuar lendo",
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { vm.setFavorite(current, !current.favorite) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                if (current.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                            )
                            Text(if (current.favorite) "  Favorito" else "  Favoritar")
                        }
                        OutlinedButton(
                            onClick = { showCollection = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Coleções")
                        }
                    }
                    TextButton(onClick = { onOpenAnnotations(bookId) }) {
                        Text("Anotações e marca-textos")
                    }
                }
            }

            // Música ambiente deste livro
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null)
                        Text("Música ambiente", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        if (current.musicTrackUri != null) "Música selecionada para este título"
                        else "Nenhuma música associada. Escolha um arquivo de áudio do celular.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MusicVolumeSlider(book = current, vm = vm)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { musicLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (current.musicTrackUri == null) "Selecionar música" else "Trocar música")
                        }
                        if (current.musicTrackUri != null) {
                            OutlinedButton(onClick = { vm.setMusic(bookId, null, null) }) {
                                Text("Remover")
                            }
                        }
                    }

                    // Trilha da internet com licença livre (Creative Commons /
                    // domínio público) — nada de música com direitos autorais.
                    OutlinedButton(
                        onClick = {
                            searchingOnline = true
                            onlineSearched = false
                            pickFailed = false
                            onlineResults = emptyList()
                            scope.launch {
                                onlineResults = InternetMusicSearch.search(current.title)
                                searchingOnline = false
                                onlineSearched = true
                            }
                        },
                        enabled = !searchingOnline && pickingTrack == null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null)
                        Text("  Buscar trilha na internet (CC/domínio público)")
                    }
                    if (searchingOnline) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.width(18.dp))
                            Text(
                                "Buscando trilhas com licença livre…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    onlineResults.forEach { track ->
                        val picking = pickingTrack == track.identifier
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = pickingTrack == null) {
                                    pickingTrack = track.identifier
                                    pickFailed = false
                                    scope.launch {
                                        val url = InternetMusicSearch.streamUrl(track.identifier)
                                        if (url != null) {
                                            vm.setMusic(
                                                bookId, url,
                                                current.musicVolume ?: 0.5f,
                                            )
                                            onlineResults = emptyList()
                                        } else {
                                            // Item sem mp3 reproduzível: mantém a
                                            // lista para escolher outra trilha.
                                            pickFailed = true
                                        }
                                        pickingTrack = null
                                    }
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (picking) {
                                CircularProgressIndicator(modifier = Modifier.width(16.dp))
                            } else {
                                Icon(
                                    Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    modifier = Modifier.width(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                )
                                Text(
                                    listOfNotNull(track.creator, track.license)
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (onlineResults.isEmpty() && !searchingOnline &&
                        pickingTrack == null && onlineSearched
                    ) {
                        Text(
                            "Nenhuma trilha com licença livre encontrada para este título.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (pickFailed) {
                        Text(
                            "Este item não tem arquivo de áudio reproduzível — tente outro.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // Narração deste livro
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null)
                        Text("Narração", style = MaterialTheme.typography.titleMedium)
                    }
                    val speed = current.ttsSpeed ?: 1.0f
                    Text(
                        "Velocidade desta leitura: %.1fx".format(speed),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Slider(
                        value = speed,
                        onValueChange = { vm.setBookSpeed(bookId, it) },
                        valueRange = 0.5f..3.0f,
                    )
                    FilledTonalButton(
                        onClick = { vm.setDynamicReading(bookId, !current.dynamicReading) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null)
                        Text(if (current.dynamicReading) "  Leitura dinâmica: ativada" else "  Leitura dinâmica: desativada")
                    }
                }
            }

            // Metadados
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Informações", style = MaterialTheme.typography.titleMedium)
                    InfoRow("Título", current.title)
                    InfoRow("Autor", current.author ?: "—")
                    InfoRow("Gênero", current.genre ?: "—")
                    InfoRow("Categoria", current.category ?: "—")
                    InfoRow("Formato", current.format)
                    InfoRow("Arquivo original", current.originalName)
                    InfoRow("Última leitura", formatDate(current.lastReadAt))
                    InfoRow("Concluído em", formatDate(current.finishedAt))
                }
            }
        }
    }

    if (showEdit) {
        EditDialog(
            book = current,
            onDismiss = { showEdit = false },
            onSave = { t, a, g, c ->
                vm.rename(bookId, t, a, g, c)
                showEdit = false
            },
        )
    }

    if (showCollection) {
        CollectionDialog(
            vm = vm,
            bookId = bookId,
            onDismiss = { showCollection = false },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Excluir livro?") },
            text = { Text("“${current.title}” será removido da biblioteca (o arquivo original no celular não é alterado).") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    vm.delete(current) { onBack() }
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(130.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun MusicVolumeSlider(book: BookEntity, vm: LibraryViewModel) {
    var volume by remember(book.id, book.musicVolume) {
        mutableFloatStateOf(book.musicVolume ?: 0.5f)
    }
    Column {
        Text(
            "Volume da música: ${(volume * 100).toInt()}%",
            style = MaterialTheme.typography.bodyMedium,
        )
        Slider(
            value = volume,
            onValueChange = { volume = it },
            onValueChangeFinished = {
                vm.setMusic(book.id, book.musicTrackUri, volume)
            },
            valueRange = 0f..1f,
        )
    }
}

@Composable
private fun EditDialog(
    book: BookEntity,
    onDismiss: () -> Unit,
    onSave: (title: String, author: String?, genre: String?, category: String?) -> Unit,
) {
    var title by remember { mutableStateOf(book.title) }
    var author by remember { mutableStateOf(book.author ?: "") }
    var genre by remember { mutableStateOf(book.genre ?: "") }
    var category by remember { mutableStateOf(book.category ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar informações") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Título") }, singleLine = true)
                OutlinedTextField(author, { author = it }, label = { Text("Autor") }, singleLine = true)
                OutlinedTextField(genre, { genre = it }, label = { Text("Gênero") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Categoria") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    title,
                    author.ifBlank { null },
                    genre.ifBlank { null },
                    category.ifBlank { null },
                )
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun CollectionDialog(
    vm: LibraryViewModel,
    bookId: Long,
    onDismiss: () -> Unit,
) {
    val collections by vm.collections.collectAsState(initial = emptyList())
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Coleções") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (collections.isEmpty()) {
                    Text("Nenhuma coleção criada ainda.",
                        style = MaterialTheme.typography.bodyMedium)
                }
                collections.forEach { collection ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(collection.name, modifier = Modifier.weight(1f))
                        TextButton(onClick = { vm.toggleCollection(collection.id, bookId) }) {
                            Text("Alternar")
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        newName, { newName = it },
                        label = { Text("Nova coleção") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = {
                        if (newName.isNotBlank()) {
                            vm.createCollection(newName.trim())
                            newName = ""
                        }
                    }) { Text("Criar") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

/** Abre o leitor adequado ao formato do livro. */
fun readerRouteFor(book: BookEntity): String = when (Format.valueOf(book.format)) {
    Format.PDF -> "reader/pdf/${book.id}"
    Format.PPT, Format.PPTX, Format.XLS, Format.XLSX -> "viewer/${book.id}"
    else -> "reader/text/${book.id}"
}
