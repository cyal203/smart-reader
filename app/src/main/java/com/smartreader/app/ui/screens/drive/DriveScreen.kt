package com.smartreader.app.ui.screens.drive

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smartreader.app.ui.LibraryViewModel

/**
 * Google Drive: conectar conta, listar arquivos de leitura na nuvem e
 * importá-los para a biblioteca (download via API REST + importação SAF).
 *
 * Requer OAuth Client ID configurado (ver docs/INSTALACAO.md).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveScreen(vm: LibraryViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.settings.collectAsState(
        initial = com.smartreader.app.data.prefs.SettingsDataStore.Settings()
    )
    val driveState by vm.driveState.collectAsState()

    LaunchedEffect(Unit) { vm.refreshDriveFiles() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Google Drive") },
                actions = {
                    IconButton(onClick = { vm.refreshDriveFiles() }, enabled = settings.driveConnected) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Atualizar")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Conexão
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Cloud, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                            Text("Conta Google", style = MaterialTheme.typography.titleMedium)
                        }
                        if (settings.driveConnected) {
                            Text(
                                "Conectado. Seus arquivos do Drive aparecem abaixo.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.driveDisconnect() }) { Text("Desconectar") }
                                Button(onClick = { vm.driveSyncNow() }) {
                                    Icon(Icons.Filled.CloudDownload, contentDescription = null)
                                    Text("  Sincronizar")
                                }
                            }
                            if (driveState.syncing) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    driveState.message ?: "Sincronizando…",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        } else {
                            Text(
                                "Conecte sua conta para importar livros diretamente da nuvem.\n" +
                                    "É necessário informar o OAuth Client ID do Google Cloud " +
                                    "(instruções em docs/INSTALACAO.md).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.driveSignIn(context) }) {
                                    Icon(Icons.Filled.Link, contentDescription = null)
                                    Text("  Conectar")
                                }
                            }
                        }
                        driveState.error?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // Lista de arquivos
            if (settings.driveConnected && driveState.files.isNotEmpty()) {
                item {
                    Text(
                        "Arquivos de leitura no Drive (${driveState.files.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(driveState.files) { file ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                Text(
                                    "${file.extension.uppercase()} • ${(file.size / 1024)} KB",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { vm.driveDownload(file, context) },
                                enabled = !driveState.syncing,
                            ) { Text("Importar") }
                        }
                    }
                }
            }

            if (settings.driveConnected && driveState.files.isEmpty() && !driveState.syncing) {
                item {
                    Text(
                        "Nenhum arquivo de leitura encontrado no Drive. " +
                            "Coloque PDFs, EPUBs ou DOCXs na sua conta e toque em Sincronizar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
