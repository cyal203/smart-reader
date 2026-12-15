package com.smartreader.app.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
 * Nova versão encontrada no GitHub Releases.
 *
 * O CI publica uma Release a cada tag `v*` com o APK anexado; aqui apenas
 * comparamos o versionName publicado com o instalado.
 */
data class AppUpdate(
    val versionName: String,
    val notes: String,
    val apkUrl: String,
)

/**
 * Resultado detalhado da verificação — distingue "sem atualização" de
 * "não consegui verificar" (importante para o botão de busca manual).
 */
sealed class UpdateCheck {
    data class Available(val update: AppUpdate) : UpdateCheck()
    object UpToDate : UpdateCheck()
    data class Failed(val message: String) : UpdateCheck()
}

/**
 * Consulta o GitHub Releases e, se houver versão mais nova, devolve a
 * atualização para baixar/instalar.
 *
 * Estratégia em duas etapas (igual ao App Amigo Secreto):
 *  1. API JSON do GitHub (mais simples) — tem limite de 60 req/hora por IP;
 *  2. Feed Atom `releases.atom` como fallback (sem esse limite), para não
 *     depender da cota quando vários celulares usam a mesma rede.
 *
 * O download usa o DownloadManager do Android (sobrevive à morte do app e
 * aparece na barra de notificações); ao terminar, um BroadcastReceiver abre
 * o instalador do sistema — que pede a confirmação do usuário.
 */
object UpdateChecker {

    data class State(
        val checking: Boolean = false,
        val latestVersion: String? = null,
        val message: String? = null,
        val updateAvailable: Boolean = false,
        val update: AppUpdate? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(Dispatchers.IO)

    /** Verifica releases em `owner/repo` e atualiza o [state]. */
    fun check(force: Boolean = false) {
        val repo = com.smartreader.app.BuildConfig.UPDATE_REPO
        if (repo.isBlank()) {
            _state.value = State(
                checking = false,
                message = "Nenhum canal de atualização configurado.",
            )
            return
        }
        scope.launch {
            _state.value = _state.value.copy(checking = true, message = null)
            when (val result = checkDetailed(repo)) {
                is UpdateCheck.Available -> {
                    val u = result.update
                    _state.value = State(
                        checking = false,
                        latestVersion = u.versionName,
                        message = "Atualização disponível: v${u.versionName}",
                        updateAvailable = true,
                        update = u,
                    )
                }
                UpdateCheck.UpToDate -> {
                    _state.value = State(
                        checking = false,
                        latestVersion = null,
                        message = "Você está na última versão " +
                            "(v${com.smartreader.app.BuildConfig.VERSION_NAME})",
                        updateAvailable = false,
                    )
                }
                is UpdateCheck.Failed -> {
                    _state.value = _state.value.copy(
                        checking = false,
                        message = result.message,
                    )
                }
            }
        }
    }

    /** Versão detalhada (usada pelo check acima). */
    private suspend fun checkDetailed(repo: String): UpdateCheck =
        withContext(Dispatchers.IO) {
            // ---------------------------------------------------- 1) API JSON
            val apiResult = try {
                val request = Request.Builder()
                    .url("https://api.github.com/repos/$repo/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SmartReader-App")
                    .build()

                client.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val body = response.body?.string()
                                ?: return@withContext UpdateCheck.Failed("Resposta vazia do GitHub.")
                            val json = JSONObject(body)
                            val tag = json.optString("tag_name").trim().trimStart('v')
                            val apk = apkUrl(json)
                            when {
                                tag.isBlank() -> UpdateCheck.Failed("Nenhuma versão publicada ainda.")
                                apk == null -> UpdateCheck.Failed("A última Release não tem APK anexado.")
                                else -> {
                                    val update = AppUpdate(
                                        versionName = tag,
                                        notes = json.optString("body").take(600),
                                        apkUrl = apk,
                                    )
                                    if (isNewer(tag, com.smartreader.app.BuildConfig.VERSION_NAME)) {
                                        UpdateCheck.Available(update)
                                    } else UpdateCheck.UpToDate
                                }
                            }
                        }
                        // 403/429 = cota da API esgotada: usa o fallback abaixo.
                        response.code == 403 || response.code == 429 -> null
                        else -> UpdateCheck.Failed("GitHub respondeu HTTP ${response.code}.")
                    }
                }
            } catch (_: Exception) {
                null // sem rede neste endpoint — tenta o feed Atom
            }
            if (apiResult != null) return@withContext apiResult

            // ------------------------------------------------- 2) feed Atom
            try {
                val request = Request.Builder()
                    .url("https://github.com/$repo/releases.atom")
                    .header("User-Agent", "SmartReader-App")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext UpdateCheck.Failed(
                            "Sem resposta do GitHub (HTTP ${response.code})."
                        )
                    }
                    val xml = response.body?.string()
                        ?: return@withContext UpdateCheck.Failed("Resposta vazia do GitHub.")

                    val entry = Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL)
                        .find(xml)?.groupValues?.get(1)
                    val tag = Regex("<title>\\s*([^<]+)</title>")
                        .find(entry ?: "")?.groupValues?.get(1)?.trim()
                        ?: return@withContext UpdateCheck.Failed("Nenhuma versão publicada ainda.")

                    val version = tag.trimStart('v')
                    val update = AppUpdate(
                        versionName = version,
                        notes = "",
                        // Convenção do workflow: app-release.apk
                        apkUrl = "https://github.com/$repo/releases/download/v$version/app-release.apk",
                    )
                    if (isNewer(version, com.smartreader.app.BuildConfig.VERSION_NAME)) {
                        UpdateCheck.Available(update)
                    } else UpdateCheck.UpToDate
                }
            } catch (e: Exception) {
                UpdateCheck.Failed(e.message ?: "Falha de rede ao verificar atualizações.")
            }
        }

    private fun apkUrl(json: JSONObject): String? {
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                return asset.optString("browser_download_url").takeIf { it.isNotBlank() }
            }
        }
        return null
    }

    /**
     * Enfileira o download do APK via DownloadManager (aparece na barra de
     * notificações e sobrevive à morte do processo). Devolve o id do download.
     */
    fun download(context: Context, update: AppUpdate): Long {
        val fileName = "SmartReader-${update.versionName}.apk"
        // Remove versão anterior já baixada.
        File(context.getExternalFilesDir("downloads"), fileName).delete()

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(update.apkUrl))
            .setTitle("Atualizando Smart Reader…")
            .setDescription("Baixando a versão ${update.versionName}")
            .setMimeType("application/vnd.android.package-archive")
            .setDestinationInExternalFilesDir(context, "downloads", fileName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)

        return try {
            manager.enqueue(request)
        } catch (_: Exception) {
            -1L
        }
    }

    /**
     * Escuta a conclusão do download e abre o instalador do Android.
     * Devolve o receiver registrado (para desregistrar depois).
     */
    fun registerInstallReceiver(context: Context, onReady: (File) -> Unit): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                val manager = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val cursor = manager.query(DownloadManager.Query().setFilterById(id))
                cursor.use {
                    if (!it.moveToFirst()) return
                    val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    if (status != DownloadManager.STATUS_SUCCESSFUL) return
                    val localUri = it.getString(it.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                        ?: return
                    val path = Uri.parse(localUri).path ?: return
                    val file = File(path)
                    if (file.exists()) onReady(file)
                }
            }
        }

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        return receiver
    }

    /** Abre a tela de instalação do APK baixado. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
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
}
