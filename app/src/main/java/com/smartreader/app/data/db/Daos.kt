package com.smartreader.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY lastReadAt DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE favorite = 1 ORDER BY lastReadAt DESC")
    fun observeFavorites(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE status = 1 ORDER BY lastReadAt DESC")
    fun observeInProgress(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE status = 2 ORDER BY finishedAt DESC")
    fun observeFinished(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY dateAdded DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getById(id: Long): BookEntity?

    @Query("SELECT * FROM books")
    suspend fun getAllOnce(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :id")
    fun observeById(id: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findByHash(sha256: String): BookEntity?

    @Query(
        """SELECT * FROM books
           WHERE title LIKE '%' || :query || '%'
              OR author LIKE '%' || :query || '%'
              OR originalName LIKE '%' || :query || '%'
           ORDER BY title COLLATE NOCASE"""
    )
    fun search(query: String): Flow<List<BookEntity>>

    @Query("SELECT DISTINCT genre FROM books WHERE genre IS NOT NULL")
    fun observeGenres(): Flow<List<String>>

    @Query("SELECT DISTINCT category FROM books WHERE category IS NOT NULL")
    fun observeCategories(): Flow<List<String>>

    @Query("SELECT * FROM books WHERE genre = :genre")
    fun observeByGenre(genre: String): Flow<List<BookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Delete
    suspend fun delete(book: BookEntity)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Atualiza progresso/posição/última leitura de forma atômica. */
    @Query(
        """UPDATE books SET progress = :progress, positionKey = :positionKey,
           lastReadAt = :at, status = :status WHERE id = :id"""
    )
    suspend fun updateProgress(id: Long, progress: Float, positionKey: String?, at: Long, status: Int)

    @Query("UPDATE books SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE books SET musicTrackUri = :uri, musicVolume = :volume WHERE id = :id")
    suspend fun setMusic(id: Long, uri: String?, volume: Float?)

    @Query("UPDATE books SET dynamicReading = :enabled WHERE id = :id")
    suspend fun setDynamicReading(id: Long, enabled: Boolean)

    @Transaction
    suspend fun upsert(book: BookEntity): Long {
        val existing = if (book.id != 0L) getById(book.id) else findByHash(book.sha256)
        return if (existing == null) insert(book) else {
            update(book.copy(id = existing.id))
            existing.id
        }
    }
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId")
    suspend fun getOnceForBook(bookId: Long): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllOnce(): List<BookmarkEntity>

    @Insert
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Delete
    suspend fun delete(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId")
    suspend fun deleteAllForBook(bookId: Long)
}

@Dao
interface AnnotationDao {
    @Query("SELECT * FROM annotations WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: Long): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotations WHERE bookId = :bookId")
    suspend fun getOnceForBook(bookId: Long): List<AnnotationEntity>

    @Query("SELECT * FROM annotations")
    suspend fun getAllOnce(): List<AnnotationEntity>

    @Query("SELECT * FROM annotations ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AnnotationEntity>>

    @Insert
    suspend fun insert(annotation: AnnotationEntity): Long

    @Update
    suspend fun update(annotation: AnnotationEntity)

    @Delete
    suspend fun delete(annotation: AnnotationEntity)

    @Query("DELETE FROM annotations WHERE bookId = :bookId")
    suspend fun deleteAllForBook(bookId: Long)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<CollectionEntity>>

    @Insert
    suspend fun insert(collection: CollectionEntity): Long

    @Delete
    suspend fun delete(collection: CollectionEntity)

    @Query("SELECT bookId FROM collection_books WHERE collectionId = :collectionId")
    suspend fun getBookIds(collectionId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBook(ref: CollectionBookCrossRef)

    @Query("DELETE FROM collection_books WHERE collectionId = :collectionId AND bookId = :bookId")
    suspend fun removeBook(collectionId: Long, bookId: Long)

    @Query("DELETE FROM collection_books WHERE bookId = :bookId")
    suspend fun removeBookFromAll(bookId: Long)

    @Query(
        """SELECT b.* FROM books b
           INNER JOIN collection_books cb ON cb.bookId = b.id
           WHERE cb.collectionId = :collectionId ORDER BY b.title COLLATE NOCASE"""
    )
    fun observeBooks(collectionId: Long): Flow<List<BookEntity>>
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId")
    fun observeTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getTracks(playlistId: Long): List<TrackEntity>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert
    suspend fun insertTrack(track: TrackEntity): Long

    @Delete
    suspend fun deletePlaylist(playlist: PlaylistEntity)

    @Delete
    suspend fun deleteTrack(track: TrackEntity)
}

@Dao
interface ReadingEventDao {
    @Query("SELECT * FROM reading_events ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<ReadingEventEntity>>

    @Query(
        """SELECT re.* FROM reading_events re
           INNER JOIN books b ON b.id = re.bookId
           ORDER BY re.createdAt DESC LIMIT :limit"""
    )
    fun observeRecentWithBooks(limit: Int = 100): Flow<List<ReadingEventEntity>>

    @Insert
    suspend fun insert(event: ReadingEventEntity): Long

    @Query("DELETE FROM reading_events WHERE createdAt < :before")
    suspend fun pruneOlderThan(before: Long)

    @Query("DELETE FROM reading_events WHERE bookId = :bookId")
    suspend fun deleteAllForBook(bookId: Long)
}
