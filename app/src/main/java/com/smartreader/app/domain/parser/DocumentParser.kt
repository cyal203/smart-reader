package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File

/** Parser que converte um arquivo importado em [DocumentContent]. */
interface DocumentParser {
    /** Formatos atendidos por este parser. */
    val formats: Set<Format>

    /**
     * Converte o arquivo em conteúdo de leitura.
     * @param imagesDir diretório onde gravar imagens embutidas (opcional).
     * @throws ParserException quando o arquivo não puder ser convertido.
     */
    fun parse(file: File, format: Format, imagesDir: File? = null): DocumentContent
}

class ParserException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Helpers comuns a todos os parsers de texto. */
object TextUtils {

    /** Normaliza espaços em branco preservando quebras de parágrafo. */
    fun normalize(text: String): String =
        text.replace("\r\n", "\n").replace('\r', '\n')
            .replace(Regex("[ \t\u00A0]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

    /** Divide texto bruto em parágrafos inteligentes. */
    fun toParagraphs(raw: String): List<Paragraph> {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return emptyList()

        // Prefere quebras em linha dupla; se não houver, usa quebra simples.
        val blocks = if (normalized.contains("\n\n")) {
            normalized.split(Regex("\n\n+"))
        } else {
            normalized.split('\n')
        }
        return blocks.mapNotNull { block ->
            val text = block.replace('\n', ' ').trim()
            if (text.isEmpty()) null else Paragraph(text, styleFor(text))
        }
    }

    /** Heurística de estilo: títulos curtos em caixa alta ou numerados. */
    private fun styleFor(text: String): ParagraphStyle = when {
        text.length <= 80 && text == text.uppercase() &&
            text.any { it.isLetter() } && !text.endsWith(".") -> ParagraphStyle.HEADING1
        Regex("^#{1,6}\\s").containsMatchIn(text) ->
            ParagraphStyle.HEADING1
        else -> ParagraphStyle.BODY
    }

    /** Remove marcadores de cabeçalhos/rodapés de página comuns em digitalizados. */
    fun stripNoise(text: String): String {
        val lines = text.lines()
        if (lines.size < 4) return text
        // Detecta linhas curtas repetidas (cabeçalho/rodapé) em ≥3 páginas.
        val freq = lines.filter { it.trim().length in 1..60 }
            .groupingBy { it.trim() }.eachCount()
        val repeated = freq.filterValues { it >= 3 && it >= lines.size / 8 }.keys
        return lines.filter { it.trim() !in repeated }.joinToString("\n")
    }
}
