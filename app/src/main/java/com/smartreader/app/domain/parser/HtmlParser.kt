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
        "iframe", "svg", "table", "button",
    )

    private val BLOCK_TAGS = setOf(
        "p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "li", "blockquote",
        "pre", "section", "article", "ul", "ol", "dl", "table", "tr", "hr",
    )

    /**
     * Converte um elemento em parágrafos.
     * @param resolveImage converte a referência de uma `<img>` (src ou
     * `recindex` do MOBI) em caminho absoluto de arquivo; null descarta.
     */
    fun convert(body: Element, resolveImage: ((String) -> String?)? = null): List<Paragraph> {
        val result = mutableListOf<Paragraph>()
        walk(body, result, inheritedStyle = ParagraphStyle.BODY, resolveImage = resolveImage)
        return result.filter { it.text.isNotBlank() || it.image != null }
    }

    private fun walk(
        node: Node,
        out: MutableList<Paragraph>,
        inheritedStyle: ParagraphStyle,
        resolveImage: ((String) -> String?)? = null,
    ) {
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

                // Imagem embutida (EPUB: src; MOBI: recindex)
                if (tag == "img" && resolveImage != null) {
                    val ref = node.attr("src").ifBlank {
                        node.attr("recindex").takeIf { it.isNotBlank() }?.let { "recindex:$it" } ?: ""
                    }
                    if (ref.isNotBlank()) {
                        val path = runCatching { resolveImage(ref) }.getOrNull()
                        if (path != null) out.add(Paragraph("", ParagraphStyle.BODY, image = path))
                    }
                    return
                }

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
                            node.childNodes().forEach { walk(it, out, style, resolveImage) }
                        } else {
                            val directText = collectText(node)
                            if (directText.isNotBlank()) {
                                out.add(Paragraph(directText.trim(), style))
                            } else {
                                // Bloco que só contém imagem
                                node.select("img").forEach { img ->
                                    val ref = img.attr("src").ifBlank {
                                        img.attr("recindex").takeIf { it.isNotBlank() }?.let { "recindex:$it" } ?: ""
                                    }
                                    if (ref.isNotBlank()) {
                                        val path = runCatching { resolveImage!!(ref) }.getOrNull()
                                        if (path != null) out.add(Paragraph("", ParagraphStyle.BODY, image = path))
                                    }
                                }
                            }
                        }
                    }
                    else -> node.childNodes().forEach { walk(it, out, inheritedStyle, resolveImage) }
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

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent {
        val doc = Jsoup.parse(file, Charsets.UTF_8.name())
        return fromDocument(doc, format, fallbackTitle = file.nameWithoutExtension, baseDir = file.parentFile, imagesDir = imagesDir)
    }

    /** Resolve `src` de `<img>` para um arquivo local (relativo ao HTML). */
    private fun resolveLocalImage(ref: String, baseDir: File?, imagesDir: File?): String? {
        val clean = ref.substringBefore('#').trim()
        if (clean.isBlank() || clean.startsWith("http")) return null
        val src = if (clean.startsWith("file://")) File(clean.removePrefix("file://"))
        else File(baseDir ?: return null, clean)
        if (!src.exists() || src.length() == 0L) return null
        // Copia para o diretório de imagens do livro (mesmo destino do EPUB)
        if (imagesDir != null) {
            return runCatching {
                imagesDir.mkdirs()
                val out = File(imagesDir, src.name)
                if (!out.exists() || out.length() == 0L) src.copyTo(out, overwrite = true)
                out.absolutePath
            }.getOrNull()
        }
        return src.absolutePath
    }

    fun fromDocument(
        doc: Document,
        format: Format,
        fallbackTitle: String,
        baseDir: File? = null,
        imagesDir: File? = null,
    ): DocumentContent {
        val title = doc.title().ifBlank {
            doc.selectFirst("meta[property=og:title]")?.attr("content")
                ?.ifBlank { fallbackTitle } ?: fallbackTitle
        }
        val author = doc.selectFirst("meta[name=author]")?.attr("content")?.ifBlank { null }
            ?: doc.selectFirst("meta[property=book:author]")?.attr("content")?.ifBlank { null }
        val description = doc.selectFirst("meta[name=description]")?.attr("content")?.ifBlank { null }
            ?: doc.selectFirst("meta[property=og:description]")?.attr("content")?.ifBlank { null }

        val body = doc.body() ?: doc
        val paragraphs = HtmlToParagraphs.convert(body) { ref ->
            resolveLocalImage(ref, baseDir, imagesDir)
        }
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
