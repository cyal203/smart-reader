package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import java.io.File
import java.util.zip.ZipFile

/**
 * PPTX: um capítulo por slide; parágrafos = caixas de texto na ordem do slide.
 */
class PptxParser : DocumentParser {

    override val formats = setOf(Format.PPTX)

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent = ZipFile(file).use { zip ->
        // Ordem dos slides via presentation.xml + rels
        val slidePaths = linkedSetOf<String>()
        zip.getEntry("ppt/presentation.xml")?.let { entry ->
            val xml = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
            val doc = DocxParser.newDbf().newDocumentBuilder()
                .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
            val ids = doc.getElementsByTagNameNS("*", "sldId")
            val relsXml = zip.getEntry("ppt/_rels/presentation.xml.rels")
                ?.let { r -> zip.getInputStream(r).use { String(it.readBytes(), Charsets.UTF_8) } }
            val rels = parseRels(relsXml)
            for (i in 0 until ids.length) {
                val rid = ids.item(i).attributes.getNamedItem("r:id")?.nodeValue
                    ?: ids.item(i).attributes.getNamedItem("id")?.nodeValue
                val target = rid?.let { rels[it] }
                if (target != null) slidePaths.add("ppt/$target")
            }
        }
        // Fallback: lista direta de slides
        if (slidePaths.isEmpty()) {
            zip.entries().toList()
                .filter { it.name.matches(Regex("ppt/slides/slide\\d+\\.xml")) }
                .sortedBy { it.name.extractNumber() }
                .forEach { slidePaths.add(it.name) }
        }

        val chapters = mutableListOf<Chapter>()
        for ((index, path) in slidePaths.withIndex()) {
            val entry = zip.getEntry(path) ?: continue
            val xml = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
            val doc = DocxParser.newDbf().newDocumentBuilder()
                .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
            val texts = doc.getElementsByTagNameNS("*", "t")
            val paragraphs = mutableListOf<Paragraph>()
            for (i in 0 until texts.length) {
                val t = texts.item(i).textContent?.trim()
                if (!t.isNullOrBlank()) paragraphs.add(Paragraph(t, ParagraphStyle.BODY))
            }
            if (paragraphs.isEmpty()) continue
            chapters.add(
                Chapter(
                    id = "ch$index",
                    title = paragraphs.first().text.take(60),
                    paragraphs = paragraphs,
                )
            )
        }
        if (chapters.isEmpty()) throw ParserException("PPTX sem slides legíveis")

        DocumentContent(
            title = file.nameWithoutExtension,
            chapters = chapters,
            toc = chapters.mapIndexed { i, ch -> TocEntry(ch.title, i) },
            format = Format.PPTX,
        )
    }

    private fun String.extractNumber(): Int = Regex("\\d+").find(this)?.value?.toIntOrNull() ?: 0

