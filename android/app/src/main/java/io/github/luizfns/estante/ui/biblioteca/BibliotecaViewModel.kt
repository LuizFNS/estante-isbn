package io.github.luizfns.estante.ui.biblioteca

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Agrupamento
import io.github.luizfns.estante.data.Grupo
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Organizacao
import io.github.luizfns.estante.data.Pasta
import io.github.luizfns.estante.data.Preferencias
import io.github.luizfns.estante.data.StatusLeitura
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Ordem(val rotulo: String) {
    RECENTES("Adicionados recentemente"),
    TITULO("Título"),
    AUTOR("Autor"),
    AVALIACAO("Avaliação"),
}

/** Meia-noite de hoje, no fuso do aparelho. */
private fun inicioDeHoje(): Long =
    java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

enum class Visao(val rotulo: String) { LIVROS("Livros"), PASTAS("Pastas") }

/** Chave de seleção de uma pasta: "p<id>" (do usuário) ou "a<nome>" (automática). */
fun chave(g: Grupo): String = g.pastaId?.let { "p$it" } ?: "a${g.nome}"

data class Filtros(
    val termo: String = "",
    val status: StatusLeitura? = null,
    val genero: String? = null,
    val apenasLc: Boolean = false,
    val ordem: Ordem = Ordem.RECENTES,
)

data class BibliotecaUi(
    val livros: List<Livro> = emptyList(),
    val total: Int = 0,
    val contagem: Map<StatusLeitura, Int> = emptyMap(),
    val totalLc: Int = 0,
    val generos: List<Pair<String, Int>> = emptyList(),
    val pastas: List<Grupo> = emptyList(),
    val automaticas: List<Grupo> = emptyList(),
    val todasPastas: List<Pasta> = emptyList(),
    val carregando: Boolean = true,
    /** Layout Grimório: cartão da próxima LC e prateleira "Lendo agora" (sem filtros). */
    val proximaLc: Livro? = null,
    val lendo: List<Livro> = emptyList(),
)

