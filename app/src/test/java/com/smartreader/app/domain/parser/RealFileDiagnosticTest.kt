package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File
import org.junit.Test

/** Diagnóstico com arquivos reais (ignora silenciosamente se não existirem). */
class RealFileDiagnosticTest {

    private val candidates = listOf(
        """C:\Users\Alan\Downloads\Overlord Mangá\Overlord - Volume 15 - A Divina Meia-Elfa - Maruyama Kugane.mobi""",
        """C:\Users\Alan\Downloads\Livros\Nova pasta\A pequena Dorrit - Charles Dickens (Ilustrado).mobi""",
    )

    @Test
    fun diagnosticarArquivosReais() {
        for (path in candidates) {
            val f = File(path)
            if (!f.exists()) {
                println("SKIP (nao existe): $path")
                continue
            }
            println("=== ${f.name} (${f.length()} bytes) ===")
            // Cabeçalho PalmDB
            val bytes = f.readBytes()
            if (bytes.size > 78) {
                val numRec = ((bytes[76].toInt() and 0xFF) shl 8) or (bytes[77].toInt() and 0xFF)
                val rec0 = ((bytes[78].toInt() and 0xFF) shl 24) or
                    ((bytes[79].toInt() and 0xFF) shl 16) or
                    ((bytes[80].toInt() and 0xFF) shl 8) or
                    (bytes[81].toInt() and 0xFF)
                fun u16(o: Int) = ((bytes[rec0 + o].toInt() and 0xFF) shl 8) or (bytes[rec0 + o + 1].toInt() and 0xFF)
                fun u32(o: Int) = (u16(o) shl 16) or u16(o + 2)
                println("numRecords=$numRec rec0Start=$rec0 compression=${u16(0)} textLength=${u32(4)} recordCount=${u16(8)} encryption=${u16(12)}")
                println("rec0 head: " + (0 until 40).joinToString(" ") { "%02X".format(bytes[rec0 + it]) })
                val mobiSig = String(bytes, rec0 + 16, 4)
                println("mobiSig=$mobiSig headerLen=${if (mobiSig == "MOBI") u32(20) else -1} encoding=${if (mobiSig == "MOBI") u32(28) else -1}")
            }
            try {
                val content = MobiParser().parse(f, Format.MOBI, java.nio.file.Files.createTempDirectory("diag_imgs").toFile())
                val texts = content.chapters.flatMap { it.paragraphs }
                println("OK: chapters=${content.chapters.size} paragraphs=${texts.size} fallback=${content.isFallbackText}")
                val all = texts.joinToString("") { it.text }
                println("replacementChars=${all.count { it == '\uFFFD' }} totalChars=${all.length}")
                val snip = all.substring(0, minOf(100, all.length))
                println("codepoints: " + snip.toCharArray().joinToString(" ") { "U+%04X".format(it.code) })
            } catch (e: Exception) {
                println("EXCECAO: ${e::class.simpleName}: ${e.message}")
            }
        }
    }
}
