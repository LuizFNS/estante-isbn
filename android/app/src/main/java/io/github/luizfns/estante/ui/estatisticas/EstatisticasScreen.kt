package io.github.luizfns.estante.ui.estatisticas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.StatusLeitura
import java.util.Locale

private val MESES = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstatisticasScreen(vm: EstatisticasViewModel) {
    val e by vm.ui.collectAsStateWithLifecycle()

    Scaffold(topBar = { TopAppBar(title = { Text("Estatísticas") }) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Numero("Na estante", e.total.toString())
                Numero("Lidos em ${e.ano}", e.lidosNoAno.toString())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Numero("Páginas lidas", "%,d".format(Locale("pt", "BR"), e.paginasLidas))
                Numero("Nota média", e.mediaAvaliacao?.let { "%.1f ★".format(it) } ?: "—")
            }

            Secao("Por status") {
                StatusLeitura.entries.forEach { s ->
                    Barra(s.rotulo, e.porStatus[s] ?: 0, e.total)
                }
            }

            Secao("Lidos por mês em ${e.ano}") { GraficoMeses(e.lidosPorMes) }

            if (e.topAutores.isNotEmpty()) {
                Secao("Autores mais presentes") {
                    val max = e.topAutores.first().second
                    e.topAutores.forEach { (nome, n) -> Barra(nome, n, max) }
                }
            }
            if (e.topGeneros.isNotEmpty()) {
                Secao("Gêneros mais presentes") {
                    val max = e.topGeneros.first().second
                    e.topGeneros.forEach { (nome, n) -> Barra(nome, n, max) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Numero(rotulo: String, valor: String) {
    Card(Modifier.weight(1f)) {
        Column(Modifier.padding(16.dp)) {
            Text(valor, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(rotulo, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Secao(titulo: String, conteudo: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            conteudo()
        }
    }
}

@Composable
private fun Barra(rotulo: String, valor: Int, maximo: Int) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(rotulo, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium)
            Text(valor.toString(), style = MaterialTheme.typography.bodyMedium)
        }
        LinearProgressIndicator(
            progress = { if (maximo == 0) 0f else valor.toFloat() / maximo },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun GraficoMeses(valores: List<Int>) {
    val max = (valores.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(120.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        valores.forEachIndexed { i, v ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                if (v > 0) Text(v.toString(), style = MaterialTheme.typography.labelSmall)
                Box(
                    Modifier
                        .width(14.dp)
                        .height((80 * v / max).dp.coerceAtLeast(2.dp))
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(
                            if (v > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                )
                Spacer(Modifier.height(4.dp))
                Text(MESES[i], style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
