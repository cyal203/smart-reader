package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format

/** Estilo de um parágrafo dentro do documento. */
enum class ParagraphStyle { BODY, HEADING1, HEADING2, HEADING3, QUOTE, CODE, LIST_ITEM, TITLE }

/** Unidade de texto renderizável no leitor. */
data class Paragraph(
    val text: String,
    val style: ParagraphStyle = ParagraphStyle.BODY,
    /** Caminho absoluto de imagem embutida no documento (EPUB/MOBI), se houver. */
    val image: String? = null,
)

/** Capítulo/seção do documento. */
data class Chapter(
    val id: String,
    val title: String,
    val paragraphs: List<Paragraph>,
)

/** Item do sumário navegável. */
data class TocEntry(
    val title: String,
    val chapterIndex: Int,
    /** Anchor opcional dentro do capítulo (EPUB). */
    val anchor: String? = null,
)

/** Modelo completo de um documento já convertido para leitura. */
data class DocumentContent(
    val title: String,
    val author: String? = null,
    val language: String? = null,
    val description: String? = null,
    val chapters: List<Chapter>,
    val toc: List<TocEntry>,
    val format: Format,
    /** Bytes da capa, quando extraída do arquivo (EPUB). */
    val coverBytes: ByteArray? = null,
    /** Indica que o texto veio de extração genérica (fallback/OCR). */
    val isFallbackText: Boolean = false,
) {
    val totalParagraphs: Int = chapters.sumOf { it.paragraphs.size }

    companion object {
        fun empty(format: Format = Format.UNKNOWN) = DocumentContent(
            title = "", chapters = emptyList(), toc = emptyList(), format = format,
        )
    }
}

/**
 * Posição de leitura serializável: "ch=<índice do capítulo>;<p=<parágrafo>>".
 * Usada para retomar a leitura, sincronizar o TTS e a leitura dinâmica.
 */
object Position {
    fun of(chapterIndex: Int, paragraphIndex: Int = 0) = "ch=$chapterIndex;p=$paragraphIndex"

    fun chapterIndex(key: String?): Int =
        key?.substringAfter("ch=", "")?.substringBefore(";")?.toIntOrNull() ?: 0

    fun paragraphIndex(key: String?): Int =
        key?.substringAfter("p=", "")?.substringBefore(";")?.toIntOrNull() ?: 0
}
