package com.smartreader.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Verificador de atualizações via GitHub Releases.
 *
 * Consulta a API pública do GitHub, compara com a versão instalada
 * (semver) e baixa o APK para instalação via FileProvider — respeitando
 * o mecanismo de instalação do Android (o usuário confirma a instalação).
 */
object UpdateChecker {

    data class State(
        val checking: Boolean = false,
        val latestVersion: String? = null,
        val apkUrl: String? = null,
        val message: String? = null,
        val updateAvailable: Boolean = false,
        val downloadedFile: File? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(Dispatchers.IO)

    /** Verifica releases em `owner/repo`. */
    fun check(context: Context, force: Boolean = false) {
        val repo = com.smartreader.app.BuildConfig.UPDATE_REPO
        scope.launch {
            _state.value = _state.value.copy(checking = true, message = null)
            try {
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$repo/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        _state.value = _state.value.copy(
                            checking = false,
                            message = "Sem resposta do GitHub (${resp.code})",
                        )
                        return@launch
                    }
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    val tag = json.optString("tag_name").removePrefix("v")
                    val assets = json.optJSONArray("assets")
                    var apkUrl: String? = null
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val a = assets.getJSONObject(i)
                            if (a.optString("name").endsWith(".apk")) {
                                apkUrl = a.optString("browser_download_url")
                                break
                            }
                        }
                    }
                    val current = com.smartreader.app.BuildConfig.VERSION_NAME
                    val available = isNewer(tag, current)
                    _state.value = State(
                        checking = false,
                        latestVersion = tag.ifBlank { null },
                        apkUrl = apkUrl,
                        updateAvailable = available && apkUrl != null,
                        message = when {
                            tag.isBlank() -> "Nenhuma versão publicada"
                            available -> "Atualização disponível: v$tag"
                            else -> "Você está na última versão (v$current)"
                        },
                    )
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    checking = false,
                    message = "Falha na verificação: ${e.message}",
                )
            }
        }
    }

    /** Compara versões semver ("1.2.3"). Retorna true se `latest` > `current`. */
    fun isNewer(latest: String, current: String): Boolean {
        if (latest.isBlank() || current.isBlank()) return false
        val l = latest.split('.', '-').map { it.toIntOrNull() ?: 0 }
        val c = current.split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(l.size, c.size)) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv != cv) return lv > cv
        }
        return false
    }

    /** Baixa o APK e dispara a instalação (confirmação do usuário). */
    fun downloadAndInstall(context: Context) {
        val url = _state.value.apkUrl ?: return
        scope.launch {
            _state.value = _state.value.copy(checking = true, message = "Baixando atualização…")
            try {
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                    val target = File(dir, "smart-reader-update.apk")
                    val req = Request.Builder().url(url).build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        resp.body?.byteStream()?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                    target
                }
                _state.value = _state.value.copy(
                    checking = false,
                    downloadedFile = file,
                    message = "Download concluído. Instalação iniciada…",
                )
                installApk(context, file)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    checking = false,
                    message = "Falha no download: ${e.message}",
                )
            }
        }
    }

    private fun installApk(context: Context, file: File) {
        val uri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
        } else {
            Uri.fromFile(file)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
