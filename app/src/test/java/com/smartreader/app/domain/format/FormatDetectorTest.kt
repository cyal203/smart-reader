package com.smartreader.app.domain.format

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatDetectorTest {

    @Test
    fun `detecta PDF por magic bytes`() {
        val head = "%PDF-1.7\n%âãÏÓ".toByteArray()
        assertEquals(Format.PDF, FormatDetector.detect("documento.pdf", head))
        // Mesmo com extensão errada, magic bytes vencem
        assertEquals(Format.PDF, FormatDetector.detect("arquivo.txt", head))
    }

    @Test
    fun `detecta RTF por magic bytes`() {
        val head = "{\\rtf1\\ansi Teste}".toByteArray()
        assertEquals(Format.RTF, FormatDetector.detect("doc.rtf", head))
    }

    @Test
    fun `detecta OLE (DOC legado)`() {
        val head = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte(),
        ) + ByteArray(64)
        assertEquals(Format.DOC, FormatDetector.detect("antigo.doc", head))
        // OLE com extensão XLS/PPT preserva a extensão
        assertEquals(Format.XLS, FormatDetector.detect("planilha.xls", head))
        assertEquals(Format.PPT, FormatDetector.detect("slides.ppt", head))
    }

    @Test
    fun `detecta MOBI por PalmDB header`() {
        val head = ByteArray(100)
        "BOOKMOBI".toByteArray().copyInto(head, 60)
        assertEquals(Format.MOBI, FormatDetector.detect("livro.mobi", head))
        assertEquals(Format.AZW3, FormatDetector.detect("livro.azw3", head))
    }

    @Test
    fun `detecta ZIP com extensão de EPUB`() {
        val head = byteArrayOf('P'.toByte(), 'K'.toByte(), 3, 4) + ByteArray(40)
        assertEquals(Format.EPUB, FormatDetector.detect("livro.epub", head))
        assertEquals(Format.DOCX, FormatDetector.detect("texto.docx", head))
    }

    @Test
    fun `detecta HTML`() {
        val head = "<!DOCTYPE html>\n<html><body>Olá</body></html>".toByteArray()
        assertEquals(Format.HTML, FormatDetector.detect("pagina.html", head))
    }

    @Test
    fun `fallback para extensão quando magic bytes ausentes`() {
        assertEquals(Format.TXT, FormatDetector.detect("nota.txt", "texto puro".toByteArray()))
        assertEquals(Format.EPUB, FormatDetector.detect("x.epub", ByteArray(0)))
    }

    @Test
    fun `confirmWithZip identifica EPUB real`() {
        val zipBytes = buildZip(
            "mimetype" to "application/epub+zip",
            "META-INF/container.xml" to "<container/>",
        )
        val zin = ZipInputStream(ByteArrayInputStream(zipBytes))
        assertEquals(Format.EPUB, FormatDetector.confirmWithZip("livro.epub", zin))
    }

    @Test
    fun `confirmWithZip identifica DOCX real`() {
        val zipBytes = buildZip("word/document.xml" to "<w:document/>")
        val zin = ZipInputStream(ByteArrayInputStream(zipBytes))
        assertEquals(Format.DOCX, FormatDetector.confirmWithZip("texto.docx", zin))
    }

    @Test
    fun `detectStream le cabecalho do stream`() {
        val stream = ByteArrayInputStream("%PDF-1.4".toByteArray())
        assertEquals(Format.PDF, FormatDetector.detectStream("a.pdf", stream))
    }

    private fun buildZip(vararg entries: Pair<String, String>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
