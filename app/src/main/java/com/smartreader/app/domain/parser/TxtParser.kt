package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import org.mozilla.universalchardet.UniversalDetector
import java.io.File

/** TXT: detecta automaticamente a codificação (UTF-8, ISO-8859-1, Windows-1252...). */
class TxtParser : DocumentParser {

    override val formats = setOf(Format.TXT)

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent {
        val bytes = file.readBytes()
        val charset = detectCharset(bytes)
        val text = String(bytes, charset)
        val paragraphs = TextUtils.toParagraphs(text)
        return DocumentContent(
            title = file.nameWithoutExtension,
            chapters = listOf(Chapter(id = "ch0", title = file.nameWithoutExtension, paragraphs = paragraphs)),
            toc = listOf(TocEntry(file.nameWithoutExtension, 0)),
            format = Format.TXT,
        )
    }

    companion object {
        fun detectCharset(bytes: ByteArray): java.nio.charset.Charset {
            return try {
                val detector = UniversalDetector(null)
                val chunk = if (bytes.size > 64 * 1024) bytes.copyOfRange(0, 64 * 1024) else bytes
                detector.handleData(chunk, 0, chunk.size)
                detector.dataEnd()
                val enc = detector.detectedCharset
                detector.reset()
                when {
                    enc == null -> {
                        // Sem detecção: valida UTF-8, senão assume Windows-1252 (pt-BR).
                        if (isValidUtf8(bytes)) Charsets.UTF_8
                        else charset("windows-1252")
                    }
                    enc.equals("UTF-8", true) -> Charsets.UTF_8
                    enc.equals("UTF-16LE", true) -> charset("UTF-16LE")
                    enc.equals("UTF-16BE", true) -> charset("UTF-16BE")
                    else -> charset(enc)
                }
            } catch (e: Exception) {
                Charsets.UTF_8
            }
        }

        fun isValidUtf8(bytes: ByteArray): Boolean = try {
            val charset = Charsets.UTF_8.newDecoder()
            charset.onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            charset.onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            charset.decode(java.nio.ByteBuffer.wrap(bytes))
            true
        } catch (e: Exception) {
            false
        }
    }
}
