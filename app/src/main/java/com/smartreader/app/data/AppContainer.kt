package com.smartreader.app.data

import android.content.Context
import com.smartreader.app.audio.music.MusicController
import com.smartreader.app.data.db.SmartReaderDatabase
import com.smartreader.app.data.prefs.SettingsDataStore
import com.smartreader.app.data.repo.LibraryRepository

/**
 * Contêiner de dependências (injeção manual simples).
 * Acessível via [com.smartreader.app.SmartReaderApp.container].
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: SmartReaderDatabase = SmartReaderDatabase.get(appContext)
    val settings: SettingsDataStore = SettingsDataStore(appContext)
    val library: LibraryRepository = LibraryRepository(appContext, database)
    val backup = com.smartreader.app.data.repo.BackupManager(appContext, database)
    val drive = com.smartreader.app.data.drive.DriveManager(appContext)
    val music: MusicController = MusicController(appContext)
}
