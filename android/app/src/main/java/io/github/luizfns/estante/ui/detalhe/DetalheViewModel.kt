package io.github.luizfns.estante.ui.detalhe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.StatusLeitura
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetalheUi {
    data object Carregando : DetalheUi
    data object Removido : DetalheUi
    data class Pronto(val livro: Livro) : DetalheUi
}

class DetalheViewModel(private val repo: LivroRepository, estado: SavedStateHandle) : ViewModel() {
    private val isbn: String = checkNotNull(estado.get<String>("isbn"))

    val ui: StateFlow<DetalheUi> = repo.observar(isbn)
        .map { if (it == null) DetalheUi.Removido else DetalheUi.Pronto(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetalheUi.Carregando)

    private fun comLivro(acao: suspend (Livro) -> Unit) {
        val livro = (ui.value as? DetalheUi.Pronto)?.livro ?: return
        viewModelScope.launch { acao(livro) }
    }

    fun mudarStatus(s: StatusLeitura) = comLivro { repo.mudarStatus(it, s) }
    fun avaliar(nota: Int?) = comLivro { repo.avaliar(it, nota) }
    fun salvarNotas(texto: String) = comLivro { repo.anotar(it, texto) }
    fun remover() = comLivro { repo.remover(it) }

    private val _completando = MutableStateFlow(false)
    val completando: StateFlow<Boolean> = _completando.asStateFlow()

    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    /** Consulta as fontes de novo e preenche sinopse, capa, páginas etc. que estiverem faltando. */
    fun completarDados() = comLivro {
        if (_completando.value) return@comLivro
        _completando.value = true
        _mensagem.value = try {
            if (repo.completarDados(it)) "Dados completados" else "Nenhum dado novo nas fontes"
        } catch (e: Exception) {
            "Sem conexão com as bases de livros"
        } finally {
            _completando.value = false
        }
    }

    fun mensagemExibida() {
        _mensagem.value = null
    }
}
