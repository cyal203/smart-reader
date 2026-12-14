package com.smartreader.app.data.drive

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Integração com o Google Drive (Drive REST API).
 *
 * A conta é conectada via Google Sign-In com escopo Drive. A lista de
 * arquivos de leitura é exibida na UI e o download importa para a
 * biblioteca. Requer OAuth Client ID (docs/INSTALACAO.md).
 */
class DriveManager(private val context: Context) {

    data class DriveFile(
        val id: String,
        val name: String,
        val size: Long,
        val extension: String,
        val parents: List<String> = emptyList(),
    )

    data class State(
        val syncing: Boolean = false,
        val files: List<DriveFile> = emptyList(),
        val message: String? = null,
        val error: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var drive: Drive? = null

    val isConfigured: Boolean
        get() = runCatching {
            context.getString(com.smartreader.app.R.string.google_oauth_client_id)
        }.getOrDefault("").let { it.isNotBlank() && !it.contains("COLE_SEU") }

    /** Inicia o fluxo de login (retorna a Intent para a Activity). */
    fun signInIntent(): Intent? {
        if (!isConfigured) {
            _state.value = _state.value.copy(
                error = "Configure o OAuth Client ID em strings.xml (google_oauth_client_id)."
            )
            return null
        }
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_READONLY))
            .build()
        return GoogleSignIn.getClient(context, gso).signInIntent
    }

    /** Chamado após o retorno do login. */
    fun handleSignInResult(data: Intent?) {
        val account = GoogleSignIn.getSignedInAccountFromIntent(data)
            .result
            ?: run {
                _state.value = _state.value.copy(error = "Login cancelado.")
                return
            }
        connect(account.email ?: "conta Google")
    }

    fun connect(accountName: String) {
        runCatching {
            val credential = GoogleAccountCredential
                .usingOAuth2(context, listOf(DriveScopes.DRIVE_READONLY))
                .setSelectedAccountName(accountName)
            drive = Drive.Builder(
                NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                credential,
            ).setApplicationName("Smart Reader").build()
            _state.value = _state.value.copy(error = null, message = "Conectado como $accountName")
        }.onFailure {
            _state.value = _state.value.copy(error = "Falha ao conectar: ${it.message}")
        }
    }

    fun disconnect() {
        runCatching {
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail().build()
            GoogleSignIn.getClient(context, gso).signOut()
        }
        drive = null
        _state.value = State()
    }

    /** Lista arquivos de leitura no Drive. */
    suspend fun refreshFiles() = withContext(Dispatchers.IO) {
        val d = drive ?: return@withContext
        _state.value = _state.value.copy(syncing = true, error = null)
        runCatching {
            val mimeFilter = listOf(
                "application/pdf",
                "application/epub+zip",
                "text/plain",
                "text/html",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/x-mobipocket-ebook",
            ).joinToString(" or ") { "mimeType = '$it'" }
            val result = d.files().list()
                .setQ("trashed = false and ($mimeFilter)")
                .setFields("files(id,name,size,mimeType,parents)")
                .setPageSize(100)
                .execute()
            val files = (result.files ?: emptyList()).map { f ->
                DriveFile(
                    id = f.id,
                    name = f.name,
                    size = f.getSize() ?: 0L,
                    extension = f.name.substringAfterLast('.', ""),
                    parents = f.getParents() ?: emptyList(),
                )
            }
            _state.value = _state.value.copy(syncing = false, files = files,
                message = "${files.size} arquivo(s) encontrado(s)")
        }.onFailure {
            _state.value = _state.value.copy(
                syncing = false,
                error = "Falha ao listar: ${it.message}",
            )
        }
    }

    /** Baixa um arquivo do Drive para o cache local; retorna o Uri do arquivo. */
    suspend fun download(file: DriveFile): Uri? = withContext(Dispatchers.IO) {
        val d = drive ?: return@withContext null
        _state.value = _state.value.copy(syncing = true, message = "Baixando ${file.name}…")
        runCatching {
            val dir = java.io.File(context.cacheDir, "drive").apply { mkdirs() }
            val target = java.io.File(dir, file.name)
            d.files().get(file.id).executeAndDownloadTo(FileOutputStream(target))
            _state.value = _state.value.copy(syncing = false, message = "Download concluído")
            Uri.fromFile(target)
        }.getOrNull()?.also {
            _state.value = _state.value.copy(syncing = false)
        } ?: run {
            _state.value = _state.value.copy(syncing = false, error = "Falha no download de ${file.name}")
            null
        }
    }

    /**
     * Baixa o livro e, quando existe, uma imagem com o mesmo nome na mesma
     * pasta (ex.: `livro.pdf` + `livro.jpg`) para servir de capa.
     * Retorna a lista de Uris: [livro, capa?].
     */
    suspend fun downloadWithSiblingCover(file: DriveFile): List<Uri> = withContext(Dispatchers.IO) {
        val bookUri = download(file) ?: return@withContext emptyList()
        val coverUri = runCatching { downloadSiblingCover(file) }.getOrNull()
        listOfNotNull(bookUri, coverUri)
    }

    /** Procura e baixa a imagem com o mesmo nome do livro no Drive. */
    private suspend fun downloadSiblingCover(file: DriveFile): Uri? {
        val d = drive ?: return null
        val base = file.name.substringBeforeLast('.', "")
        if (base.isBlank()) return null
        val imageExts = listOf("jpg", "jpeg", "png", "webp", "bmp")
        val escaped = base.replace("\\", "\\\\").replace("'", "\\'")

        val result = d.files().list()
            .setQ("trashed = false and mimeType contains 'image/' and name contains '$escaped'")
            .setFields("files(id,name,parents)")
            .setPageSize(25)
            .execute()
        val candidates = (result.files ?: emptyList()).filter { f ->
            f.name.substringBeforeLast('.', "").equals(base, ignoreCase = true) &&
                f.name.substringAfterLast('.', "").lowercase() in imageExts
        }
        if (candidates.isEmpty()) return null

        // Prefere a imagem da mesma pasta do livro
        val sameFolder = candidates.firstOrNull { f ->
            val parents = f.getParents() ?: emptyList()
            file.parents.isNotEmpty() && parents.any { it in file.parents }
        } ?: candidates.first()

        val dir = java.io.File(context.cacheDir, "drive").apply { mkdirs() }
        val target = java.io.File(dir, sameFolder.name)
        d.files().get(sameFolder.id).executeAndDownloadTo(FileOutputStream(target))
        return Uri.fromFile(target)
    }
}
