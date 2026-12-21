package io.github.luizfns.estante.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.StatusLeitura
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

sealed interface EstadoScanner {
    data object Aguardando : EstadoScanner
    data class Buscando(val isbn: String) : EstadoScanner
    data class Encontrado(val livro: Livro) : EstadoScanner
    data class JaNaEstante(val livro: Livro) : EstadoScanner
    data class Adicionado(val livro: Livro) : EstadoScanner
    data class NaoEncontrado(val isbn: String) : EstadoScanner
    data class Erro(val isbn: String, val mensagem: String) : EstadoScanner
}

class ScannerViewModel(private val repo: LivroRepository) : ViewModel() {

    private val _estado = MutableStateFlow<EstadoScanner>(EstadoScanner.Aguardando)
    val estado: StateFlow<EstadoScanner> = _estado.asStateFlow()

    /**
     * ISBN cujo resultado acabou de ser fechado: é ignorado enquanto continuar na
     * frente da câmera, para o mesmo livro não reabrir logo depois de "Escanear outro".
     */
    private var ignorado: String? = null

    /** Chamado pela câmera (várias vezes por segundo). Ignora leituras enquanto há um resultado na tela. */
    fun aoLer(isbn: String): Boolean {
        if (_estado.value != EstadoScanner.Aguardando || isbn == ignorado) return false
        buscar(isbn)
        return true
    }

    /** A câmera deixou de ver qualquer código: o último livro pode ser lido de novo. */
    fun aoDetectar(viuCodigo: Boolean) {
        if (!viuCodigo) ignorado = null
    }

    /** ISBN digitado: busca sempre, mesmo que seja o último lido. */
    fun buscarDigitado(isbn: String) {
        ignorado = null
        buscar(isbn)
    }

    fun tentarDeNovo() {
        (_estado.value as? EstadoScanner.Erro)?.let { buscar(it.isbn) }
    }

    private fun buscar(isbn: String) {
        ignorado = isbn
        _estado.value = EstadoScanner.Buscando(isbn)
        viewModelScope.launch {
            // Primeiro o banco local, como no scanner desktop; só depois a internet.
            repo.obterLocal(isbn)?.let {
                _estado.value = EstadoScanner.JaNaEstante(it)
                return@launch
            }
            _estado.value = try {
                repo.buscarOnline(isbn)?.let { EstadoScanner.Encontrado(it) }
                    ?: EstadoScanner.NaoEncontrado(isbn)
            } catch (e: IOException) {
                EstadoScanner.Erro(isbn, e.message?.takeIf { "Ajustes" in it } ?: "Sem conexão. Verifique a internet e tente de novo.")
            }
        }
    }

    fun adicionar(livro: Livro, status: StatusLeitura) = viewModelScope.launch {
        repo.adicionar(livro, status)
        _estado.value = EstadoScanner.Adicionado(repo.obterLocal(livro.isbn) ?: livro)
    }

    fun adicionarManual(isbn: String, titulo: String, autor: String, status: StatusLeitura) =
        adicionar(
            Livro(
                isbn = isbn,
                titulo = titulo.trim().ifBlank { "Livro $isbn" },
                autor = autor.trim().ifBlank { "Autor desconhecido" },
            ),
            status,
        )

    fun escanearOutro() {
        _estado.value = EstadoScanner.Aguardando
    }
}
