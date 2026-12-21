package io.github.luizfns.estante.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import io.github.luizfns.estante.util.Isbn
import java.io.IOException

/** Bases públicas consultadas (nenhuma exige chave de API). */
enum class Fonte(val nome: String, val descricao: String) {
    OPEN_LIBRARY("Open Library", "Dados da edição"),
    OPEN_LIBRARY_BUSCA("Open Library Busca", "Gêneros, capa e ano da obra"),
    GOOGLE_BOOKS("Google Books", "Sinopse, páginas e categorias"),
    BRASIL_API("BrasilAPI", "CBL e Mercado Editorial: melhor para edições brasileiras"),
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
 * (978-85, 978-65) a BrasilAPI tem prioridade. Se nenhuma trouxer capa, roda
 * a [BuscaCapa] separada.
 */
class LivroApi(
    private val fontesAtivas: () -> Set<Fonte>,
    private val chaveGoogle: () -> String?,
    private val buscaCapa: BuscaCapa,
) {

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
        val dados = respostas.mapNotNull { it.getOrNull() }
        val d = mesclar(dados)
        val titulo = d.titulo ?: return@withContext null
        Livro(
            isbn = isbn,
            titulo = titulo,
            autor = d.autor ?: "Autor desconhecido",
            editora = d.editora,
            ano = d.ano,
            paginas = d.paginas,
            generos = d.generos,
            // a primeira capa das fontes que for uma imagem de verdade; senão, a busca de capa separada
            capaUrl = dados.mapNotNull { it.capaUrl }.map(::https).distinct().firstOrNull(Http::imagemValida)
                ?: buscaCapa.buscar(isbn, titulo, d.autor ?: ""),
            sinopse = d.sinopse,
        )
    }

    /**
     * Busca por nome (título e, opcionalmente, autor) no Google Books e na Open
     * Library ao mesmo tempo. Resultados sem ISBN recebem um id próprio
     * ([Isbn.novoIdSemIsbn]). Lança IOException se as duas falharem.
     */
    suspend fun buscarPorTitulo(termo: String): List<Livro> = withContext(Dispatchers.IO) {
        val t = termo.trim()
        if (t.isEmpty()) return@withContext emptyList()
        val (google, ol) = coroutineScope {
            val g = async { runCatching { googleTitulo(t) } }
            val o = async { runCatching { openLibraryTitulo(t) } }
            g.await() to o.await()
        }
        if (google.isFailure && ol.isFailure) {
            throw IOException("Sem conexão com as bases de livros", google.exceptionOrNull())
        }
        juntarResultados(google.getOrDefault(emptyList()), ol.getOrDefault(emptyList()))
    }

    private fun googleTitulo(termo: String): List<Livro> {
        val raiz = getJson(
            "https://www.googleapis.com/books/v1/volumes?q=${Http.codificar(termo)}" +
                "&maxResults=20&printType=books" + parametroChaveGoogle(chaveGoogle())
        ) ?: return emptyList()
        val itens = raiz.optJSONArray("items") ?: return emptyList()
        return (0 until itens.length()).mapNotNull { i ->
            val v = itens.optJSONObject(i)?.optJSONObject("volumeInfo") ?: return@mapNotNull null
            val titulo = v.texto("title") ?: return@mapNotNull null
            val ids = v.optJSONArray("industryIdentifiers")
            val isbn = (0 until (ids?.length() ?: 0)).mapNotNull { j ->
                ids!!.optJSONObject(j)?.texto("identifier")?.let(Isbn::normalizar)
            }.firstOrNull()
            Livro(
                isbn = isbn ?: Isbn.novoIdSemIsbn(),
                titulo = v.texto("subtitle")?.let { "$titulo: $it" } ?: titulo,
                autor = v.optJSONArray("authors")?.strings()?.take(3)?.joinToString(", ")?.ifBlank { null }
                    ?: "Autor desconhecido",
                editora = v.texto("publisher"),
                ano = extrairAno(v.optString("publishedDate")),
                paginas = v.optInt("pageCount").takeIf { it > 0 },
                generos = v.optJSONArray("categories")?.strings().orEmpty().take(5),
                capaUrl = v.capaGoogle(),
                sinopse = v.texto("description"),
            )
        }
    }

