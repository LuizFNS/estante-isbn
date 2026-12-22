package io.github.luizfns.estante.ui.pasta

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.Organizacao
import io.github.luizfns.estante.ui.componentes.BarraSelecao
import io.github.luizfns.estante.ui.componentes.BotaoMudarStatus
import io.github.luizfns.estante.ui.componentes.CabecalhoDegrade
import io.github.luizfns.estante.ui.componentes.DialogoConfirmar
import io.github.luizfns.estante.ui.componentes.Capa
import io.github.luizfns.estante.ui.componentes.CartaoLivro
import io.github.luizfns.estante.ui.componentes.DialogoNomePasta
import io.github.luizfns.estante.ui.componentes.quantidade

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastaScreen(vm: PastaViewModel, voltar: () -> Unit, abrirLivro: (String) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val selecionados by vm.selecionados.collectAsStateWithLifecycle()
    val mensagem by vm.mensagem.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }
    var renomear by rememberSaveable { mutableStateOf(false) }
    var excluir by rememberSaveable { mutableStateOf(false) }
    var adicionar by rememberSaveable { mutableStateOf(false) }
    var excluirLivros by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(mensagem) {
        mensagem?.let { snackbar.showSnackbar(it); vm.mensagemExibida() }
    }
    LaunchedEffect(ui) { if (ui == PastaUi.Removida) voltar() }
    BackHandler(enabled = selecionados.isNotEmpty()) { vm.limparSelecao() }

    val p = ui as? PastaUi.Pronta
    val manual = p?.pastaId != null

    Scaffold(
        topBar = {
            if (selecionados.isNotEmpty()) {
                BarraSelecao(selecionados.size, vm::limparSelecao) {
                    if (manual) {
                        IconButton(onClick = vm::removerSelecionados) {
                            Icon(Icons.Filled.FolderOff, "Tirar da pasta")
                        }
                    }
                    BotaoMudarStatus(vm::mudarStatusSelecionados)
                    IconButton(onClick = { excluirLivros = true }) {
                        Icon(Icons.Filled.Delete, "Remover da estante")
                    }
                }
            } else {
                CabecalhoDegrade(
                    titulo = p?.nome.orEmpty(),
                    subtitulo = p?.let {
                        quantidade(it.livros.size) + (it.agrupamento?.let { a -> " · por ${a.rotulo.lowercase()}" } ?: "")
                    },
                    navigationIcon = {
                        IconButton(onClick = voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                    },
                    actions = {
                        if (p != null && !manual) {
                            IconButton(onClick = vm::salvarComoPasta, enabled = !p.jaSalva) {
                                Icon(
                                    if (p.jaSalva) Icons.Filled.BookmarkAdded else Icons.Filled.Bookmark,
                                    if (p.jaSalva) "Já está em Minhas pastas" else "Salvar como pasta",
                                )
                            }
                        }
                        if (manual) {
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais opções") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Renomear") },
                                        leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, null) },
                                        onClick = { menu = false; renomear = true },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Excluir pasta") },
                                        leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                        onClick = { menu = false; excluir = true },
                                    )
                                }
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (manual && selecionados.isEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { adicionar = true },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Adicionar livros") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            p == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            p.livros.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(padding).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Pasta vazia", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.padding(4.dp))
                Text(
                    "Toque em \"Adicionar livros\" ou, na tela de um livro, em \"Adicionar à pasta\".",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(padding),
            ) {
                items(p.livros, key = { it.isbn }) { livro ->
                    val selecionando = selecionados.isNotEmpty()
                    CartaoLivro(
                        livro = livro,
                        selecionado = livro.isbn in selecionados,
                        aoClicar = { if (selecionando) vm.alternarSelecao(livro.isbn) else abrirLivro(livro.isbn) },
                        aoSegurar = { vm.alternarSelecao(livro.isbn) },
                    )
                }
            }
        }
    }

    if (excluirLivros && selecionados.isNotEmpty()) {
        DialogoConfirmar(
            titulo = "Remover ${selecionados.size} livro(s) da estante?",
            texto = "Os livros, as avaliações e as anotações serão apagados da estante e de todas as pastas.",
            confirmar = "Remover",
            aoConfirmar = { excluirLivros = false; vm.excluirSelecionadosDaEstante() },
            aoCancelar = { excluirLivros = false },
        )
    }
    if (renomear && p != null) {
        DialogoNomePasta(
            titulo = "Renomear pasta",
            inicial = p.nome,
            confirmar = "Salvar",
            aoConfirmar = { vm.renomear(it); renomear = false },
            aoCancelar = { renomear = false },
        )
    }
    if (excluir && p != null) {
        AlertDialog(
            onDismissRequest = { excluir = false },
            icon = { Icon(Icons.Filled.Delete, null) },
            title = { Text("Excluir \"${p.nome}\"?") },
            text = { Text("Só a pasta é apagada. Os livros continuam na estante.") },
            confirmButton = { TextButton(onClick = { excluir = false; vm.excluir() }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { excluir = false }) { Text("Cancelar") } },
        )
    }
    if (adicionar && p != null) {
        DialogoAdicionarLivros(
            livros = p.fora,
            aoConfirmar = { vm.adicionar(it); adicionar = false },
            aoCancelar = { adicionar = false },
        )
    }
}

/** Lista com busca para escolher livros da estante. */
@Composable
private fun DialogoAdicionarLivros(
    livros: List<Livro>,
    aoConfirmar: (Set<String>) -> Unit,
    aoCancelar: () -> Unit,
) {
    var termo by remember { mutableStateOf("") }
    val marcados = remember { emptyList<String>().toMutableStateList() }
    val t = Organizacao.normalizar(termo)
    val visiveis = livros.filter {
        t.isEmpty() || Organizacao.normalizar(it.titulo).contains(t) || Organizacao.normalizar(it.autor).contains(t)
    }
    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text("Adicionar livros") },
        text = {
            Column {
                if (livros.isEmpty()) {
                    Text("Todos os livros da estante já estão nesta pasta.")
                    return@Column
                }
                OutlinedTextField(
                    value = termo, onValueChange = { termo = it },
                    placeholder = { Text("Buscar") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(visiveis, key = { it.isbn }) { l ->
                        val marcado = l.isbn in marcados
                        ListItem(
                            headlineContent = { Text(l.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(l.autor, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { Capa(l.imagemCapa, l.titulo, Modifier.size(36.dp, 54.dp), sombra = 1.dp) },
                            trailingContent = { Checkbox(marcado, onCheckedChange = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { if (marcado) marcados -= l.isbn else marcados += l.isbn },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = marcados.isNotEmpty(), onClick = { aoConfirmar(marcados.toSet()) }) {
                Text(if (marcados.isEmpty()) "Adicionar" else "Adicionar (${marcados.size})")
            }
        },
        dismissButton = { TextButton(onClick = aoCancelar) { Text("Cancelar") } },
    )
}
