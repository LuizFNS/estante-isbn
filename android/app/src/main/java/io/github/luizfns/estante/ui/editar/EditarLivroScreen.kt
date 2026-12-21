package io.github.luizfns.estante.ui.editar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.ui.componentes.Capa

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditarLivroScreen(vm: EditarLivroViewModel, voltar: () -> Unit) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    LaunchedEffect(estado) {
        if (estado == EstadoEdicao.Salvo || estado == EstadoEdicao.NaoEncontrado) voltar()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar livro") },
                navigationIcon = { IconButton(onClick = voltar) { Icon(Icons.Filled.Close, "Cancelar") } },
                actions = {
                    Button(
                        onClick = vm::salvar,
                        enabled = estado is EstadoEdicao.Editando,
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text("Salvar") }
                },
            )
        },
    ) { padding ->
        when (val e = estado) {
            is EstadoEdicao.Editando -> Formulario(e, vm, Modifier.padding(padding))
            else -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Formulario(e: EstadoEdicao.Editando, vm: EditarLivroViewModel, modifier: Modifier) {
    val f = e.form
    val novoGenero by vm.novoGenero.collectAsStateWithLifecycle()
    fun erro(msg: String?) = if (e.mostrarErros) msg else null

    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Capa(f.capaUrl.trim().ifEmpty { null }, f.titulo, Modifier.size(width = 84.dp, height = 126.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text("ISBN ${e.isbn}", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Status, avaliação e anotações não mudam aqui.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Campo("Título", f.titulo, erro(f.erroTitulo)) { v -> vm.mudar { it.copy(titulo = v) } }
        Campo("Autor(es)", f.autor, null, "Separe vários com vírgula") { v -> vm.mudar { it.copy(autor = v) } }
        Campo("Editora", f.editora, null) { v -> vm.mudar { it.copy(editora = v) } }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Campo(
                "Ano", f.ano, erro(f.erroAno), numero = true, modifier = Modifier.weight(1f),
            ) { v -> vm.mudar { it.copy(ano = v.filter(Char::isDigit).take(4)) } }
            Campo(
                "Páginas", f.paginas, erro(f.erroPaginas), numero = true, modifier = Modifier.weight(1f),
            ) { v -> vm.mudar { it.copy(paginas = v.filter(Char::isDigit).take(5)) } }
        }

        Text("Gêneros", style = MaterialTheme.typography.titleSmall)
        if (f.generos.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                f.generos.forEach { g ->
                    InputChip(
                        selected = false,
                        onClick = { vm.removerGenero(g) },
                        label = { Text(g) },
                        trailingIcon = { Icon(Icons.Filled.Close, "Remover $g", Modifier.size(16.dp)) },
                    )
                }
            }
        }
        OutlinedTextField(
            value = novoGenero,
            onValueChange = { vm.novoGenero.value = it },
            label = { Text("Adicionar gênero") },
            placeholder = { Text("Ex.: Fantasia") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.adicionarGenero() }),
            trailingIcon = {
                IconButton(onClick = vm::adicionarGenero, enabled = novoGenero.isNotBlank()) {
                    Icon(Icons.Filled.Add, "Adicionar gênero")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Campo(
            "Endereço da capa", f.capaUrl, erro(f.erroCapa), "Cole o link de uma imagem (https://…)",
        ) { v -> vm.mudar { it.copy(capaUrl = v) } }

        OutlinedTextField(
            value = f.sinopse,
            onValueChange = { v -> vm.mudar { it.copy(sinopse = v) } },
            label = { Text("Sinopse") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Campo(
    rotulo: String,
    valor: String,
    erro: String?,
    ajuda: String? = null,
    numero: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
    aoMudar: (String) -> Unit,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = aoMudar,
        label = { Text(rotulo) },
        isError = erro != null,
        supportingText = (erro ?: ajuda)?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numero) KeyboardType.Number else KeyboardType.Text,
            capitalization = if (numero) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
        ),
        modifier = modifier,
    )
}
