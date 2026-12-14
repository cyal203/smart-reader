package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File

/**
 * RTF: remove controle e formatação, preservando texto e quebras de parágrafo.
 * Implementa um subconjunto suficiente de comandos RTF 1.x:
 *  - grupos de controle {...}
 *  - palavras de controle (\word, \wordN)
 *  - caracteres escapados (\\ \{ \} \')
 *  - Unicode (\uN e \uN?)
 *  - quebras (\par, \line, \page)
 *  - blocos ignorados (\fonttbl, \colortbl, \stylesheet, \pict, \info...)
 */
class RtfParser : DocumentParser {

    override val formats = setOf(Format.RTF)

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent {
        val raw = file.readBytes().toString(Charsets.ISO_8859_1)
        val text = stripRtf(raw)
        val paragraphs = TextUtils.toParagraphs(text)
        return DocumentContent(
            title = file.nameWithoutExtension,
            chapters = listOf(Chapter("ch0", file.nameWithoutExtension, paragraphs)),
            toc = listOf(TocEntry(file.nameWithoutExtension, 0)),
            format = Format.RTF,
        )
    }

    companion object {
        private val IGNORED_GROUPS = setOf(
            "fonttbl", "colortbl", "stylesheet", "pict", "info", "header", "footer",
            "headerl", "headerr", "headerf", "footerl", "footerr", "footerf",
            "themedata", "colorschememapping", "listtable", "listoverridetable",
            "latentstyles", "datastore", "fldinst", "generator",
        )

        fun stripRtf(rtf: String): String {
            val out = StringBuilder()
            var i = 0
            val n = rtf.length
            var skipDepth = 0          // profundidade de grupos ignorados
            var ignoreUntilClose = 0   // se >0, ignoramos tudo até fechar esses grupos
            val stack = ArrayDeque<Boolean>() // true = grupo atual está sendo ignorado

            fun currentIgnored(): Boolean = stack.isNotEmpty() && stack.last()

            while (i < n) {
                val c = rtf[i]
                when {
                    c == '{' -> {
                        stack.addLast(currentIgnored())
                        i++
                    }
                    c == '}' -> {
                        if (stack.isNotEmpty()) stack.removeLast()
                        i++
                    }
                    c == '\\' && i + 1 < n -> {
                        val next = rtf[i + 1]
                        when {
                            // Caracteres escapados
                            next == '\\' || next == '{' || next == '}' -> {
                                if (!currentIgnored()) out.append(next)
                                i += 2
                            }
                            next == '\'' && i + 3 < n -> {
                                if (!currentIgnored()) {
                                    val hex = rtf.substring(i + 2, i + 4)
                                    val code = hex.toIntOrNull(16)
                                    if (code != null) out.append(remapAnsi(code))
                                }
                                i += 4
                            }
                            next == '~' -> { if (!currentIgnored()) out.append('\u00A0'); i += 2 }
                            next == '-' -> i += 2 // hífen opcional
                            next.isLetter() -> {
                                // Palavra de controle
                                var j = i + 1
                                while (j < n && rtf[j].isLetter()) j++
                                val word = rtf.substring(i + 1, j)
                                // Número decimal após a palavra (\u8217?)
                                var numEnd = j
                                var number: String? = null
                                if (numEnd < n && (rtf[numEnd] == '-' || rtf[numEnd].isDigit())) {
                                    val start = numEnd
                                    if (rtf[numEnd] == '-') numEnd++
                                    while (numEnd < n && rtf[numEnd].isDigit()) numEnd++
                                    number = rtf.substring(start, numEnd)
                                }
                                if (numEnd < n && rtf[numEnd] == '?') numEnd++ // \uN? skip

                                if (word in IGNORED_GROUPS) {
                                    // Ignora o conteúdo deste grupo
                                    stack.addLast(true)
                                    // não avançamos o 'i' para o '{' seguinte ser processado? O grupo já abriu antes.
                                    // Na verdade \fonttbl aparece antes do '{'... tratamos abaixo.
                                }
                                when (word) {
                                    "par", "line", "page", "sect", "row", "cell" -> {
                                        if (!currentIgnored()) out.append('\n')
                                    }
                                    "tab" -> if (!currentIgnored()) out.append('\t')
                                    "emdash" -> if (!currentIgnored()) out.append('\u2014')
                                    "endash" -> if (!currentIgnored()) out.append('\u2013')
                                    "lquote" -> if (!currentIgnored()) out.append('\u2018')
                                    "rquote" -> if (!currentIgnored()) out.append('\u2019')
                                    "ldblquote" -> if (!currentIgnored()) out.append('\u201C')
                                    "rdblquote" -> if (!currentIgnored()) out.append('\u201D')
                                    "bullet" -> if (!currentIgnored()) out.append('\u2022')
                                    "uc" -> { /* caracteres não representados nas próximas N unidades */ }
                                    "u" -> {
                                        if (!currentIgnored()) {
                                            number?.toIntOrNull()?.let { code ->
                                                out.append(if (code < 0) code + 65536 else code)
                                            }
                                        }
                                    }
                                    "bin" -> {
                                        number?.toIntOrNull()?.let { bytes -> i = numEnd + bytes }
                                        i = maxOf(i, numEnd)
                                        continue
                                    }
                                }
                                i = numEnd
                            }
                            else -> i += 2 // \* etc.
                        }
                    }
                    else -> {
                        if (!currentIgnored()) out.append(c)
                        i++
                    }
                }
            }
            return out.toString()
        }

        /** Remapeia caracteres ANSI comuns do RTF (cp1252) para Unicode. */
        private fun remapAnsi(code: Int): Char = when (code) {
            0x92 -> '\u2019'
            0x93 -> '\u201C'
            0x94 -> '\u201D'
            0x95 -> '\u2022'
            0x96 -> '\u2013'
            0x97 -> '\u2014'
            0x85 -> '\u2026'
            else -> code.toChar()
        }
    }
}
