package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.jsoup.Jsoup

/**
 * MOBI/AZW (PalmDOC + KF8 básico):
 * - cabeçalho PalmDB + registro 0 (compressão, codificação, título)
 * - descompressão PalmDOC (LZ77) quando aplicável
 * - metadados EXTH (autor, título, capa no offset 201)
 * - o texto interno é **HTML** (como no calibre): convertido com
 *   [HtmlToParagraphs] em vez de jogar as tags cruas na tela
 * - imagens embutidas extraídas dos resource records (recindex)
 * - fallback: extração de strings quando HUFF/CDIC ou cifra (não suportados)
 */
class MobiParser : DocumentParser {

    override val formats = setOf(Format.MOBI, Format.AZW, Format.AZW3)

    private data class MobiResult(
        val title: String?,
        val author: String?,
        val paragraphs: List<Paragraph>,
        val cover: ByteArray?,
        val isHtml: Boolean,
    )

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent {
        val bytes = file.readBytes()
        return try {
            val r = parseMobi(bytes, file, imagesDir)
            val title = r.title?.ifBlank { null } ?: file.nameWithoutExtension
            DocumentContent(
                title = title,
                author = r.author?.ifBlank { null },
                chapters = listOf(Chapter("ch0", title, r.paragraphs)),
                toc = listOf(TocEntry(title, 0)),
                format = format,
                coverBytes = r.cover,
            )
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

    private fun parseMobi(bytes: ByteArray, file: File, imagesDir: File?): MobiResult {
        if (bytes.size < 78) throw ParserException("Arquivo PalmDB truncado")
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)

        val numRecords = buf.getShort(76).toInt() and 0xFFFF
        if (numRecords < 2) throw ParserException("PalmDB sem registros de texto")

        // Tabela de offsets: 8 bytes por registro a partir do offset 78.
        // Atenção: usar get absoluto num buffer "wrap(bytes, off, len)"
        // indexa a partir do início do array — por isso as leituras
        // usam o buffer do arquivo inteiro com offset absoluto.
        val recordOffsets = IntArray(numRecords)
        for (i in 0 until numRecords) {
            val pos = 78 + i * 8
            if (pos + 4 > bytes.size) break
            recordOffsets[i] = buf.getInt(pos)
        }

        val rec0Start = recordOffsets[0]
        val rec0End = if (numRecords > 1) recordOffsets[1] else bytes.size
        val rec0Len = rec0End - rec0Start
        if (rec0Start <= 0 || rec0Len < 16) throw ParserException("Registro 0 inválido")

        fun u16(off: Int) = buf.getShort(rec0Start + off).toInt() and 0xFFFF
        fun u32(off: Int) = buf.getInt(rec0Start + off)

        // Tabela oficial da spec MOBI:
        //   1 = sem compressão, 2 = PalmDOC (LZ77), 17480 = HUFF/CDIC
        val compression = u16(0)
        val textLength = u32(4)
        val recordCount = u16(8)
        val encryption = u16(12)   // 0=sem cifra

        if (encryption != 0) throw ParserException("Arquivo MOBI cifrado não suportado")
        if (compression !in setOf(1, 2, 17480)) {
            throw ParserException("Compressão MOBI desconhecida ($compression)")
        }

        // Cabeçalho MOBI (offset 16 do registro 0)
        var encoding = 1252 // cp1252 por padrão
        var title: String? = null
        var author: String? = null
        var mobiHeaderLen = 0
        var coverOffset = -1
        if (rec0Len > 16 + 16 && String(bytes, rec0Start + 16, 4) == "MOBI") {
            mobiHeaderLen = u32(20)
            encoding = u32(28)
            // Nome completo (título embutido no PalmDB)
            val nameOffset = u32(16 + 0x54)
            val nameLength = u32(16 + 0x58)
            if (nameOffset in 0 until rec0Len && nameLength in 1..4096 &&
                rec0Start + nameOffset + nameLength <= bytes.size
            ) {
                title = String(bytes, rec0Start + nameOffset, nameLength, charsetFor(encoding)).trim()
            }
            // EXTH após o cabeçalho MOBI
            val exthStart = rec0Start + 16 + mobiHeaderLen
            if (mobiHeaderLen > 0 && exthStart + 8 <= bytes.size &&
                String(bytes, exthStart, 4) == "EXTH"
            ) {
                val exthCount = buf.getInt(exthStart + 8)
                var pos = 12
                repeat(exthCount.coerceIn(0, 500)) {
                    if (exthStart + pos + 8 > bytes.size) return@repeat
                    val type = buf.getInt(exthStart + pos)
                    val len = buf.getInt(exthStart + pos + 4)
                    if (len < 8 || exthStart + pos + len > bytes.size) return@repeat
                    val data = bytes.copyOfRange(exthStart + pos + 8, exthStart + pos + len)
                    when (type) {
                        100 -> author = String(data, charsetFor(encoding)).trim().ifBlank { author }
                        503 -> title = String(data, charsetFor(encoding)).trim().ifBlank { title }
                        // 201 = cover offset (índice sobre o primeiro record de imagem)
                        201 -> if (data.size >= 4) {
                            coverOffset = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN).int
                        }
                    }
                    pos += len
                }
            }
        }

        // Concatena e descomprime os registros de texto
        // (1 = sem compressão, 2 = PalmDOC LZ77, 17480 = HUFF/CDIC)
        val huffDecoder = if (compression == 17480) {
            val huffIndex = if (mobiHeaderLen >= 0x74) u32(16 + 0x70) else 0
            val huffCount = if (mobiHeaderLen >= 0x78) u32(16 + 0x74) else 0
            if (huffIndex <= 0 || huffCount < 2 || huffIndex + huffCount > numRecords) {
                throw ParserException("Registros HUFF/CDIC ausentes")
            }
            fun recordBytes(idx: Int): ByteArray {
                val s = recordOffsets[idx]
                val e = if (idx + 1 < recordOffsets.size) recordOffsets[idx + 1] else bytes.size
                return bytes.copyOfRange(s, e)
            }
            HuffCdicDecoder(
                recordBytes(huffIndex),
                (1 until huffCount).map { recordBytes(huffIndex + it) },
            )
        } else null

        val chunks = mutableListOf<ByteArray>()
        val endRecord = minOf(recordCount, numRecords - 1)
        for (r in 1..endRecord) {
            if (r >= recordOffsets.size) break
            val start = recordOffsets[r]
            val end = if (r + 1 < recordOffsets.size) recordOffsets[r + 1] else bytes.size
            if (start >= end || end > bytes.size) continue
            val chunk = bytes.copyOfRange(start, end)
            chunks += when (compression) {
                1 -> chunk
                2 -> try {
                    PalmdocDecoder.decompress(chunk)
                } catch (e: Exception) {
                    throw ParserException("Falha na descompressão PalmDOC", e)
                }
                else -> try {
                    huffDecoder!!.unpack(chunk)
                } catch (e: Exception) {
                    throw ParserException("Falha na descompressão HUFF/CDIC", e)
                }
            }
        }

        // Codificação: a do cabeçalho MOBI, mas se ela diz cp1252 e os
        // bytes são UTF-8 válido, usa UTF-8 (muitos geradores marcam errado).
        val allBytes = if (chunks.size == 1) chunks[0] else chunks.reduce { a, b -> a + b }
        // O cabeçalho 65001 é confiável: bytes inválidos isolados viram
        // U+FFFD (raros), enquanto Latin-1 destruiria TODOS os acentos.
        // Só inverte quando o cabeçalho diz cp1252 e os bytes são UTF-8.
        val charset = when {
            encoding == 65001 -> Charsets.UTF_8
            isValidUtf8(allBytes) -> Charsets.UTF_8
            else -> charsetFor(encoding)
        }
        val sb = StringBuilder()
        chunks.forEach { sb.append(String(it, charset)) }

        var text = sb.toString().take(textLength.takeIf { it in 1..sb.length } ?: sb.length)
        text = TextUtils.normalize(text)

        // ---- Resource records: imagens embutidas ----
        // Registros de texto: 1..recordCount. Os demais são recursos.
        val imageResources = mutableListOf<ByteArray>()
        for (r in (recordCount + 1) until numRecords) {
            if (r >= recordOffsets.size) break
            val start = recordOffsets[r]
            val end = if (r + 1 < recordOffsets.size) recordOffsets[r + 1] else bytes.size
            if (start <= 0 || start >= end || end > bytes.size) continue
            val chunk = bytes.copyOfRange(start, end)
            if (isImage(chunk)) imageResources += chunk
        }

        val cover = coverOffset.takeIf { it in imageResources.indices }
            ?.let { imageResources[it] }
            // Fallback (como o calibre): sem EXTH 201, a primeira imagem
            // costuma ser a capa
            ?: imageResources.firstOrNull()

        // ---- Texto: HTML interno (como no calibre) ou texto puro ----
        val looksHtml = HTML_HINT.containsMatchIn(text)
        val paragraphs: List<Paragraph> = if (looksHtml) {
            val doc = Jsoup.parse(text)
            HtmlToParagraphs.convert(doc.body() ?: doc) { ref ->
                saveImage(ref, imageResources, imagesDir)
            }
        } else {
            text = text.replace(Regex("\\n{3,}"), "\n\n")
            TextUtils.toParagraphs(text)
        }
        if (paragraphs.isEmpty()) throw ParserException("MOBI sem texto extraível")

        // Remove linhas de numeração de página frequentes (só em texto puro)
        val finalParagraphs = if (!looksHtml && paragraphs.size > 30) {
            val freq = paragraphs.groupingBy { it.text.trim() }.eachCount()
            val noise = freq.filterValues { it >= 4 }.keys
            paragraphs.filter { it.text.trim() !in noise }
        } else paragraphs

        return MobiResult(title, author, finalParagraphs, cover, looksHtml)
    }

