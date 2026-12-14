package com.smartreader.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smartreader.app.SmartReaderApp
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.data.repo.LibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Estado da importação (para snackbar/feedback na UI). */
data class ImportStatus(
    val imported: Int = 0,
    val duplicated: Int = 0,
    val failed: Int = 0,
    val running: Boolean = false,
    val message: String? = null,
)

/** Ocorrência de um termo no conteúdo de um livro. */
data class ContentHit(val book: BookEntity, val snippet: String)

/**
 * ViewModel compartilhado pela atividade: expõe a biblioteca e as
 * ações principais (importar, favoritar, progresso, música...).
 */
class LibraryViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as SmartReaderApp).container
    val library: LibraryRepository = container.library
    val settings = container.settings
    private val database get() = container.database

    val books = library.observeAll()
    val favorites = library.observeFavorites()
    val inProgress = library.observeInProgress()
    val finished = library.observeFinished()
    val recent = library.observeRecent(24)
    val history = library.observeHistory(80)

    private val _importStatus = MutableStateFlow(ImportStatus())
    val importStatus: StateFlow<ImportStatus> = _importStatus.asStateFlow()

    fun search(query: String) = library.observeSearch(query)

    /** Busca no texto em cache dos livros (limitado para não travar a UI). */
    fun searchContent(query: String): List<ContentHit> {
        if (query.isBlank()) return emptyList()
        val q = query.trim()
        val out = mutableListOf<ContentHit>()
        val covers = library.textCacheDir
        for (file in covers.listFiles().orEmpty()) {
            if (out.size >= 30) break
            val bookId = file.nameWithoutExtension.toLongOrNull() ?: continue
            val book = runCatching {
                kotlinx.coroutines.runBlocking { library.get(bookId) }
            }.getOrNull() ?: continue
            val text = runCatching { file.readText() }.getOrNull() ?: continue
            val idx = text.indexOf(q, ignoreCase = true)
            if (idx < 0) continue
            val start = (idx - 60).coerceAtLeast(0)
            val end = (idx + q.length + 60).coerceAtMost(text.length)
            out += ContentHit(book, text.substring(start, end).replace('\n', ' '))
        }
        return out
    }

    /** Importa uma ou várias URIs escolhidas pelo seletor do Android (SAF). */
    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _importStatus.value = ImportStatus(running = true, message = "Importando ${uris.size} arquivo(s)…")
            var ok = 0
            var dup = 0
            var fail = 0
            for (uri in uris) {
                try {
                    val result = withContext(Dispatchers.IO) { library.importFromUri(uri) }
                    if (result.duplicated) dup++ else ok++
                } catch (e: Exception) {
                    fail++
                }
            }
            _importStatus.value = ImportStatus(
                imported = ok,
                duplicated = dup,
                failed = fail,
                message = buildString {
                    if (ok > 0) append("$ok importado(s)")
                    if (dup > 0) append(if (isNotEmpty()) " • $dup duplicado(s)" else "$dup duplicado(s)")
                    if (fail > 0) append(if (isNotEmpty()) " • $fail falha(s)" else "$fail falha(s)")
                },
            )
        }
    }

    fun consumeImportStatus() {
        _importStatus.value = ImportStatus()
    }

    fun setFavorite(book: BookEntity, favorite: Boolean) = viewModelScope.launch {
        library.setFavorite(book, favorite)
    }

    fun saveProgress(bookId: Long, progress: Float, positionKey: String?, finished: Boolean) =
        viewModelScope.launch {
            library.saveProgress(bookId, progress, positionKey, finished)
        }

    fun delete(book: BookEntity, onDone: () -> Unit = {}) = viewModelScope.launch {
        library.delete(book)
        onDone()
    }

    fun setMusic(bookId: Long, uri: String?, volume: Float?) = viewModelScope.launch {
        library.setMusic(bookId, uri, volume)
    }

    fun rename(
        bookId: Long,
        title: String,
        author: String?,
        genre: String?,
        category: String?,
    ) = viewModelScope.launch {
        library.rename(bookId, title, author, genre, category)
    }

    fun recordEvent(bookId: Long, type: String, detail: String? = null) = viewModelScope.launch {
        library.recordEvent(bookId, type, detail)
    }

    fun setSort(value: String) = viewModelScope.launch { settings.setLibrarySort(value) }

    fun setViewMode(value: String) = viewModelScope.launch { settings.setLibraryViewMode(value) }

    fun setSetting(key: String, value: Any?) = viewModelScope.launch { settings.set(key, value) }

    // ---- Preferências do leitor ----
    fun setFontSize(v: Int) = viewModelScope.launch { settings.setFontSize(v) }
    fun setLineSpacing(v: Float) = viewModelScope.launch { settings.setLineSpacing(v) }
    fun setMargin(v: Int) = viewModelScope.launch { settings.setMargin(v) }
    fun setFontFamily(v: String) = viewModelScope.launch { settings.setFontFamily(v) }
    fun setReadingTheme(v: String) = viewModelScope.launch { settings.setReadingTheme(v) }
    fun setBrightness(v: Float) = viewModelScope.launch { settings.setBrightness(v) }
    fun setKeepScreenOn(v: Boolean) = viewModelScope.launch { settings.setKeepScreenOn(v) }
    fun setTtsSpeed(v: Float) = viewModelScope.launch { settings.setTtsSpeed(v) }
    fun setMusicVolume(v: Float) = viewModelScope.launch { settings.setMusicVolume(v) }

    // ---- Anotações e marca-página ----
    fun annotationsFor(bookId: Long) = database.annotationDao().observeForBook(bookId)

    fun bookmarksFor(bookId: Long) = database.bookmarkDao().observeForBook(bookId)

    fun toggleHighlight(bookId: Long, positionKey: String, text: String) = viewModelScope.launch {
        val dao = database.annotationDao()
        val existing = dao.getOnceForBook(bookId).firstOrNull {
            it.positionKey == positionKey && it.type == "HIGHLIGHT"
        }
        if (existing != null) dao.delete(existing)
        else dao.insert(
            com.smartreader.app.data.db.AnnotationEntity(
                bookId = bookId,
                type = "HIGHLIGHT",
                selectedText = text.take(500),
                positionKey = positionKey,
            )
        )
    }

    fun addNote(bookId: Long, positionKey: String, text: String, note: String) =
        viewModelScope.launch {
            val dao = database.annotationDao()
            val existing = dao.getOnceForBook(bookId).firstOrNull {
                it.positionKey == positionKey && it.type == "NOTE"
            }
            if (existing != null) dao.update(existing.copy(note = note))
            else dao.insert(
                com.smartreader.app.data.db.AnnotationEntity(
                    bookId = bookId,
                    type = "NOTE",
                    selectedText = text.take(500),
                    note = note,
                    positionKey = positionKey,
                )
            )
        }

    fun deleteAnnotation(annotation: com.smartreader.app.data.db.AnnotationEntity) =
        viewModelScope.launch { database.annotationDao().delete(annotation) }

    fun deleteBookmark(bookmark: com.smartreader.app.data.db.BookmarkEntity) =
        viewModelScope.launch { database.bookmarkDao().delete(bookmark) }

    fun toggleBookmark(bookId: Long, positionKey: String, title: String) = viewModelScope.launch {
        val dao = database.bookmarkDao()
        val existing = dao.getOnceForBook(bookId).firstOrNull { it.positionKey == positionKey }
        if (existing != null) dao.delete(existing)
        else dao.insert(
            com.smartreader.app.data.db.BookmarkEntity(
                bookId = bookId,
                title = title,
                positionKey = positionKey,
            )
        )
    }

    // ---- Música ambiente por livro ----

    /** Persiste a permissão da URI escolhida e associa a música ao livro. */
    fun attachMusic(bookId: Long, uri: Uri) = viewModelScope.launch {
        try {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (e: SecurityException) {
            // Alguns provedores não suportam permissão persistente; segue mesmo assim.
        }
        val book = library.get(bookId)
        library.setMusic(bookId, uri.toString(), book?.musicVolume ?: 0.5f)
        library.recordEvent(bookId, "MUSIC", uri.toString())
    }

    fun setBookSpeed(bookId: Long, speed: Float) = viewModelScope.launch {
        library.setBookSpeed(bookId, speed)
    }

    fun setDynamicReading(bookId: Long, enabled: Boolean) = viewModelScope.launch {
        library.setDynamicReading(bookId, enabled)
    }

    // ---- Backup ----
    fun exportBackupTo(uri: Uri) = viewModelScope.launch {        try {
            val n = container.backup.exportTo(uri)
            _importStatus.value = ImportStatus(message = "Backup exportado ($n livros).")
        } catch (e: Exception) {
            _importStatus.value = ImportStatus(message = "Falha no backup: ${e.message}")
        }
    }

    fun importBackupFrom(uri: Uri) = viewModelScope.launch {
        try {
            val n = container.backup.importFrom(uri)
            _importStatus.value = ImportStatus(message = "Backup restaurado ($n itens).")
        } catch (e: Exception) {
            _importStatus.value = ImportStatus(message = "Falha ao restaurar: ${e.message}")
        }
    }

    // ---- Google Drive ----
    val driveManager = container.drive
    val driveState = driveManager.state

    fun driveSignInIntent(): Intent? = driveManager.signInIntent()

    fun driveSignInResult(data: Intent?) = driveManager.handleSignInResult(data)

    fun driveSignIn(context: android.content.Context) {
        driveManager.signInIntent()?.let { intent ->
            runCatching {
                (context as? android.app.Activity)?.startActivityForResult(intent, 9001)
                    ?: context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun driveDisconnect() = driveManager.disconnect()

    fun refreshDriveFiles() = viewModelScope.launch { driveManager.refreshFiles() }

    fun driveSyncNow() = viewModelScope.launch { driveManager.refreshFiles() }

    fun driveDownload(file: com.smartreader.app.data.drive.DriveManager.DriveFile, context: android.content.Context) =
        viewModelScope.launch {
            val uri = driveManager.download(file) ?: return@launch
            importUris(listOf(uri))
        }

    // ---- Coleções ----

    val collections = database.collectionDao().observeAll()

    fun createCollection(name: String) = viewModelScope.launch {
        database.collectionDao().insert(com.smartreader.app.data.db.CollectionEntity(name = name))
    }

    fun toggleCollection(collectionId: Long, bookId: Long) = viewModelScope.launch {
        val dao = database.collectionDao()
        val current = dao.getBookIds(collectionId)
        if (bookId in current) dao.removeBook(collectionId, bookId)
        else dao.addBook(com.smartreader.app.data.db.CollectionBookCrossRef(collectionId, bookId))
    }
}
