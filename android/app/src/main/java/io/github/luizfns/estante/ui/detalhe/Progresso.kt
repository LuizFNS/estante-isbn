package io.github.luizfns.estante.ui.detalhe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.luizfns.estante.data.EntradaProgresso
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.ui.componentes.BarraProgresso
import io.github.luizfns.estante.ui.componentes.RotuloGrimorio
import io.github.luizfns.estante.ui.componentes.textoProgresso

/** Cartão "Progresso" da tela do livro (layout Grimório). */
@Composable
fun CartaoProgresso(livro: Livro, aoAtualizar: () -> Unit, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(cores.surfaceContainer, MaterialTheme.shapes.medium)
            .border(1.dp, cores.primary.copy(alpha = 0.2f), MaterialTheme.shapes.medium)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                RotuloGrimorio("Progresso")
                Spacer(Modifier.height(4.dp))
                Text(
                    textoProgresso(livro) ?: "Ainda não marcado",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            FilledTonalButton(onClick = aoAtualizar) { Text(if (livro.percentualLido == null && livro.paginaAtual == null) "Marcar" else "Atualizar") }
        }
        Spacer(Modifier.height(10.dp))
        BarraProgresso(livro.percentualLido ?: 0)
    }
}

/**
 * Pede o progresso pela página atual ou pelo percentual. Pela página, mostra
 * na hora o percentual calculado quando o livro tem o total de páginas.
 */
@Composable
fun DialogoProgresso(
    livro: Livro,
    aoSalvar: (EntradaProgresso?) -> Unit,
    aoCancelar: () -> Unit,
) {
    // Começa pelo modo que o leitor usou da última vez; sem nada marcado, página se o livro tiver o total.
    var porPagina by rememberSaveable {
        mutableStateOf(livro.paginaAtual != null || (livro.progresso == null && livro.paginas != null))
    }
    var pagina by rememberSaveable { mutableStateOf(livro.paginaAtual?.toString().orEmpty()) }
    var pct by rememberSaveable { mutableStateOf((livro.percentualLido ?: 0).toFloat()) }

    val paginaNum = pagina.toIntOrNull()
    val entrada: EntradaProgresso? = if (porPagina) {
        paginaNum?.let { EntradaProgresso.Pagina(it) }
    } else {
        EntradaProgresso.Percentual(pct.toInt())
    }
    val previa = entrada?.let { LivroRepository.calcularProgresso(it, livro.paginas) }

    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text("Progresso da leitura") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = porPagina, onClick = { porPagina = true },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Página") }
                    SegmentedButton(
                        selected = !porPagina, onClick = { porPagina = false },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Percentual") }
                }
                if (porPagina) {
                    OutlinedTextField(
                        value = pagina,
                        onValueChange = { t -> pagina = t.filter(Char::isDigit).take(5) },
                        label = { Text("Página atual") },
                        suffix = livro.paginas?.let { { Text("de $it") } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val dica = when {
                        paginaNum == null -> null
                        livro.paginas == null -> "O livro não tem o total de páginas; edite os dados para ver o percentual."
                        else -> "${previa?.second ?: 0}% lido"
                    }
                    if (dica != null) {
                        Text(dica, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Text("${pct.toInt()}%", style = MaterialTheme.typography.headlineSmall)
                    Slider(value = pct, onValueChange = { pct = it }, valueRange = 0f..100f, steps = 19)
                    Text(
                        "Avança de 5 em 5%.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { aoSalvar(entrada) }, enabled = entrada != null) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (livro.paginaAtual != null || livro.progresso != null) {
                    TextButton(onClick = { aoSalvar(null) }) { Text("Limpar") }
                }
                TextButton(onClick = aoCancelar) { Text("Cancelar") }
            }
        },
    )
}
