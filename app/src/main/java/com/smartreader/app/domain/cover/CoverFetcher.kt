package com.smartreader.app.domain.cover

import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Busca automática de capa pela web usando a API pública do Google Books
 * (não requer chave de API). Retorna os bytes da imagem ou null.
 *
 * Ordem de escolha: capa embutida no arquivo → imagem com o mesmo nome
 * junto ao livro → busca online ([fetchOnline]).
 */
object CoverFetcher {

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val MAX_BYTES = 5 * 1024 * 1024

    /** Busca a capa de `title` (e opcionalmente `author`) no Google Books. */
    suspend fun fetchOnline(title: String, author: String?): ByteArray? =
        withContext(Dispatchers.IO) {
            if (title.isBlank()) return@withContext null
            try {
                val query = buildString {
                    append("intitle:").append(title.trim())
                    if (!author.isNullOrBlank()) {
                        append(" inauthor:").append(author.trim())
                    }
                }
                val url = "https://www.googleapis.com/books/v1/volumes?maxResults=1&q=" +
                    URLEncoder.encode(query, "UTF-8")

                val body = http.newCall(Request.Builder().url(url).build())
                    .execute().use { resp ->
                        if (!resp.isSuccessful) return@withContext null
                        resp.body?.string()
                    } ?: return@withContext null

                val items = JSONObject(body).optJSONArray("items") ?: return@withContext null
                for (i in 0 until items.length()) {
                    val info = items.getJSONObject(i).optJSONObject("volumeInfo") ?: continue
                    val links = info.optJSONObject("imageLinks") ?: continue
                    val thumb = links.optString("thumbnail").ifBlank {
                        links.optString("smallThumbnail")
                    }
                    if (thumb.isBlank()) continue
                    // A API às vezes devolve http; HTTPS evita bloqueio em Android 9+
                    val https = thumb.replaceFirst("http://", "https://")
                    val bytes = download(https) ?: continue
                    if (bytes.size > 1000) return@withContext bytes
                }
                null
            } catch (e: Exception) {
                null
            }
        }

    private fun download(url: String): ByteArray? = try {
        http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val contentLength = resp.body?.contentLength() ?: -1
            if (contentLength in 0..MAX_BYTES) {
                resp.body?.bytes()
            } else {
                // Tamanho desconhecido: lê com limite
                val stream = resp.body?.byteStream() ?: return null
                stream.use {
                    val buf = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val n = it.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_BYTES) break
                        out.write(buf, 0, n)
                    }
                    if (total > MAX_BYTES) null else out.toByteArray()
                }
            }
        }
    } catch (e: Exception) {
        null
    }
}
