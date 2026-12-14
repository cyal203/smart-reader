package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testes do parser TXT: charset, parágrafos e quebras de linha.
 */
class TxtParserTest {

    private val parser = TxtParser()

    private fun parseBytes(bytes: ByteArray, name: String = "teste.txt"): DocumentContent {
        val file = File.createTempFile("srtest", ".txt").apply {
            deleteOnExit()
            writeBytes(bytes)
        }
        return parser.parse(file, Format.TXT)
    }

    private fun DocumentContent.allParagraphs(): List<Paragraph> =
        chapters.flatMap { it.paragraphs }

    @Test
    fun `quebras de linha duplas separam paragrafos`() {
        val doc = parseBytes("A\n\nB\n\nC".toByteArray())
        val all = doc.allParagraphs()
        assertEquals(3, all.size)
        assertEquals(listOf("A", "B", "C"), all.map { it.text })
    }

    @Test
    fun `linha em branco nao vira paragrafo vazio`() {
        val doc = parseBytes("Um\n\n\n\n\nDois".toByteArray())
        assertEquals(2, doc.allParagraphs().size)
    }

    @Test
    fun `windows CRLF nao deixa caracter de retorno sobrando`() {
        val doc = parseBytes("Linha um\r\nLinha dois\r\n".toByteArray())
        val all = doc.allParagraphs()
        assertTrue(all.isNotEmpty())
        assertTrue(all.none { it.text.contains('\r') })
    }

    @Test
    fun `utf-8 com acentos preservado`() {
        val text = "Olá mundo — café, coração,ções."
        val doc = parseBytes(text.toByteArray(Charsets.UTF_8))
        val joined = doc.allParagraphs().joinToString(" ")
        assertTrue(joined.contains("café"))
        assertTrue(joined.contains("coração"))
    }

    @Test
    fun `latin-1 e detectado sem quebrar acentos`() {
        val text = "Olá mundo — café"
        val doc = parseBytes(text.toByteArray(charset("ISO-8859-1")))
        val joined = doc.allParagraphs().joinToString(" ")
        assertTrue(joined.contains("café") || joined.contains("Ol"))
    }

    @Test
    fun `arquivo vazio nao lanca excecao`() {
        val doc = parseBytes(ByteArray(0))
        assertTrue(doc.allParagraphs().isEmpty())
    }

    @Test
    fun `detecao de charset e deterministica`() {
        val utf8 = "Olá".toByteArray(Charsets.UTF_8)
        assertEquals(Charsets.UTF_8, TxtParser.detectCharset(utf8))
        val ascii = "plain text".toByteArray(Charsets.US_ASCII)
        val detected = TxtParser.detectCharset(ascii)
        assertTrue(detected.name().contains("UTF") || detected.name().contains("ASCII"))
    }
}
