package io.github.luizfns.estante.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Busca metadados: Open Library primeiro, Google Books completa o que faltar. */
class LivroApi {

    /** Devolve null se o ISBN não existir nas bases; lança IOException se nenhuma responder. */
    suspend fun buscar(isbn: String): Livro? = withContext(Dispatchers.IO) {
        var resultado: Livro? = null
        var falha: Exception? = null
        var respondeu = false
        for (fonte in listOf(::openLibrary, ::googleBooks)) {
            val dados = try {
                fonte(isbn).also { respondeu = true }
            } catch (e: Exception) {
                falha = e
                null
            } ?: continue
            resultado = resultado?.completarCom(dados) ?: dados
            if (resultado.capaUrl != null && resultado.generos.isNotEmpty()) break
        }
        // Nenhuma fonte respondeu: provavelmente sem internet.
        if (!respondeu && falha != null) throw IOException("Sem conexão com as bases de livros", falha)
        resultado
    }

    private fun Livro.completarCom(outro: Livro) = copy(
        editora = editora ?: outro.editora,
        ano = ano ?: outro.ano,
        paginas = paginas ?: outro.paginas,
        generos = generos.ifEmpty { outro.generos },
        capaUrl = capaUrl ?: outro.capaUrl,
    )

    private fun getJson(url: String): JSONObject {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 8000
        con.readTimeout = 8000
        con.setRequestProperty("User-Agent", "EstanteISBN/1.0 (Android)")
        try {
            return JSONObject(con.inputStream.bufferedReader().use { it.readText() })
        } finally {
            con.disconnect()
        }
    }

    private fun openLibrary(isbn: String): Livro? {
        val raiz = getJson("https://openlibrary.org/api/books?bibkeys=ISBN:$isbn&format=json&jscmd=data")
        val l = raiz.optJSONObject("ISBN:$isbn") ?: return null

        val autores = l.optJSONArray("authors")
        val nomes = (0 until (autores?.length() ?: 0)).take(3)
            .mapNotNull { autores!!.optJSONObject(it)?.optString("name")?.takeIf(String::isNotBlank) }
        val editoras = l.optJSONArray("publishers")
        val subjects = l.optJSONArray("subjects")
        val generos = (0 until (subjects?.length() ?: 0))
            .mapNotNull { subjects!!.optJSONObject(it)?.optString("name")?.takeIf(String::isNotBlank) }
            .distinct().take(5)

        return Livro(
            isbn = isbn,
            titulo = l.optString("title").ifBlank { "Título não encontrado" },
            autor = nomes.joinToString(", ").ifBlank { "Autor desconhecido" },
            editora = editoras?.optJSONObject(0)?.optString("name")?.takeIf(String::isNotBlank),
            ano = extrairAno(l.optString("publish_date")),
            paginas = l.optInt("number_of_pages").takeIf { it > 0 },
            generos = generos,
            capaUrl = l.optJSONObject("cover")?.optString("medium")?.takeIf(String::isNotBlank)
                ?.replace("http://", "https://"),
        )
    }

    private fun googleBooks(isbn: String): Livro? {
        val raiz = getJson("https://www.googleapis.com/books/v1/volumes?q=isbn:$isbn")
        val v = raiz.optJSONArray("items")?.optJSONObject(0)?.optJSONObject("volumeInfo") ?: return null

        val autores = v.optJSONArray("authors")
        val nomes = (0 until (autores?.length() ?: 0)).take(3).map { autores!!.getString(it) }
        val cats = v.optJSONArray("categories")

        return Livro(
            isbn = isbn,
            titulo = v.optString("title").ifBlank { "Título não encontrado" },
            autor = nomes.joinToString(", ").ifBlank { "Autor desconhecido" },
            editora = v.optString("publisher").takeIf(String::isNotBlank),
            ano = extrairAno(v.optString("publishedDate")),
            paginas = v.optInt("pageCount").takeIf { it > 0 },
            generos = (0 until (cats?.length() ?: 0)).map { cats!!.getString(it) }.take(5),
            capaUrl = v.optJSONObject("imageLinks")?.optString("thumbnail")?.takeIf(String::isNotBlank)
                ?.replace("http://", "https://"),
        )
    }

    private fun extrairAno(texto: String?): Int? =
        texto?.let { Regex("""\b(1[5-9]\d\d|20\d\d)\b""").find(it)?.value?.toInt() }
}
