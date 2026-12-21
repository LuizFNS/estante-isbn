package io.github.luizfns.estante.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Onde procurar a capa quando as fontes de dados não trazem uma. */
enum class FonteCapa(val nome: String, val descricao: String) {
    OPEN_LIBRARY_ISBN("Open Library por ISBN", "Capa cadastrada para o ISBN exato"),
    GOOGLE_TITULO("Busca no Google Books", "Pesquisa \"título autor\" e usa o primeiro resultado com capa"),
    OPEN_LIBRARY_TITULO("Open Library por título", "Primeira obra com capa para o título e autor"),
}

/**
 * Busca de capa separada da busca de dados: tenta as fontes em ordem e para
 * na primeira que encontrar uma imagem.
 */
class BuscaCapa(
    private val ativas: () -> Set<FonteCapa>,
    private val chaveGoogle: () -> String?,
) {
    suspend fun buscar(isbn: String, titulo: String, autor: String): String? = withContext(Dispatchers.IO) {
        FonteCapa.entries.filter { it in ativas() }.firstNotNullOfOrNull { fonte ->
            runCatching {
                when (fonte) {
                    FonteCapa.OPEN_LIBRARY_ISBN -> openLibraryIsbn(isbn)
                    FonteCapa.GOOGLE_TITULO -> googleTitulo(titulo, autor)
                    FonteCapa.OPEN_LIBRARY_TITULO -> openLibraryTitulo(titulo, autor)
                }
            }.getOrNull()
        }
    }

    private fun openLibraryIsbn(isbn: String): String? {
        val url = "https://covers.openlibrary.org/b/isbn/$isbn-M.jpg"
        return url.takeIf { Http.existe("$it?default=false") }
    }

    private fun googleTitulo(titulo: String, autor: String): String? {
        val termo = termoDeBusca(titulo, autor).ifEmpty { return null }
        val raiz = Http.getJson(
            "https://www.googleapis.com/books/v1/volumes?q=${Http.codificar(termo)}" +
                "&maxResults=10&printType=books" + parametroChaveGoogle(chaveGoogle())
        ) ?: return null
        val itens = raiz.optJSONArray("items") ?: return null
        return (0 until itens.length()).firstNotNullOfOrNull {
            itens.optJSONObject(it)?.optJSONObject("volumeInfo")?.capaGoogle()
        }
    }

    private fun openLibraryTitulo(titulo: String, autor: String): String? {
        val principal = tituloPrincipal(titulo).ifEmpty { return null }
        val autorPrincipal = primeiroAutor(autor)
        val url = "https://openlibrary.org/search.json?title=${Http.codificar(principal)}" +
            (if (autorPrincipal.isNotEmpty()) "&author=${Http.codificar(autorPrincipal)}" else "") +
            "&fields=cover_i&limit=10"
        val docs = Http.getJson(url)?.optJSONArray("docs") ?: return null
        return (0 until docs.length()).firstNotNullOfOrNull { i ->
            docs.optJSONObject(i)?.optLong("cover_i")?.takeIf { it > 0 }
                ?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }
        }
    }

    companion object {
        fun tituloPrincipal(titulo: String) = titulo.substringBefore(':').trim()

        fun primeiroAutor(autor: String) =
            autor.substringBefore(',').trim().takeUnless { it == "Autor desconhecido" }.orEmpty()

        /** Texto da busca por título: título sem subtítulo + primeiro autor. */
        fun termoDeBusca(titulo: String, autor: String) =
            "${tituloPrincipal(titulo)} ${primeiroAutor(autor)}".trim()
    }
}
