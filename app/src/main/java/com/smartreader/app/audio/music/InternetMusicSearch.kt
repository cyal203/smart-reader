package com.smartreader.app.audio.music

import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Trilha encontrada na Internet Archive (licença livre verificada). */
data class OnlineTrack(
    val identifier: String,
    val title: String,
    val creator: String?,
    val license: String,
)

/**
 * Busca de trilhas sonoras com LICENÇA LIVRE na Internet Archive.
 *
 * O projeto não usa música com direitos autorais: a query já filtra por
 * `licenseurl:*creativecommons*` / `*publicdomain*` (CC ou domínio público)
 * e a checagem client-side é mantida como rede de segurança.
 *
 * Estratégia para "combinar com o livro":
 * 1) palavras significativas do título em `title:` (ex.: overlord);
 * 2) se nada for encontrado, sugestões musicais genéricas (ambient,
 *    relaxing, piano, soundtrack) — sempre com licença livre.
 *
 * A reprodução é por streaming direto (ExoPlayer aceita a URL https).
 */
object InternetMusicSearch {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Termos comuns descartados ao montar a query a partir do título. */
    private val STOPWORDS = setOf(
        "volume", "parte", "part", "livro", "book", "the", "and", "with",
        "para", "com", "uma", "dos", "das", "de", "da", "do",
    )

    /** Licenças aceitas (CC ou domínio público). */
    private fun isFreeLicense(licenseUrl: String?): Boolean {
        val l = licenseUrl?.lowercase() ?: return false
        return "creativecommons" in l || "publicdomain" in l || "pdm" in l
    }

    private const val LICENSE_FILTER =
        "(licenseurl:*creativecommons* OR licenseurl:*publicdomain* OR licenseurl:*pdm*)"

    /** Marcadores de que o item é MÚSICA (e não audiobook/podcast). */
    private val MUSIC_MARKERS = listOf(
        "music", "musica", "música", "ambient", "soundtrack", "instrumental",
        "piano", "relaxing", "orchestra", "symphony", "song", "theme", "score",
        "lofi", "chill", "calm", "guitar", "violin", "beat", "meditation",
    )

    private fun looksLikeMusic(title: String, creator: String?): Boolean {
        val t = (title + " " + (creator ?: "")).lowercase()
        return MUSIC_MARKERS.any { it in t }
    }

    /** Executa uma query e devolve os docs válidos (ou null em falha de rede). */
    private suspend fun query(q: String): List<org.json.JSONObject>? =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = "https://archive.org/advancedsearch.php?q=$encoded" +
                "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=licenseurl" +
                "&rows=24&page=1&output=json&sort[]=downloads+desc"
            val request = Request.Builder().url(url).header("User-Agent", "SmartReader/1.0").build()
            val body = try {
                client.newCall(request).execute().use { it.body?.string() }
            } catch (e: java.io.IOException) {
                null
            } ?: return@withContext null
            val docs = JSONObject(body).optJSONObject("response")?.optJSONArray("docs")
                ?: return@withContext null
            buildList {
                for (i in 0 until docs.length()) add(docs.getJSONObject(i))
            }
        }

    /**
     * Busca áudios com licença livre relacionados a [query] (título do livro).
     *
     * Ordem: 1) itens do título que são música; 2) música CC genérica
     * (ambient/relaxing/piano/soundtrack); 3) qualquer item do título
     * (último recurso). Ordenado por popularidade.
     */
    suspend fun search(query: String): List<OnlineTrack> {
        // Palavras significativas do título (4+ letras, sem stopwords/números)
        val words = query.lowercase()
            .replace(Regex("[^\\p{L}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 4 && it !in STOPWORDS }
            .distinct()
            .take(4)

        val byTitle = if (words.isNotEmpty()) {
            "title:(${words.joinToString(" OR ")}) AND mediatype:(audio) AND $LICENSE_FILTER"
        } else null

        val genericMusic = "(title:(ambient) OR title:(relaxing) OR title:(piano) " +
            "OR title:(soundtrack) OR title:(instrumental)) " +
            "AND mediatype:(audio) AND $LICENSE_FILTER"

        val docs1 = (byTitle?.let { query(it) } ?: emptyList())
        val music = docs1.filter { looksLikeMusic(it.optString("title"), it.optString("creator").ifBlank { null }) }
        val docs = when {
            music.isNotEmpty() -> music
            else -> (query(genericMusic) ?: emptyList()).ifEmpty { docs1 }
        }

        return docs.mapNotNull { d ->
            val license = d.optString("licenseurl")
            if (!isFreeLicense(license)) return@mapNotNull null
            OnlineTrack(
                identifier = d.getString("identifier"),
                title = d.optString("title").ifBlank { d.getString("identifier") },
                creator = d.optString("creator").ifBlank { null },
                license = license.substringAfterLast('/').ifBlank { "CC" },
            )
        }.distinctBy { it.identifier }
    }

    /**
     * Resolve a URL de streaming (mp3) de um item da Internet Archive.
     * Retorna null se o item não tiver arquivo de áudio reproduzível.
     */
    suspend fun streamUrl(identifier: String): String? = withContext(Dispatchers.IO) {
        val url = "https://archive.org/metadata/$identifier"
        val request = Request.Builder().url(url).header("User-Agent", "SmartReader/1.0").build()
        val body = client.newCall(request).execute().use { it.body?.string() } ?: return@withContext null
        val files = JSONObject(body).optJSONArray("files") ?: return@withContext null

        var best: String? = null
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            val name = f.optString("name")
            val format = f.optString("format")
            if (!name.endsWith(".mp3", ignoreCase = true)) continue
            // Prefere VBR MP3 / MP3 puro sobre transcodificações
            if ("VBR MP3" == format || "MP3" == format) {
                best = name
                break
            }
            if (best == null) best = name
        }
        best?.let { "https://archive.org/download/$identifier/${encodePath(it)}" }
    }

    /** Codifica o caminho do arquivo preservando barras (pastas no item). */
    private fun encodePath(path: String): String =
        path.split("/").joinToString("/") { part ->
            URLEncoder.encode(part, "UTF-8").replace("+", "%20")
        }
}
