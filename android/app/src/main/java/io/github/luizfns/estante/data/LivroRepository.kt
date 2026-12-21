package io.github.luizfns.estante.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class LivroRepository(
    private val db: EstanteDatabase,
    private val api: LivroApi,
    private val lembretes: Lembretes? = null,
) {
    private val dao = db.livroDao()
    private val pastaDao = db.pastaDao()

    val livros: Flow<List<Livro>> = dao.observarTodos()
    val pastas: Flow<List<Pasta>> = pastaDao.observarPastas()
    val vinculos: Flow<List<LivroPasta>> = pastaDao.observarVinculos()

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

    suspend fun definirCapa(isbn: String, url: String?) =
        dao.definirCapa(isbn, url?.trim()?.ifEmpty { null }?.let(::https))

    /**
     * Procura capa para os livros sem capa ou com capa quebrada (link que não
     * entrega imagem). [progresso] recebe (feitos, total). Devolve quantas capas novas.
     */
    suspend fun buscarCapasFaltando(progresso: (Int, Int) -> Unit = { _, _ -> }): Int =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val livros = dao.todos()
            var novas = 0
            livros.forEachIndexed { i, l ->
                progresso(i, livros.size)
                val atual = l.capaUrl
                if (atual == null || !Http.imagemValida(atual)) {
                    val capa = runCatching { api.buscarCapa(l) }.getOrNull()
                    if (capa != null && capa != atual) {
                        dao.definirCapa(l.isbn, capa)
                        novas++
                    } else if (atual != null && atual != https(atual)) {
                        dao.definirCapa(l.isbn, https(atual))
                    }
                }
            }
            progresso(livros.size, livros.size)
            novas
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
    }

    // ---------- em lote (seleção múltipla) ----------

    suspend fun removerLivros(isbns: Collection<String>) {
        db.withTransaction {
            isbns.forEach { isbn ->
                pastaDao.desvincularLivro(isbn)
                dao.obter(isbn)?.let { dao.remover(it) }
            }
        }
        isbns.forEach { lembretes?.cancelar(it) }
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