    /** `recindex:N` (mobi7) → arquivo salvo em imagesDir. */
    private fun saveImage(
        ref: String,
        resources: List<ByteArray>,
        imagesDir: File?,
    ): String? {
        if (imagesDir == null) return null
        val idx = ref.substringAfter("recindex:", "").toIntOrNull() ?: return null
        val res = resources.getOrNull(idx - 1) ?: return null
        if (!isImage(res)) return null
        return try {
            imagesDir.mkdirs()
            val ext = when {
                res.size > 3 && res[0] == 0xFF.toByte() -> "jpg"
                res.size > 3 && res[1] == 0x50.toByte() && res[2] == 0x4E.toByte() -> "png"
                res.size > 3 && res[0] == 0x47.toByte() -> "gif"
                else -> "jpg"
            }
            val out = File(imagesDir, "mobi_${idx}.$ext")
            if (!out.exists() || out.length() == 0L) out.writeBytes(res)
            out.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    private fun isImage(b: ByteArray): Boolean {
        if (b.size < 4) return false
        val b0 = b[0].toInt() and 0xFF
        val b1 = b[1].toInt() and 0xFF
        val b2 = b[2].toInt() and 0xFF
        return (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) ||           // JPEG
            (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E) ||              // PNG
            (b0 == 0x47 && b1 == 0x49 && b2 == 0x46) ||              // GIF
            (b0 == 0x42 && b1 == 0x4D)                               // BMP
    }

    private fun charsetFor(encoding: Int): java.nio.charset.Charset = when (encoding) {
        65001 -> Charsets.UTF_8
        // ISO-8859-1 existe em todos os Androids; cobre os acentos pt-BR.
        else -> Charsets.ISO_8859_1
    }

    /** Detecta se os bytes são UTF-8 bem formado (heurística do calibre). */
    private fun isValidUtf8(b: ByteArray): Boolean {
        var i = 0
        while (i < b.size) {
            val c = b[i].toInt() and 0xFF
            val extra = when {
                c < 0x80 -> 0
                c in 0xC2..0xDF -> 1
                c in 0xE0..0xEF -> 2
                c in 0xF0..0xF4 -> 3
                else -> return false
            }
            if (i + extra > b.size - 1) return false
            for (k in 1..extra) {
                if (((b[i + k].toInt() and 0xFF) and 0xC0) != 0x80) return false
            }
            i += extra + 1
        }
        return true
    }

    private companion object {
        val HTML_HINT = Regex(
            "<(html|body|p|div|br|a|h[1-6]|b|i|em|strong|img|span|table)\\b",
            RegexOption.IGNORE_CASE,
        )
    }
}

/**
 * Descompressor PalmDOC (compressão 2), conforme a spec MOBI:
 * - `00` → literal 0
 * - `01..08` → run: o byte é a contagem n; copia os próximos n bytes
 * - `09..7F` → literal
 * - `80..BF` → back reference: este byte + o próximo formam um UInt16
 *   big-endian; bits 13..3 = distância (1..2047), bits 2..0 = comprimento−3
 *   (3..10 bytes); cópia byte a byte (pode sobrescrever a origem)
 * - `C0..FF` → espaço (0x20) + (byte XOR 0x80)
 */
object PalmdocDecoder {
    fun decompress(input: ByteArray): ByteArray {
        val out = ArrayList<Byte>(input.size * 3)
        var i = 0
        val n = input.size
        while (i < n) {
            val c = input[i].toInt() and 0xFF
            when {
                c == 0x00 -> { out.add(0); i++ }
                c in 0x01..0x08 -> {
                    // Run de literals: copia os próximos n bytes
                    val count = c
                    i++
                    repeat(count) {
                        if (i < n) { out.add(input[i]); i++ }
                    }
                }
                c < 0x80 -> { out.add(input[i]); i++ }   // 09..7F
                c in 0x80..0xBF -> {
                    // Back reference de 2 bytes
                    if (i + 1 >= n) break
                    val v = (c shl 8) or (input[i + 1].toInt() and 0xFF)
                    val distance = (v shr 3) and 0x7FF
                    val length = (v and 0x07) + 3
                    i += 2
                    copyFrom(out, distance.coerceAtLeast(1), length)
                }
                else -> {
                    // C0..FF: espaço + caractere (XOR 0x80)
                    out.add(0x20)
                    out.add((c xor 0x80).toByte())
                    i++
                }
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
