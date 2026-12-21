package io.github.luizfns.estante.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Bases públicas consultadas (nenhuma exige chave de API). */
enum class Fonte(val nome: String, val descricao: String) {
    OPEN_LIBRARY("Open Library", "Dados da edição"),
    OPEN_LIBRARY_BUSCA("Open Library Busca", "Gêneros, capa e ano da obra"),
    GOOGLE_BOOKS("Google Books", "Sinopse, páginas e categorias"),
    BRASIL_API("BrasilAPI", "CBL e Mercado Editorial: melhor para edições brasileiras"),
    CAPA_OPEN_LIBRARY("Capas Open Library", "Só a capa, pelo ISBN"),
}

/** Resultado parcial de uma fonte; os campos nulos são completados por outras. */
data class DadosLivro(
    val titulo: String? = null,
    val autor: String? = null,
    val editora: String? = null,
    val ano: Int? = null,
    val paginas: Int? = null,
    val generos: List<String> = emptyList(),
    val capaUrl: String? = null,
    val sinopse: String? = null,
)

/**
 * Consulta as fontes ativas em paralelo e mescla os resultados: cada campo vem
 * da primeira fonte (na ordem de prioridade) que o tiver. Em ISBNs brasileiros
 * (978-85, 978-65) a BrasilAPI tem prioridade.
 */
class LivroApi(private val fontesAtivas: () -> Set<Fonte>) {

    /** Devolve null se o ISBN não existir nas bases; lança IOException se nenhuma responder. */
    suspend fun buscar(isbn: String): Livro? = withContext(Dispatchers.IO) {
        val ordem = ordemDasFontes(isbn, fontesAtivas())
        if (ordem.isEmpty()) throw IOException("Nenhuma fonte de consulta ativa. Ative uma em Ajustes.")

        val respostas = coroutineScope {
            ordem.map { fonte -> async { runCatching { consultar(fonte, isbn) } } }.awaitAll()
        }
        if (respostas.all { it.isFailure }) {
            throw IOException("Sem conexão com as bases de livros", respostas.first().exceptionOrNull())
        }
        val d = mesclar(respostas.mapNotNull { it.getOrNull() })
        val titulo = d.titulo ?: return@withContext null
        Livro(
            isbn = isbn,
            titulo = titulo,
            autor = d.autor ?: "Autor desconhecido",
            editora = d.editora,
            ano = d.ano,
            paginas = d.paginas,
            generos = d.generos,
            capaUrl = d.capaUrl,
            sinopse = d.sinopse,
        )
    }

    private fun consultar(fonte: Fonte, isbn: String): DadosLivro? = when (fonte) {
        Fonte.OPEN_LIBRARY -> openLibrary(isbn)
        Fonte.OPEN_LIBRARY_BUSCA -> openLibraryBusca(isbn)
        Fonte.GOOGLE_BOOKS -> googleBooks(isbn)
        Fonte.BRASIL_API -> brasilApi(isbn)
        Fonte.CAPA_OPEN_LIBRARY -> capaOpenLibrary(isbn)
    }

    // ---------- fontes ----------

    private fun brasilApi(isbn: String): DadosLivro? {
        val o = getJson("https://brasilapi.com.br/api/isbn/v1/$isbn") ?: return null
        val titulo = o.texto("title") ?: return null
        return DadosLivro(
            titulo = o.texto("subtitle")?.let { "$titulo: $it" } ?: titulo,
            // a lista da CBL mistura autor, tradutor e ilustrador; o primeiro é o autor
            autor = o.optJSONArray("authors")?.strings()?.firstOrNull(),
            editora = o.texto("publisher"),
            ano = o.optInt("year").takeIf { it > 0 },
            paginas = o.optInt("page_count").takeIf { it > 0 },
            generos = o.optJSONArray("subjects")?.strings().orEmpty(),
            capaUrl = o.texto("cover_url"),
            sinopse = o.texto("synopsis")?.trim(),
        )
    }

    private fun openLibrary(isbn: String): DadosLivro? {
        val raiz = getJson("https://openlibrary.org/api/books?bibkeys=ISBN:$isbn&format=json&jscmd=data")
        val l = raiz?.optJSONObject("ISBN:$isbn") ?: return null
        return DadosLivro(
            titulo = l.texto("title"),
            autor = l.optJSONArray("authors")?.nomes()?.take(3)?.joinToString(", ")?.ifBlank { null },
            editora = l.optJSONArray("publishers")?.nomes()?.firstOrNull(),
            ano = extrairAno(l.optString("publish_date")),
            paginas = l.optInt("number_of_pages").takeIf { it > 0 },
            generos = l.optJSONArray("subjects")?.nomes().orEmpty(),
            capaUrl = l.optJSONObject("cover")?.texto("medium")?.replace("http://", "https://"),
        )
    }

