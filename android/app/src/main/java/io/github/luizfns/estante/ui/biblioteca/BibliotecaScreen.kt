package io.github.luizfns.estante.ui.biblioteca

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.StatusLeitura
import io.github.luizfns.estante.ui.componentes.Capa
import io.github.luizfns.estante.ui.componentes.Estrelas
import io.github.luizfns.estante.ui.componentes.SeloStatus
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BibliotecaScreen(
    vm: BibliotecaViewModel,
    abrirLivro: (String) -> Unit,
    abrirScanner: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val busca by vm.busca.collectAsStateWithLifecycle()
    val filtro by vm.filtro.collectAsStateWithLifecycle()
    val ordem by vm.ordem.collectAsStateWithLifecycle()
    val mensagem by vm.mensagem.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var menuOrdem by remember { mutableStateOf(false) }

    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportar { json ->
            ctx.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(json) }
        }
    }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importar {
            ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
        }
    }

    LaunchedEffect(mensagem) {
        mensagem?.let {
            snackbar.showSnackbar(it)
            vm.mensagemExibida()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Minha estante") },
                actions = {
                    Box {
                        IconButton(onClick = { menuOrdem = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, "Ordenar")
                        }
                        DropdownMenu(expanded = menuOrdem, onDismissRequest = { menuOrdem = false }) {
                            Ordem.entries.forEach { o ->
                                DropdownMenuItem(
                                    text = {
                                        Text(o.rotulo, fontWeight = if (o == ordem) FontWeight.Bold else null)
                                    },
                                    onClick = { vm.ordem.value = o; menuOrdem = false },
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais opções") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Exportar JSON") },
                                leadingIcon = { Icon(Icons.Filled.FileUpload, null) },
                                onClick = {
                                    menu = false
                                    exportar.launch("estante-${LocalDate.now()}.json")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Importar JSON") },
                                leadingIcon = { Icon(Icons.Filled.FileDownload, null) },
                                onClick = {
                                    menu = false
                                    importar.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                                },
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = busca,
                onValueChange = { vm.busca.value = it },
                placeholder = { Text("Buscar por título, autor, gênero ou ISBN") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (busca.isNotEmpty()) {
                        IconButton(onClick = { vm.busca.value = "" }) { Icon(Icons.Filled.Close, "Limpar busca") }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = filtro == null,
                        onClick = { vm.filtro.value = null },
                        label = { Text("Todos (${ui.total})") },
                    )
                }
                items(StatusLeitura.entries.size) { i ->
                    val s = StatusLeitura.entries[i]
                    FilterChip(
                        selected = filtro == s,
                        onClick = { vm.filtro.value = if (filtro == s) null else s },
                        label = { Text("${s.rotulo} (${ui.contagem[s] ?: 0})") },
                    )
                }
            }

            when {
                ui.carregando -> Unit
                ui.total == 0 -> EstanteVazia(abrirScanner)
                ui.livros.isEmpty() -> Text(
                    "Nenhum livro encontrado.",
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    textAlign = TextAlign.Center,
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 110.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(ui.livros, key = { it.isbn }) { livro ->
                        CartaoLivro(livro) { abrirLivro(livro.isbn) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartaoLivro(livro: Livro, aoClicar: () -> Unit) {
    Column(Modifier.clickable(onClick = aoClicar)) {
        Box {
            Capa(livro.capaUrl, livro.titulo, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            SeloStatus(livro.status, Modifier.align(Alignment.BottomStart).padding(4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            livro.titulo, style = MaterialTheme.typography.titleSmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
            livro.autor, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (livro.avaliacao != null) Estrelas(livro.avaliacao, tamanho = 14.dp)
    }
}

@Composable
private fun EstanteVazia(abrirScanner: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.MenuBook, null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.height(72.dp).aspectRatio(1f),
        )
        Spacer(Modifier.height(16.dp))
        Text("Sua estante está vazia", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Escaneie o código de barras de um livro para começar.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = abrirScanner) {
            Icon(Icons.Filled.QrCodeScanner, null)
            Spacer(Modifier.padding(4.dp))
            Text("Escanear livro")
        }
    }
}
