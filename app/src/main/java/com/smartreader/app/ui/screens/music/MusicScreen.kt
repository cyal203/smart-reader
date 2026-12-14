package com.smartreader.app.ui.screens.music

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smartreader.app.audio.music.MusicService
import com.smartreader.app.ui.LibraryViewModel

/**
 * Música: toca/para a música ambiente, ajusta o volume padrão e
 * associa rapidamente áudios aos livros (um por título).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(vm: LibraryViewModel) {
    val context = LocalContext.current
    val playing by MusicService.playing.collectAsState()
    val nowTitle by MusicService.title.collectAsState()
    val settings by vm.settings.settings.collectAsState(
        initial = com.smartreader.app.data.prefs.SettingsDataStore.Settings()
    )
    val books by vm.books.collectAsState(initial = emptyList())
    val withMusic = books.filter { it.musicTrackUri != null }

    var volume by remember(settings.musicVolume) {
        mutableFloatStateOf(settings.musicVolume)
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Música") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { picker.launch(arrayOf("audio/*")) }) {
                Icon(Icons.Filled.Add, contentDescription = "Associar música")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Reprodução atual
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                            Text("Reprodução", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            if (playing) "Tocando: $nowTitle" else "Nenhuma música tocando",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(onClick = {
                                if (playing) MusicService.stop(context)
                            }) {
                                Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Parar")
                            }
                        }
                    }
                }
            }

            // Volume padrão
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Volume padrão da música: ${(volume * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Slider(
                            value = volume,
                            onValueChange = { volume = it },
                            onValueChangeFinished = { vm.setMusicVolume(volume) },
                            valueRange = 0f..1f,
                        )
                        Text(
                            "Cada livro pode ter seu próprio volume em Detalhes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Text(
                    "Livros com música ambiente (${withMusic.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (withMusic.isEmpty()) {
                item {
                    Text(
                        "Nenhum livro com música. Toque em + e escolha um áudio,\n" +
                            "ou associe em Detalhes do livro → Música ambiente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(withMusic, key = { it.id }) { book ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary)
                        Column(Modifier.weight(1f)) {
                            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                "Volume: ${((book.musicVolume ?: volume) * 100).toInt()}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = {
                            context.startForegroundService(
                                android.content.Intent(context, MusicService::class.java)
                                    .setAction(MusicService.ACTION_PLAY)
                                    .putExtra(MusicService.EXTRA_URI, book.musicTrackUri)
                                    .putExtra(MusicService.EXTRA_VOLUME, book.musicVolume ?: volume)
                                    .putExtra(MusicService.EXTRA_TITLE, book.title)
                            )
                        }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Tocar")
                        }
                        IconButton(onClick = { vm.setMusic(book.id, null, null) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remover")
                        }
                    }
                }
            }
        }
    }
}
