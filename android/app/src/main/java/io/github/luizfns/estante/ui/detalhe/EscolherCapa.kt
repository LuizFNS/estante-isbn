package io.github.luizfns.estante.ui.detalhe

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.luizfns.estante.data.https
import io.github.luizfns.estante.ui.componentes.Capa

sealed interface EstadoCapas {
    data object Fechado : EstadoCapas
    data object Buscando : EstadoCapas
    data class Pronto(val urls: List<String>) : EstadoCapas
    data object Erro : EstadoCapas
}

/** Grade com as capas encontradas em todas as fontes; também aceita um link colado. */
@Composable
fun DialogoCapas(
    titulo: String,
    atual: String?,
    estado: EstadoCapas,
    aoEscolher: (String) -> Unit,
    aoRemover: () -> Unit,
    aoTentarDeNovo: () -> Unit,
    aoFechar: () -> Unit,
) {
    var link by remember { mutableStateOf("") }
    val linkValido = link.trim().let { it.startsWith("https://") || it.startsWith("http://") }
    AlertDialog(
        onDismissRequest = aoFechar,
        icon = { Icon(Icons.Filled.Image, null) },
        title = { Text("Escolher capa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (estado) {
                    EstadoCapas.Buscando, EstadoCapas.Fechado -> Box(
                        Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                    EstadoCapas.Erro -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Sem conexão com as bases de capas.", textAlign = TextAlign.Center)
                        TextButton(onClick = aoTentarDeNovo) { Text("Tentar de novo") }
                    }
                    is EstadoCapas.Pronto -> if (estado.urls.isEmpty()) {
                        Text(
                            "Nenhuma capa encontrada para \"$titulo\". Cole abaixo o link de uma imagem.",
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Text(
                            "${estado.urls.size} opção(ões) encontrada(s). Toque para usar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 380.dp),
                        ) {
                            items(estado.urls) { url ->
                                val escolhida = atual != null && https(atual) == url
                                Capa(
                                    url, titulo,
                                    Modifier
                                        .aspectRatio(2f / 3f)
                                        .then(
                                            if (escolhida) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                            else Modifier
                                        )
                                        .clickable { aoEscolher(url) },
                                    sombra = 2.dp,
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("Ou cole o link de uma imagem") },
                    singleLine = true,
                    trailingIcon = {
                        TextButton(enabled = linkValido, onClick = { aoEscolher(link.trim()) }) { Text("Usar") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = aoFechar) { Text("Fechar") } },
        dismissButton = {
            if (atual != null) {
                TextButton(onClick = aoRemover) { Text("Remover capa", color = MaterialTheme.colorScheme.error) }
            }
        },
    )
}

