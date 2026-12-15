package com.smartreader.app.audio.tts

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regras de início da narração a partir de uma palavra tocada.
 */
class TtsStartTest {

    // ---- wordStartIn: offset do primeiro char da palavra ----

    @Test
    fun `offset no meio da palavra recua para o inicio dela`() {
        assertEquals(4, TtsStart.wordStartIn("Olá mundo cruel", 6))
    }

    @Test
    fun `offset na primeira letra devolve a propria posicao`() {
        assertEquals(4, TtsStart.wordStartIn("Olá mundo cruel", 4))
    }

    @Test
    fun `offset no espaco usa a palavra anterior`() {
        // "Olá" ocupa 0..2; o espaço está em 3
        assertEquals(0, TtsStart.wordStartIn("Olá mundo", 3))
    }

    @Test
    fun `offset no fim do texto usa a ultima palavra`() {
        assertEquals(4, TtsStart.wordStartIn("Olá mundo", 9))
    }

    @Test
    fun `texto vazio devolve zero`() {
        assertEquals(0, TtsStart.wordStartIn("", 3))
    }

    @Test
    fun `apenas espacos devolve o proprio fim`() {
        assertEquals(3, TtsStart.wordStartIn("   ", 1))
    }

    // ---- wordAt: palavra para exibir na interface ----

    @Test
    fun `wordAt devolve a palavra com acento`() {
        assertEquals("Divina", TtsStart.wordAt("A Divina Meia-Elfa", 6))
    }

    @Test
    fun `wordAt em posicao invalida devolve vazio`() {
        assertEquals("", TtsStart.wordAt("   ", 1))
    }

    // ---- startIndexFor: frase de onde narrar ----

    private val spans = listOf(
        TtsStart.Span(chapterIndex = 0, paragraphIndex = 0, offsetInPara = 0, length = 16),
        TtsStart.Span(chapterIndex = 0, paragraphIndex = 0, offsetInPara = 17, length = 16),
        TtsStart.Span(chapterIndex = 0, paragraphIndex = 1, offsetInPara = 0, length = 16),
        TtsStart.Span(chapterIndex = 1, paragraphIndex = 0, offsetInPara = 0, length = 14),
    )

    @Test
    fun `charOffset no meio da primeira frase comeca nela`() {
        assertEquals(0, TtsStart.startIndexFor(0, 0, 5, spans))
    }

    @Test
    fun `charOffset na segunda frase comeca nela`() {
        assertEquals(1, TtsStart.startIndexFor(0, 0, 20, spans))
    }

    @Test
    fun `charOffset zero comeca no inicio do paragrafo`() {
        assertEquals(0, TtsStart.startIndexFor(0, 0, 0, spans))
    }

    @Test
    fun `charOffset fora do paragrafo cai no inicio dele`() {
        assertEquals(0, TtsStart.startIndexFor(0, 0, 999, spans))
    }

    @Test
    fun `paragrafo inexistente cai no inicio do capitulo`() {
        // parágrafo 2 não existe no capítulo 0 → primeira frase do capítulo
        assertEquals(0, TtsStart.startIndexFor(0, 2, 0, spans))
    }

    @Test
    fun `capitulo encontrado comeca nele`() {
        assertEquals(3, TtsStart.startIndexFor(1, 0, 0, spans))
    }

    @Test
    fun `capitulo inexistente volta ao inicio do documento`() {
        assertEquals(0, TtsStart.startIndexFor(9, 0, 0, spans))
    }
}
