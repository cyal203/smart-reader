package com.smartreader.app.audio.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Envoltório do Android TextToSpeech:
 * - voz pt-BR, velocidade/entonação ajustáveis
 * - fala frase a frase (permite sincronização com o texto)
 * - emite eventos de início/fim de frase e de palavra (onRangeStart)
 */
class TtsManager(context: Context) {

    sealed interface Event {
        data class SentenceStart(val id: String) : Event
        data class SentenceDone(val id: String) : Event
        data class SentenceError(val id: String) : Event
        /** Destaque de palavra dentro da frase. */
        data class Range(val id: String, val start: Int, val end: Int) : Event
        data class RangeWord(val id: String, val start: Int, val end: Int) : Event
    }

    data class VoiceInfo(val name: String, val locale: String, val quality: Int)

    private var tts: TextToSpeech? = null
    var ready = false
        private set

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 64)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceInfo>>(emptyList())
    val availableVoices: StateFlow<List<VoiceInfo>> = _availableVoices.asStateFlow()

    private val _languageReady = MutableStateFlow(false)
    val languageReady: StateFlow<Boolean> = _languageReady.asStateFlow()

    var speed: Float = 1.0f
    var pitch: Float = 1.0f
    var voiceName: String? = null

    /** Frase aguardando o motor do TTS inicializar (evita fala perdida). */
    private var pending: Pair<String, String>? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val t = tts ?: return@TextToSpeech
                val result = t.setLanguage(Locale("pt", "BR"))
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    // Sem pt-BR: usa qualquer disponível para não quebrar a leitura.
                    t.language = Locale.getDefault()
                }
                _languageReady.value = true
                refreshVoices(t)
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String) {
                        _events.tryEmit(Event.SentenceStart(utteranceId))
                    }

                    override fun onDone(utteranceId: String) {
                        _events.tryEmit(Event.SentenceDone(utteranceId))
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String) {
                        _events.tryEmit(Event.SentenceError(utteranceId))
                    }

                    override fun onError(utteranceId: String, errorCode: Int) {
                        _events.tryEmit(Event.SentenceError(utteranceId))
                    }

                    override fun onRangeStart(utteranceId: String, start: Int, end: Int, frame: Int) {
                        _events.tryEmit(Event.Range(utteranceId, start, end))
                        _events.tryEmit(Event.RangeWord(utteranceId, start, end))
                    }
                })
                ready = true
                // Motor pronto: fala a frase que estava pendente
                pending?.let { (text, id) ->
                    pending = null
                    speakSentence(text, id)
                }
            }
        }
    }

    private fun refreshVoices(t: TextToSpeech) {
        try {
            val voices = t.voices ?: return
            _availableVoices.value = voices
                .filter { !it.isNetworkConnectionRequired || it.quality >= 200 }
                .map { VoiceInfo(it.name, it.locale.toLanguageTag(), it.quality) }
                .sortedByDescending { it.quality }
        } catch (e: Exception) {
            // Algumas engines não expõem vozes; seguimos com o padrão.
        }
    }

    /** Fala uma frase isolada com id próprio (não usa fila do sistema). */
    fun speakSentence(text: String, id: String) {
        val t = tts
        // Motor ainda inicializando: guarda para falar assim que estiver pronto
        if (t == null || !ready) {
            pending = text to id
            return
        }
        t.setSpeechRate(speed)
        t.setPitch(pitch)
        voiceName?.let { name ->
            try {
                t.voices?.firstOrNull { it.name == name }?.let { t.voice = it }
            } catch (e: Exception) {
            }
        }
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    /** Adiciona frase à fila (para encadeamento sem cortes). */
    fun speakQueued(text: String, id: String) {
        val t = tts ?: return
        t.setSpeechRate(speed)
        t.setPitch(pitch)
        t.speak(text, TextToSpeech.QUEUE_ADD, null, id)
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
