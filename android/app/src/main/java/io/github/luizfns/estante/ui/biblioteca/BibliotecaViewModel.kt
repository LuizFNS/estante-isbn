package io.github.luizfns.estante.ui.biblioteca

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Agrupamento
import io.github.luizfns.estante.data.Grupo
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Organizacao
import io.github.luizfns.estante.data.Pasta
import io.github.luizfns.estante.data.StatusLeitura
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Ordem(val rotulo: String) {
    RECENTES("Adicionados recentemente"),
    TITULO("Título"),
    AUTOR("Autor"),
    AVALIACAO("Avaliação"),
}

enum class Visao(val rotulo: String) { LIVROS("Livros"), PASTAS("Pastas") }

data class Filtros(
    val termo: String = "",
    val status: StatusLeitura? = null,
    val genero: String? = null,
    val ordem: Ordem = Ordem.RECENTES,
)

data class BibliotecaUi(
    val livros: List<Livro> = emptyList(),
    val total: Int = 0,
    val contagem: Map<StatusLeitura, Int> = emptyMap(),
    val generos: List<Pair<String, Int>> = emptyList(),
    val pastas: List<Grupo> = emptyList(),
    val automaticas: List<Grupo> = emptyList(),
    val todasPastas: List<Pasta> = emptyList(),
    val carregando: Boolean = true,
)

class BibliotecaViewModel(private val repo: LivroRepository) : ViewModel() {

    private val _filtros = MutableStateFlow(Filtros())
    val filtros: StateFlow<Filtros> = _filtros.asStateFlow()

    val visao = MutableStateFlow(Visao.LIVROS)
    val agrupamento = MutableStateFlow(Agrupamento.GENERO)

    private val _selecionados = MutableStateFlow<Set<String>>(emptySet())
    val selecionados: StateFlow<Set<String>> = _selecionados.asStateFlow()

    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    val ui: StateFlow<BibliotecaUi> = combine(
        repo.livros, repo.pastas, repo.vinculos, _filtros, agrupamento,
    ) { todos, pastas, vinculos, f, agrup ->
        val t = Organizacao.normalizar(f.termo)
        val filtrados = todos
            .filter { f.status == null || it.status == f.status }
            .filter { f.genero == null || Organizacao.temGenero(it, f.genero) }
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
        val porIsbn = todos.associateBy { it.isbn }
        val membros = vinculos.groupBy({ it.pastaId }, { it.isbn })
        BibliotecaUi(
            livros = filtrados,
            total = todos.size,
            contagem = todos.groupingBy { it.status }.eachCount(),
            generos = Organizacao.generos(todos),
            pastas = pastas.map { p ->
                Grupo(p.nome, membros[p.id].orEmpty().mapNotNull(porIsbn::get), pastaId = p.id)
            },
            automaticas = Organizacao.agrupar(todos, agrup),
            todasPastas = pastas,
            carregando = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BibliotecaUi())

    fun buscar(termo: String) = _filtros.update { it.copy(termo = termo) }
    fun filtrarStatus(s: StatusLeitura?) = _filtros.update { it.copy(status = s) }
    fun filtrarGenero(g: String?) = _filtros.update { it.copy(genero = g) }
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
