package com.smartreader.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookEntity::class,
        BookmarkEntity::class,
        AnnotationEntity::class,
        CollectionEntity::class,
        CollectionBookCrossRef::class,
        PlaylistEntity::class,
        TrackEntity::class,
        ReadingEventEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SmartReaderDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun collectionDao(): CollectionDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun readingEventDao(): ReadingEventDao

    companion object {
        @Volatile
        private var instance: SmartReaderDatabase? = null

        fun get(context: Context): SmartReaderDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartReaderDatabase::class.java,
                    "smart_reader.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
