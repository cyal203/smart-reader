package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * MOBI/AZW (PalmDOC):
 * - cabeçalho PalmDB + registro 0 (compressão, codificação, título)
 * - descompressão PalmDOC (LZ77) quando aplicável
 * - metadados EXTH (autor, título)
 * - fallback: extração de strings quando HUFF/CDIC ou cifra (não suportados)
 */
class MobiParser : DocumentParser {

    override val formats = setOf(Format.MOBI, Format.AZW, Format.AZW3)

    override fun parse(file: File, format: Format): DocumentContent {
        val bytes = file.readBytes()
        return try {
            parseMobi(bytes, file, format)
        } catch (e: Exception) {
            // Fallback: extrai texto legível do arquivo (visualização compatível).
            val text = StringsExtractor.extract(bytes)
            if (text.isBlank()) throw ParserException("Não foi possível extrair o texto de ${file.name}", e)
            val paragraphs = TextUtils.toParagraphs(text)
            DocumentContent(
                title = file.nameWithoutExtension,
                chapters = listOf(Chapter("ch0", file.nameWithoutExtension, paragraphs)),
                toc = listOf(TocEntry(file.nameWithoutExtension, 0)),
                format = format,
                isFallbackText = true,
            )
        }
    }

    private fun parseMobi(bytes: ByteArray, file: File, format: Format): DocumentContent {
        if (bytes.size < 78) throw ParserException("Arquivo PalmDB truncado")
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)

        val numRecords = buf.getShort(76).toInt() and 0xFFFF
        if (numRecords < 2) throw ParserException("PalmDB sem registros de texto")

        // Tabela de offsets: 8 bytes por registro a partir do offset 78
        val recordOffsets = IntArray(numRecords)
        for (i in 0 until numRecords) {
            val pos = 78 + i * 8
            if (pos + 4 > bytes.size) break
            recordOffsets[i] = ByteBuffer.wrap(bytes, pos, 4).order(ByteOrder.BIG_ENDIAN).int
        }

        val rec0Start = recordOffsets[0]
        val rec0End = if (numRecords > 1) recordOffsets[1] else bytes.size
        val rec0 = ByteBuffer.wrap(bytes, rec0Start, rec0End - rec0Start).order(ByteOrder.BIG_ENDIAN)

        val compression = rec0.getShort(0).toInt() and 0xFFFF   // 0=nenhuma, 1=PalmDOC, 2=HUFF/CDIC
        val textLength = rec0.getInt(4)
        val recordCount = rec0.getShort(8).toInt() and 0xFFFF
        val encryption = rec0.getShort(12).toInt() and 0xFFFF  // 0=sem cifra

        if (encryption != 0) throw ParserException("Arquivo MOBI cifrado não suportado")
        if (compression == 2) throw ParserException("Compressão HUFF/CDIC não suportada")

        // Cabeçalho MOBI (offset 16 do registro 0)
        var encoding = 1252 // cp1252 por padrão
        var title: String? = null
        var author: String? = null
        var mobiHeaderLen = 0
        if (rec0.remaining() > 16 + 16 && String(bytes, rec0Start + 16, 4) == "MOBI") {
            mobiHeaderLen = rec0.getInt(20)
            encoding = rec0.getInt(28)
            // Nome completo (título embutido no PalmDB)
            val nameOffset = rec0.getInt(16 + 0x54)
            val nameLength = rec0.getInt(16 + 0x58)
            if (nameOffset in 0 until rec0.capacity() && nameLength in 1..4096 &&
                rec0Start + nameOffset + nameLength <= bytes.size
            ) {
                title = String(bytes, rec0Start + nameOffset, nameLength, charsetFor(encoding)).trim()
            }
            // EXTH após o cabeçalho MOBI
            val exthStart = rec0Start + 16 + mobiHeaderLen
            if (mobiHeaderLen > 0 && exthStart + 8 <= bytes.size &&
                String(bytes, exthStart, 4) == "EXTH"
            ) {
                val exthBuf = ByteBuffer.wrap(bytes, exthStart, bytes.size - exthStart)
                    .order(ByteOrder.BIG_ENDIAN)
                val exthCount = exthBuf.getInt(8)
                var pos = 12
                repeat(exthCount.coerceAtMost(500)) {
                    if (exthStart + pos + 8 > bytes.size) return@repeat
                    val type = exthBuf.getInt(pos)
                    val len = exthBuf.getInt(pos + 4)
                    if (len < 8 || exthStart + pos + len > bytes.size) return@repeat
                    val data = bytes.copyOfRange(exthStart + pos + 8, exthStart + pos + len)
                    when (type) {
                        100 -> author = String(data, charsetFor(encoding)).trim().ifBlank { author }
                        503 -> title = String(data, charsetFor(encoding)).trim().ifBlank { title }
                    }
                    pos += len
                }
            }
        }

