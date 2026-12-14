package com.smartreader.app.data.repo

import android.content.Context
import android.net.Uri
import com.smartreader.app.data.db.SmartReaderDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup/restauração da biblioteca em JSON (metadados + anotações).
 * Os arquivos originais não são copiados (continam no SAF/celular);
 * o backup preserva títulos, progresso, favoritos, coleções e notas.
 */
class BackupManager(
    private val context: Context,
    private val db: SmartReaderDatabase,
) {

    suspend fun exportTo(uri: Uri): Int = withContext(Dispatchers.IO) {
        val books = db.bookDao().getAllOnce()
        val root = JSONObject()
        root.put("app", "SmartReader")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val arr = JSONArray()
        books.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("title", b.title)
                put("author", b.author ?: JSONObject.NULL)
                put("genre", b.genre ?: JSONObject.NULL)
                put("category", b.category ?: JSONObject.NULL)
                put("format", b.format)
                put("originalName", b.originalName)
                put("progress", b.progress.toDouble())
                put("status", b.status)
                put("favorite", b.favorite)
                put("positionKey", b.positionKey ?: JSONObject.NULL)
                put("wordCount", b.wordCount)
                put("pageCount", b.pageCount ?: JSONObject.NULL)
                put("dateAdded", b.dateAdded)
                put("lastReadAt", b.lastReadAt ?: JSONObject.NULL)
            })
        }
        root.put("books", arr)

        val annotations = JSONArray()
        db.annotationDao().getAllOnce().forEach { a ->
            annotations.put(JSONObject().apply {
                put("bookId", a.bookId)
                put("type", a.type)
                put("selectedText", a.selectedText)
                put("note", a.note ?: JSONObject.NULL)
                put("positionKey", a.positionKey)
                put("createdAt", a.createdAt)
            })
        }
        root.put("annotations", annotations)

        val bookmarks = JSONArray()
        db.bookmarkDao().getAllOnce().forEach { b ->
            bookmarks.put(JSONObject().apply {
                put("bookId", b.bookId)
                put("title", b.title)
                put("positionKey", b.positionKey)
                put("createdAt", b.createdAt)
            })
        }
        root.put("bookmarks", bookmarks)

        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Não foi possível abrir o destino")
        books.size
    }

    /** Restaura anotações/marcas; retorna contagem de itens restaurados. */
    suspend fun importFrom(uri: Uri): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)
            ?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("Não foi possível ler o arquivo")
        val root = JSONObject(text)
        var count = 0

        val annArr = root.optJSONArray("annotations")
        if (annArr != null) {
            val existing = db.annotationDao().getAllOnce()
                .map { it.bookId to it.positionKey to it.type }.toSet()
            for (i in 0 until annArr.length()) {
                val o = annArr.getJSONObject(i)
                val key = o.getLong("bookId") to o.getString("positionKey") to o.getString("type")
                if (key in existing) continue
                if (db.bookDao().getById(o.getLong("bookId")) == null) continue
                db.annotationDao().insert(
                    com.smartreader.app.data.db.AnnotationEntity(
                        bookId = o.getLong("bookId"),
                        type = o.getString("type"),
                        selectedText = o.optString("selectedText"),
                        note = if (o.isNull("note")) null else o.getString("note"),
                        positionKey = o.getString("positionKey"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
                count++
            }
        }

        val bmArr = root.optJSONArray("bookmarks")
        if (bmArr != null) {
            val existing = db.bookmarkDao().getAllOnce()
                .map { it.bookId to it.positionKey }.toSet()
            for (i in 0 until bmArr.length()) {
                val o = bmArr.getJSONObject(i)
                val key = o.getLong("bookId") to o.getString("positionKey")
                if (key in existing) continue
                if (db.bookDao().getById(o.getLong("bookId")) == null) continue
                db.bookmarkDao().insert(
                    com.smartreader.app.data.db.BookmarkEntity(
                        bookId = o.getLong("bookId"),
                        title = o.getString("title"),
                        positionKey = o.getString("positionKey"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
                count++
            }
        }
        count
    }
}