class BibliotecaViewModel(
    private val repo: LivroRepository,
    private val preferencias: Preferencias,
) : ViewModel() {

    private val _filtros = MutableStateFlow(Filtros())
    val filtros: StateFlow<Filtros> = _filtros.asStateFlow()

    val visao = MutableStateFlow(Visao.LIVROS)
    val agrupamento = MutableStateFlow(Agrupamento.GENERO)

    private val _selecionados = MutableStateFlow<Set<String>>(emptySet())
    val selecionados: StateFlow<Set<String>> = _selecionados.asStateFlow()

    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    val ui: StateFlow<BibliotecaUi> = combine(
        repo.livros, repo.pastas, repo.vinculos, _filtros.combine(preferencias.lcPrimeiro, ::Pair), agrupamento,
    ) { todos, pastas, vinculos, (f, lcPrimeiro), agrup ->
        val t = Organizacao.normalizar(f.termo)
        val filtrados = todos
            .filter { f.status == null || it.status == f.status }
            .filter { f.genero == null || Organizacao.temGenero(it, f.genero) }
            .filter { !f.apenasLc || it.lc }
            .filter {
                t.isEmpty() || Organizacao.normalizar(it.titulo).contains(t) ||
                    Organizacao.normalizar(it.autor).contains(t) || it.isbn.contains(t) ||
                    it.generos.any { g -> Organizacao.normalizar(g).contains(t) }
            }
            .let { lista ->
                when (f.ordem) {
                    Ordem.RECENTES -> lista
                    Ordem.TITULO -> lista.sortedBy { Organizacao.normalizar(it.titulo) }
                    Ordem.AUTOR -> lista.sortedBy { Organizacao.normalizar(it.autor) }
                    Ordem.AVALIACAO -> lista.sortedByDescending { it.avaliacao ?: 0 }
                }
            }
            .let { if (lcPrimeiro) Organizacao.priorizarLc(it, inicioDeHoje()) else it }
        val porIsbn = todos.associateBy { it.isbn }
        val membros = vinculos.groupBy({ it.pastaId }, { it.isbn })
        BibliotecaUi(
            livros = filtrados,
            total = todos.size,
            contagem = todos.groupingBy { it.status }.eachCount(),
            totalLc = todos.count { it.lc },
            generos = Organizacao.generos(todos),
            pastas = pastas.map { p ->
                Grupo(p.nome, membros[p.id].orEmpty().mapNotNull(porIsbn::get), pastaId = p.id)
            },
            automaticas = Organizacao.agrupar(todos, agrup),
            todasPastas = pastas,
            carregando = false,
            proximaLc = Organizacao.proximaLc(todos, inicioDeHoje()),
            lendo = Organizacao.lendoAgora(todos),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BibliotecaUi())

    fun buscar(termo: String) = _filtros.update { it.copy(termo = termo) }
    fun filtrarStatus(s: StatusLeitura?) = _filtros.update { it.copy(status = s) }
    fun filtrarGenero(g: String?) = _filtros.update { it.copy(genero = g) }
    fun alternarLc() = _filtros.update { it.copy(apenasLc = !it.apenasLc) }
    fun ordenar(o: Ordem) = _filtros.update { it.copy(ordem = o) }
    fun limparFiltros() = _filtros.update { Filtros(ordem = it.ordem) }

    private inline fun MutableStateFlow<Filtros>.update(f: (Filtros) -> Filtros) { value = f(value) }

    // ---------- seleção ----------

    fun alternarSelecao(isbn: String) {
        _selecionados.value = _selecionados.value.let { if (isbn in it) it - isbn else it + isbn }
    }

    fun selecionarTodos() {
        _selecionados.value = ui.value.livros.map { it.isbn }.toSet()
    }

    fun limparSelecao() {
        _selecionados.value = emptySet()
    }

    /** Pastas que já contêm todos os livros selecionados (vêm marcadas no diálogo). */
    fun pastasEmComum(): Set<Long> {
        val sel = _selecionados.value
        return ui.value.pastas.filter { g -> g.livros.map { it.isbn }.containsAll(sel) }.mapNotNull { it.pastaId }.toSet()
    }

    /** Sugestões de nome de pasta a partir dos livros selecionados. */
    fun sugestoes(): List<String> {
        val sel = ui.value.livros.filter { it.isbn in _selecionados.value }
        return sel.flatMap { it.generos }.distinct() + sel.flatMap(Organizacao::autores).distinct()
    }

    fun aplicarPastasNaSelecao(marcadas: Set<Long>, novas: List<String>) = viewModelScope.launch {
        val sel = _selecionados.value
        val antes = pastasEmComum()
        runCatching {
            (marcadas - antes).forEach { repo.adicionarAPasta(it, sel) }
            (antes - marcadas).forEach { repo.removerDaPasta(it, sel) }
            novas.forEach { repo.criarPastaCom(it, sel) }
        }.onSuccess {
            _mensagem.value = "Pastas atualizadas (${sel.size} livro(s))"
            limparSelecao()
        }.onFailure { _mensagem.value = "Não foi possível salvar: ${it.message}" }
    }

    fun excluirSelecionados() = viewModelScope.launch {
        val sel = _selecionados.value
        _mensagem.value = runCatching { repo.removerLivros(sel); "${sel.size} livro(s) removido(s) da estante" }
            .getOrElse { "Não foi possível remover: ${it.message}" }
        limparSelecao()
    }

    fun mudarStatusSelecionados(status: StatusLeitura) = viewModelScope.launch {
        val sel = _selecionados.value
        repo.mudarStatus(sel, status)
        _mensagem.value = "${sel.size} livro(s) marcado(s) como \"${status.rotulo}\""
        limparSelecao()
    }

    // ---------- seleção de pastas ----------

    /** Chaves das pastas selecionadas: "p<id>" para pastas do usuário, "a<nome>" para automáticas. */
    private val _pastasSelecionadas = MutableStateFlow<Set<String>>(emptySet())
    val pastasSelecionadas: StateFlow<Set<String>> = _pastasSelecionadas.asStateFlow()

    fun alternarPasta(chave: String) {
        _pastasSelecionadas.value = _pastasSelecionadas.value.let { if (chave in it) it - chave else it + chave }
    }

    fun limparSelecaoPastas() {
        _pastasSelecionadas.value = emptySet()
    }

    fun selecionarTodasPastas() {
        _pastasSelecionadas.value = ui.value.pastas.map { chave(it) }.toSet()
    }

    private fun idsSelecionados(): List<Long> =
        _pastasSelecionadas.value.filter { it.startsWith("p") }.mapNotNull { it.drop(1).toLongOrNull() }

    private fun automaticasSelecionadas(): List<Grupo> {
        val nomes = _pastasSelecionadas.value.filter { it.startsWith("a") }.map { it.drop(1) }.toSet()
        return ui.value.automaticas.filter { it.nome in nomes }
    }

    fun excluirPastasSelecionadas() = viewModelScope.launch {
        val ids = idsSelecionados()
        repo.removerPastas(ids)
        _mensagem.value = "${ids.size} pasta(s) excluída(s). Os livros continuam na estante."
        limparSelecaoPastas()
    }

    /** Transforma as pastas automáticas selecionadas em pastas do usuário. */
    fun salvarAutomaticasSelecionadas() = viewModelScope.launch {
        val grupos = automaticasSelecionadas()
        grupos.forEach { g -> repo.criarPastaCom(g.nome, g.livros.map { it.isbn }) }
        _mensagem.value = "${grupos.size} pasta(s) salva(s) em Minhas pastas"
        limparSelecaoPastas()
    }

    /** Junta as pastas selecionadas (do usuário e automáticas) numa pasta nova ou existente. */
    fun juntarPastasSelecionadas(nome: String) = viewModelScope.launch {
        val membros = ui.value.pastas.filter { chave(it) in _pastasSelecionadas.value }.flatMap { it.livros } +
            automaticasSelecionadas().flatMap { it.livros }
        repo.criarPastaCom(nome, membros.map { it.isbn }.toSet())
        _mensagem.value = "Pasta \"$nome\" com ${membros.distinctBy { it.isbn }.size} livro(s)"
        limparSelecaoPastas()
    }

    /** Livros das pastas selecionadas, para mudar o status de todos de uma vez. */
    fun mudarStatusDasPastas(status: StatusLeitura) = viewModelScope.launch {
        val isbns = (ui.value.pastas.filter { chave(it) in _pastasSelecionadas.value } + automaticasSelecionadas())
            .flatMap { it.livros }.map { it.isbn }.toSet()
        repo.mudarStatus(isbns, status)
        _mensagem.value = "${isbns.size} livro(s) marcado(s) como \"${status.rotulo}\""
        limparSelecaoPastas()
    }

    fun renomearPastaSelecionada(nome: String) = viewModelScope.launch {
        val id = idsSelecionados().singleOrNull() ?: return@launch
        _mensagem.value = if (repo.renomearPasta(id, nome)) "Pasta renomeada" else "Já existe uma pasta com esse nome"
        limparSelecaoPastas()
    }

    fun mudarVisao(v: Visao) {
        limparSelecao()
        limparSelecaoPastas()
        visao.value = v
    }

    // ---------- pastas ----------

    fun criarPasta(nome: String) = viewModelScope.launch {
        _mensagem.value = runCatching { repo.criarPasta(nome); "Pasta \"$nome\" criada" }
            .getOrElse { "Não foi possível criar a pasta" }
    }

    fun salvarGrupoComoPasta(grupo: Grupo) = viewModelScope.launch {
        _mensagem.value = runCatching {
            repo.criarPastaCom(grupo.nome, grupo.livros.map { it.isbn })
            "Pasta \"${grupo.nome}\" salva com ${grupo.livros.size} livro(s)"
        }.getOrElse { "Não foi possível criar a pasta" }
    }

    fun criarPastasPorGenero() = viewModelScope.launch {
        _mensagem.value = runCatching {
            val n = repo.criarPastasPorGenero()
            if (n == 0) "As pastas de gênero já existem (livros novos foram incluídos)" else "$n pasta(s) de gênero criadas"
        }.getOrElse { "Não foi possível criar as pastas" }
    }

    // ---------- capas ----------

    private val _progressoCapas = MutableStateFlow<String?>(null)
    /** Texto de progresso enquanto busca capas ("12/40"), ou null quando parado. */
    val progressoCapas: StateFlow<String?> = _progressoCapas.asStateFlow()

    /** Contador dos livros sem a tag interna de capa. */
    val semCapa: StateFlow<Int> = repo.semCapa.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Ao abrir a estante: se o contador for maior que zero, busca em segundo plano, sem avisos. */
    fun buscarCapasAutomatico() {
        if (_progressoCapas.value != null) return
        viewModelScope.launch {
            runCatching { repo.conferirMiniaturas() }
            if (repo.semCapa.first() == 0) return@launch
            if (_progressoCapas.value != null) return@launch
            _progressoCapas.value = "…"
            try {
                val r = repo.buscarCapasFaltando(automatica = true) { feito, total ->
                    if (total > 0) _progressoCapas.value = "$feito/$total"
                }
                if (r.prontas > 0) _mensagem.value = if (r.prontas == 1) "1 capa baixada" else "${r.prontas} capas baixadas"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // silenciosa: tenta de novo na próxima vez
            } finally {
                _progressoCapas.value = null
            }
        }
    }

    fun buscarCapasFaltando() {
        if (_progressoCapas.value != null) return
        _progressoCapas.value = "…"
        viewModelScope.launch {
            _mensagem.value = try {
                val r = repo.buscarCapasFaltando { feito, total -> _progressoCapas.value = "$feito/$total" }
                when {
                    r.prontas == 0 && r.semCapa == 0 -> "Todos os livros já têm capa"
                    r.semCapa == 0 -> if (r.prontas == 1) "1 capa pronta" else "${r.prontas} capas prontas"
                    else -> "${r.prontas} capa(s) prontas · ${r.semCapa} livro(s) seguem sem capa"
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                "Não foi possível buscar as capas"
            } finally {
                _progressoCapas.value = null
            }
        }
    }

    // ---------- arquivo ----------

    fun exportar(escrever: (String) -> Unit) = viewModelScope.launch {
        _mensagem.value = runCatching {
            val json = repo.exportarJson()
            withContext(Dispatchers.IO) { escrever(json) }
            "Biblioteca exportada (${ui.value.total} livros)"
        }.getOrElse { "Falha ao exportar: ${it.message}" }
    }

    fun importar(ler: () -> String) = viewModelScope.launch {
        _mensagem.value = runCatching {
            val n = repo.importarJson(withContext(Dispatchers.IO) { ler() })
            if (n == 0) "Nenhum livro novo no arquivo" else "$n livro(s) importado(s)"
        }.getOrElse { "Arquivo inválido: ${it.message}" }
    }

    fun mensagemExibida() {
        _mensagem.value = null
    }
}
