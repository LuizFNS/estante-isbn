package io.github.luizfns.estante.data

import kotlinx.coroutines.flow.Flow

class LivroRepository(private val dao: LivroDao, private val api: LivroApi) {

    val livros: Flow<List<Livro>> = dao.observarTodos()

    fun observar(isbn: String): Flow<Livro?> = dao.observar(isbn)

    suspend fun obterLocal(isbn: String): Livro? = dao.obter(isbn)

    suspend fun buscarOnline(isbn: String): Livro? = api.buscar(isbn)

    suspend fun adicionar(livro: Livro, status: StatusLeitura): Boolean {
        val agora = System.currentTimeMillis()
        val novo = livro.copy(
            status = status,
            adicionadoEm = agora,
            lidoEm = if (status == StatusLeitura.LIDO) agora else null,
        )
        return dao.inserir(novo) != -1L
    }

    suspend fun mudarStatus(livro: Livro, status: StatusLeitura) {
        val lidoEm = when {
            status != StatusLeitura.LIDO -> null
            else -> livro.lidoEm ?: System.currentTimeMillis()
        }
        dao.atualizar(livro.copy(status = status, lidoEm = lidoEm))
    }

    suspend fun avaliar(livro: Livro, nota: Int?) =
        dao.atualizar(livro.copy(avaliacao = nota?.coerceIn(1, 5)))

    suspend fun anotar(livro: Livro, notas: String) =
        dao.atualizar(livro.copy(notas = notas.ifBlank { null }))

    /**
     * Busca o livro de novo nas fontes e preenche só o que está vazio.
     * Status, avaliação, anotações e datas ficam como estão. Devolve true se algo mudou.
     */
    suspend fun completarDados(livro: Livro): Boolean {
        val novo = api.buscar(livro.isbn)
        if (novo == null) {
            // nenhuma base conhece o ISBN: ainda dá para achar a capa pelo título
            if (livro.capaUrl != null) return false
            val capa = api.buscarCapa(livro) ?: return false
            dao.atualizar(livro.copy(capaUrl = capa))
            return true
        }
        val completo = livro.copy(
            autor = if (livro.autor == "Autor desconhecido") novo.autor else livro.autor,
            editora = livro.editora ?: novo.editora,
            ano = livro.ano ?: novo.ano,
            paginas = livro.paginas ?: novo.paginas,
            generos = livro.generos.ifEmpty { novo.generos },
            capaUrl = livro.capaUrl ?: novo.capaUrl,
            sinopse = livro.sinopse ?: novo.sinopse,
        )
        if (completo == livro) return false
        dao.atualizar(completo)
        return true
    }

    suspend fun remover(livro: Livro) = dao.remover(livro)

    suspend fun exportarJson(): String = ExportacaoJson.exportar(dao.todos())

    /** Devolve quantos livros novos entraram (os já existentes são mantidos). */
    suspend fun importarJson(texto: String): Int =
        ExportacaoJson.importar(texto).count { dao.inserir(it) != -1L }
}
