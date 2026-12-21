package io.github.luizfns.estante.ui.editar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.FormLivro
import io.github.luizfns.estante.data.LivroRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EstadoEdicao {
    data object Carregando : EstadoEdicao
    data object NaoEncontrado : EstadoEdicao
    data class Editando(val isbn: String, val form: FormLivro, val mostrarErros: Boolean = false) : EstadoEdicao
    data object Salvo : EstadoEdicao
}

class EditarLivroViewModel(private val repo: LivroRepository, estado: SavedStateHandle) : ViewModel() {
    private val isbn: String = checkNotNull(estado["isbn"])

    private val _estado = MutableStateFlow<EstadoEdicao>(EstadoEdicao.Carregando)
    val estado: StateFlow<EstadoEdicao> = _estado.asStateFlow()

    /** Texto do campo de novo gênero (fica aqui para sobreviver à rotação). */
    val novoGenero = MutableStateFlow("")

    init {
        viewModelScope.launch {
            val livro = repo.obterLocal(isbn)
            _estado.value = if (livro == null) EstadoEdicao.NaoEncontrado
            else EstadoEdicao.Editando(isbn, FormLivro.de(livro))
        }
    }

    fun mudar(f: (FormLivro) -> FormLivro) {
        val e = _estado.value as? EstadoEdicao.Editando ?: return
        _estado.value = e.copy(form = f(e.form))
    }

    fun adicionarGenero() {
        mudar { it.comGenero(novoGenero.value) }
        novoGenero.value = ""
    }

    fun removerGenero(g: String) = mudar { it.copy(generos = it.generos - g) }

    fun salvar() {
        val e = _estado.value as? EstadoEdicao.Editando ?: return
        // gênero digitado mas não confirmado também entra
        val form = e.form.comGenero(novoGenero.value)
        if (!form.valido) {
            _estado.value = e.copy(form = form, mostrarErros = true)
            return
        }
        viewModelScope.launch {
            _estado.value = if (repo.editar(isbn, form)) EstadoEdicao.Salvo else EstadoEdicao.NaoEncontrado
        }
    }
}
