package io.github.luizfns.estante.ui.estatisticas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.StatusLeitura
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class Estatisticas(
    val total: Int = 0,
    val porStatus: Map<StatusLeitura, Int> = emptyMap(),
    val lidosNoAno: Int = 0,
    val paginasLidas: Int = 0,
    val mediaAvaliacao: Double? = null,
    val topAutores: List<Pair<String, Int>> = emptyList(),
    val topGeneros: List<Pair<String, Int>> = emptyList(),
    val lidosPorMes: List<Int> = List(12) { 0 },
    val ano: Int = LocalDate.now().year,
)

class EstatisticasViewModel(repo: LivroRepository) : ViewModel() {
    val ui: StateFlow<Estatisticas> = repo.livros.map(::calcular)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Estatisticas())

    private fun calcular(livros: List<Livro>): Estatisticas {
        val ano = LocalDate.now().year
        val lidos = livros.filter { it.status == StatusLeitura.LIDO }
        val datasLeitura = lidos.mapNotNull { l ->
            l.lidoEm?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
        }.filter { it.year == ano }
        val avaliacoes = livros.mapNotNull { it.avaliacao }

        return Estatisticas(
            total = livros.size,
            porStatus = livros.groupingBy { it.status }.eachCount(),
            lidosNoAno = datasLeitura.size,
            paginasLidas = lidos.sumOf { it.paginas ?: 0 },
            mediaAvaliacao = avaliacoes.takeIf { it.isNotEmpty() }?.average(),
            topAutores = livros.groupingBy { it.autor }.eachCount().toList().sortedByDescending { it.second }.take(5),
            topGeneros = livros.flatMap { it.generos }.groupingBy { it }.eachCount().toList()
                .sortedByDescending { it.second }.take(5),
            lidosPorMes = List(12) { m -> datasLeitura.count { it.monthValue == m + 1 } },
            ano = ano,
        )
    }
}
