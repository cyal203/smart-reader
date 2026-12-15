package com.smartreader.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.smartreader.app.navigation.AppNavGraph
import com.smartreader.app.ui.theme.SmartReaderTheme
import com.smartreader.app.update.UpdateChecker
import com.smartreader.app.update.UpdateDialog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Atividade única do aplicativo. Toda a interface é Jetpack Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Android 13+ (API 33): POST_NOTIFICATIONS é negada por padrão sem
        // pedido em runtime — sem ela a notificação da narração/música é
        // bloqueada (o serviço roda, mas o usuário não vê os controles).
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }

        // Verificação silenciosa de atualização (se habilitada nas configurações)
        lifecycleScope.launch {
            val app = application as SmartReaderApp
            app.container.settings.settings.first().let { s ->
                if (s.updateCheckEnabled) {
                    UpdateChecker.check()
                }
            }
        }

        setContent {
            SmartReaderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val updateState by UpdateChecker.state.collectAsStateWithLifecycle()
    var pendingUpdate by remember { mutableStateOf<com.smartreader.app.update.AppUpdate?>(null) }

    // Quando o download termina, abre o instalador do Android.
    DisposableEffect(Unit) {
        val receiver = UpdateChecker.registerInstallReceiver(context) { apk ->
            UpdateChecker.install(context, apk)
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    // Nova versão detectada na abertura → diálogo de atualização.
    LaunchedEffect(updateState.update) {
        val u = updateState.update
        if (u != null && pendingUpdate == null) pendingUpdate = u
    }

    pendingUpdate?.let { update ->
        UpdateDialog(
            update = update,
            onUpdate = {
                UpdateChecker.download(context, update)
                pendingUpdate = null
            },
            onDismiss = { pendingUpdate = null }
        )
    }

    AppNavGraph()
}
