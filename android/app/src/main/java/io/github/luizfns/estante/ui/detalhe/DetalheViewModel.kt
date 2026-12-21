package io.github.luizfns.estante.ui.detalhe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Organizacao
import io.github.luizfns.estante.data.Pasta
import io.github.luizfns.estante.data.StatusLeitura
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetalheUi {
    data object Carregando : DetalheUi
    data object Removido : DetalheUi
    data class Pronto(
        val livro: Livro,
        val pastasDoLivro: List<Pasta> = emptyList(),
        val todasPastas: List<Pasta> = emptyList(),
    ) : DetalheUi
}

class DetalheViewModel(private val repo: LivroRepository, estado: SavedStateHandle) : ViewModel() {
    private val isbn: String = checkNotNull(estado.get<String>("isbn"))

    val ui: StateFlow<DetalheUi> = combine(repo.observar(isbn), repo.pastas, repo.vinculos) { livro, pastas, vinculos ->
        if (livro == null) return@combine DetalheUi.Removido
        val minhas = vinculos.filter { it.isbn == isbn }.map { it.pastaId }.toSet()
        DetalheUi.Pronto(livro, pastas.filter { it.id in minhas }, pastas)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetalheUi.Carregando)

    // Tudo pelo ISBN: o repositório lê o livro atual do banco antes de alterar.
    fun mudarStatus(s: StatusLeitura) = viewModelScope.launch { repo.mudarStatus(isbn, s) }
    fun avaliar(nota: Int?) = viewModelScope.launch { repo.avaliar(isbn, nota) }
    fun salvarNotas(texto: String) = viewModelScope.launch { repo.anotar(isbn, texto) }

    fun remover() {
        val livro = (ui.value as? DetalheUi.Pronto)?.livro ?: return
        viewModelScope.launch { repo.remover(livro) }
    }

    /** Sugestões de pasta para este livro: os gêneros e os autores. */
    fun sugestoes(): List<String> {
        val livro = (ui.value as? DetalheUi.Pronto)?.livro ?: return emptyList()
        return livro.generos + Organizacao.autores(livro).filter { it != "Autor desconhecido" }
    }

    fun definirPastas(marcadas: Set<Long>, novas: List<String>) = viewModelScope.launch {
        val atuais = (ui.value as? DetalheUi.Pronto)?.pastasDoLivro?.map { it.id }?.toSet() ?: return@launch
        (marcadas - atuais).forEach { repo.adicionarAPasta(it, listOf(isbn)) }
        (atuais - marcadas).forEach { repo.removerDaPasta(it, listOf(isbn)) }
        novas.forEach { repo.criarPastaCom(it, listOf(isbn)) }
    }

    fun tirarDaPasta(pastaId: Long) = viewModelScope.launch { repo.removerDaPasta(pastaId, listOf(isbn)) }

    private val _completando = MutableStateFlow(false)
    val completando: StateFlow<Boolean> = _completando.asStateFlow()

    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    /** Consulta as fontes de novo e preenche sinopse, capa, páginas etc. que estiverem faltando. */
    fun completarDados() {
        if (_completando.value) return
        _completando.value = true
        viewModelScope.launch {
            _mensagem.value = try {
                if (repo.completarDados(isbn)) "Dados completados" else "Nenhum dado novo nas fontes"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                "Sem conexão com as bases de livros"
            } finally {
                _completando.value = false
            }
        }
    }

    fun mensagemExibida() {
        _mensagem.value = null
    }
}
