package com.smartreader.app.ui.screens.dynamic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.smartreader.app.audio.tts.TtsService
import com.smartreader.app.audio.tts.TtsSync
import com.smartreader.app.audio.music.MusicService
import com.smartreader.app.ui.LibraryViewModel

/**
 * LEITURA DINÂMICA: narração em voz alta com destaque da frase/palavra
 * atual sincronizado em tempo real (TtsSync), controles de narração,
 * velocidade e música ambiente.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicReadingScreen(
    vm: LibraryViewModel,
    bookId: Long,
    onBack: () -> Unit,
) {
    val book by vm.library.observeById(bookId).collectAsState(initial = null)
    val sync by TtsSync.state.collectAsState()
    val ttsPlaying by TtsService.playing.collectAsState()
    val musicPlaying by MusicService.playing.collectAsState()
    val settings by vm.settings.settings.collectAsState(
        initial = com.smartreader.app.data.prefs.SettingsDataStore.Settings()
    )
    val context = LocalContext.current

    val state = sync?.takeIf { it.bookId == bookId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Leitura dinâmica") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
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
            Text(
                book?.title ?: "",
                style = MaterialTheme.typography.headlineSmall,
            )

            // Texto sincronizado
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary)
                        Text(
                            when {
                                state == null -> "Narração parada"
                                state.isSpeaking -> "Narrando…"
                                else -> "Pausado"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    val sentence = state?.sentenceText
                    if (!sentence.isNullOrBlank()) {
                        val annotated = buildAnnotatedString {
                            val ws = state.wordStart
                            val we = state.wordEnd
                            if (ws in 0 until sentence.length && we > ws && we <= sentence.length) {
                                append(sentence.substring(0, ws))
                                withStyle(
                                    SpanStyle(
                                        background = Color(0x66F5B942),
                                        fontWeight = FontWeight.Bold,
                                    )
                                ) { append(sentence.substring(ws, we)) }
                                if (we < sentence.length) append(sentence.substring(we))
                            } else {
                                append(sentence)
                            }
                        }
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                lineHeight = MaterialTheme.typography.headlineSmall.lineHeight,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            "Toque em ▶ para começar a narração. O texto da frase atual aparecerá aqui, " +
                                "com a palavra sendo falada em destaque.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (state != null && state.mode == "pdf") {
                        Text(
                            "Página ${state.pageIndex + 1} (texto extraído por OCR)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (state != null) {
                        Text(
                            "Capítulo ${state.chapterIndex + 1} • Parágrafo ${state.paragraphIndex + 1}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Controles da narração
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Narração", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalIconButton(onClick = {
                            context.startService(
                                android.content.Intent(context, TtsService::class.java)
                                    .setAction(TtsService.ACTION_PREV)
                            )
                        }) { Icon(Icons.Filled.SkipPrevious, contentDescription = "Anterior") }

                        FilledTonalIconButton(onClick = {
                            if (ttsPlaying) TtsService.pause(context) else TtsService.resume(context)
                        }) {
                            Icon(
                                if (ttsPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (ttsPlaying) "Pausar" else "Retomar",
                            )
                        }

                        FilledTonalIconButton(onClick = {
                            context.startService(
                                android.content.Intent(context, TtsService::class.java)
                                    .setAction(TtsService.ACTION_NEXT)
                            )
                        }) { Icon(Icons.Filled.SkipNext, contentDescription = "Próxima") }

                        FilledTonalIconButton(onClick = { TtsService.stop(context) }) {
                            Icon(Icons.Filled.Stop, contentDescription = "Parar")
                        }
                    }

                    var speed = state?.speed ?: settings.ttsSpeed
                    Text("Velocidade: %.1fx".format(speed),
                        style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = speed,
                        onValueChange = { v ->
                            speed = v
                            vm.setTtsSpeed(v)
                        },
                        valueRange = 0.5f..3.0f,
                    )
                }
            }

            // Música ambiente
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Música ambiente", style = MaterialTheme.typography.titleMedium)
                    if (book?.musicTrackUri == null) {
                        Text(
                            "Nenhuma música associada a este livro. Escolha em Detalhes → Música ambiente.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalIconButton(onClick = {
                                if (musicPlaying) MusicService.stop(context)
                                else book?.let {
                                    context.startForegroundService(
                                        android.content.Intent(context, MusicService::class.java)
                                            .setAction(MusicService.ACTION_PLAY)
                                            .putExtra(MusicService.EXTRA_URI, it.musicTrackUri)
                                            .putExtra(
                                                MusicService.EXTRA_VOLUME,
                                                it.musicVolume ?: settings.musicVolume,
                                            )
                                            .putExtra(MusicService.EXTRA_TITLE, it.title)
                                    )
                                }
                            }) {
                                Icon(
                                    if (musicPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Música",
                                )
                            }
                            Text(
                                if (musicPlaying) "Tocando ao fundo" else "Música parada",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            }

            Text(
                "A leitura dinâmica funciona com qualquer formato de texto e com PDFs " +
                    "(via OCR). A velocidade pode ser ajustada por livro em Detalhes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
