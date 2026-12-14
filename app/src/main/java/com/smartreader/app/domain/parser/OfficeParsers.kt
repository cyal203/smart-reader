package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/**
 * DOCX (Office Open XML): lê word/document.xml na ordem dos parágrafos,
 * preservando títulos (estilos Heading) e quebras de linha.
 */
class DocxParser : DocumentParser {

    override val formats = setOf(Format.DOCX)

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent = ZipFile(file).use { zip ->
        val docEntry = zip.getEntry("word/document.xml")
            ?: throw ParserException("DOCX sem word/document.xml")
        val xml = zip.getInputStream(docEntry).use { String(it.readBytes(), Charsets.UTF_8) }
        val doc = newDbf().newDocumentBuilder()
            .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))

        val paragraphs = mutableListOf<Paragraph>()
        val nodes = doc.getElementsByTagNameNS("*", "p")
        for (i in 0 until nodes.length) {
            val p = nodes.item(i) as? org.w3c.dom.Element ?: continue
            val sb = StringBuilder()

            // Estilo do parágrafo (títulos)
            var style: ParagraphStyle = ParagraphStyle.BODY
            val styles = p.getElementsByTagNameNS("*", "pStyle")
            if (styles.length > 0) {
                val styleVal = styles.item(0).attributes.getNamedItem("w:val")?.nodeValue
                    ?: styles.item(0).attributes.getNamedItem("val")?.nodeValue
                style = when {
                    styleVal == null -> ParagraphStyle.BODY
                    styleVal.contains("Heading1", true) || styleVal == "Title" -> ParagraphStyle.HEADING1
                    styleVal.contains("Heading2", true) -> ParagraphStyle.HEADING2
                    styleVal.contains("Heading3", true) || styleVal.contains("Heading4", true) -> ParagraphStyle.HEADING3
                    styleVal.contains("Quote", true) -> ParagraphStyle.QUOTE
                    styleVal.contains("List", true) -> ParagraphStyle.LIST_ITEM
                    else -> ParagraphStyle.BODY
                }
            }

            // Texto: w:t, quebras w:br e tabs w:tab
            val descendants = p.getElementsByTagNameNS("*", "*")
            for (j in 0 until descendants.length) {
                val node = descendants.item(j)
                when (node.localName) {
                    "t" -> sb.append(node.textContent)
                    "br", "cr" -> sb.append('\n')
                    "tab" -> sb.append('\t')
                }
            }
            val text = sb.toString().trim()
            if (text.isNotBlank()) paragraphs.add(Paragraph(text, style))
        }

        // Metadados (docProps/core.xml)
        var title: String? = null
        var author: String? = null
        zip.getEntry("docProps/core.xml")?.let { entry ->
            val core = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
            val coreDoc = Jsoup.parse(core, "", Parser.xmlParser())
            title = coreDoc.selectFirst("title")?.text()?.ifBlank { null }
            author = coreDoc.selectFirst("creator")?.text()?.ifBlank { null }
        }

        val finalTitle = title ?: file.nameWithoutExtension
        DocumentContent(
            title = finalTitle,
            author = author,
            chapters = listOf(Chapter("ch0", finalTitle, paragraphs)),
            toc = listOf(TocEntry(finalTitle, 0)),
            format = Format.DOCX,
        )
    }

    companion object {
        fun newDbf(): DocumentBuilderFactory =
            DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            }
    }
}

/**
 * ODT (OpenDocument Text): lê content.xml — text:p e text:h.
 */
class OdtParser : DocumentParser {

    override val formats = setOf(Format.ODT)

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent = ZipFile(file).use { zip ->
        val entry = zip.getEntry("content.xml")
            ?: throw ParserException("ODT sem content.xml")
        val xml = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
        val doc = DocxParser.newDbf().newDocumentBuilder()
            .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))

        val paragraphs = mutableListOf<Paragraph>()
        val nodes = doc.getElementsByTagNameNS("*", "p")
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            // Ignora parágrafos de notas de rodapé/Comentários? mantemos todos os textos.
            val text = node.textContent?.trim() ?: continue
            if (text.isNotBlank()) {
                val isHeading = node.localName == "h"
                paragraphs.add(
                    Paragraph(text, if (isHeading) ParagraphStyle.HEADING1 else ParagraphStyle.BODY)
                )
            }
        }

        // Metadados: meta.xml
        var title: String? = null
        var author: String? = null
        zip.getEntry("meta.xml")?.let { mEntry ->
            val meta = zip.getInputStream(mEntry).use { String(it.readBytes(), Charsets.UTF_8) }
            val metaDoc = Jsoup.parse(meta, "", Parser.xmlParser())
            title = metaDoc.selectFirst("title")?.text()?.ifBlank { null }
            author = metaDoc.selectFirst("initial-creator")?.text()?.ifBlank { null }
                ?: metaDoc.selectFirst("creator")?.text()?.ifBlank { null }
        }

        val finalTitle = title ?: file.nameWithoutExtension
        DocumentContent(
            title = finalTitle,
            author = author,
            chapters = listOf(Chapter("ch0", finalTitle, paragraphs)),
            toc = listOf(TocEntry(finalTitle, 0)),
            format = Format.ODT,
        )
    }
}
