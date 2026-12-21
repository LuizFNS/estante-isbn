package io.github.luizfns.estante.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
    /** Primeira capa válida (a imagem é conferida, não só o link). */
    suspend fun buscar(isbn: String, titulo: String, autor: String): String? = withContext(Dispatchers.IO) {
        FonteCapa.entries.filter { it in ativas() }.firstNotNullOfOrNull { fonte ->
            runCatching { porFonte(fonte, isbn, titulo, autor, 10) }.getOrDefault(emptyList())
                .firstOrNull(Http::imagemValida)
        }
    }

    /**
     * Várias opções de capa de todas as fontes (até [limite]), já conferidas,
     * para o usuário escolher em "Buscar capa".
     */
    suspend fun candidatas(isbn: String, titulo: String, autor: String, limite: Int = 12): List<String> =
        withContext(Dispatchers.IO) {
            val urls = coroutineScope {
                FonteCapa.entries.map { f ->
                    async { runCatching { porFonte(f, isbn, titulo, autor, 6) }.getOrDefault(emptyList()) }
                }.awaitAll()
            }.flatten().map(::https).distinct()
            coroutineScope {
                urls.map { u -> async { u.takeIf(Http::imagemValida) } }.awaitAll()
            }.filterNotNull().take(limite)
        }

    private fun porFonte(fonte: FonteCapa, isbn: String, titulo: String, autor: String, max: Int): List<String> =
        when (fonte) {
            FonteCapa.OPEN_LIBRARY_ISBN -> listOfNotNull(openLibraryIsbn(isbn))
            FonteCapa.GOOGLE_TITULO -> googleTitulo(titulo, autor, isbn, max)
            FonteCapa.OPEN_LIBRARY_TITULO -> openLibraryTitulo(titulo, autor, max)
        }

    private fun openLibraryIsbn(isbn: String): String? {
        if (!io.github.luizfns.estante.util.Isbn.temIsbn(isbn)) return null
        // ?default=false faz a Open Library responder 404 em vez de uma imagem vazia
        return "https://covers.openlibrary.org/b/isbn/$isbn-L.jpg?default=false"
    }

    /** Miniaturas do Google Books: primeiro pelo ISBN, depois pela busca "título autor". */
    private fun googleTitulo(titulo: String, autor: String, isbn: String, max: Int): List<String> {
        val chave = parametroChaveGoogle(chaveGoogle())
        val consultas = buildList {
            if (io.github.luizfns.estante.util.Isbn.temIsbn(isbn)) add("isbn:$isbn")
            termoDeBusca(titulo, autor).takeIf { it.isNotEmpty() }?.let(::add)
        }
        return consultas.flatMap { q ->
            val raiz = runCatching {
                Http.getJson("https://www.googleapis.com/books/v1/volumes?q=${Http.codificar(q)}&maxResults=10&printType=books$chave")
            }.getOrNull() ?: return@flatMap emptyList()
            val itens = raiz.optJSONArray("items") ?: return@flatMap emptyList()
            (0 until itens.length()).mapNotNull { itens.optJSONObject(it)?.optJSONObject("volumeInfo")?.capaGoogle() }
        }.distinct().take(max)
    }

    private fun openLibraryTitulo(titulo: String, autor: String, max: Int): List<String> {
        val principal = tituloPrincipal(titulo).ifEmpty { return emptyList() }
        val autorPrincipal = primeiroAutor(autor)
        val url = "https://openlibrary.org/search.json?title=${Http.codificar(principal)}" +
            (if (autorPrincipal.isNotEmpty()) "&author=${Http.codificar(autorPrincipal)}" else "") +
            "&fields=cover_i&limit=15"
        val docs = Http.getJson(url)?.optJSONArray("docs") ?: return emptyList()
        return (0 until docs.length()).mapNotNull { i ->
            docs.optJSONObject(i)?.optLong("cover_i")?.takeIf { it > 0 }
                ?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg" }
        }.distinct().take(max)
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
