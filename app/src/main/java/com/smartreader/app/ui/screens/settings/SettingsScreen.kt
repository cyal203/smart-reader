package com.smartreader.app.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smartreader.app.ui.LibraryViewModel
import com.smartreader.app.update.UpdateChecker

/**
 * Configurações: tema, leitura, voz, áudio, biblioteca, atualizações,
 * Google Drive e backup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: LibraryViewModel,
    onBack: () -> Unit,
    onOpenDrive: () -> Unit,
) {
    val settings by vm.settings.settings.collectAsState(
        initial = com.smartreader.app.data.prefs.SettingsDataStore.Settings()
    )
    val context = LocalContext.current
    val updateState by UpdateChecker.state.collectAsState()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) vm.exportBackupTo(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vm.importBackupFrom(uri) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurações") },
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // ---- Aparência ----
            SectionTitle("Aparência")
            RowSetting("Tema do app") {
                CycleButton(
                    value = when (settings.themeMode) {
                        "light" -> "Claro"; "dark" -> "Escuro"; else -> "Sistema"
                    },
                    onNext = {
                        val next = when (settings.themeMode) {
                            "system" -> "light"; "light" -> "dark"; else -> "system"
                        }
                        vm.setSetting("themeMode", next)
                    },
                )
            }
            RowSetting("Tema do leitor") {
                CycleButton(
                    value = when (settings.readingTheme) {
                        "dark" -> "Escuro"; "sepia" -> "Sépia"; else -> "Claro"
                    },
                    onNext = {
                        val next = when (settings.readingTheme) {
                            "light" -> "dark"; "dark" -> "sepia"; else -> "light"
                        }
                        vm.setReadingTheme(next)
                    },
                )
            }

            // ---- Leitura ----
            SectionTitle("Leitura")
            SliderSetting(
                label = "Tamanho da fonte: ${settings.fontSizeSp}sp",
                value = settings.fontSizeSp.toFloat(),
                range = 12f..30f,
                onChange = { vm.setFontSize(it.toInt()) },
            )
            SliderSetting(
                label = "Espaçamento: %.1f".format(settings.lineSpacing),
                value = settings.lineSpacing,
                range = 1.0f..2.5f,
                onChange = { vm.setLineSpacing(it) },
            )
            SliderSetting(
                label = if (settings.brightness < 0) "Brilho: sistema"
                else "Brilho: ${(settings.brightness * 100).toInt()}%",
                value = if (settings.brightness < 0) 1f else settings.brightness,
                range = 0.05f..1f,
                onChange = { vm.setBrightness(it) },
                onReset = { vm.setBrightness(-1f) },
            )
            RowSetting("Manter tela ligada") {
                Switch(
                    checked = settings.keepScreenOn,
                    onCheckedChange = { vm.setKeepScreenOn(it) },
                )
            }

            // ---- Voz / Narração ----
            SectionTitle("Narração (voz)")
            SliderSetting(
                label = "Velocidade: %.1fx".format(settings.ttsSpeed),
                value = settings.ttsSpeed,
                range = 0.5f..3.0f,
                onChange = { vm.setTtsSpeed(it) },
            )
            SliderSetting(
                label = "Tom de voz: %.1f".format(settings.ttsPitch),
                value = settings.ttsPitch,
                range = 0.5f..2.0f,
                onChange = { vm.setSetting("ttsPitch", it) },
            )
            RowSetting("Pular numeração de página") {
                Switch(
                    checked = settings.ttsSkipPageNumbers,
                    onCheckedChange = { vm.setSetting("ttsSkipPageNumbers", it) },
                )
            }

            // ---- Áudio ----
            SectionTitle("Música ambiente")
            SliderSetting(
                label = "Volume padrão: ${(settings.musicVolume * 100).toInt()}%",
                value = settings.musicVolume,
                range = 0f..1f,
                onChange = { vm.setMusicVolume(it) },
            )
            RowSetting("Tocar música ao abrir leitor") {
                Switch(
                    checked = settings.musicEnabledByDefault,
                    onCheckedChange = { vm.setSetting("musicEnabledByDefault", it) },
                )
            }

            // ---- Biblioteca ----
            SectionTitle("Biblioteca")
            RowSetting("Visualização padrão") {
                CycleButton(
                    value = if (settings.libraryViewMode == "grid") "Grade" else "Lista",
                    onNext = {
                        vm.setViewMode(
                            if (settings.libraryViewMode == "grid") "list" else "grid"
                        )
                    },
                )
            }

            // ---- Nuvem ----
            SectionTitle("Nuvem e backup")
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Cloud, contentDescription = null)
                        Text("Google Drive")
                    }
                    TextButton(onClick = onOpenDrive) {
                        Text(if (settings.driveConnected) "Gerenciar" else "Conectar")
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Backup local (exportar dados)")
                    TextButton(onClick = { exportLauncher.launch("smart-reader-backup.json") }) { Text("Exportar") }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Restaurar backup")
                    TextButton(onClick = { importLauncher.launch(arrayOf("application/json")) }) { Text("Importar") }
                }
            }

            // ---- Atualizações ----
            SectionTitle("Atualizações")
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                        Column {
                            Text("Verificar atualizações")
                            Text(
                                updateState.message ?: "Busca no GitHub Releases",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(
                        onClick = { UpdateChecker.check(force = true) },
                        enabled = !updateState.checking,
                    ) { Text("Verificar") }
                }
                if (updateState.latestVersion != null) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Nova versão: ${updateState.latestVersion}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(
                            onClick = {
                                updateState.update?.let { UpdateChecker.download(context, it) }
                            }
                        ) { Text("Baixar") }
                    }
                }
            }
            RowSetting("Verificar atualizações ao abrir") {
                Switch(
                    checked = settings.updateCheckEnabled,
                    onCheckedChange = { vm.setSetting("updateCheckEnabled", it) },
                )
            }

            // ---- Sobre ----
            SectionTitle("Sobre")
            Text(
                "Smart Reader — leitor de livros e documentos.\n" +
                    "Versão ${com.smartreader.app.BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Seus arquivos ficam apenas no seu celular. Nenhum dado é enviado " +
                    "para servidores, exceto quando você usa o Google Drive.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun RowSetting(label: String, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        content()
    }
}

@Composable
private fun CycleButton(value: String, onNext: () -> Unit) {
    TextButton(onClick = onNext) { Text(value) }
}

@Composable
private fun SliderSetting(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onReset: (() -> Unit)? = null,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (onReset != null) {
                TextButton(onClick = onReset) { Text("Padrão") }
            }
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
