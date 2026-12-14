package com.smartreader.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.smartreader.app.data.AppContainer

/**
 * Application do Smart Reader.
 * Cria o contêiner de dependências (injeção manual simples) e os canais
 * de notificação usados por narração, música e atualizações.
 */
class SmartReaderApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_TTS,
                    getString(R.string.notification_channel_tts),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_MUSIC,
                    getString(R.string.notification_channel_music),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_UPDATES,
                    getString(R.string.notification_channel_updates),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    companion object {
        const val CHANNEL_TTS = "tts"
        const val CHANNEL_MUSIC = "music"
        const val CHANNEL_UPDATES = "updates"
    }
}