    private fun openLibraryBusca(isbn: String): DadosLivro? {
        val raiz = getJson(
            "https://openlibrary.org/search.json?isbn=$isbn" +
                "&fields=title,author_name,subject,first_publish_year,number_of_pages_median,cover_i"
        )
        val o = raiz?.optJSONArray("docs")?.optJSONObject(0) ?: return null
        return DadosLivro(
            titulo = o.texto("title"),
            autor = o.optJSONArray("author_name")?.strings()?.take(3)?.joinToString(", ")?.ifBlank { null },
            ano = o.optInt("first_publish_year").takeIf { it > 0 },
            paginas = o.optInt("number_of_pages_median").takeIf { it > 0 },
            generos = o.optJSONArray("subject")?.strings().orEmpty(),
            capaUrl = o.optLong("cover_i").takeIf { it > 0 }
                ?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" },
        )
    }

    private fun googleBooks(isbn: String): DadosLivro? {
        val raiz = getJson("https://www.googleapis.com/books/v1/volumes?q=isbn:$isbn")
        val v = raiz?.optJSONArray("items")?.optJSONObject(0)?.optJSONObject("volumeInfo") ?: return null
        return DadosLivro(
            titulo = v.texto("title"),
            autor = v.optJSONArray("authors")?.strings()?.take(3)?.joinToString(", ")?.ifBlank { null },
            editora = v.texto("publisher"),
            ano = extrairAno(v.optString("publishedDate")),
            paginas = v.optInt("pageCount").takeIf { it > 0 },
            generos = v.optJSONArray("categories")?.strings().orEmpty(),
            capaUrl = v.optJSONObject("imageLinks")?.texto("thumbnail")?.replace("http://", "https://"),
            sinopse = v.texto("description"),
        )
    }

    private fun capaOpenLibrary(isbn: String): DadosLivro? {
        val url = "https://covers.openlibrary.org/b/isbn/$isbn-M.jpg"
        val con = abrir("$url?default=false").apply {
            requestMethod = "HEAD"
            instanceFollowRedirects = false
        }
        try {
            return if (con.responseCode in listOf(200, 302)) DadosLivro(capaUrl = url) else null
        } finally {
            con.disconnect()
        }
    }

    // ---------- utilitários ----------

    private fun abrir(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("User-Agent", "EstanteISBN (Android)")
    }

    /** null em 404 (livro não encontrado); exceção em falha de rede. */
    private fun getJson(url: String): JSONObject? {
        val con = abrir(url)
        try {
            if (con.responseCode == 404) return null
            if (con.responseCode !in 200..299) throw IOException("HTTP ${con.responseCode} em $url")
            return JSONObject(con.inputStream.bufferedReader().use { it.readText() })
        } finally {
            con.disconnect()
        }
    }

    private fun JSONObject.texto(k: String): String? =
        if (isNull(k)) null else optString(k).trim().takeIf(String::isNotBlank)

    private fun JSONArray.strings(): List<String> =
        (0 until length()).mapNotNull { optString(it).trim().takeIf(String::isNotBlank) }

    private fun JSONArray.nomes(): List<String> =
        (0 until length()).mapNotNull { optJSONObject(it)?.texto("name") }

    private fun extrairAno(texto: String?): Int? =
        texto?.let { Regex("""\b(1[5-9]\d\d|20\d\d)\b""").find(it)?.value?.toInt() }

    companion object {
        fun ordemDasFontes(isbn: String, ativas: Set<Fonte>): List<Fonte> {
            val ordem = Fonte.entries.toMutableList()
            if (isbn.startsWith("97885") || isbn.startsWith("97865")) {
                ordem.remove(Fonte.BRASIL_API)
                ordem.add(0, Fonte.BRASIL_API)
            }
            return ordem.filter { it in ativas }
        }

        fun mesclar(resultados: List<DadosLivro>): DadosLivro {
            val generos = mutableListOf<String>()
            resultados.flatMap { it.generos }.forEach { g ->
                if (generos.none { it.equals(g, ignoreCase = true) }) generos += g
            }
            return DadosLivro(
                titulo = resultados.firstNotNullOfOrNull { it.titulo },
                autor = resultados.firstNotNullOfOrNull { it.autor },
                editora = resultados.firstNotNullOfOrNull { it.editora },
                ano = resultados.firstNotNullOfOrNull { it.ano },
                paginas = resultados.firstNotNullOfOrNull { it.paginas },
                generos = generos.take(5),
                capaUrl = resultados.firstNotNullOfOrNull { it.capaUrl },
                sinopse = resultados.firstNotNullOfOrNull { it.sinopse },
            )
        }
    }
}
