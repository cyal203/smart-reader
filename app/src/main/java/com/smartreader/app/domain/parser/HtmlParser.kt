package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.io.File

/**
 * Conversor compartilhado: XHTML/HTML → parágrafos com estilos.
 * Usado pelo leitor de EPUB e pelo leitor de HTML.
 */
object HtmlToParagraphs {

    private val SKIP_TAGS = setOf(
        "script", "style", "nav", "header", "footer", "aside", "form",
        "iframe", "svg", "figure", "figcaption", "table", "button",
    )

    private val BLOCK_TAGS = setOf(
        "p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "li", "blockquote",
        "pre", "section", "article", "ul", "ol", "dl", "table", "tr", "hr",
    )

    fun convert(body: Element): List<Paragraph> {
        val result = mutableListOf<Paragraph>()
        walk(body, result, inheritedStyle = ParagraphStyle.BODY)
        return result.filter { it.text.isNotBlank() }
    }

    private fun walk(node: Node, out: MutableList<Paragraph>, inheritedStyle: ParagraphStyle) {
        when (node) {
            is TextNode -> {
                val text = node.text().trim()
                if (text.isNotEmpty() && inheritedStyle != ParagraphStyle.CODE) {
                    // Texto solto vira parágrafo do estilo corrente.
                    out.add(Paragraph(text, inheritedStyle))
                }
            }
            is Element -> {
                val tag = node.tagName().lowercase()
                if (tag in SKIP_TAGS) return
                // Marcadores de página de EPUB (pagebreak) são ignorados.
                if (node.hasClass("pagebreak") || node.attr("epub:type").contains("pagebreak")) return

                val style = styleFor(tag, node, inheritedStyle)
                when {
                    tag in setOf("h1", "h2", "h3", "h4", "h5", "h6") -> {
                        val text = node.text().trim()
                        if (text.isNotEmpty()) out.add(Paragraph(text, style))
                    }
                    tag in setOf("p", "div", "li", "blockquote", "pre", "section", "article",
                        "figcaption", "dt", "dd", "td", "th", "hgroup") -> {
                        val hasBlockChildren = node.children().any {
                            it.tagName().lowercase() in BLOCK_TAGS
                        }
                        if (hasBlockChildren) {
                            node.childNodes().forEach { walk(it, out, style) }
                        } else {
                            val directText = collectText(node)
                            if (directText.isNotBlank()) {
                                out.add(Paragraph(directText.trim(), style))
                            }
                        }
                    }
                    else -> node.childNodes().forEach { walk(it, out, inheritedStyle) }
                }
            }
        }
    }

    /** Coleta apenas o texto direto (sem duplicar filhos já convertidos). */
    private fun collectText(element: Element): String {
        val sb = StringBuilder()
        for (child in element.childNodes()) {
            when (child) {
                is TextNode -> sb.append(child.text())
                is Element -> {
                    val t = child.tagName().lowercase()
                    if (t !in SKIP_TAGS && t !in setOf("h1", "h2", "h3", "h4", "h5", "h6")) {
                        sb.append(collectText(child))
                    }
                }
            }
        }
        return sb.toString().replace(Regex("[ \t\u00A0]+"), " ").trim()
    }

    private fun styleFor(tag: String, element: Element, inherited: ParagraphStyle): ParagraphStyle = when (tag) {
        "h1" -> ParagraphStyle.HEADING1
        "h2" -> ParagraphStyle.HEADING2
        "h3", "h4" -> ParagraphStyle.HEADING3
        "blockquote" -> ParagraphStyle.QUOTE
        "pre", "code" -> ParagraphStyle.CODE
        "li" -> ParagraphStyle.LIST_ITEM
        else -> {
            val cls = element.className().lowercase()
            when {
                "title" in cls && element.tagName() == "div" -> ParagraphStyle.TITLE
                else -> inherited
            }
        }
    }

    fun parseHtml(html: String): Document = Jsoup.parse(html)
}

/** HTML standalone: extrai título, autor (meta) e corpo. */
class HtmlParser : DocumentParser {

    override val formats = setOf(Format.HTML, Format.HTM)

    override fun parse(file: File, format: Format): DocumentContent {
        val doc = Jsoup.parse(file, Charsets.UTF_8.name())
        return fromDocument(doc, format, fallbackTitle = file.nameWithoutExtension)
    }

    fun fromDocument(doc: Document, format: Format, fallbackTitle: String): DocumentContent {
        val title = doc.title().ifBlank {
            doc.selectFirst("meta[property=og:title]")?.attr("content")
                ?.ifBlank { fallbackTitle } ?: fallbackTitle
        }
        val author = doc.selectFirst("meta[name=author]")?.attr("content")?.ifBlank { null }
            ?: doc.selectFirst("meta[property=book:author]")?.attr("content")?.ifBlank { null }
        val description = doc.selectFirst("meta[name=description]")?.attr("content")?.ifBlank { null }
            ?: doc.selectFirst("meta[property=og:description]")?.attr("content")?.ifBlank { null }

        val body = doc.body() ?: doc
        val paragraphs = HtmlToParagraphs.convert(body)
        val chapter = Chapter(id = "ch0", title = title, paragraphs = paragraphs)

        return DocumentContent(
            title = title,
            author = author,
            description = description,
            chapters = listOf(chapter),
            toc = listOf(TocEntry(title, 0)),
            format = format,
        )
    }
}