        // Concatena e descomprime os registros de texto
        val sb = StringBuilder()
        val endRecord = minOf(recordCount, numRecords - 1)
        for (r in 1..endRecord) {
            if (r >= recordOffsets.size) break
            val start = recordOffsets[r]
            val end = if (r + 1 < recordOffsets.size) recordOffsets[r + 1] else bytes.size
            if (start >= end || end > bytes.size) continue
            val chunk = bytes.copyOfRange(start, end)
            val decoded = when (compression) {
                0 -> chunk
                1 -> try {
                    PalmdocDecoder.decompress(chunk)
                } catch (e: Exception) {
                    throw ParserException("Falha na descompressão PalmDOC", e)
                }
                else -> chunk
            }
            sb.append(String(decoded, charsetFor(encoding)))
        }

        var text = sb.toString().take(textLength.takeIf { it in 1..sb.length } ?: sb.length)
        text = TextUtils.normalize(text)

        // Quebras comuns do MOBI → parágrafos
        text = text.replace(Regex("\\n{3,}"), "\n\n")
        var paragraphs = TextUtils.toParagraphs(text)
        if (paragraphs.isEmpty()) throw ParserException("MOBI sem texto extraível")

        // Remove linhas de numeração de página frequentes
        if (paragraphs.size > 30) {
            val freq = paragraphs.groupingBy { it.text.trim() }.eachCount()
            val noise = freq.filterValues { it >= 4 }.keys
            paragraphs = paragraphs.filter { it.text.trim() !in noise }
        }

        val finalTitle = title?.ifBlank { null } ?: file.nameWithoutExtension
        return DocumentContent(
            title = finalTitle,
            author = author?.ifBlank { null },
            chapters = listOf(Chapter("ch0", finalTitle, paragraphs)),
            toc = listOf(TocEntry(finalTitle, 0)),
            format = format,
        )
    }

    private fun charsetFor(encoding: Int): java.nio.charset.Charset = when (encoding) {
        65001 -> Charsets.UTF_8
        1252 -> charset("windows-1252")
        else -> try {
            charset("windows-$encoding")
        } catch (e: Exception) {
            Charsets.UTF_8
        }
    }
}

/**
 * Descompressor PalmDOC (algoritmo do SDK Palm / spec MOBI).
 * Tokens: byte < 0x80 literal; 0x09/0x0A/0x0D literal;
 * distance length pair; 0xC0..0xFF = par distância/literal acentuado.
 */
object PalmdocDecoder {
    fun decompress(input: ByteArray): ByteArray {
        val out = ArrayList<Byte>(input.size * 3)
        var i = 0
        val n = input.size
        while (i < n) {
            val c = input[i].toInt() and 0xFF
            when {
                c in 0x09..0x0A || c == 0x0D || c < 0x80 -> {
                    out.add(input[i]); i++
                }
                c in 0x80..0xBF && i + 1 < n -> {
                    // 2 bytes: distância + comprimento
                    val pair = ((c and 0x3F) shl 8) or (input[i + 1].toInt() and 0xFF)
                    val distance = (pair shr 4) + 1
                    val length = (pair and 0x0F) + 2
                    copyFrom(out, distance, length)
                    i += 2
                }
                c >= 0xC0 && i + 1 < n -> {
                    // 2 bytes: distância (6 bits) + dois caracteres literal
                    val pair = ((c and 0x3F) shl 8) or (input[i + 1].toInt() and 0xFF)
                    val distance = (pair shr 4) + 1
                    copyFrom(out, distance, 1)
                    out.add(((pair and 0x0F) + 0x30).toByte())
                    i += 2
                }
                else -> { out.add(input[i]); i++ }
            }
        }
        return out.toByteArray()
    }

    private fun copyFrom(out: ArrayList<Byte>, distance: Int, length: Int) {
        val start = out.size - distance
        for (k in 0 until length) {
            val idx = start + k
            out.add(if (idx in 0 until out.size) out[idx] else 0x20)
        }
    }
}
