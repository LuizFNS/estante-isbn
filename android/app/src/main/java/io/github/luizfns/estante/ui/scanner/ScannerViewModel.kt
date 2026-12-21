package io.github.luizfns.estante.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Preferencias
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

enum class Resultado(val rotulo: String) {
    ADICIONADO("Adicionado"),
    JA_NA_ESTANTE("Já estava na estante"),
    NAO_ENCONTRADO("Não encontrado: toque para preencher"),
    ERRO("Sem conexão: toque para tentar de novo"),
}

/** Um item da lista de escaneados abaixo da câmera (modo rápido). */
data class Escaneado(
    val isbn: String,
    val resultado: Resultado,
    val livro: Livro? = null,
    val momento: Long = System.currentTimeMillis(),
)

class ScannerViewModel(
    private val repo: LivroRepository,
    private val preferencias: Preferencias,
) : ViewModel() {

    private val _estado = MutableStateFlow<EstadoScanner>(EstadoScanner.Aguardando)
    val estado: StateFlow<EstadoScanner> = _estado.asStateFlow()

    /** Modo rápido: com um status escolhido, os livros entram direto, sem confirmação. */
    val statusAutomatico: StateFlow<StatusLeitura?> = preferencias.statusAutomatico

    private val _recentes = MutableStateFlow<List<Escaneado>>(emptyList())
    val recentes: StateFlow<List<Escaneado>> = _recentes.asStateFlow()

    fun definirStatusAutomatico(s: StatusLeitura?) = preferencias.definirStatusAutomatico(s)

    /**
     * ISBN cujo resultado acabou de ser tratado: é ignorado enquanto continuar na
     * frente da câmera, para o mesmo livro não reabrir logo depois de "Escanear outro".
     */
    private var ignorado: String? = null

    /** Chamado pela câmera (várias vezes por segundo). Devolve true se a leitura foi aceita. */
    fun aoLer(isbn: String): Boolean {
        if (_estado.value != EstadoScanner.Aguardando || isbn == ignorado) return false
        // A câmera lê o mesmo código muitas vezes. Livro que já está na lista de
        // escaneados recentes é ignorado em silêncio (só erro de conexão tenta de novo).
        if (jaEscaneado(isbn)) {
            ignorado = isbn
            return false
        }
        buscar(isbn)
        return true
    }

    private fun jaEscaneado(isbn: String): Boolean = jaEscaneado(isbn, _recentes.value)

    companion object {
        fun jaEscaneado(isbn: String, recentes: List<Escaneado>): Boolean =
            recentes.any { it.isbn == isbn && it.resultado != Resultado.ERRO }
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

    fun tentarDeNovo(item: Escaneado) {
        if (_estado.value is EstadoScanner.Buscando) return
        _recentes.value = _recentes.value - item
        buscar(item.isbn)
    }

    private fun registrar(item: Escaneado) {
        val limite = preferencias.recentes.value.coerceAtLeast(1)
        _recentes.value = (listOf(item) + _recentes.value.filter { it.isbn != item.isbn }).take(limite)
    }

    private fun buscar(isbn: String) {
        ignorado = isbn
        _estado.value = EstadoScanner.Buscando(isbn)
        val automatico = statusAutomatico.value
        viewModelScope.launch {
            // Primeiro o banco local, como no scanner desktop; só depois a internet.
            repo.obterLocal(isbn)?.let {
                registrar(Escaneado(isbn, Resultado.JA_NA_ESTANTE, it))
                _estado.value = if (automatico != null) EstadoScanner.Aguardando else EstadoScanner.JaNaEstante(it)
                return@launch
            }
            val livro = try {
                repo.buscarOnline(isbn)
            } catch (e: IOException) {
                registrar(Escaneado(isbn, Resultado.ERRO))
                _estado.value = if (automatico != null) EstadoScanner.Aguardando else EstadoScanner.Erro(
                    isbn,
                    e.message?.takeIf { "Ajustes" in it } ?: "Sem conexão. Verifique a internet e tente de novo.",
                )
                return@launch
            }
            when {
                livro == null -> {
                    registrar(Escaneado(isbn, Resultado.NAO_ENCONTRADO))
                    _estado.value = if (automatico != null) EstadoScanner.Aguardando else EstadoScanner.NaoEncontrado(isbn)
                }
                automatico != null -> {
                    repo.adicionar(livro, automatico)
                    registrar(Escaneado(isbn, Resultado.ADICIONADO, repo.obterLocal(isbn) ?: livro))
                    _estado.value = EstadoScanner.Aguardando
                }
                else -> _estado.value = EstadoScanner.Encontrado(livro)
            }
        }
    }

    fun adicionar(livro: Livro, status: StatusLeitura) = viewModelScope.launch {
        repo.adicionar(livro, status)
        val salvo = repo.obterLocal(livro.isbn) ?: livro
        registrar(Escaneado(livro.isbn, Resultado.ADICIONADO, salvo))
        _estado.value = EstadoScanner.Adicionado(salvo)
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

    /** Desfaz uma inclusão do modo rápido (tira o livro da estante e da lista). */
    fun desfazer(item: Escaneado) = viewModelScope.launch {
        repo.obterLocal(item.isbn)?.let { repo.remover(it) }
        _recentes.value = _recentes.value - item
    }

    /** Muda o status de um livro recém-escaneado direto pela lista. */
    fun mudarStatus(item: Escaneado, status: StatusLeitura) = viewModelScope.launch {
        repo.mudarStatus(item.isbn, status)
        val atualizado = repo.obterLocal(item.isbn)
        _recentes.value = _recentes.value.map { if (it == item) it.copy(livro = atualizado) else it }
    }

    fun limparRecentes() {
        _recentes.value = emptyList()
    }

    fun escanearOutro() {
        _estado.value = EstadoScanner.Aguardando
    }
}
