package com.smartreader.app.domain.format

/**
 * Formatos de arquivo suportados pelo Smart Reader.
 */
enum class Format(val extension: String, val label: String) {
    PDF("pdf", "PDF"),
    EPUB("epub", "EPUB"),
    DOC("doc", "DOC"),
    DOCX("docx", "DOCX"),
    TXT("txt", "TXT"),
    RTF("rtf", "RTF"),
    HTML("html", "HTML"),
    HTM("htm", "HTML"),
    MOBI("mobi", "MOBI"),
    AZW("azw", "AZW"),
    AZW3("azw3", "AZW3"),
    ODT("odt", "ODT"),
    PPT("ppt", "PPT"),
    PPTX("pptx", "PPTX"),
    XLS("xls", "XLS"),
    XLSX("xlsx", "XLSX"),
    UNKNOWN("bin", "Desconhecido");

    /** Leitura em voz alta / renderização textual é possível para o formato? */
    val isTextual: Boolean
        get() = this in TEXT_FORMATS

    companion object {
        val TEXT_FORMATS = setOf(
            EPUB, TXT, RTF, HTML, HTM, MOBI, AZW, AZW3, DOCX, ODT, PPTX, XLSX, DOC, PPT, XLS
        )

        /** Formatos com leitor nativo de formatação (renderização fiel). */
        val PAGED_FORMATS = setOf(PDF)

        /** Formatos exibidos como texto estruturado (visualização compatível). */
        val VIEWER_FORMATS = setOf(PPT, PPTX, XLS, XLSX, DOC, PPT)

        fun fromExtension(ext: String): Format =
            entries.firstOrNull { it.extension.equals(ext, ignoreCase = true) }
                ?: when (ext.lowercase()) {
                    "text" -> TXT
                    "xhtml", "htm" -> HTM
                    "kf8" -> AZW3
                    else -> UNKNOWN
                }
    }
}
