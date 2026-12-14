package com.smartreader.app.domain.format

import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Identificação automática do formato: combina extensão + "magic bytes"
 * (assinatura binária) + inspeção do conteúdo interno quando é ZIP.
 */
object FormatDetector {

    data class Result(val format: Format, val confidence: Confidence) {
        enum class Confidence { HIGH, MEDIUM, LOW }
    }

    fun detect(fileName: String, head: ByteArray): Format {
        val ext = fileName.substringAfterLast('.', "").removeSuffix("/")
        val byExt = Format.fromExtension(ext)
        val byMagic = detectByMagic(head)

        // Magic bytes têm prioridade quando são inequívocos.
        return when (byMagic) {
            Magic.PDF -> Format.PDF
            Magic.RTF -> Format.RTF
            Magic.OLE -> if (byExt in setOf(Format.XLS, Format.PPT)) byExt else Format.DOC
            Magic.PALM_MOBI -> if (byExt == Format.AZW3) Format.AZW3 else
                if (byExt == Format.AZW) Format.AZW else Format.MOBI
            Magic.ZIP -> resolveZip(head, byExt)
            Magic.HTML -> if (byExt == Format.HTM) Format.HTM else Format.HTML
            Magic.NONE -> byExt
        }
    }

    /** Lê a assinatura inicial do arquivo para identificação. */
    fun detectStream(fileName: String, input: InputStream): Format {
        val head = ByteArray(8 * 1024)
        val read = input.read(head)
        return detect(fileName, if (read > 0) head.copyOf(read) else ByteArray(0))
    }

    private enum class Magic { PDF, RTF, OLE, PALM_MOBI, ZIP, HTML, NONE }

    private fun detectByMagic(head: ByteArray): Magic = when {
        head.size >= 4 && head[0] == '%'.toByte() &&
            String(head, 0, 4) == "%PDF" -> Magic.PDF
        head.size >= 5 && String(head, 0, 5) == "{\\rtf" -> Magic.RTF
        head.size >= 8 && head.copyOfRange(0, 8).contentEquals(
            byteArrayOf(
                0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
                0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte(),
            )
        ) -> Magic.OLE
        head.size >= 68 && looksLikePalmDoc(head) -> Magic.PALM_MOBI
        head.size >= 4 && head[0] == 'P'.toByte() && head[1] == 'K'.toByte() &&
            (head[2].toInt() == 3 || head[2].toInt() == 5 || head[2].toInt() == 7) -> Magic.ZIP
        looksLikeHtml(head) -> Magic.HTML
        else -> Magic.NONE
    }

    /** PalmDB: "BOOKMOBI" ou "TEXtMOBI" no offset 60. */
    private fun looksLikePalmDoc(head: ByteArray): Boolean {
        if (head.size < 68) return false
        val type = String(head, 60, 8)
        return type == "BOOKMOBI" || type == "TEXtMOBI" || type == "TEXtREXT"
    }

    private fun looksLikeHtml(head: ByteArray): Boolean {
        val text = String(head).trimStart().lowercase()
        return text.startsWith("<!doctype html") || text.startsWith("<html") ||
            text.startsWith("<head") || text.startsWith("<body")
    }

    /** Arquivos ZIP: diferencia EPUB/DOCX/ODT/PPTX/XLSX pela extensão; a
     *  confirmação interna é feita na importação via [confirmWithZip]. */
    private fun resolveZip(head: ByteArray, byExt: Format): Format =
        if (byExt in setOf(Format.EPUB, Format.DOCX, Format.ODT, Format.PPTX, Format.XLSX)) {
            byExt
        } else {
            byExt
        }

    /** Confirma o formato abrindo o ZIP real (usado na importação). */
    fun confirmWithZip(fileName: String, zip: ZipInputStream): Format {
        val entries = mutableSetOf<String>()
        while (true) {
            val entry = zip.nextEntry ?: break
            entries.add(entry.name)
            if (entries.size > 50) break
        }
        return when {
            "mimetype" in entries && "META-INF/container.xml" in entries -> Format.EPUB
            "word/document.xml" in entries -> Format.DOCX
            "content.xml" in entries && "mimetype" in entries -> Format.ODT
            "ppt/presentation.xml" in entries -> Format.PPTX
            "xl/workbook.xml" in entries -> Format.XLSX
            else -> detect(fileName, ByteArray(0))
        }
    }
}
