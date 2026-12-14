package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Constrói MOBIs mínimos (PalmDB) em memória para testar a leitura
 * do HTML interno e das imagens embutidas (como no calibre).
 */
class MobiParserTest {

    /** Monta um arquivo PalmDB com header, registro 0 (PalmDOC) e os records dados. */
    private fun buildMobi(records: List<ByteArray>): ByteArray {
        val headerSize = 78
        val tableSize = records.size * 8
        val total = headerSize + tableSize + records.sumOf { it.size }
        val buf = ByteBuffer.allocate(total).order(ByteOrder.BIG_ENDIAN)

        // Cabeçalho PalmDB
        buf.position(0)
        val name = "TESTBOOK".toByteArray()
        buf.put(name)
        buf.position(76)
        buf.putShort(records.size.toShort())

        // Tabela de offsets (8 bytes por record)
        var offset = headerSize + tableSize
        buf.position(headerSize)
        for (rec in records) {
            buf.putInt(offset)
            buf.putInt(0)
            offset += rec.size
        }

        // Records
        for (rec in records) {
            buf.put(rec)
        }
        return buf.array()
    }

    /** Registro 0: cabeçalho PalmDOC (compressão 1 = sem descompressão). */
    private fun palmDocRecord(textLength: Int, textRecords: Int): ByteArray {
        val b = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
        b.putShort(1)              // compressão: nenhuma (spec MOBI: 1)
        b.putShort(0)              // unused
        b.putInt(textLength)       // tamanho do texto
        b.putShort(textRecords.toShort()) // records de texto
        b.putShort(16384)          // recordSize
        b.putShort(0)              // sem cifra
        b.putShort(0)              // unused
        return b.array()
    }

    private fun tempFile(bytes: ByteArray): File =
        File.createTempFile("mobi_test", ".mobi").apply {
            deleteOnExit()
            writeBytes(bytes)
        }

    @Test
    fun htmlInternoViraParagrafosSemTags() {
        val html = "<html><body><h1>Capítulo Um</h1>" +
            "<p>Olá, mundo!</p><p>Segundo parágrafo.</p></body></html>"
        val textBytes = html.toByteArray(Charsets.UTF_8)
        val rec0 = palmDocRecord(textBytes.size, 1)
        val file = tempFile(buildMobi(listOf(rec0, textBytes)))

        val content = MobiParser().parse(file, Format.MOBI, null)
        val texts = content.chapters[0].paragraphs.map { it.text }

        assertTrue("fallback=${content.isFallbackText} texts=$texts", texts.any { it == "Olá, mundo!" })
        assertTrue("deveria conter o título", texts.any { it == "Capítulo Um" })
        assertFalse("nenhuma tag HTML pode aparecer", texts.any { it.contains("<p>") })
        assertFalse("nenhum atributo de classe pode aparecer", texts.any { it.contains("class=") })
    }

    @Test
    fun imagemEmbutidaPorRecindexViraCaminho() {
        val html = "<html><body><p>Figura:</p><img recindex=\"1\"/><p>Fim.</p></body></html>"
        val textBytes = html.toByteArray(Charsets.UTF_8)
        val jpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
            0, 16, 'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(),
            0, 1, 1, 0, 0, 1, 0, 1, 0, 0,
            0xFF.toByte(), 0xD9.toByte(),
        )
        val rec0 = palmDocRecord(textBytes.size, 1)
        val imagesDir = java.nio.file.Files.createTempDirectory("mobi_imgs").toFile()
        imagesDir.deleteOnExit()
        val file = tempFile(buildMobi(listOf(rec0, textBytes, jpeg)))

        val content = MobiParser().parse(file, Format.MOBI, imagesDir)
        val paragraphs = content.chapters[0].paragraphs
        val imagePara = paragraphs.firstOrNull { it.image != null }

        assertNotNull("a imagem do recindex deveria ser extraída", imagePara)
        val imgFile = File(imagePara!!.image!!)
        assertTrue("arquivo da imagem deveria existir", imgFile.exists())
        assertTrue("arquivo da imagem não deveria estar vazio", imgFile.length() > 0)
    }

    @Test
    fun textoPuroSemHtmlContinuaFuncionando() {
        val text = "Primeiro parágrafo.\n\nSegundo parágrafo."
        val textBytes = text.toByteArray(Charsets.UTF_8)
        val rec0 = palmDocRecord(textBytes.size, 1)
        val file = tempFile(buildMobi(listOf(rec0, textBytes)))

        val content = MobiParser().parse(file, Format.MOBI, null)
        val texts = content.chapters[0].paragraphs.map { it.text }

        assertTrue("texts=$texts", texts.any { it == "Primeiro parágrafo." })
        assertTrue(texts.any { it == "Segundo parágrafo." })
    }

    // ---- Vetores conhecidos do algoritmo PalmDOC (spec MOBI) ----

    @Test
    fun palmdocLiteraisEParesDeEspaco() {
        // 0x48 0x69 = "Hi" (literais < 0x80); 0xC1 = espaço + 'A' (XOR 0x80)
        val out = PalmdocDecoder.decompress(byteArrayOf(0x48, 0x69, 0xC1.toByte()))
        assertEquals("Hi A", String(out, Charsets.ISO_8859_1))
    }

    @Test
    fun palmdocRunDeLiterais() {
        // 0x03 = run de 3 literais seguintes: 0x41 0x42 0x43 = "ABC"
        val out = PalmdocDecoder.decompress(byteArrayOf(0x03, 0x41, 0x42, 0x43))
        assertEquals("ABC", String(out, Charsets.ISO_8859_1))
    }

    @Test
    fun palmdocBackReferenceDistancia1() {
        // "Hi" + par 0x8008: distância=1, comprimento=3 → repete o último byte
        val out = PalmdocDecoder.decompress(
            byteArrayOf(0x48, 0x69, 0x80.toByte(), 0x08),
        )
        assertEquals("Hiiii", String(out, Charsets.ISO_8859_1))
    }
}
