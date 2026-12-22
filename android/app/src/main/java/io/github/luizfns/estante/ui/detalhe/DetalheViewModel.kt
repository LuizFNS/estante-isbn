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
    /** Último status escolhido pelo usuário: a tela oferece compartilhar a mudança. */
    private val _statusMudou = MutableStateFlow<StatusLeitura?>(null)
    val statusMudou: StateFlow<StatusLeitura?> = _statusMudou.asStateFlow()

    fun mudarStatus(s: StatusLeitura) = viewModelScope.launch {
        val antes = (ui.value as? DetalheUi.Pronto)?.livro?.status
        repo.mudarStatus(isbn, s)
        if (antes != s) _statusMudou.value = s
    }

    fun statusMudouExibido() {
        _statusMudou.value = null
    }

    /** Marca/atualiza a Leitura Coletiva (e agenda o aviso). */
    fun definirLc(lc: Boolean, data: Long? = null, nome: String? = null, lembrete: Boolean = false) =
        viewModelScope.launch { repo.definirLc(isbn, lc, data, nome, lembrete) }
    fun definirProgresso(entrada: io.github.luizfns.estante.data.EntradaProgresso?) =
        viewModelScope.launch { repo.definirProgresso(isbn, entrada) }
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

    // ---------- capa ----------

    private val _capas = MutableStateFlow<EstadoCapas>(EstadoCapas.Fechado)
    val capas: StateFlow<EstadoCapas> = _capas.asStateFlow()

    fun buscarCapas() {
        _capas.value = EstadoCapas.Buscando
        viewModelScope.launch {
            _capas.value = try {
                EstadoCapas.Pronto(repo.capasCandidatas(isbn))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                EstadoCapas.Erro
            }
        }
    }

    fun escolherCapa(url: String?) {
        _capas.value = EstadoCapas.Fechado
        viewModelScope.launch {
            repo.definirCapa(isbn, url)
            _mensagem.value = if (url == null) "Capa removida" else "Capa atualizada"
        }
    }

    fun fecharCapas() {
        _capas.value = EstadoCapas.Fechado
    }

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
