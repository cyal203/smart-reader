package com.smartreader.app.audio.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.smartreader.app.MainActivity
import com.smartreader.app.R
import com.smartreader.app.SmartReaderApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Serviço foreground de MÚSICA AMBIENTE (Media3/ExoPlayer).
 *
 * Toca o áudio associado ao livro atual, em loop, com volume
 * independente da narração (mix de áudio do Android).
 */
class MusicService : Service() {

    companion object {
        const val CHANNEL_ID = "music_channel"
        const val NOTIFICATION_ID = 43

        const val ACTION_PLAY = "com.smartreader.app.music.PLAY"
        const val ACTION_PAUSE = "com.smartreader.app.music.PAUSE"
        const val ACTION_STOP = "com.smartreader.app.music.STOP"

        const val EXTRA_URI = "uri"
        const val EXTRA_VOLUME = "volume"
        const val EXTRA_TITLE = "title"

        private val _playing = MutableStateFlow(false)
        val playing: StateFlow<Boolean> = _playing.asStateFlow()

        private val _title = MutableStateFlow("")
        val title: StateFlow<String> = _title.asStateFlow()

        fun stop(context: android.content.Context) {
            context.startService(Intent(context, MusicService::class.java).setAction(ACTION_STOP))
        }
    }

    private var player: ExoPlayer? = null
    private var currentUri: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                // Com o serviço novo o player ainda é null: sem ler os extras
                // aqui a música nunca começava (todos os chamadores enviam
                // ACTION_PLAY com EXTRA_URI, e o ramo else era inalcançável).
                val uri = intent.getStringExtra(EXTRA_URI)
                if (uri != null && uri != currentUri) {
                    val volume = intent.getFloatExtra(EXTRA_VOLUME, 0.5f)
                    val title = intent.getStringExtra(EXTRA_TITLE) ?: "Música ambiente"
                    playUri(uri, volume, title)
                } else {
                    player?.play()
                    _playing.value = true
                    updateNotification()
                }
            }
            ACTION_PAUSE -> {
                player?.pause()
                _playing.value = false
                updateNotification()
            }
            ACTION_STOP -> stopSelf()
            else -> {
                val uri = intent?.getStringExtra(EXTRA_URI)
                val volume = intent?.getFloatExtra(EXTRA_VOLUME, 0.5f) ?: 0.5f
                val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Música ambiente"
                if (uri.isNullOrEmpty()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                playUri(uri, volume, title)
            }
        }
        return START_NOT_STICKY
    }

    private fun playUri(uri: String, volume: Float, title: String) {
        if (uri == currentUri && player != null) {
            player?.volume = volume
            player?.play()
            _playing.value = true
            updateNotification()
            return
        }
        releasePlayer()
        currentUri = uri
        _title.value = title
        val exo = ExoPlayer.Builder(this).build()
        player = exo
        exo.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
        exo.volume = volume.coerceIn(0f, 1f)
        exo.repeatMode = Player.REPEAT_MODE_ALL
        exo.playWhenReady = true
        exo.prepare()
        _playing.value = true
        updateNotification()
    }

    fun setVolume(volume: Float) {
        player?.volume = volume.coerceIn(0f, 1f)
    }

    private fun releasePlayer() {
        player?.release()
        player = null
        currentUri = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Música ambiente", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Música de fundo durante a leitura" }
            )
        }
    }

    private fun updateNotification() {
        val open = PendingIntent.getActivity(
            this, 100,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val actionIntent = PendingIntent.getService(
            this, 200,
            Intent(this, MusicService::class.java)
                .setAction(if (_playing.value) ACTION_PAUSE else ACTION_PLAY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this, 201,
            Intent(this, MusicService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Smart Reader — música ambiente")
            .setContentText(_title.value)
            .setContentIntent(open)
            .setOngoing(_playing.value)
            .addAction(0, if (_playing.value) "Pausar" else "Tocar", actionIntent)
            .addAction(0, "Parar", stopIntent)
            .build()

        val mgr = getSystemService(NotificationManager::class.java)
        mgr.notify(NOTIFICATION_ID, notification)
        if (_playing.value) startForeground(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        releasePlayer()
        _playing.value = false
        super.onDestroy()
    }
}
