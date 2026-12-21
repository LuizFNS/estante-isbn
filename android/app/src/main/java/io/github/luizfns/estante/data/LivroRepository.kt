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

    suspend fun remover(livro: Livro) = dao.remover(livro)

    suspend fun exportarJson(): String = ExportacaoJson.exportar(dao.todos())

    /** Devolve quantos livros novos entraram (os já existentes são mantidos). */
    suspend fun importarJson(texto: String): Int =
        ExportacaoJson.importar(texto).count { dao.inserir(it) != -1L }
}
