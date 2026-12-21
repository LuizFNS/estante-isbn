package io.github.luizfns.estante.ui.adicionar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.StatusLeitura
import io.github.luizfns.estante.ui.componentes.Capa
import io.github.luizfns.estante.util.Isbn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuscaNomeScreen(
    vm: BuscaNomeViewModel,
    voltar: () -> Unit,
    cadastrarManual: (titulo: String?) -> Unit,
) {
    val termo by vm.termo.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val estado by vm.estado.collectAsStateWithLifecycle()
    val candidatos by vm.candidatos.collectAsStateWithLifecycle()
    val mensagem by vm.mensagem.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val foco = remember { FocusRequester() }
    var menuStatus by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { if (estado == EstadoBusca.Inicio) foco.requestFocus() }
    LaunchedEffect(mensagem) { mensagem?.let { snackbar.showSnackbar(it); vm.mensagemExibida() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Adicionar por nome") },
                navigationIcon = {
                    IconButton(onClick = voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = termo,
                onValueChange = { vm.termo.value = it },
                placeholder = { Text("Título do livro (e o autor, se quiser)") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (termo.isNotEmpty()) IconButton(onClick = { vm.termo.value = "" }) { Icon(Icons.Filled.Close, "Limpar") }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.buscar() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(foco),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    AssistChip(
                        onClick = { menuStatus = true },
                        label = { Text("Adicionar como: ${status.rotulo}") },
                        trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
                    )
                    DropdownMenu(expanded = menuStatus, onDismissRequest = { menuStatus = false }) {
                        StatusLeitura.entries.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.rotulo) },
                                leadingIcon = { if (s == status) Icon(Icons.Filled.Check, null) },
                                onClick = { vm.status.value = s; menuStatus = false },
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                FilledTonalButton(onClick = vm::buscar, enabled = termo.trim().length >= 2) { Text("Buscar") }
            }

            when (val e = estado) {
                EstadoBusca.Inicio -> Dica(
                    "Digite o título e toque em Buscar. Se o livro não aparecer, dá para cadastrar à mão.",
                    cadastrarManual = { cadastrarManual(null) },
                )
                EstadoBusca.Buscando -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is EstadoBusca.Vazio -> Dica(
                    "Nenhum livro encontrado para \"${e.termo}\".",
                    cadastrarManual = { cadastrarManual(e.termo) },
                )
                is EstadoBusca.Erro -> Dica(e.mensagem, cadastrarManual = { cadastrarManual(termo.ifBlank { null }) })
                is EstadoBusca.Resultados -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(candidatos, key = { it.livro.isbn + it.livro.titulo }) { c ->
                        Resultado(c, aoAdicionar = { vm.adicionar(c.livro) })
                    }
                    item {
                        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Não é nenhum destes?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(onClick = { cadastrarManual(termo.ifBlank { null }) }) {
                                Icon(Icons.Filled.EditNote, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Cadastrar à mão")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Resultado(c: Candidato, aoAdicionar: () -> Unit) {
    val l = c.livro
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Capa(l.capaUrl, l.titulo, Modifier.size(width = 56.dp, height = 84.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(l.titulo, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    l.autor, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    listOfNotNull(l.editora, l.ano?.toString(), Isbn.rotulo(l.isbn)).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                c.naEstante -> Icon(Icons.Filled.Check, "Já está na estante", tint = MaterialTheme.colorScheme.primary)
                c.adicionando -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                else -> IconButton(onClick = aoAdicionar) { Icon(Icons.Filled.Add, "Adicionar à estante") }
            }
        }
    }
}

@Composable
private fun Dica(texto: String, cadastrarManual: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(texto, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = cadastrarManual) {
            Icon(Icons.Filled.EditNote, null)
            Spacer(Modifier.width(8.dp))
            Text("Cadastrar à mão")
        }
    }
}