    private fun parseRels(xml: String?): Map<String, String> {
        if (xml == null) return emptyMap()
        return try {
            val doc = DocxParser.newDbf().newDocumentBuilder()
                .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
            val rels = doc.getElementsByTagNameNS("*", "Relationship")
            buildMap {
                for (i in 0 until rels.length) {
                    val el = rels.item(i)
                    val id = el.attributes.getNamedItem("Id")?.nodeValue ?: continue
                    val target = el.attributes.getNamedItem("Target")?.nodeValue ?: continue
                    put(id, target.removePrefix("../"))
                }
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }
}

/**
 * XLSX: um capítulo por planilha; linhas como texto com células separadas por " | ".
 */
class XlsxParser : DocumentParser {

    override val formats = setOf(Format.XLSX)

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent = ZipFile(file).use { zip ->
        // Strings compartilhadas
        val sharedStrings = mutableListOf<String>()
        zip.getEntry("xl/sharedStrings.xml")?.let { entry ->
            val xml = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
            val doc = DocxParser.newDbf().newDocumentBuilder()
                .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
            val items = doc.getElementsByTagNameNS("*", "si")
            for (i in 0 until items.length) {
                val si = items.item(i) as? org.w3c.dom.Element ?: continue
                val tNodes = si.getElementsByTagNameNS("*", "t")
                val sb = StringBuilder()
                for (j in 0 until tNodes.length) sb.append(tNodes.item(j).textContent)
                sharedStrings.add(sb.toString())
            }
        }

        // Nomes das planilhas
        val sheetNames = linkedMapOf<String, String>() // path → nome
        zip.getEntry("xl/workbook.xml")?.let { entry ->
            val xml = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
            val doc = DocxParser.newDbf().newDocumentBuilder()
                .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
            val sheets = doc.getElementsByTagNameNS("*", "sheet")
            for (i in 0 until sheets.length) {
                val el = sheets.item(i)
                val name = el.attributes.getNamedItem("name")?.nodeValue ?: "Planilha ${i + 1}"
                val rid = el.attributes.getNamedItem("r:id")?.nodeValue
                sheetNames[rid ?: "sheetId${i + 1}"] = name
            }
        }
        val relsXml = zip.getEntry("xl/_rels/workbook.xml.rels")
            ?.let { r -> zip.getInputStream(r).use { String(it.readBytes(), Charsets.UTF_8) } }
        val rels = try {
            val doc = DocxParser.newDbf().newDocumentBuilder()
                .parse(java.io.ByteArrayInputStream((relsXml ?: "").toByteArray(Charsets.UTF_8)))
            val relNodes = doc.getElementsByTagNameNS("*", "Relationship")
            buildMap<String, String> {
                for (i in 0 until relNodes.length) {
                    val el = relNodes.item(i)
                    val id = el.attributes.getNamedItem("Id")?.nodeValue ?: continue
                    val target = el.attributes.getNamedItem("Target")?.nodeValue ?: continue
                    put(id, target.removePrefix("../"))
                }
            }
        } catch (e: Exception) {
            emptyMap()
        }

        // Planilhas na ordem
        val sheetEntries = zip.entries().toList()
            .filter { it.name.matches(Regex("xl/worksheets/sheet\\d+\\.xml")) }
            .sortedBy { it.name.let { n -> Regex("\\d+").find(n)?.value?.toIntOrNull() ?: 0 } }

        val chapters = mutableListOf<Chapter>()
        for ((index, sheetEntry) in sheetEntries.withIndex()) {
            val xml = zip.getInputStream(sheetEntry).use { String(it.readBytes(), Charsets.UTF_8) }
            val doc = DocxParser.newDbf().newDocumentBuilder()
                .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
            val rows = doc.getElementsByTagNameNS("*", "row")
            val paragraphs = mutableListOf<Paragraph>()
            for (r in 0 until rows.length) {
                val rowEl = rows.item(r) as? org.w3c.dom.Element ?: continue
                val cells = rowEl.getElementsByTagNameNS("*", "c")
                val values = mutableListOf<String>()
                for (c in 0 until cells.length) {
                    val cell = cells.item(c) as? org.w3c.dom.Element ?: continue
                    val type = cell.attributes.getNamedItem("t")?.nodeValue
                    val v = cell.getElementsByTagNameNS("*", "v").item(0)?.textContent
                    val inline = cell.getElementsByTagNameNS("*", "t").item(0)?.textContent
                    val value = when {
                        inline != null -> inline
                        type == "s" -> v?.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                        else -> v ?: ""
                    }
                    values.add(value)
                }
                val line = values.joinToString(" | ").trim(' ', '|')
                if (line.isNotBlank()) paragraphs.add(Paragraph(line, ParagraphStyle.BODY))
            }
            if (paragraphs.isEmpty()) continue
            val rid = sheetNames.keys.elementAtOrNull(index)
            val name = rid?.let { sheetNames[it] } ?: sheetNames.values.elementAtOrNull(index)
                ?: "Planilha ${index + 1}"
            chapters.add(Chapter(id = "ch$index", title = name, paragraphs = paragraphs))
        }
        if (chapters.isEmpty()) throw ParserException("XLSX sem planilhas legíveis")

        DocumentContent(
            title = file.nameWithoutExtension,
            chapters = chapters,
            toc = chapters.mapIndexed { i, ch -> TocEntry(ch.title, i) },
            format = Format.XLSX,
        )
    }
}
