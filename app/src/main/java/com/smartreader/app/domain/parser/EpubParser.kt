package com.smartreader.app.domain.parser

import com.smartreader.app.domain.format.Format
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser
import java.io.File
import java.util.zip.ZipFile

/**
 * EPUB 2 e EPUB 3:
 * - lê META-INF/container.xml para localizar o OPF
 * - extrai metadados (título, autor, idioma, descrição)
 * - extrai a capa quando disponível
 * - monta o sumário (nav EPUB3 ou NCX EPUB2)
 * - converte cada capítulo XHTML em parágrafos com estilos
 */
class EpubParser : DocumentParser {

    override val formats = setOf(Format.EPUB)

    override fun parse(file: File, format: Format, imagesDir: File?): DocumentContent {
        ZipFile(file).use { zip ->
            // 1) container.xml → caminho do OPF
            val container = zip.getInputStream(
                zip.getEntry("META-INF/container.xml")
                    ?: throw ParserException("EPUB sem META-INF/container.xml")
            ).use { String(it.readBytes(), Charsets.UTF_8) }
            val opfPath = Jsoup.parse(container, "", Parser.xmlParser())
                .selectFirst("rootfile[full-path]")?.attr("full-path")
                ?.ifBlank { null }
                ?: throw ParserException("EPUB sem rootfile no container.xml")

            // 2) OPF: metadados, manifesto e spine (XML nativo por causa dos namespaces)
            val opfText = zip.getInputStream(zip.getEntry(opfPath))
                .use { String(it.readBytes(), Charsets.UTF_8) }
            val opf = parseXml(opfText)
            val opfDir = opfPath.substringBeforeLast('/', "")

            val title = xmlText(opf, "title") ?: file.nameWithoutExtension
            val author = xmlText(opf, "creator")
            val language = xmlText(opf, "language")
            val description = xmlText(opf, "description")

            // Mapa id → item do manifesto
            val manifestItems = mutableMapOf<String, ManifestItem>()
            val manifestNodes = opf.getElementsByTagNameNS("*", "item")
            for (i in 0 until manifestNodes.length) {
                val el = manifestNodes.item(i)
                val id = el.attributes.getNamedItem("id")?.nodeValue ?: continue
                manifestItems[id] = ManifestItem(
                    href = resolvePath(opfDir, el.attributes.getNamedItem("href")?.nodeValue ?: continue),
                    mediaType = el.attributes.getNamedItem("media-type")?.nodeValue ?: "",
                    properties = el.attributes.getNamedItem("properties")?.nodeValue ?: "",
                )
            }

            // 3) Capa
            val cover = findCover(zip, opf, manifestItems)

            // 4) Spine na ordem de leitura
            val spineNodes = opf.getElementsByTagNameNS("*", "itemref")
            val spineIds = buildList {
                for (i in 0 until spineNodes.length) {
                    val id = spineNodes.item(i).attributes.getNamedItem("idref")?.nodeValue
                    if (!id.isNullOrBlank()) add(id)
                }
            }
            val chapters = mutableListOf<Chapter>()
            val chapterIndexByHref = mutableMapOf<String, Int>()

            for (id in spineIds) {
                val item = manifestItems[id] ?: continue
                if (!item.mediaType.contains("html") && !item.mediaType.contains("xml")) continue
                val entry = zip.getEntry(item.href) ?: continue
                val xhtml = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
                val doc = Jsoup.parse(xhtml)
                val chapterTitle = doc.selectFirst("h1, h2, title")?.text()?.ifBlank { null }
                    ?: "Capítulo ${chapters.size + 1}"
                val paragraphs = HtmlToParagraphs.convert(doc.body() ?: doc) { ref ->
                    extractImage(zip, item.href, ref, imagesDir)
                }
                if (paragraphs.isEmpty()) continue
                chapterIndexByHref[item.href] = chapters.size
                chapters.add(
                    Chapter(
                        id = "ch${chapters.size}",
                        title = chapterTitle,
                        paragraphs = paragraphs,
                    )
                )
            }

            if (chapters.isEmpty()) throw ParserException("EPUB sem capítulos legíveis no spine")

            // 5) Sumário: nav EPUB3, senão NCX
            val toc = buildToc(zip, manifestItems, chapterIndexByHref)
                .ifEmpty {
                    chapters.mapIndexed { i, ch -> TocEntry(ch.title, i) }
                }

            return DocumentContent(
                title = title,
                author = author,
                language = language,
                description = description,
                chapters = chapters,
                toc = toc,
                format = Format.EPUB,
                coverBytes = cover,
            )
        }
    }

    private data class ManifestItem(val href: String, val mediaType: String, val properties: String)

    /**
     * Extrai uma imagem do ZIP para [imagesDir] e retorna o caminho absoluto.
     * [baseHref] é o capítulo atual (para resolver caminhos relativos).
     */
    private fun extractImage(
        zip: ZipFile,
        baseHref: String,
        ref: String,
        imagesDir: File?,
    ): String? {
        if (imagesDir == null) return null
        val clean = ref.substringBefore('#').trim()
        if (clean.isBlank()) return null
        val href = resolvePath(baseHref.substringBeforeLast('/', ""), clean)
        val entry = runCatching { zip.getEntry(href) }.getOrNull() ?: return null
        return runCatching {
            zip.getInputStream(entry).use { input ->
                imagesDir.mkdirs()
                val name = href.replace('/', '_').replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .takeIf { it.isNotBlank() } ?: "img_${href.hashCode()}.jpg"
                val out = File(imagesDir, name)
                if (!out.exists() || out.length() == 0L) {
                    out.outputStream().use { input.copyTo(it) }
                }
                out.absolutePath
            }
        }.getOrNull()
    }

