package io.github.luizfns.estante.ui.adicionar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Organizacao
import io.github.luizfns.estante.data.Preferencias
import io.github.luizfns.estante.data.StatusLeitura
import io.github.luizfns.estante.util.Isbn
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

sealed interface EstadoBusca {
    data object Inicio : EstadoBusca
    data object Buscando : EstadoBusca
    data class Resultados(val livros: List<Livro>) : EstadoBusca
    data class Vazio(val termo: String) : EstadoBusca
    data class Erro(val mensagem: String) : EstadoBusca
}

/** Resultado da busca e se ele já está na estante. */
data class Candidato(val livro: Livro, val naEstante: Boolean, val adicionando: Boolean)

class BuscaNomeViewModel(
    private val repo: LivroRepository,
    preferencias: Preferencias,
) : ViewModel() {

    val termo = MutableStateFlow("")
    val status = MutableStateFlow(preferencias.statusAutomatico.value ?: StatusLeitura.LIDO)

    private val _estado = MutableStateFlow<EstadoBusca>(EstadoBusca.Inicio)
    val estado: StateFlow<EstadoBusca> = _estado.asStateFlow()

    private val adicionando = MutableStateFlow<Set<String>>(emptySet())

    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    /** Resultados marcados com "já está na estante" (por ISBN, ou título+autor quando não há ISBN). */
    val candidatos: StateFlow<List<Candidato>> = combine(_estado, repo.livros, adicionando) { e, livros, add ->
        val r = (e as? EstadoBusca.Resultados)?.livros ?: return@combine emptyList()
        val isbns = livros.map { it.isbn }.toSet()
        val chaves = livros.map(::chave).toSet()
        r.map { l ->
            Candidato(l, (Isbn.temIsbn(l.isbn) && l.isbn in isbns) || chave(l) in chaves, l.isbn in add)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun chave(l: Livro) = Organizacao.normalizar(l.titulo.substringBefore(':')) + "|" +
        Organizacao.normalizar(l.autor.substringBefore(','))

    private var tarefa: Job? = null

    fun buscar() {
        val t = termo.value.trim()
        if (t.length < 2) return
        tarefa?.cancel()
        tarefa = viewModelScope.launch {
            _estado.value = EstadoBusca.Buscando
            _estado.value = try {
                val r = repo.buscarPorTitulo(t)
                if (r.isEmpty()) EstadoBusca.Vazio(t) else EstadoBusca.Resultados(r)
            } catch (e: IOException) {
                EstadoBusca.Erro("Sem conexão com as bases de livros. Você pode cadastrar à mão.")
            }
        }
    }

    /** Busca os dados completos pelo ISBN (sinopse, gêneros, capa) e adiciona. */
    fun adicionar(livro: Livro) {
        if (livro.isbn in adicionando.value) return
        adicionando.value = adicionando.value + livro.isbn
        viewModelScope.launch {
            val completo = repo.enriquecer(livro)
            val ok = repo.adicionar(completo, status.value)
            adicionando.value = adicionando.value - livro.isbn
            _mensagem.value = if (ok) "\"${livro.titulo}\" adicionado como ${status.value.rotulo}"
            else "Este livro já está na estante"
        }
    }

    fun mensagemExibida() {
        _mensagem.value = null
    }
}
