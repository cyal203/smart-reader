package com.smartreader.app.audio.tts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.smartreader.app.MainActivity
import com.smartreader.app.R
import com.smartreader.app.SmartReaderApp
import com.smartreader.app.domain.parser.DocumentContent
import com.smartreader.app.domain.parser.ParserRegistry
import com.smartreader.app.domain.parser.Position
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Serviço foreground de NARRAÇÃO (TTS).
 *
 * Lê frase a frase, emite eventos para a Leitura Dinâmica (TtsSync) e
 * controla a música ambiente em segundo plano (pausa/retoma).
 */
class TtsService : Service() {

    companion object {
        const val TAG = "TtsService"
        const val CHANNEL_ID = "tts_channel"
        const val NOTIFICATION_ID = 42

        const val ACTION_PLAY = "com.smartreader.app.tts.PLAY"
        const val ACTION_PAUSE = "com.smartreader.app.tts.PAUSE"
        const val ACTION_STOP = "com.smartreader.app.tts.STOP"
        const val ACTION_NEXT = "com.smartreader.app.tts.NEXT"
        const val ACTION_PREV = "com.smartreader.app.tts.PREV"
        const val ACTION_SEEK = "com.smartreader.app.tts.SEEK"

        const val EXTRA_BOOK_ID = "book_id"
        const val EXTRA_MODE = "mode" // "text" | "pdf"
        const val EXTRA_CHAPTER = "chapter"
        const val EXTRA_PARAGRAPH = "paragraph"
        /**
         * Offset (chars) da palavra de onde narrar dentro do parágrafo.
         */
        const val EXTRA_CHAR_OFFSET = "charOffset"
        /**
         * Marca um início explícito de narração (toque em palavra / botão
         * "Ouvir"), distinto da retomada da notificação (ACTION_PLAY sem
         * este extra), que apenas continua de onde parou.
         */
        const val EXTRA_EXPLICIT_START = "explicitStart"
        const val EXTRA_PAGE = "page"
        const val EXTRA_INDEX = "index" // frase alvo do SEEK

        private val _playing = MutableStateFlow(false)
        val playing: StateFlow<Boolean> = _playing.asStateFlow()

        /** Posição da narração: (frase atual, total de frases) — barra de progresso. */
        private val _position = MutableStateFlow(0 to 0)
        val position: StateFlow<Pair<Int, Int>> = _position.asStateFlow()

        private val _currentText = MutableStateFlow("")
        val currentText: StateFlow<String> = _currentText.asStateFlow()

        fun pause(context: android.content.Context) {
            context.startService(Intent(context, TtsService::class.java).setAction(ACTION_PAUSE))
        }

        fun resume(context: android.content.Context) {
            context.startService(Intent(context, TtsService::class.java).setAction(ACTION_PLAY))
        }

        fun stop(context: android.content.Context) {
            context.startService(Intent(context, TtsService::class.java).setAction(ACTION_STOP))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tts: TtsManager? = null
    private var eventJob: Job? = null

    private var bookId: Long = -1
    private var mode: String = "text"
    private var content: DocumentContent? = null
    private var sentences: List<Sentence> = emptyList()
    private var index: Int = 0
    private var paused = false

    private data class Sentence(
        val chapterIndex: Int,
        val paragraphIndex: Int,
        val text: String,
        /** offsets no parágrafo original (para destaque) */
        val offsetInPara: Int,
    )

    override fun onCreate() {
        super.onCreate()
        createChannel()
        tts = TtsManager(this)
        eventJob = scope.launch {
            tts?.events?.collect { ev -> handleTtsEvent(ev) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Exigência do Android: após startForegroundService() o serviço DEVE
        // chamar startForeground() imediatamente; sem isso o sistema lança
        // ForegroundServiceDidNotStartInTimeException e derruba o app.
        // A notificação é reescrita abaixo com o texto real da narração.
        startForeground(
            NOTIFICATION_ID,
            buildNotification(
                _currentText.value.take(80).ifBlank { "Preparando narração…" },
                ongoing = true,
            ),
        )
        Log.d(TAG, "onStartCommand action=${intent?.action} " +
            "book=${intent?.getLongExtra(EXTRA_BOOK_ID, -1)} " +
            "ch=${intent?.getIntExtra(EXTRA_CHAPTER, -1)} " +
            "para=${intent?.getIntExtra(EXTRA_PARAGRAPH, -1)}")
        when (intent?.action) {
            ACTION_PAUSE -> {
                paused = true
                _playing.value = false
                tts?.stop()
                updateNotification()
            }
            ACTION_STOP -> {
                stopSelf()
            }
            ACTION_NEXT -> goTo(index + 1)
            ACTION_PREV -> goTo(max(0, index - 1))
            ACTION_SEEK -> goTo(intent.getIntExtra(EXTRA_INDEX, index))
            ACTION_PLAY -> if (intent?.getBooleanExtra(EXTRA_EXPLICIT_START, false) == true) {
                // Posição explícita (toque em palavra / botão "Ouvir"):
                // (re)inicia a narração do ponto pedido, mesmo que já esteja falando
                startFromIntent(intent)
            } else if (sentences.isNotEmpty() && content != null) {
                // Retomar narração já iniciada (notificação/barra, sem extras)
                paused = false
                _playing.value = true
                speakCurrent()
                updateNotification()
            } else {
                // Primeira chamada: inicia a leitura do zero (ou de onde parou)
                startFromIntent(intent)
            }
            else -> startFromIntent(intent)
        }
        return START_NOT_STICKY
    }

    /** Lê os extras do intent e inicia a narração. */
    private fun startFromIntent(intent: Intent?) {
        bookId = intent?.getLongExtra(EXTRA_BOOK_ID, -1) ?: -1
        mode = intent?.getStringExtra(EXTRA_MODE) ?: "text"
        val chapter = intent?.getIntExtra(EXTRA_CHAPTER, 0) ?: 0
        val paragraph = intent?.getIntExtra(EXTRA_PARAGRAPH, 0) ?: 0
        val charOffset = intent?.getIntExtra(EXTRA_CHAR_OFFSET, 0) ?: 0
        if (bookId <= 0) {
            stopSelf()
            return
        }
        startReading(chapter, paragraph, charOffset)
    }

    private fun startReading(chapter: Int, paragraph: Int, charOffset: Int = 0) {
        scope.launch {
            _playing.value = true
            paused = false
            try {
                if (mode == "pdf") {
                    // PDF: narra a página atual via OCR
                    val page = chapter // no modo pdf o "chapter" carrega a página
                    val text = readPdfPage(page)
                    sentences = splitSentences(text).map {
                        Sentence(page, 0, it, 0)
                    }
                    TtsSync.update(
                        TtsSync.SyncState(
                            bookId = bookId, mode = "pdf", pageIndex = page,
                            sentenceText = sentences.firstOrNull()?.text ?: "",
                            isSpeaking = true,
                        )
                    )
                } else {
                    val doc = withContextIO {
                        val book = (application as SmartReaderApp).container.library.get(bookId)
                        Log.d(TAG, "book=$book id=$bookId")
                        book?.let {
                            val lib = (application as SmartReaderApp).container.library
                            ParserRegistry.parseCached(
                                bookId,
                                File(lib.documentsDir, it.storagePath),
                                com.smartreader.app.domain.format.Format.valueOf(it.format),
                                lib.imagesDirFor(bookId),
                            )
                        }
                    }
                    content = doc
                    if (doc == null) {
                        Log.w(TAG, "documento nulo (bookId=$bookId); encerrando")
                        stopSelf()
                        return@launch
                    }
                    sentences = buildSentences(doc)
                }
                Log.d(TAG, "sentences=${sentences.size} " +
                    "chapters=${content?.chapters?.size}")
                val spans = sentences.map {
                    TtsStart.Span(it.chapterIndex, it.paragraphIndex, it.offsetInPara, it.text.length)
                }
                val startIdx = TtsStart.startIndexFor(chapter, paragraph, charOffset, spans)
                // Recorta a primeira frase para a narração começar exatamente
                // na palavra tocada (o resto do parágrafo segue normalmente).
                if (charOffset > 0) {
                    val s = sentences.getOrNull(startIdx)
                    if (s != null && s.chapterIndex == chapter && s.paragraphIndex == paragraph) {
                        val rel = charOffset - s.offsetInPara
                        val trimmed = TtsStart.trimToWord(s.text, s.offsetInPara, rel)
                        if (trimmed != null) {
                            val updated = sentences.toMutableList()
                            updated[startIdx] = s.copy(
                                text = trimmed.text,
                                offsetInPara = trimmed.offsetInPara,
                            )
                            sentences = updated
                        }
                    }
                }
                goTo(startIdx)
            } catch (e: Exception) {
                Log.e(TAG, "falha ao iniciar narração", e)
                _playing.value = false
                stopSelf()
            }
        }
    }

    private suspend fun <T> withContextIO(block: suspend () -> T): T =
        kotlinx.coroutines.withContext(Dispatchers.IO) { block() }

    private fun buildSentences(doc: DocumentContent): List<Sentence> {
        val list = mutableListOf<Sentence>()
        doc.chapters.forEachIndexed { ci, ch ->
            ch.paragraphs.forEachIndexed { pi, p ->
                if (p.text.isBlank()) return@forEachIndexed
                var offset = 0
                for (s in splitSentences(p.text)) {
                    list.add(Sentence(ci, pi, s, offset))
                    offset += s.length + 1
                }
            }
        }
        return list
    }

    /** Divide o texto em frases (respeitando pontuação PT-BR). */
    fun splitSentences(text: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            sb.append(c)
            if (c in ".!?;…" && (i + 1 >= text.length || text[i + 1].isWhitespace())) {
                // evita "Sr." e números (1.5)
                val prev = if (i > 0) text[i - 1] else ' '
                val isAbbrev = prev.isLetter() && prev.isUpperCase()
                val isNumber = prev.isDigit() && c == '.'
                if (!isAbbrev && !isNumber && sb.length > 2) {
                    out.add(sb.toString().trim())
                    sb.clear()
                }
            }
            i++
        }
        if (sb.isNotBlank()) out.add(sb.toString().trim())
        return out.filter { it.isNotBlank() }
    }

    private fun readPdfPage(page: Int): String {
        val book = runCatching {
            kotlinx.coroutines.runBlocking {
                (application as SmartReaderApp).container.library.get(bookId)
            }
        }.getOrNull() ?: return ""
        val file = File(
            (application as SmartReaderApp).container.library.documentsDir,
            book.storagePath,
        )
        val engine = com.smartreader.app.domain.pdf.PdfEngine(file)
        return try {
            val text = kotlinx.coroutines.runBlocking {
                engine.textRange(page, page, this@TtsService)
            }
            text
        } finally {
            engine.close()
        }
    }

    private fun goTo(newIndex: Int) {
        if (newIndex !in sentences.indices) {
            // fim do livro
            _playing.value = false
            paused = true
            tts?.stop()
            _position.value = sentences.size to sentences.size
            TtsSync.update(TtsSync.SyncState(bookId = bookId, mode = mode, isSpeaking = false))
            updateNotification()
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
            return
        }
        index = newIndex
        speakCurrent()
    }

    private fun speakCurrent() {
        val s = sentences.getOrNull(index) ?: return
        Log.d(TAG, "speak[$index/${sentences.size}]: ${s.text.take(60)}")
        _currentText.value = s.text
        _position.value = index to sentences.size
        TtsSync.update(
            TtsSync.SyncState(
                bookId = bookId,
                mode = mode,
                chapterIndex = s.chapterIndex,
                paragraphIndex = s.paragraphIndex,
                sentenceText = s.text,
                sentenceStart = s.offsetInPara,
                sentenceEnd = s.offsetInPara + s.text.length,
                isSpeaking = true,
                speed = tts?.speed ?: 1f,
                pageIndex = if (mode == "pdf") s.chapterIndex else 0,
            )
        )
        // Pausa a música ambiente enquanto fala? Não — a música toca junto;
        // aqui apenas garante volume coerente via MusicService.
        tts?.speakSentence(s.text, UUID.randomUUID().toString())
        updateNotification()
    }

    private fun handleTtsEvent(ev: TtsManager.Event) {
        when (ev) {
            is TtsManager.Event.SentenceDone, is TtsManager.Event.SentenceError -> {
                if (_playing.value && !paused) {
                    val next = index + 1
                    if (mode == "pdf" && next >= sentences.size) {
                        // avança página no modo PDF
                        val nextPage = (sentences.firstOrNull()?.chapterIndex ?: 0) + 1
                        scope.launch {
                            val text = readPdfPage(nextPage)
                            if (text.isBlank()) {
                                goTo(next)
                            } else {
                                sentences = splitSentences(text).map { Sentence(nextPage, 0, it, 0) }
                                index = 0
                                speakCurrent()
                            }
                        }
                    } else {
                        goTo(next)
                    }
                }
            }
            is TtsManager.Event.RangeWord -> {
                val s = sentences.getOrNull(index) ?: return
                val cur = TtsSync.state.value ?: return
                if (cur.bookId != bookId) return
                TtsSync.update(
                    cur.copy(
                        wordStart = s.offsetInPara + ev.start,
                        wordEnd = s.offsetInPara + ev.end,
                    )
                )
            }
            else -> Unit
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Narração",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = "Leitura em voz alta" }
            )
        }
    }

    private fun updateNotification() {
        val notification = buildNotification(
            _currentText.value.take(80),
            ongoing = _playing.value,
        )
        val mgr = getSystemService(NotificationManager::class.java)
        mgr.notify(NOTIFICATION_ID, notification)
        if (_playing.value) startForeground(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(contentText: String, ongoing: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val pausePi = PendingIntent.getService(
            this, 1,
            Intent(this, TtsService::class.java)
                .setAction(if (paused) ACTION_PLAY else ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPi = PendingIntent.getService(
            this, 2,
            Intent(this, TtsService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val nextPi = PendingIntent.getService(
            this, 3,
            Intent(this, TtsService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Smart Reader — narração")
            .setContentText(contentText)
            .setContentIntent(open)
            .setOngoing(ongoing)
            .addAction(0, if (paused) "Retomar" else "Pausar", pausePi)
            .addAction(0, "Próxima", nextPi)
            .addAction(0, "Parar", stopPi)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        eventJob?.cancel()
        tts?.shutdown()
        _playing.value = false
        TtsSync.clear(bookId)
        (application as? SmartReaderApp)?.let { app ->
            // desvincula música ambiente ao encerrar a narração
            app.container.music?.stop()
        }
        scope.cancel()
        super.onDestroy()
    }
}