    /** Parse XML namespace-tolerante (OPF/NCX usam prefixos como dc:). */
    private fun parseXml(xml: String): org.w3c.dom.Document =
        javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        }.newDocumentBuilder()
            .parse(java.io.ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))

    /** Primeiro texto de elemento pelo nome local (ignora prefixo como "dc:"). */
    private fun xmlText(doc: org.w3c.dom.Document, localName: String): String? {
        val nodes = doc.getElementsByTagNameNS("*", localName)
        for (i in 0 until nodes.length) {
            val text = nodes.item(i).textContent?.trim()
            if (!text.isNullOrEmpty()) return text
        }
        return null
    }

    private fun resolvePath(dir: String, href: String): String {
        val clean = href.substringBefore('#')
        if (dir.isEmpty()) return clean
        val parts = (dir.split('/') + clean.split('/')).toMutableList()
        val result = ArrayDeque<String>()
        for (p in parts) when {
            p.isEmpty() || p == "." -> {}
            p == ".." -> if (result.isNotEmpty()) result.removeLast()
            else -> result.addLast(p)
        }
        return result.joinToString("/")
    }

    private fun findCover(
        zip: ZipFile,
        opf: org.w3c.dom.Document,
        manifest: Map<String, ManifestItem>,
    ): ByteArray? = try {
        // Estratégia 1: item com properties="cover-image"
        var coverItem = manifest.values.firstOrNull { "cover-image" in it.properties }
        // Estratégia 2: <meta name="cover" content="id"/>
        if (coverItem == null) {
            val metas = opf.getElementsByTagNameNS("*", "meta")
            var coverId: String? = null
            for (i in 0 until metas.length) {
                val el = metas.item(i)
                val name = el.attributes.getNamedItem("name")?.nodeValue
                if (name == "cover") {
                    coverId = el.attributes.getNamedItem("content")?.nodeValue
                    break
                }
            }
            coverId?.let { manifest[it] }
        }
        // Estratégia 3: href contendo "cover"
        if (coverItem == null) {
            coverItem = manifest.values.firstOrNull {
                it.href.substringAfterLast('/').startsWith("cover") &&
                    it.mediaType.startsWith("image/")
            }
        }
        coverItem?.let { item ->
            zip.getEntry(item.href)?.let { entry ->
                zip.getInputStream(entry).use { it.readBytes() }
            }
        }
    } catch (e: Exception) {
        null
    }

    private fun buildToc(
        zip: ZipFile,
        manifest: Map<String, ManifestItem>,
        chapterIndexByHref: Map<String, Int>,
    ): List<TocEntry> {
        val entries = mutableListOf<TocEntry>()

        // EPUB3: arquivo nav com properties="nav"
        val nav = manifest.values.firstOrNull { "nav" in it.properties }
        if (nav != null) {
            val entry = zip.getEntry(nav.href)
            if (entry != null) {
                val doc = Jsoup.parse(zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) })
                val tocNav = doc.select("nav").firstOrNull { it.select("a[href]").isNotEmpty() }
                tocNav?.select("a[href]")?.forEach { a ->
                    val (href, anchor) = splitAnchor(a.attr("href"))
                    val chapterIndex = chapterIndexByHref[resolvePath(
                        nav.href.substringBeforeLast('/', ""), href
                    )]
                    if (chapterIndex != null) {
                        entries.add(TocEntry(a.text().ifBlank { "Capítulo ${chapterIndex + 1}" }, chapterIndex, anchor))
                    }
                }
            }
        }

        if (entries.isNotEmpty()) return entries

        // EPUB2: toc.ncx
        val ncx = manifest.values.firstOrNull { it.mediaType.contains("ncx") }
            ?: return emptyList()
        val ncxEntry = zip.getEntry(ncx.href) ?: return emptyList()
        val ncxText = zip.getInputStream(ncxEntry).use { String(it.readBytes(), Charsets.UTF_8) }
        val ncxDoc = parseXml(ncxText)
        val ncxDir = ncx.href.substringBeforeLast('/', "")
        val navPoints = ncxDoc.getElementsByTagNameNS("*", "navPoint")
        for (i in 0 until navPoints.length) {
            val point = navPoints.item(i) as? org.w3c.dom.Element ?: continue
            val label = point.getElementsByTagNameNS("*", "text").item(0)?.textContent?.trim()
            val src = point.getElementsByTagNameNS("*", "content").item(0)
                ?.attributes?.getNamedItem("src")?.nodeValue
            if (label.isNullOrEmpty() || src.isNullOrEmpty()) continue
            val (href, anchor) = splitAnchor(src)
            val chapterIndex = chapterIndexByHref[resolvePath(ncxDir, href)]
            if (chapterIndex != null) {
                entries.add(TocEntry(label, chapterIndex, anchor))
            }
        }
        return entries
    }

    private fun splitAnchor(href: String): Pair<String, String?> {
        val idx = href.indexOf('#')
        return if (idx >= 0) href.substring(0, idx) to href.substring(idx + 1)
        else href to null
    }
}
