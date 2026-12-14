package com.smartreader.app.data.repo

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.data.db.ReadingEventEntity
import com.smartreader.app.data.db.SmartReaderDatabase
import com.smartreader.app.domain.format.Format
import com.smartreader.app.domain.format.FormatDetector
import com.smartreader.app.domain.parser.ParserRegistry
import com.smartreader.app.domain.parser.ParserException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Biblioteca digital: importa arquivos (SAF), identifica formato/metadados,
 * extrai capa, detecta duplicados e expõe as consultas da tela Biblioteca.
 */
class LibraryRepository(
    private val context: Context,
    private val db: SmartReaderDatabase,
) {
    data class ImportResult(val bookId: Long, val duplicated: Boolean, val title: String)

    val appContext: Context = context.applicationContext

    private val booksDao get() = db.bookDao()
    private val eventsDao get() = db.readingEventDao()

    val documentsDir: File get() = File(context.filesDir, "documents").apply { mkdirs() }
    private val coversDir: File get() = File(context.filesDir, "covers").apply { mkdirs() }
    val textCacheDir: File get() = File(context.filesDir, "textcache").apply { mkdirs() }

    // ---- Consultas (Flow) ----
    fun observeAll(): Flow<List<BookEntity>> = booksDao.observeAll()
    fun observeFavorites(): Flow<List<BookEntity>> = booksDao.observeFavorites()
    fun observeInProgress(): Flow<List<BookEntity>> = booksDao.observeInProgress()
    fun observeFinished(): Flow<List<BookEntity>> = booksDao.observeFinished()
    fun observeRecent(limit: Int = 20): Flow<List<BookEntity>> = booksDao.observeRecent(limit)
    fun observeSearch(q: String): Flow<List<BookEntity>> = booksDao.search(q)
    fun observeById(id: Long): Flow<BookEntity?> = booksDao.observeById(id)
    fun observeGenres(): Flow<List<String>> = booksDao.observeGenres()
    fun observeCategories(): Flow<List<String>> = booksDao.observeCategories()

    suspend fun get(id: Long): BookEntity? = booksDao.getById(id)

    // ---- Importação ----
    suspend fun importFromUri(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val resolver: ContentResolver = context.contentResolver
        val displayName = queryDisplayName(resolver, uri) ?: "arquivo"
        val ext = displayName.substringAfterLast('.', "")

        // 1) Cópia para o armazenamento interno com SHA-256 em streaming
        val temp = File.createTempFile("import_", ".part", context.cacheDir)
        val sha256 = try {
            val input = resolver.openInputStream(uri)
                ?: throw ParserException("Não foi possível abrir $displayName")
            input.use { ins ->
                val digest = MessageDigest.getInstance("SHA-256")
                temp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = ins.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                    }
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        } catch (e: Exception) {
            temp.delete()
            throw ParserException("Falha ao copiar $displayName: ${e.message}", e)
        }

        // 2) Duplicado?
        booksDao.findByHash(sha256)?.let { existing ->
            temp.delete()
            return@withContext ImportResult(existing.id, true, existing.title)
        }

        // 3) Formato
        val head = ByteArray(8 * 1024).let { buf ->
            temp.inputStream().use { ins ->
                val n = ins.read(buf)
                if (n > 0) buf.copyOf(n) else ByteArray(0)
            }
        }
        var format = FormatDetector.detect(displayName, head)
        if (format == Format.UNKNOWN && ext.isNotBlank()) format = Format.fromExtension(ext)

        // Confirmação interna para ZIPs com extensão ambígua
        if (format == Format.UNKNOWN) {
            format = confirmZip(displayName, temp) ?: format
        }

        // 4) Nome definitivo
        val finalExt = displayName.substringAfterLast('.', "").let {
            if (it.isNotBlank()) ".$it" else ".${format.extension}"
        }
        val target = File(documentsDir, "${System.currentTimeMillis()}_${sanitarize(displayName)}")
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }

        // 5) Metadados (título/autor/capa) via parser
        var title: String? = null
        var author: String? = null
        var coverBytes: ByteArray? = null
        var wordCount = 0
        try {
            val content = ParserRegistry.parse(target, format)
            if (content != null) {
                title = content.title.ifBlank { null }
                author = content.author
                coverBytes = content.coverBytes
                wordCount = content.chapters.sumOf { ch ->
                    ch.paragraphs.sumOf { p -> p.text.count { it.isWhitespace() || it == ' ' } + 1 }
                }
            }
        } catch (e: ParserException) {
            // Formato não parseável agora: registra mesmo assim com nome do arquivo
        }

        val (heuristicTitle, heuristicAuthor) = TitleHeuristic.parse(displayName)
        val book = BookEntity(
            title = (title ?: heuristicTitle).trim().ifBlank { displayName },
            author = author ?: heuristicAuthor,
            format = format.name,
            storagePath = target.name,
            originalName = displayName,
            sha256 = sha256,
            wordCount = wordCount,
        )
        val id = booksDao.insert(book)

        // Capa extraída (EPUB)
        if (coverBytes != null) {
            runCatching {
                File(coversDir, "$id.jpg").writeBytes(coverBytes)
                booksDao.update(book.copy(id = id, coverPath = "covers/$id.jpg"))
            }
        }

        eventsDao.insert(ReadingEventEntity(bookId = id, type = "IMPORT", detail = displayName))
        ImportResult(id, false, book.title)
    }

    /** Confirma o tipo real de ZIP pela estrutura interna. */
    private fun confirmZip(name: String, file: File): Format? = try {
        java.util.zip.ZipInputStream(file.inputStream().buffered()).use { zip ->
            var guard = 0
            while (guard++ < 60) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.name == "mimetype" -> {
                        val mime = ByteArray(64)
                        zip.read(mime)
                        if (String(mime).contains("epub")) return Format.EPUB
                    }
                    entry.name == "word/document.xml" -> return Format.DOCX
                    entry.name == "content.xml" -> return Format.ODT
                    entry.name == "ppt/presentation.xml" -> return Format.PPTX
                    entry.name == "xl/workbook.xml" -> return Format.XLSX
                }
            }
        }
        null
    } catch (e: Exception) {
        null
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return c.getString(idx)
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun sanitarize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)

    // ---- Arquivos ----
    fun fileFor(book: BookEntity): File = File(documentsDir, book.storagePath)

    fun coverFor(book: BookEntity): File? =
        book.coverPath?.let { File(context.filesDir, it) }?.takeIf { it.exists() }

    /**
     * Texto completo do livro (cache em arquivo) — usado na pesquisa de
     * conteúdo e na narração com limpeza de ruído.
     */
    fun fullTextFor(book: BookEntity): String {
        val cache = File(textCacheDir, "${book.id}.txt")
        if (cache.exists()) return cache.readText()
        val content = ParserRegistry.parseCached(book.id, fileFor(book), Format.valueOf(book.format))
            ?: return ""
        val text = content.chapters.joinToString("\n\n") { ch ->
            ch.paragraphs.joinToString("\n") { it.text }
        }
        cache.writeText(text)
        return text
    }

    fun invalidateTextCache(bookId: Long) {
        File(textCacheDir, "$bookId.txt").delete()
        ParserRegistry.invalidate(bookId)
    }

    suspend fun setBookSpeed(bookId: Long, speed: Float) {
        val book = booksDao.getById(bookId) ?: return
        booksDao.update(book.copy(ttsSpeed = speed.coerceIn(0.5f, 3.0f)))
    }

    // ---- Mutações ----
    suspend fun setFavorite(book: BookEntity, favorite: Boolean) = booksDao.setFavorite(book.id, favorite)

    suspend fun saveProgress(bookId: Long, progress: Float, positionKey: String?, finished: Boolean) {
        val book = booksDao.getById(bookId) ?: return
        val status = when {
            finished -> 2
            progress > 0f -> 1
            else -> book.status
        }
        booksDao.updateProgress(
            id = bookId,
            progress = progress.coerceIn(0f, 1f),
            positionKey = positionKey,
            at = System.currentTimeMillis(),
            status = status,
        )
        if (finished && book.finishedAt == null) {
            booksDao.update(book.copy(finishedAt = System.currentTimeMillis()))
            eventsDao.insert(ReadingEventEntity(bookId = bookId, type = "FINISH"))
        }
        if (status == 1 && book.status == 0) {
            eventsDao.insert(ReadingEventEntity(bookId = bookId, type = "OPEN"))
        }
    }

    suspend fun setMusic(bookId: Long, uri: String?, volume: Float?) =
        booksDao.setMusic(bookId, uri, volume)

    suspend fun setDynamicReading(bookId: Long, enabled: Boolean) =
        booksDao.setDynamicReading(bookId, enabled)

    suspend fun rename(bookId: Long, title: String, author: String?, genre: String?, category: String?) {
        val book = booksDao.getById(bookId) ?: return
        booksDao.update(
            book.copy(
                title = title.trim().ifBlank { book.title },
                author = author?.trim()?.ifBlank { null },
                genre = genre?.trim()?.ifBlank { null },
                category = category?.trim()?.ifBlank { null },
            )
        )
        invalidateTextCache(bookId)
    }

    suspend fun delete(book: BookEntity) {
        fileFor(book).delete()
        coverFor(book)?.delete()
        File(textCacheDir, "${book.id}.txt").delete()
        ParserRegistry.invalidate(book.id)
        db.bookmarkDao().deleteAllForBook(book.id)
        db.annotationDao().deleteAllForBook(book.id)
        db.collectionDao().removeBookFromAll(book.id)
        db.readingEventDao().deleteAllForBook(book.id)
        booksDao.deleteById(book.id)
    }

    suspend fun recordEvent(bookId: Long, type: String, detail: String? = null) {
        eventsDao.insert(ReadingEventEntity(bookId = bookId, type = type, detail = detail))
    }

    fun observeHistory(limit: Int = 100) = eventsDao.observeRecent(limit)

    // ---- Heurística de título/autor a partir do nome do arquivo ----
    object TitleHeuristic {
        fun parse(fileName: String): Pair<String, String?> {
            var base = fileName.substringAfterLast('/').substringAfterLast('\\')
            base = base.substringBeforeLast('.', base)
            base = base.replace('_', ' ')
                .replace(Regex("\\s*\\((epub|pdf|docx?|txt|azw3?|mobi|odt|rtf|html?)\\s*\\)$", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*\\[.*?]"), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()

            // "Autor - Título" (padrão Calibre) ou "Título - Autor"
            val parts = base.split(" - ", " — ", " – ")
            return when {
                parts.size >= 2 -> {
                    val a = parts[0].trim()
                    val t = parts.drop(1).joinToString(" - ").trim()
                    // Se a primeira parte parece um título (termina em ponto ou é curta demais), inverte
                    if (a.length <= 3 || a.endsWith(".")) t to a else t to a
                }
                else -> base to null
            }
        }
    }
}
