package io.github.luizfns.estante.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class LivroRepository(
    private val db: EstanteDatabase,
    private val api: LivroApi,
    private val lembretes: Lembretes? = null,
    private val miniaturas: Miniaturas? = null,
) {
    private val dao = db.livroDao()
    private val pastaDao = db.pastaDao()

    val livros: Flow<List<Livro>> = dao.observarTodos()
    val pastas: Flow<List<Pasta>> = pastaDao.observarPastas()
    val vinculos: Flow<List<LivroPasta>> = pastaDao.observarVinculos()

    /** Contador dos livros sem a tag interna de capa. */
    val semCapa: Flow<Int> = dao.contarSemCapa()

    fun observar(isbn: String): Flow<Livro?> = dao.observar(isbn)

    suspend fun obterLocal(isbn: String): Livro? = dao.obter(isbn)

    suspend fun buscarOnline(isbn: String): Livro? = api.buscar(isbn)

    suspend fun buscarPorTitulo(termo: String): List<Livro> = api.buscarPorTitulo(termo)

    /**
     * Completa um resultado da busca por nome com a busca por ISBN (sinopse,
     * gêneros…). Sem ISBN ou sem conexão, devolve o próprio resultado.
     */
    suspend fun enriquecer(livro: Livro): Livro {
        if (!io.github.luizfns.estante.util.Isbn.temIsbn(livro.isbn)) {
            return if (livro.capaUrl != null) livro else livro.copy(capaUrl = runCatching { api.buscarCapa(livro) }.getOrNull())
        }
        val completo = runCatching { api.buscar(livro.isbn) }.getOrNull() ?: return livro
        return Organizacao.completar(livro, completo)
    }

    // ---------- capas ----------

    suspend fun capasCandidatas(isbn: String): List<String> {
        val livro = dao.obter(isbn) ?: return emptyList()
        return api.capasCandidatas(livro)
    }

    /**
     * Capa escolhida pelo usuário: baixa a miniatura na hora. null remove a capa e
     * impede que a busca automática ponha outra no lugar.
     */
    suspend fun definirCapa(isbn: String, url: String?): Unit = withContext(Dispatchers.IO) {
        val limpa = url?.trim()?.ifEmpty { null }?.let(::https)
        if (limpa == null) {
            miniaturas?.apagar(isbn)
            dao.definirCapa(isbn, null, false, null, Livro.CAPA_NUNCA_BUSCAR)
            return@withContext
        }
        val local = Http.baixarImagem(limpa)?.let { miniaturas?.salvar(isbn, it) }
        dao.definirCapa(isbn, limpa, local != null, local, System.currentTimeMillis())
    }

    /**
     * Miniatura apagada (ex.: backup restaurado em outro aparelho sem os arquivos):
     * o livro perde a tag e volta para a fila da busca de capas.
     */
    suspend fun conferirMiniaturas(): Unit = withContext(Dispatchers.IO) {
        dao.todos().filter { it.capaLocal != null && !java.io.File(it.capaLocal).exists() }.forEach {
            dao.definirCapa(it.isbn, it.capaUrl, false, null, null)
        }
    }

    /** Resultado de uma rodada de busca de capas. */
    data class ResultadoCapas(val prontas: Int, val semCapa: Int)

    /**
     * Confere os livros sem a tag de capa: valida o endereço atual ou procura um
     * novo nas fontes, baixa a miniatura e marca a tag. Na busca [automatica], os
     * livros já procurados há menos de [ESPERA_CAPA] ficam de fora, para não
     * consultar as fontes a cada abertura do app.
     */
    suspend fun buscarCapasFaltando(
        automatica: Boolean = false,
        progresso: (Int, Int) -> Unit = { _, _ -> },
    ): ResultadoCapas = withContext(Dispatchers.IO) {
        conferirMiniaturas()
        val agora = System.currentTimeMillis()
        val livros = dao.semCapa().filter { precisaBuscarCapa(it, agora, automatica) }
        var prontas = 0
        livros.forEachIndexed { i, l ->
            progresso(i, livros.size)
            var url = l.capaUrl?.let(::https)
            var bytes = url?.let(Http::baixarImagem)
            if (bytes == null) {
                url = try {
                    api.buscarCapa(l)?.let(::https)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                bytes = url?.let(Http::baixarImagem)
            }
            val local = bytes?.let { miniaturas?.salvar(l.isbn, it) }
            val gravou = db.withTransaction {
                // A rede pode demorar: se o usuário trocou a capa nesse meio-tempo, a dele vale.
                val atual = dao.obter(l.isbn) ?: return@withTransaction false
                if (atual.capaUrl != l.capaUrl || atual.temCapa) return@withTransaction false
                if (bytes != null) dao.definirCapa(l.isbn, url, local != null || miniaturas == null, local, agora)
                else dao.definirCapa(l.isbn, l.capaUrl?.let(::https), false, null, agora)
                bytes != null
            }
            if (gravou) prontas++ else if (local != null) miniaturas?.apagar(l.isbn)
        }
        progresso(livros.size, livros.size)
        ResultadoCapas(prontas, livros.size - prontas)
    }

    companion object {
        /** Página e percentual a gravar; páginas além do total viram o total. */
        fun calcularProgresso(entrada: EntradaProgresso?, totalPaginas: Int?): Pair<Int?, Int?> = when (entrada) {
            null -> null to null
            is EntradaProgresso.Pagina -> {
                val p = entrada.pagina.coerceAtLeast(0).let { if (totalPaginas != null && totalPaginas > 0) it.coerceAtMost(totalPaginas) else it }
                p to Livro.percentual(p, totalPaginas)
            }
            is EntradaProgresso.Percentual -> null to entrada.valor.coerceIn(0, 100)
        }

        /** Intervalo entre duas buscas automáticas de capa para o mesmo livro. */
        const val ESPERA_CAPA = 7L * 24 * 60 * 60 * 1000

        fun precisaBuscarCapa(l: Livro, agora: Long, automatica: Boolean): Boolean = when {
            l.temCapa -> false
            l.capaVerificadaEm == Livro.CAPA_NUNCA_BUSCAR -> false
            !automatica -> true
            else -> l.capaVerificadaEm == null || agora - l.capaVerificadaEm >= ESPERA_CAPA
        }
    }

    // ---------- Leitura Coletiva ----------

    suspend fun definirLc(isbn: String, lc: Boolean, data: Long?, nome: String?, lembrete: Boolean) {
        dao.definirLc(isbn, lc, if (lc) data else null, if (lc) nome?.trim()?.ifEmpty { null } else null, lc && lembrete)
        dao.obter(isbn)?.let { lembretes?.atualizar(it) }
    }

    /** Reagenda os avisos (ex.: depois de importar um backup). */
    suspend fun reagendarLembretes() {
        dao.lembretesFuturos(System.currentTimeMillis()).forEach { lembretes?.atualizar(it) }
    }

    suspend fun adicionar(livro: Livro, status: StatusLeitura): Boolean {
        val agora = System.currentTimeMillis()
        val novo = livro.copy(
            status = status,
            adicionadoEm = agora,
            lidoEm = if (status == StatusLeitura.LIDO) agora else null,
        )
        return dao.inserir(novo) != -1L
    }

    // As alterações abaixo leem o livro atual do banco e mudam só a coluna
    // envolvida. Antes o app regravava a cópia que a tela tinha em mãos e podia
    // desfazer uma mudança feita logo antes (ou durante a busca nas fontes).

    suspend fun mudarStatus(isbn: String, status: StatusLeitura) = db.withTransaction {
        val atual = dao.obter(isbn) ?: return@withTransaction
        val lidoEm = if (status != StatusLeitura.LIDO) null else atual.lidoEm ?: System.currentTimeMillis()
        dao.definirStatus(isbn, status.name, lidoEm)
    }

    /**
     * Progresso da leitura, pela página ou pelo percentual (o outro fica nulo).
     * Pela página, o percentual é calculado quando o livro tem o total de páginas.
     */
    suspend fun definirProgresso(isbn: String, entrada: EntradaProgresso?) = db.withTransaction {
        val atual = dao.obter(isbn) ?: return@withTransaction
        val (pagina, pct) = calcularProgresso(entrada, atual.paginas)
        dao.definirProgresso(isbn, pagina, pct)
    }

    suspend fun avaliar(isbn: String, nota: Int?) = dao.definirAvaliacao(isbn, nota?.coerceIn(1, 5))

    suspend fun anotar(isbn: String, notas: String) = dao.definirNotas(isbn, notas.ifBlank { null })

    /** Salva os dados editados à mão (título, autor, gêneros, capa…). */
    suspend fun editar(isbn: String, form: FormLivro): Boolean = db.withTransaction {
        val atual = dao.obter(isbn) ?: return@withTransaction false
        gravarDados(form.aplicarEm(atual))
        true
    }

    /**
     * Busca o livro de novo nas fontes e preenche só o que está vazio.
     * Status, avaliação, anotações e datas ficam como estão. Devolve true se algo mudou.
     */
    suspend fun completarDados(isbn: String): Boolean {
        val antes = dao.obter(isbn) ?: return false
        val novo = api.buscar(isbn)
        val capa = if (novo == null && antes.capaUrl == null) api.buscarCapa(antes) else null
        // A rede pode levar vários segundos: o livro é relido para não perder o que mudou nesse meio-tempo.
        return db.withTransaction {
            val atual = dao.obter(isbn) ?: return@withTransaction false
            val completo = when {
                novo != null -> Organizacao.completar(atual, novo)
                capa != null && atual.capaUrl == null -> atual.copy(capaUrl = capa)
                else -> atual
            }
            if (completo == atual) return@withTransaction false
            gravarDados(completo)
            true
        }
    }

    private suspend fun gravarDados(l: Livro) =
        dao.definirDados(l.isbn, l.titulo, l.autor, l.editora, l.ano, l.paginas, l.generos, l.capaUrl, l.sinopse)

    suspend fun remover(livro: Livro) {
        db.withTransaction {
            pastaDao.desvincularLivro(livro.isbn)
            dao.remover(livro)
        }
        lembretes?.cancelar(livro.isbn)
        miniaturas?.apagar(livro.isbn)
    }

    // ---------- em lote (seleção múltipla) ----------

    suspend fun removerLivros(isbns: Collection<String>) {
        db.withTransaction {
            isbns.forEach { isbn ->
                pastaDao.desvincularLivro(isbn)
                dao.obter(isbn)?.let { dao.remover(it) }
            }
        }
        isbns.forEach { lembretes?.cancelar(it); miniaturas?.apagar(it) }
    }

    suspend fun mudarStatus(isbns: Collection<String>, status: StatusLeitura) = db.withTransaction {
        isbns.forEach { mudarStatus(it, status) }
    }

    suspend fun removerPastas(ids: Collection<Long>) = db.withTransaction {
        ids.forEach { removerPasta(it) }
    }

    // ---------- pastas ----------

    /** Cria a pasta (ou reaproveita uma com o mesmo nome) e devolve o id. */
    suspend fun criarPasta(nome: String): Long = db.withTransaction {
        val limpo = nome.trim().replace(Regex("\\s+"), " ")
        require(limpo.isNotEmpty()) { "Nome vazio" }
        pastaDao.porNome(limpo)?.id ?: pastaDao.inserir(Pasta(nome = limpo))
    }

    /** Devolve false se já existir outra pasta com esse nome. */
    suspend fun renomearPasta(id: Long, nome: String): Boolean = db.withTransaction {
        val limpo = nome.trim().replace(Regex("\\s+"), " ")
        if (limpo.isEmpty()) return@withTransaction false
        val outra = pastaDao.porNome(limpo)
        if (outra != null && outra.id != id) return@withTransaction false
        pastaDao.renomear(id, limpo)
        true
    }

    suspend fun removerPasta(id: Long) = db.withTransaction {
        pastaDao.esvaziar(id)
        pastaDao.remover(id)
    }

    suspend fun adicionarAPasta(pastaId: Long, isbns: Collection<String>) =
        pastaDao.vincular(isbns.map { LivroPasta(pastaId, it) })

    suspend fun removerDaPasta(pastaId: Long, isbns: Collection<String>) =
        pastaDao.desvincular(pastaId, isbns.toList())

    suspend fun criarPastaCom(nome: String, isbns: Collection<String>): Long = db.withTransaction {
        val id = criarPasta(nome)
        adicionarAPasta(id, isbns)
        id
    }

    /**
     * Uma pasta para cada gênero, considerando só o 1º e o 2º gênero de cada livro.
     * Devolve quantas pastas novas foram criadas.
     */
    suspend fun criarPastasPorGenero(): Int = db.withTransaction {
        val antes = pastaDao.pastas().size
        Organizacao.pastasPorGenero(dao.todos()).forEach { (nome, isbns) -> criarPastaCom(nome, isbns) }
        pastaDao.pastas().size - antes
    }

    // ---------- exportação ----------

    suspend fun exportarJson(): String {
        val pastas = pastaDao.pastas()
        val vinculos = pastaDao.vinculos().groupBy({ it.pastaId }, { it.isbn })
        return ExportacaoJson.exportar(dao.todos(), pastas.associate { it.nome to vinculos[it.id].orEmpty() })
    }

    /** Devolve quantos livros novos entraram (os já existentes são mantidos). */
    suspend fun importarJson(texto: String): Int {
        val dados = ExportacaoJson.ler(texto)
        return db.withTransaction {
            val novos = dados.livros.count { dao.inserir(it) != -1L }
            val existentes = dao.isbns().toSet()
            dados.pastas.forEach { (nome, isbns) -> criarPastaCom(nome, isbns.filter { it in existentes }) }
            novos
        }.also { reagendarLembretes() }
    }
}

/** Como o leitor informou o progresso. */
sealed interface EntradaProgresso {
    data class Pagina(val pagina: Int) : EntradaProgresso
    data class Percentual(val valor: Int) : EntradaProgresso
}
