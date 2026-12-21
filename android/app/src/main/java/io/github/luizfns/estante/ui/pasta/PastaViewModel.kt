package io.github.luizfns.estante.ui.pasta

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Agrupamento
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Organizacao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PastaUi {
    data object Carregando : PastaUi
    data object Removida : PastaUi
    data class Pronta(
        val nome: String,
        val livros: List<Livro>,
        /** Livros da estante fora desta pasta (para adicionar). */
        val fora: List<Livro>,
        val pastaId: Long?,
        val agrupamento: Agrupamento?,
        /** Pasta automática que já foi salva como pasta do usuário. */
        val jaSalva: Boolean,
    ) : PastaUi
}

/**
 * Tela de uma pasta. Rota: pasta/{tipo}/{chave}, onde tipo é "manual" (chave = id)
 * ou o nome de um [Agrupamento] (chave = gênero, autor…).
 */
class PastaViewModel(private val repo: LivroRepository, estado: SavedStateHandle) : ViewModel() {
    private val tipo: String = checkNotNull(estado["tipo"])
    private val chave: String = checkNotNull(estado["chave"])
    private val pastaId: Long? = if (tipo == MANUAL) chave.toLongOrNull() else null
    private val agrupamento: Agrupamento? = Agrupamento.entries.firstOrNull { it.name == tipo }

    private val _selecionados = MutableStateFlow<Set<String>>(emptySet())
    val selecionados: StateFlow<Set<String>> = _selecionados.asStateFlow()

    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    val ui: StateFlow<PastaUi> = combine(repo.livros, repo.pastas, repo.vinculos) { livros, pastas, vinculos ->
        if (pastaId != null) {
            val pasta = pastas.firstOrNull { it.id == pastaId } ?: return@combine PastaUi.Removida
            val isbns = vinculos.filter { it.pastaId == pastaId }.map { it.isbn }.toSet()
            PastaUi.Pronta(
                nome = pasta.nome,
                livros = livros.filter { it.isbn in isbns },
                fora = livros.filter { it.isbn !in isbns },
                pastaId = pastaId, agrupamento = null, jaSalva = true,
            )
        } else {
            val tipoAuto = agrupamento ?: return@combine PastaUi.Removida
            val doGrupo = Organizacao.livrosDoGrupo(livros, tipoAuto, chave)
            PastaUi.Pronta(
                nome = chave,
                livros = doGrupo,
                fora = emptyList(),
                pastaId = null, agrupamento = tipoAuto,
                jaSalva = pastas.any { Organizacao.normalizar(it.nome) == Organizacao.normalizar(chave) },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PastaUi.Carregando)

    private fun pronta() = ui.value as? PastaUi.Pronta

    fun alternarSelecao(isbn: String) {
        _selecionados.value = _selecionados.value.let { if (isbn in it) it - isbn else it + isbn }
    }

    fun limparSelecao() {
        _selecionados.value = emptySet()
    }

    fun renomear(nome: String) = viewModelScope.launch {
        val id = pastaId ?: return@launch
        if (!repo.renomearPasta(id, nome)) _mensagem.value = "Já existe uma pasta com esse nome"
    }

    fun excluir() = viewModelScope.launch { pastaId?.let { repo.removerPasta(it) } }

    fun adicionar(isbns: Set<String>) = viewModelScope.launch {
        val id = pastaId ?: return@launch
        repo.adicionarAPasta(id, isbns)
        _mensagem.value = "${isbns.size} livro(s) adicionado(s)"
    }

    fun removerSelecionados() = viewModelScope.launch {
        val id = pastaId ?: return@launch
        val sel = _selecionados.value
        repo.removerDaPasta(id, sel)
        limparSelecao()
        _mensagem.value = "${sel.size} livro(s) tirado(s) da pasta"
    }

    fun mudarStatusSelecionados(status: io.github.luizfns.estante.data.StatusLeitura) = viewModelScope.launch {
        val sel = _selecionados.value
        repo.mudarStatus(sel, status)
        limparSelecao()
        _mensagem.value = "${sel.size} livro(s) marcado(s) como \"${status.rotulo}\""
    }

    fun excluirSelecionadosDaEstante() = viewModelScope.launch {
        val sel = _selecionados.value
        repo.removerLivros(sel)
        limparSelecao()
        _mensagem.value = "${sel.size} livro(s) removido(s) da estante"
    }

    /** Transforma a pasta automática em pasta do usuário (com os mesmos livros). */
    fun salvarComoPasta() = viewModelScope.launch {
        val p = pronta() ?: return@launch
        _mensagem.value = runCatching {
            repo.criarPastaCom(p.nome, p.livros.map { it.isbn })
            "Pasta \"${p.nome}\" salva em Minhas pastas"
        }.getOrElse { "Não foi possível salvar a pasta" }
    }

    fun mensagemExibida() {
        _mensagem.value = null
    }

    companion object {
        const val MANUAL = "manual"
    }
}
