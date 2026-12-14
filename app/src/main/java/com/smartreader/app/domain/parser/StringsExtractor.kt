package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File

/**
 * Extração genérica de texto legível de binários (DOC/PPT/XLS legados,
 * MOBI com compressão não suportada, AZW3...).
 *
 * Busca sequências imprimíveis em ASCII e UTF-16LE — uma "visualização
 * compatível" que preserva o arquivo original (conforme requisito do projeto).
 */
object StringsExtractor {

    private const val MIN_RUN = 5

    fun extract(bytes: ByteArray): String {
        val runs = mutableListOf<String>()

        // ASCII / Latin-1 imprimível
        val ascii = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 0x20..0x7E || c == 0x09 || c == 0x0A || c in 0xC0..0xFF) {
                ascii.append(c.toChar())
            } else {
                if (ascii.length >= MIN_RUN) runs.add(ascii.toString())
                ascii.setLength(0)
            }
        }
        if (ascii.length >= MIN_RUN) runs.add(ascii.toString())

        // UTF-16LE: char imprimível seguido de 0x00
        val utf16 = StringBuilder()
        var i = 0
        while (i + 1 < bytes.size) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt() and 0xFF
            if (hi == 0 && (lo in 0x20..0x7E || lo in 0x09..0x0A)) {
                utf16.append(lo.toChar())
                i += 2
            } else {
                if (utf16.length >= MIN_RUN) runs.add(utf16.toString())
                utf16.setLength(0)
                i += 2
            }
        }
        if (utf16.length >= MIN_RUN) runs.add(utf16.toString())

        // Junta e filtra ruído (endereços hex longos, caminhos de sistema)
        return runs
            .map { it.replace(Regex("[ \\t]+"), " ").trim() }
            .filter { run ->
                run.length >= MIN_RUN &&
                    run.any { it.isLetter() } &&
                    !run.startsWith("Microsoft Corporation") &&
                    !Regex("^0x[0-9A-Fa-f]{8}$").matches(run)
            }
            .distinct()
            .joinToString("\n")
    }

    fun extract(file: File): String = extract(file.readBytes())
}

/** Fallback para DOC/PPT/XLS legados (OLE compound files). */
class LegacyOfficeParser : DocumentParser {

    override val formats = setOf(Format.DOC, Format.PPT, Format.XLS)

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent {
        val text = StringsExtractor.extract(file)
        if (text.isBlank()) {
            throw ParserException(
                "Não foi possível extrair o texto de ${file.name} ($format). " +
                    "Converta o arquivo para DOCX/PPTX/XLSX ou PDF e importe novamente."
            )
        }
        val paragraphs = TextUtils.toParagraphs(text)
        return DocumentContent(
            title = file.nameWithoutExtension,
            chapters = listOf(Chapter("ch0", file.nameWithoutExtension, paragraphs)),
            toc = listOf(TocEntry(file.nameWithoutExtension, 0)),
            format = format,
            isFallbackText = true,
        )
    }
}
