package com.smartreader.app.audio.tts

/**
 * Regras puras para iniciar a narração em uma posição exata do texto:
 * o leitor detecta a palavra tocada e o serviço recorta a primeira frase
 * para começar exatamente nela.
 *
 * Funções sem estado (testáveis em JVM sem Android).
 */
object TtsStart {

    /** Localização de uma frase dentro do documento. */
    data class Span(
        val chapterIndex: Int,
        val paragraphIndex: Int,
        val offsetInPara: Int,
        val length: Int,
    )

    private fun isWordChar(c: Char) = c.isLetterOrDigit()

    /** Índice do primeiro char da palavra que contém [offset] em [text]. */
    fun wordStartIn(text: String, offset: Int): Int {
        if (text.isEmpty()) return 0
        val i = offset.coerceIn(0, text.length)
        // Dentro de uma palavra: recua até o primeiro char dela.
        if (i < text.length && isWordChar(text[i])) {
            var k = i
            while (k > 0 && isWordChar(text[k - 1])) k--
            return k
        }
        // Espaço ou fim do texto: usa a palavra logo antes…
        var k = i
        while (k > 0 && !isWordChar(text[k - 1])) k--
        if (k > 0) {
            var s = k
            while (s > 0 && isWordChar(text[s - 1])) s--
            return s
        }
        // …ou a próxima à direita.
        while (k < text.length && !isWordChar(text[k])) k++
        return k
    }

    /** A palavra que contém [offset] (para exibir na interface). */
    fun wordAt(text: String, offset: Int): String {
        val start = wordStartIn(text, offset)
        if (start >= text.length) return ""
        var end = start
        while (end < text.length && isWordChar(text[end])) end++
        return text.substring(start, end)
    }

    /**
     * Índice da frase de onde a narração deve começar:
     * 1) a frase que contém [charOffset] no parágrafo pedido;
     * 2) a primeira frase desse parágrafo (ou do próximo parágrafo equivalente);
     * 3) a primeira frase do capítulo;
     * 4) o início do documento.
     */
    fun startIndexFor(
        chapter: Int,
        paragraph: Int,
        charOffset: Int,
        spans: List<Span>,
    ): Int {
        if (charOffset > 0) {
            val hit = spans.indexOfFirst {
                it.chapterIndex == chapter && it.paragraphIndex == paragraph &&
                    charOffset >= it.offsetInPara &&
                    charOffset < it.offsetInPara + it.length
            }
            if (hit >= 0) return hit
        }
        val para = spans.indexOfFirst {
            it.chapterIndex == chapter && it.paragraphIndex >= paragraph
        }
        if (para >= 0) return para
        val chap = spans.indexOfFirst { it.chapterIndex == chapter }
        return if (chap >= 0) chap else 0
    }
}
