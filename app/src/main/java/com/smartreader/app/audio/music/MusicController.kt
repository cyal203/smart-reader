package com.smartreader.app.audio.music

import android.content.Context
import android.content.Intent
import com.smartreader.app.data.db.BookEntity

/**
 * Fachada simples para iniciar/parar a música ambiente por livro.
 */
class MusicController(private val context: Context) {

    fun startForBook(book: BookEntity, defaultVolume: Float) {
        val uri = book.musicTrackUri ?: return
        val volume = book.musicVolume ?: defaultVolume
        val intent = Intent(context, MusicService::class.java)
            .setAction(MusicService.ACTION_PLAY)
            .putExtra(MusicService.EXTRA_URI, uri)
            .putExtra(MusicService.EXTRA_VOLUME, volume)
            .putExtra(MusicService.EXTRA_TITLE, book.title)
        context.startForegroundService(intent)
    }

    fun stop() {
        context.startService(
            Intent(context, MusicService::class.java).setAction(MusicService.ACTION_STOP)
        )
    }

    fun pause() {
        context.startService(
            Intent(context, MusicService::class.java).setAction(MusicService.ACTION_PAUSE)
        )
    }
}
