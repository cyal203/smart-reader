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

    /** Hífen/apóstrofo conta como parte da palavra quando fica entre letras/dígitos. */
    private fun isWordJoiner(text: String, i: Int): Boolean {
        if (i !in text.indices) return false
        val c = text[i]
        if (c != '-' && c != '\u2019' && c != '\'') return false
        val prev = text.getOrNull(i - 1) ?: return false
        val next = text.getOrNull(i + 1) ?: return false
        return isWordChar(prev) && isWordChar(next)
    }

    private fun isWordPart(text: String, i: Int): Boolean =
        i in text.indices && (isWordChar(text[i]) || isWordJoiner(text, i))

    /** Índice do primeiro char da palavra que contém [offset] em [text]. */
    fun wordStartIn(text: String, offset: Int): Int {
        if (text.isEmpty()) return 0
        val i = offset.coerceIn(0, text.length)
        // Dentro de uma palavra: recua até o primeiro char dela.
        if (i < text.length && isWordPart(text, i)) {
            var k = i
            while (k > 0 && isWordPart(text, k - 1)) k--
            // não começar num joiner solto
            while (k < text.length && !isWordChar(text[k])) k++
            return k
        }
        // Espaço/pontuação: prefere a palavra à direita (onde o dedo caiu)…
        var right = i
        while (right < text.length && !isWordChar(text[right])) right++
        if (right < text.length) {
            var s = right
            while (s > 0 && isWordPart(text, s - 1)) s--
            while (s < text.length && !isWordChar(text[s])) s++
            return s
        }
        // …senão a palavra anterior.
        var left = i
        while (left > 0 && !isWordChar(text[left - 1])) left--
        var s = left
        while (s > 0 && isWordPart(text, s - 1)) s--
        while (s < text.length && !isWordChar(text[s])) s++
        return s
    }

    /** A palavra que contém [offset] (para exibir na interface). */
    fun wordAt(text: String, offset: Int): String {
        val start = wordStartIn(text, offset)
        if (start >= text.length) return ""
        var end = start
        while (end < text.length && isWordPart(text, end)) end++
        while (end > start && !isWordChar(text[end - 1])) end--
        return text.substring(start, end)
    }

    data class Trimmed(val text: String, val offsetInPara: Int)

    /**
     * Recorta uma frase para começar na palavra que contém [relOffset]
     * (offset relativo ao início da frase). Retorna null quando não há
     * recorte útil (offset no início/fora/sem palavra real).
     *
     * [offsetInPara] é o offset absoluto da frase no parágrafo original;
     * o retorno traz o offset absoluto ajustado para manter o destaque
     * de palavra (TtsSync) coerente.
     */
    fun trimToWord(text: String, offsetInPara: Int, relOffset: Int): Trimmed? {
        if (relOffset !in 1 until text.length) return null
        val wordStart = wordStartIn(text, relOffset)
        if (wordStart !in 1 until text.length) return null
        val newText = text.substring(wordStart)
        if (newText.isBlank()) return null
        return Trimmed(text = newText, offsetInPara = offsetInPara + wordStart)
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