    private fun openLibraryTitulo(termo: String): List<Livro> {
        val raiz = getJson(
            "https://openlibrary.org/search.json?q=${Http.codificar(termo)}&limit=15" +
                "&fields=title,author_name,first_publish_year,number_of_pages_median,cover_i,isbn,publisher,subject"
        ) ?: return emptyList()
        val docs = raiz.optJSONArray("docs") ?: return emptyList()
        return (0 until docs.length()).mapNotNull { i ->
            val o = docs.optJSONObject(i) ?: return@mapNotNull null
            val titulo = o.texto("title") ?: return@mapNotNull null
            val isbns = o.optJSONArray("isbn")?.strings().orEmpty().mapNotNull(Isbn::normalizar)
            // prefere uma edição brasileira quando houver
            val isbn = isbns.firstOrNull { it.startsWith("97885") || it.startsWith("97865") } ?: isbns.firstOrNull()
            Livro(
                isbn = isbn ?: Isbn.novoIdSemIsbn(),
                titulo = titulo,
                autor = o.optJSONArray("author_name")?.strings()?.take(3)?.joinToString(", ")?.ifBlank { null }
                    ?: "Autor desconhecido",
                editora = o.optJSONArray("publisher")?.strings()?.firstOrNull(),
                ano = o.optInt("first_publish_year").takeIf { it > 0 },
                paginas = o.optInt("number_of_pages_median").takeIf { it > 0 },
                generos = o.optJSONArray("subject")?.strings().orEmpty().take(5),
                capaUrl = o.optLong("cover_i").takeIf { it > 0 }?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" },
            )
        }
    }

    /** Só a etapa de capa, para livros já cadastrados. */
    suspend fun buscarCapa(livro: Livro): String? = buscaCapa.buscar(livro.isbn, livro.titulo, livro.autor)

    /** Opções de capa para o usuário escolher. */
    suspend fun capasCandidatas(livro: Livro): List<String> =
        buscaCapa.candidatas(livro.isbn, livro.titulo, livro.autor)

    private fun consultar(fonte: Fonte, isbn: String): DadosLivro? = when (fonte) {
        Fonte.OPEN_LIBRARY -> openLibrary(isbn)
        Fonte.OPEN_LIBRARY_BUSCA -> openLibraryBusca(isbn)
        Fonte.GOOGLE_BOOKS -> googleBooks(isbn)
        Fonte.BRASIL_API -> brasilApi(isbn)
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
            capaUrl = o.texto("cover_url")?.let(::https),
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
        val raiz = getJson("https://www.googleapis.com/books/v1/volumes?q=isbn:$isbn" + parametroChaveGoogle(chaveGoogle()))
        val v = raiz?.optJSONArray("items")?.optJSONObject(0)?.optJSONObject("volumeInfo") ?: return null
        return DadosLivro(
            titulo = v.texto("title"),
            autor = v.optJSONArray("authors")?.strings()?.take(3)?.joinToString(", ")?.ifBlank { null },
            editora = v.texto("publisher"),
            ano = extrairAno(v.optString("publishedDate")),
            paginas = v.optInt("pageCount").takeIf { it > 0 },
            generos = v.optJSONArray("categories")?.strings().orEmpty(),
            capaUrl = v.capaGoogle(),
            sinopse = v.texto("description"),
        )
    }

    private fun getJson(url: String) = Http.getJson(url)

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

        /**
         * Junta as listas da busca por nome: Google Books primeiro, depois Open
         * Library; repetidos (mesmo ISBN, ou mesmo título e autor) aparecem uma vez,
         * completando os campos vazios do primeiro.
         */
        fun juntarResultados(vararg listas: List<Livro>): List<Livro> {
            val saida = mutableListOf<Livro>()
            fun chave(l: Livro) = Organizacao.normalizar(l.titulo.substringBefore(':')) + "|" +
                Organizacao.normalizar(l.autor.substringBefore(','))
            listas.flatMap { it }.forEach { l ->
                val i = saida.indexOfFirst {
                    (Isbn.temIsbn(l.isbn) && it.isbn == l.isbn) || chave(it) == chave(l)
                }
                if (i < 0) {
                    saida += l
                } else {
                    val atual = saida[i]
                    val comIsbn = if (!Isbn.temIsbn(atual.isbn) && Isbn.temIsbn(l.isbn)) atual.copy(isbn = l.isbn) else atual
                    saida[i] = Organizacao.completar(comIsbn, l)
                }
            }
            return saida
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
