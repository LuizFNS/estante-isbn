package io.github.luizfns.estante.ui.biblioteca

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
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
import java.text.Normalizer

enum class Ordem(val rotulo: String) {
    RECENTES("Adicionados recentemente"),
    TITULO("Título"),
    AUTOR("Autor"),
    AVALIACAO("Avaliação"),
}

data class BibliotecaUi(
    val livros: List<Livro> = emptyList(),
    val total: Int = 0,
    val contagem: Map<StatusLeitura, Int> = emptyMap(),
    val carregando: Boolean = true,
)

class BibliotecaViewModel(private val repo: LivroRepository) : ViewModel() {

    val busca = MutableStateFlow("")
    val filtro = MutableStateFlow<StatusLeitura?>(null)
    val ordem = MutableStateFlow(Ordem.RECENTES)

    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    val ui: StateFlow<BibliotecaUi> = combine(repo.livros, busca, filtro, ordem) { todos, termo, status, ord ->
        val t = semAcento(termo.trim())
        val filtrados = todos
            .filter { status == null || it.status == status }
            .filter {
                t.isEmpty() || semAcento(it.titulo).contains(t) || semAcento(it.autor).contains(t) ||
                    it.isbn.contains(t) || it.generos.any { g -> semAcento(g).contains(t) }
            }
            .let { lista ->
                when (ord) {
                    Ordem.RECENTES -> lista
                    Ordem.TITULO -> lista.sortedBy { semAcento(it.titulo) }
                    Ordem.AUTOR -> lista.sortedBy { semAcento(it.autor) }
                    Ordem.AVALIACAO -> lista.sortedByDescending { it.avaliacao ?: 0 }
                }
            }
        BibliotecaUi(
            livros = filtrados,
            total = todos.size,
            contagem = todos.groupingBy { it.status }.eachCount(),
            carregando = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BibliotecaUi())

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

    private fun semAcento(s: String) =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
}
