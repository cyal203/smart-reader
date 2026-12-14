package com.smartreader.app.audio.tts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Barramento de sincronização entre narração (TTS) e a interface.
 * Alimenta a LEITURA DINÂMICA (destaque da palavra/frase atuais) e é
 * acessível de qualquer tela no mesmo processo (serviços rodam juntos).
 */
object TtsSync {

    data class SyncState(
        val bookId: Long,
        /** Modo: "text" (documento) ou "pdf" (página via OCR). */
        val mode: String = "text",
        val chapterIndex: Int = 0,
        val paragraphIndex: Int = 0,
        /** Intervalo (chars) da frase atual dentro do parágrafo. */
        val sentenceStart: Int = 0,
        val sentenceEnd: Int = 0,
        /** Intervalo (chars) da palavra atual dentro do parágrafo. */
        val wordStart: Int = -1,
        val wordEnd: Int = -1,
        val isSpeaking: Boolean = false,
        val isPaused: Boolean = false,
        val speed: Float = 1.0f,
        /** Texto da frase atual (para exibição em PDF/leitura dinâmica). */
        val sentenceText: String = "",
        /** Página atual (modo PDF). */
        val pageIndex: Int = 0,
    )

    private val _state = MutableStateFlow<SyncState?>(null)
    val state: StateFlow<SyncState?> = _state.asStateFlow()

    /** Eventos de navegação (troca de capítulo exige virar a página na UI). */
    private val _chapterTick = MutableStateFlow(0)
    val chapterTick: StateFlow<Int> = _chapterTick.asStateFlow()

    fun update(state: SyncState?) {
        _state.value = state
    }

    fun chapterAdvanced() {
        _chapterTick.value = _chapterTick.value + 1
    }

    fun clear(bookId: Long? = null) {
        if (bookId == null || _state.value?.bookId == bookId) _state.value = null
    }
}
