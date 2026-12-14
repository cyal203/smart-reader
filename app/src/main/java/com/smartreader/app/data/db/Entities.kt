package com.smartreader.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Livro/documento importado para a biblioteca.
 * Uma linha = um arquivo importado (cópia interna preservada).
 */
@Entity(
    tableName = "books",
    indices = [Index("sha256"), Index("lastReadAt"), Index("title")]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Título exibido (identificado automaticamente). */
    val title: String,
    /** Autor identificado (EPUB OPF ou heurística do nome do arquivo). */
    val author: String? = null,
    /** Categoria/coleção temática (ex.: "Ficção", "Técnico"). */
    val category: String? = null,
    /** Gênero literário (usado para sugerir música ambiente). */
    val genre: String? = null,
    /** Formato detectado: PDF, EPUB, DOCX, TXT, MOBI... */
    val format: String,
    /** Caminho relativo da cópia interna do arquivo (filesDir/documents). */
    val storagePath: String,
    /** Nome original do arquivo no armazenamento de origem. */
    val originalName: String,
    /** SHA-256 do conteúdo — detecta duplicados. */
    val sha256: String,
    /** Caminho relativo da capa extraída/gerada (opcional). */
    val coverPath: String? = null,
    val description: String? = null,
    val language: String? = null,
    val pageCount: Int? = null,
    val wordCount: Int = 0,
    /** 0 = não iniciado, 1 = em andamento, 2 = concluído. */
    val status: Int = 0,
    /** Progresso 0f..1f. */
    val progress: Float = 0f,
    /** Posição de retomada (ex.: "cap-3:offset-1200" ou "page-12"). */
    val positionKey: String? = null,
    val favorite: Boolean = false,
    val dateAdded: Long = System.currentTimeMillis(),
    val lastReadAt: Long? = null,
    val finishedAt: Long? = null,
    /** Última música associada a este livro (URI local ou content://). */
    val musicTrackUri: String? = null,
    /** Volume da música ambiente deste livro (0f..1f). */
    val musicVolume: Float? = null,
    /** Velocidade de narração específica deste livro (fala por minuto relativa). */
    val ttsSpeed: Float? = null,
    /** Sincronização de leitura ativa neste livro. */
    val dynamicReading: Boolean = false,
)

/** Marcador de página favorita. */
@Entity(tableName = "bookmarks", indices = [Index("bookId")])
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val title: String,
    val positionKey: String,
    val pageNumber: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Anotação / marca-texto. */
@Entity(tableName = "annotations", indices = [Index("bookId")])
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    /** HIGHLIGHT, NOTE, FAVORITE_PASSAGE */
    val type: String,
    val selectedText: String,
    val note: String? = null,
    val color: Int = 0xFFF5B942.toInt(),
    val positionKey: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Coleção personalizada do usuário. */
@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "collection_books", primaryKeys = ["collectionId", "bookId"])
data class CollectionBookCrossRef(
    val collectionId: Long,
    val bookId: Long,
)

/** Playlist de música ambiente. */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Estilo/ambiente: suspense, romantico, epico, relaxante... */
    val style: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlist_tracks", indices = [Index("playlistId")])
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val uri: String,
    val title: String,
    val artist: String? = null,
    val durationMs: Long? = null,
)

/** Evento do histórico de leitura. */
@Entity(tableName = "reading_events", indices = [Index("bookId"), Index("createdAt")])
data class ReadingEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    /** OPEN, FINISH, BOOKMARK, IMPORT, TTS */
    val type: String,
    val detail: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
