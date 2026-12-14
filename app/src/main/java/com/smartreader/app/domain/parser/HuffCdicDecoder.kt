package com.smartreader.app.domain.parser

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Descompressão HUFF/CDIC dos registros de texto de um MOBI
 * (compressão 17480 / 0x4448 "DH"), usada por livros da Amazon e pelo
 * modo de alta compressão do Mobipocket Creator.
 *
 * Implementada a partir da especificação pública do formato (MobileRead
 * wiki / fileformats.org), que descreve:
 * - registro HUFF: tabela de 256 entradas indexada pelos 8 bits mais
 *   significativos do código (comprimento, se é definitivo, maxcode
 *   pré-deslocado) + pares min/max por comprimento (1..32);
 * - registros CDIC: dicionário de frases; cada frase é texto puro (bit 15
 *   do cabeçalho) ou ela mesma um fluxo Huffman, resolvido sob demanda.
 *
 * A janela de bits é um acumulador de 64 bits: `code` são os 32 bits a
 * partir do deslocamento `n`, e os bounds pré-deslocados não cabem em
 * 32 bits em comprimentos curtos, então tudo é computado em Long.
 */
class HuffCdicDecoder(huffRecord: ByteArray, cdicRecords: List<ByteArray>) {

    // Tabela 1: por byte inicial → comprimento, definitivo, maxcode ajustado
    private val dict1Len = IntArray(256)
    private val dict1Term = BooleanArray(256)
    private val dict1Max = LongArray(256)

    // Tabela 2: por comprimento (1..32) → mincode/maxcode ajustados
    private val minCode = LongArray(33)
    private val maxCode = LongArray(33)

    // Dicionário de frases: bytes + flag "já é texto puro"
    private class Phrase(var data: ByteArray, var plain: Boolean)
    private val phrases = ArrayList<Phrase>()

    init {
        loadHuff(huffRecord)
        cdicRecords.forEach { loadCdic(it) }
    }

    private fun loadHuff(h: ByteArray) {
        if (h.size < 24 || String(h, 0, 4) != "HUFF") {
            throw ParserException("Registro HUFF inválido")
        }
        val bb = ByteBuffer.wrap(h).order(ByteOrder.BIG_ENDIAN)
        val off1 = bb.getInt(8).coerceAtLeast(0)
        val off2 = bb.getInt(12).coerceAtLeast(0)
        if (off1 + 256 * 4 > h.size || off2 + 64 * 4 > h.size) {
            throw ParserException("Tabelas HUFF truncadas")
        }
        for (i in 0 until 256) {
            val v = bb.getInt(off1 + i * 4).toLong() and 0xFFFFFFFFL
            val len = (v and 0x1F).toInt()
            if (len == 0) throw ParserException("Entrada HUFF inválida")
            dict1Len[i] = len
            dict1Term[i] = (v and 0x80L) != 0L
            // maxcode pré-deslocado: ((raw + 1) << (32 - len)) - 1
            dict1Max[i] = (((v shr 8) + 1) shl (32 - len)) - 1
        }
        for (len in 1..32) {
            val pos = off2 + (len - 1) * 8
            val min = bb.getInt(pos).toLong() and 0xFFFFFFFFL
            val max = bb.getInt(pos + 4).toLong() and 0xFFFFFFFFL
            minCode[len] = min shl (32 - len)
            maxCode[len] = ((max + 1) shl (32 - len)) - 1
        }
    }

    private fun loadCdic(c: ByteArray) {
        if (c.size < 16 || String(c, 0, 4) != "CDIC") {
            throw ParserException("Registro CDIC inválido")
        }
        val bb = ByteBuffer.wrap(c).order(ByteOrder.BIG_ENDIAN)
        val totalPhrases = bb.getInt(8)
        val bits = bb.getInt(12).coerceIn(0, 20)
        val n = minOf(1 shl bits, totalPhrases - phrases.size)
        for (i in 0 until n) {
            val tablePos = 16 + i * 2
            if (tablePos + 2 > c.size) break
            // Offset é relativo ao byte 16 do registro
            val off = 16 + (bb.getShort(tablePos).toInt() and 0xFFFF)
            if (off + 2 > c.size) break
            val head = bb.getShort(off).toInt() and 0xFFFF
            val len = head and 0x7FFF
            val end = minOf(off + 2 + len, c.size)
            if (off + 2 > end) break
            phrases += Phrase(c.copyOfRange(off + 2, end), plain = (head and 0x8000) != 0)
        }
    }

    /** Descomprime um registro de texto. */
    fun unpack(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(data.size * 3)
        unpackBits(data, out, 0)
        return out.toByteArray()
    }

    private fun unpackBits(data: ByteArray, out: ByteArrayOutputStream, depth: Int) {
        if (depth > 32) throw ParserException("Dicionário CDIC com referência circular")
        if (data.isEmpty()) return
        // 8 bytes de folga no fim: a janela de 64 bits sempre tem o que ler
        val padded = data + ByteArray(8)
        var bitsLeft = data.size * 8L
        var pos = 0
        var x = readU64(padded, 0)
        var n = 32

        while (true) {
            if (n <= 0) {
                pos += 4
                if (pos + 8 > padded.size) break
                x = readU64(padded, pos)
                n += 32
            }
            val code = (x ushr n) and 0xFFFFFFFFL
            val first = ((code shr 24) and 0xFFL).toInt()
            var len = dict1Len[first]
            var max = dict1Max[first]
            if (!dict1Term[first]) {
                // Código longo: sobe o comprimento até caber no intervalo
                while (len < 32 && code < minCode[len]) len++
                max = maxCode[len]
            }
            n -= len
            bitsLeft -= len
            if (bitsLeft < 0) break

            val idx = ((max - code) ushr (32 - len)).toInt()
            if (idx !in phrases.indices) break

            val p = phrases[idx]
            if (!p.plain) {
                // Frase ela mesma comprimida: resolve e memoriza
                val nested = ByteArrayOutputStream()
                unpackBits(p.data, nested, depth + 1)
                p.data = nested.toByteArray()
                p.plain = true
            }
            out.write(p.data)
        }
    }

    private fun readU64(b: ByteArray, at: Int): Long {
        var v = 0L
        for (i in 0 until 8) {
            v = (v shl 8) or
                (if (at + i < b.size) b[at + i].toLong() and 0xFF else 0L)
        }
        return v
    }
}
