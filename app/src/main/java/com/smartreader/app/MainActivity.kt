package com.smartreader.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.smartreader.app.navigation.AppNavGraph
import com.smartreader.app.ui.theme.SmartReaderTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Atividade única do aplicativo. Toda a interface é Jetpack Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Verificação silenciosa de atualização (se habilitada nas configurações)
        lifecycleScope.launch {
            val app = application as SmartReaderApp
            app.container.settings.settings.first().let { s ->
                if (s.updateCheckEnabled) {
                    com.smartreader.app.update.UpdateChecker.check(this@MainActivity)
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
    AppNavGraph()
}
