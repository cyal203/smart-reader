package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File

/**
 * Escolhe o parser certo para cada formato e fornece cache em memória
 * do conteúdo já convertido (evita reparse ao navegar/retomar leitura).
 */
object ParserRegistry {

    private val parsers: List<DocumentParser> = listOf(
        EpubParser(),
        HtmlParser(),
        TxtParser(),
        RtfParser(),
        DocxParser(),
        OdtParser(),
        MobiParser(),
        PptxParser(),
        XlsxParser(),
        LegacyOfficeParser(),
    )

    /** Formatos lidos por parser próprio. */
    fun parserFor(format: Format): DocumentParser? =
        parsers.firstOrNull { format in it.formats }

    /**
     * Converte o arquivo para leitura. Para PDF retorna null —
     * o PDF usa renderização nativa ([com.smartreader.app.domain.pdf]).
     * @param imagesDir onde gravar imagens embutidas (EPUB/MOBI), opcional.
     */
    fun parse(file: File, format: Format, imagesDir: File? = null): DocumentContent? {
        if (format == Format.PDF) return null
        val parser = parserFor(format)
            ?: if (format != Format.UNKNOWN) LegacyOfficeParser() else null
            ?: return null
        return parser.parse(file, format, imagesDir)
    }

    // ---- Cache em memória (LRU simples) ----
    private const val MAX_CACHE = 8
    private val cache = LinkedHashMap<String, DocumentContent>(MAX_CACHE, 0.75f, true)

    fun parseCached(
        bookId: Long,
        file: File,
        format: Format,
        imagesDir: File? = null,
    ): DocumentContent? {
        val key = "$bookId:${file.lastModified()}:${file.length()}:${imagesDir != null}"
        synchronized(cache) { cache[key] }?.let { return it }
        val content = parse(file, format, imagesDir) ?: return null
        synchronized(cache) {
            if (cache.size >= MAX_CACHE) cache.remove(cache.keys.first())
            cache[key] = content
        }
        return content
    }

    fun invalidate(bookId: Long) {
        synchronized(cache) { cache.keys.removeAll { it.startsWith("$bookId:") } }
    }
}
