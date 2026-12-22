package io.github.luizfns.estante.ui.biblioteca

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.Agrupamento
import io.github.luizfns.estante.data.Grupo
import io.github.luizfns.estante.data.StatusLeitura
import io.github.luizfns.estante.ui.componentes.BarraSelecao
import io.github.luizfns.estante.ui.componentes.BotaoMudarStatus
import io.github.luizfns.estante.ui.componentes.CabecalhoDegrade
import io.github.luizfns.estante.ui.componentes.DialogoConfirmar
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import io.github.luizfns.estante.ui.componentes.CartaoLivro
import io.github.luizfns.estante.ui.componentes.CartaoPasta
import io.github.luizfns.estante.ui.componentes.DialogoNomePasta
import io.github.luizfns.estante.ui.componentes.DialogoPastas
import io.github.luizfns.estante.ui.componentes.quantidade
import java.time.LocalDate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.lazy.grid.LazyGridScope
import io.github.luizfns.estante.ui.componentes.AbasGrimorio
import io.github.luizfns.estante.ui.componentes.CabecalhoGrimorio
import io.github.luizfns.estante.ui.componentes.CartaoLivroGrimorio
import io.github.luizfns.estante.ui.componentes.CartaoProximaLc
import io.github.luizfns.estante.ui.componentes.ChipGrimorio
import io.github.luizfns.estante.ui.componentes.PrateleiraLendo
import io.github.luizfns.estante.ui.componentes.corStatus
import io.github.luizfns.estante.ui.theme.LocalLayoutNovo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BibliotecaScreen(
    vm: BibliotecaViewModel,
    abrirLivro: (String) -> Unit,
    abrirScanner: () -> Unit,
    abrirPasta: (Grupo) -> Unit,
    buscarPorNome: () -> Unit,
    novoLivro: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val filtros by vm.filtros.collectAsStateWithLifecycle()
    val visao by vm.visao.collectAsStateWithLifecycle()
    val agrupamento by vm.agrupamento.collectAsStateWithLifecycle()
    val selecionados by vm.selecionados.collectAsStateWithLifecycle()
    val mensagem by vm.mensagem.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var submenu by remember { mutableStateOf(Submenu.PRINCIPAL) }
    var menuAdicionar by remember { mutableStateOf(false) }
    var filtrosAbertos by rememberSaveable { mutableStateOf(false) }
    var buscaAberta by rememberSaveable { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(buscaAberta) { if (buscaAberta) runCatching { foco.requestFocus() } }
    val progressoCapas by vm.progressoCapas.collectAsStateWithLifecycle()
    val semCapa by vm.semCapa.collectAsStateWithLifecycle()
    // Toda vez que a estante aparece: se há livros sem a tag de capa, busca sozinha.
    LaunchedEffect(Unit) { vm.buscarCapasAutomatico() }
    var novaPasta by rememberSaveable { mutableStateOf(false) }
    var escolherPastas by rememberSaveable { mutableStateOf(false) }
    val pastasSel by vm.pastasSelecionadas.collectAsStateWithLifecycle()
    val selecionando = selecionados.isNotEmpty()
    val selecionandoPastas = pastasSel.isNotEmpty()
    var confirmarExclusao by rememberSaveable { mutableStateOf(false) }
    var confirmarExclusaoPastas by rememberSaveable { mutableStateOf(false) }
    var juntarPastas by rememberSaveable { mutableStateOf(false) }
    var renomearPasta by rememberSaveable { mutableStateOf(false) }
    val pastasManuaisSel = pastasSel.count { it.startsWith("p") }
    val automaticasSel = pastasSel.count { it.startsWith("a") }

    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportar { json ->
            // Alguns provedores (ex.: Google Drive) não aceitam o modo "wt"
            val saida = runCatching { ctx.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                ?: ctx.contentResolver.openOutputStream(uri)
            checkNotNull(saida) { "não foi possível abrir o arquivo" }.bufferedWriter().use { it.write(json) }
        }
    }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importar {
            checkNotNull(ctx.contentResolver.openInputStream(uri)) { "não foi possível abrir o arquivo" }
                .bufferedReader().use { it.readText() }
        }
    }

    LaunchedEffect(mensagem) {
        mensagem?.let {
            snackbar.showSnackbar(it)
            vm.mensagemExibida()
        }
    }
    BackHandler(enabled = buscaAberta && !selecionando && !selecionandoPastas) { vm.buscar(""); buscaAberta = false }
    BackHandler(enabled = selecionando) { vm.limparSelecao() }
    BackHandler(enabled = selecionandoPastas) { vm.limparSelecaoPastas() }

    val novo = LocalLayoutNovo.current

    // Indicador da busca de capas e menu ⋮: iguais nos dois layouts.
    val indicadorCapas: @Composable () -> Unit = {
        progressoCapas?.let { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
                Text(p, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val menuMais: @Composable () -> Unit = {
        Box {
            IconButton(onClick = { submenu = Submenu.PRINCIPAL; menu = true }) {
                Icon(Icons.Filled.MoreVert, "Mais opções")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                when (submenu) {
                    Submenu.PRINCIPAL -> {
                        DropdownMenuItem(
                            text = { Text(if (semCapa > 0) "Buscar capas que faltam ($semCapa)" else "Buscar capas que faltam") },
                            leadingIcon = { Icon(Icons.Filled.Image, null) },
                            enabled = progressoCapas == null && ui.total > 0,
                            onClick = { menu = false; vm.buscarCapasFaltando() },
                        )
                        DropdownMenuItem(
                            text = { Text("Organizar pastas") },
                            leadingIcon = { Icon(Icons.Filled.Folder, null) },
                            trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                            onClick = { submenu = Submenu.ORGANIZAR },
                        )
                        DropdownMenuItem(
                            text = { Text("Backup") },
                            leadingIcon = { Icon(Icons.Filled.Backup, null) },
                            trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                            onClick = { submenu = Submenu.BACKUP },
                        )
                    }
                    Submenu.ORGANIZAR -> {
                        VoltarSubmenu("Organizar pastas") { submenu = Submenu.PRINCIPAL }
                        DropdownMenuItem(
                            text = { Text("Nova pasta") },
                            leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) },
                            onClick = { menu = false; novaPasta = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Criar pastas por gênero") },
                            leadingIcon = { Icon(Icons.Filled.AutoAwesome, null) },
                            onClick = { menu = false; vm.criarPastasPorGenero() },
                        )
                    }
                    Submenu.BACKUP -> {
                        VoltarSubmenu("Backup") { submenu = Submenu.PRINCIPAL }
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
            }
        }
    }

    Scaffold(
        topBar = {
            if (selecionando) {
                BarraSelecao(selecionados.size, vm::limparSelecao) {
                    IconButton(onClick = vm::selecionarTodos) { Icon(Icons.Filled.SelectAll, "Selecionar todos") }
                    IconButton(onClick = { escolherPastas = true }) {
                        Icon(Icons.Filled.CreateNewFolder, "Adicionar à pasta")
                    }
                    BotaoMudarStatus(vm::mudarStatusSelecionados)
                    IconButton(onClick = { confirmarExclusao = true }) {
                        Icon(Icons.Filled.Delete, "Remover da estante")
                    }
                }
            } else if (selecionandoPastas) {
                BarraSelecao(pastasSel.size, vm::limparSelecaoPastas) {
                    if (pastasManuaisSel == 1 && automaticasSel == 0) {
                        IconButton(onClick = { renomearPasta = true }) {
                            Icon(Icons.Filled.DriveFileRenameOutline, "Renomear")
                        }
                    }
                    if (automaticasSel > 0) {
                        IconButton(onClick = vm::salvarAutomaticasSelecionadas) {
                            Icon(Icons.Filled.BookmarkAdd, "Salvar em Minhas pastas")
                        }
                    }
                    if (pastasSel.size > 1) {
                        IconButton(onClick = { juntarPastas = true }) {
                            Icon(Icons.AutoMirrored.Filled.CallMerge, "Juntar numa pasta")
                        }
                    }
                    BotaoMudarStatus(vm::mudarStatusDasPastas)
                    if (pastasManuaisSel > 0) {
                        IconButton(onClick = { confirmarExclusaoPastas = true }) {
                            Icon(Icons.Filled.Delete, "Excluir pastas")
                        }
                    }
                }
            } else if (novo) {
                CabecalhoGrimorio(
                    titulo = "Minha estante",
                    subtitulo = if (ui.total == 0) null else
                        "${quantidade(ui.total)} · ${ui.contagem[StatusLeitura.LIDO] ?: 0} lidos · ${ui.pastas.size} pasta(s)",
                    actions = {
                        indicadorCapas()
                        if (!buscaAberta && ui.total > 0) {
                            FilledTonalIconButton(
                                onClick = { buscaAberta = true },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                            ) { Icon(Icons.Filled.Search, "Buscar") }
                        }
                        menuMais()
                    },
                    abaixo = {
                        AnimatedVisibility(
                            visible = buscaAberta,
                            enter = expandHorizontally(expandFrom = Alignment.End) + expandVertically() + fadeIn(),
                            exit = shrinkHorizontally(shrinkTowards = Alignment.End) + shrinkVertically() + fadeOut(),
                        ) {
                            Box(Modifier.padding(top = 10.dp)) {
                                CampoBusca(filtros.termo, vm::buscar, foco) { vm.buscar(""); buscaAberta = false }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    },
                )
            } else {
                CabecalhoDegrade(
                    titulo = "Minha estante",
                    subtitulo = if (ui.total == 0) null else
                        "${quantidade(ui.total)} · ${ui.contagem[StatusLeitura.LIDO] ?: 0} lidos · ${ui.pastas.size} pasta(s)",
                    actions = {
                        indicadorCapas()
                        menuMais()
                    },
                    abaixo = {
                        // A lupa ocupa a linha inteira quando aberta e empurra Livros/Pastas para baixo.
                        AnimatedVisibility(
                            visible = buscaAberta,
                            enter = expandHorizontally(expandFrom = Alignment.End) + expandVertically() + fadeIn(),
                            exit = shrinkHorizontally(shrinkTowards = Alignment.End) + shrinkVertically() + fadeOut(),
                        ) {
                            CampoBusca(filtros.termo, vm::buscar, foco) { vm.buscar(""); buscaAberta = false }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                                Visao.entries.forEachIndexed { i, v ->
                                    SegmentedButton(
                                        selected = visao == v,
                                        onClick = { vm.mudarVisao(v) },
                                        shape = SegmentedButtonDefaults.itemShape(i, Visao.entries.size),
                                        colors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = MaterialTheme.colorScheme.surface,
                                            inactiveContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                        ),
                                    ) { Text(v.rotulo) }
                                }
                            }
                            if (!buscaAberta) {
                                Spacer(Modifier.width(8.dp))
                                FilledTonalIconButton(
                                    onClick = { buscaAberta = true },
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    ),
                                ) { Icon(Icons.Filled.Search, "Buscar") }
                            }
                        }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            // No layout Grimório, adicionar fica no botão dourado da barra de baixo.
            if (!novo && !selecionando && !selecionandoPastas && visao == Visao.LIVROS && ui.total > 0) {
                Box {
                    ExtendedFloatingActionButton(
                        onClick = { menuAdicionar = true },
                        icon = { Icon(Icons.Filled.Add, null) },
                        text = { Text("Adicionar") },
                    )
                    DropdownMenu(expanded = menuAdicionar, onDismissRequest = { menuAdicionar = false }) {
                        DropdownMenuItem(
                            text = { Text("Escanear código") },
                            leadingIcon = { Icon(Icons.Filled.QrCodeScanner, null) },
                            onClick = { menuAdicionar = false; abrirScanner() },
                        )
                        DropdownMenuItem(
                            text = { Text("Buscar por nome") },
                            leadingIcon = { Icon(Icons.Filled.Search, null) },
                            onClick = { menuAdicionar = false; buscarPorNome() },
                        )
                        DropdownMenuItem(
                            text = { Text("Cadastrar à mão") },
                            leadingIcon = { Icon(Icons.Filled.EditNote, null) },
                            onClick = { menuAdicionar = false; novoLivro() },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            // Layout Grimório: cartão da LC, prateleira "Lendo agora" e abas rolam junto com a grade.
            val cabecalho: LazyGridScope.() -> Unit = {
                if (ui.proximaLc != null) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "lc") {
                        CartaoProximaLc(ui.proximaLc!!, { abrirLivro(ui.proximaLc!!.isbn) }, Modifier.padding(bottom = 16.dp))
                    }
                }
                if (ui.lendo.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "lendo") {
                        Box(Modifier.padding(bottom = 12.dp)) { PrateleiraLendo(ui.lendo) { abrirLivro(it.isbn) } }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "abas") {
                    AbasGrimorio(
                        abas = Visao.entries.map { it.rotulo },
                        selecionada = visao.ordinal,
                        aoMudar = { vm.mudarVisao(Visao.entries[it]) },
                        filtrosAtivos = if (visao == Visao.LIVROS) contarFiltros(filtros) else null,
                        aoAbrirFiltros = { filtrosAbertos = true },
                    )
                }
            }
            when {
                ui.carregando -> Unit
                ui.total == 0 -> EstanteVazia(abrirScanner)
                novo && visao == Visao.LIVROS -> LivrosGrimorio(ui, filtros, selecionados, vm, abrirLivro, cabecalho)
                novo -> Pastas(
                    ui = ui,
                    agrupamento = agrupamento,
                    aoAgrupar = { vm.limparSelecaoPastas(); vm.agrupamento.value = it },
                    selecionadas = pastasSel,
                    aoClicarPasta = { g -> if (selecionandoPastas) vm.alternarPasta(chave(g)) else abrirPasta(g) },
                    aoSegurarPasta = { g -> vm.alternarPasta(chave(g)) },
                    novaPasta = { novaPasta = true },
                    criarPorGenero = vm::criarPastasPorGenero,
                    cabecalho = cabecalho,
                )
                visao == Visao.LIVROS -> Livros(ui, filtros, selecionados, vm, abrirLivro) { filtrosAbertos = true }
                else -> Pastas(
                    ui = ui,
                    agrupamento = agrupamento,
                    aoAgrupar = { vm.limparSelecaoPastas(); vm.agrupamento.value = it },
                    selecionadas = pastasSel,
                    aoClicarPasta = { g -> if (selecionandoPastas) vm.alternarPasta(chave(g)) else abrirPasta(g) },
                    aoSegurarPasta = { g -> vm.alternarPasta(chave(g)) },
                    novaPasta = { novaPasta = true },
                    criarPorGenero = vm::criarPastasPorGenero,
                )
            }
        }
    }

    if (filtrosAbertos) {
        PainelFiltros(ui, filtros, vm) { filtrosAbertos = false }
    }
    if (novaPasta) {
        DialogoNomePasta(
            titulo = "Nova pasta",
            aoConfirmar = { vm.criarPasta(it); novaPasta = false },
            aoCancelar = { novaPasta = false },
        )
    }
    if (confirmarExclusao && selecionando) {
        DialogoConfirmar(
            titulo = "Remover ${selecionados.size} livro(s)?",
            texto = "Os livros, as avaliações e as anotações serão apagados da estante e das pastas.",
            confirmar = "Remover",
            aoConfirmar = { confirmarExclusao = false; vm.excluirSelecionados() },
            aoCancelar = { confirmarExclusao = false },
        )
    }
    if (confirmarExclusaoPastas && selecionandoPastas) {
        DialogoConfirmar(
            titulo = "Excluir $pastasManuaisSel pasta(s)?",
            texto = "Só as pastas são apagadas; os livros continuam na estante." +
                if (automaticasSel > 0) " Pastas automáticas não são excluídas." else "",
            confirmar = "Excluir",
            aoConfirmar = { confirmarExclusaoPastas = false; vm.excluirPastasSelecionadas() },
            aoCancelar = { confirmarExclusaoPastas = false },
        )
    }
    if (juntarPastas && selecionandoPastas) {
        DialogoNomePasta(
            titulo = "Juntar ${pastasSel.size} pastas",
            confirmar = "Juntar",
            aoConfirmar = { vm.juntarPastasSelecionadas(it); juntarPastas = false },
            aoCancelar = { juntarPastas = false },
        )
    }
    if (renomearPasta && selecionandoPastas) {
        DialogoNomePasta(
            titulo = "Renomear pasta",
            inicial = ui.pastas.firstOrNull { chave(it) in pastasSel }?.nome.orEmpty(),
            confirmar = "Salvar",
            aoConfirmar = { vm.renomearPastaSelecionada(it); renomearPasta = false },
            aoCancelar = { renomearPasta = false },
        )
    }
    if (escolherPastas && selecionando) {
        DialogoPastas(
            pastas = ui.todasPastas,
            marcadasInicio = remember { vm.pastasEmComum() },
            sugestoes = remember { vm.sugestoes() },
            aoConfirmar = { marcadas, novas ->
                vm.aplicarPastasNaSelecao(marcadas, novas)
                escolherPastas = false
            },
            aoCancelar = { escolherPastas = false },
        )
    }
}

@Composable
private fun CampoBusca(termo: String, aoMudar: (String) -> Unit, foco: FocusRequester, aoFechar: () -> Unit) {
    OutlinedTextField(
        value = termo,
        onValueChange = aoMudar,
        placeholder = { Text("Título, autor, gênero ou ISBN") },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = {
            IconButton(onClick = aoFechar) { Icon(Icons.Filled.Close, "Fechar busca") }
        },
        singleLine = true,
        shape = RoundedCornerShape(50),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            unfocusedBorderColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(foco),
    )
}

@Composable
private fun Livros(
    ui: BibliotecaUi,
    filtros: Filtros,
    selecionados: Set<String>,
    vm: BibliotecaViewModel,
    abrirLivro: (String) -> Unit,
    abrirFiltros: () -> Unit,
) {
    val extras = listOfNotNull(
        filtros.status?.takeIf { it !in RAPIDOS }?.let { it.rotulo to { vm.filtrarStatus(null) } },
        filtros.genero?.let { it to { vm.filtrarGenero(null) } },
    )
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            val n = extras.size + if (filtros.ordem != Ordem.RECENTES) 1 else 0
            FilterChip(
                selected = n > 0,
                onClick = abrirFiltros,
                leadingIcon = { Icon(Icons.Filled.Tune, null, Modifier.size(18.dp)) },
                label = { Text(if (n > 0) "Filtros ($n)" else "Filtros") },
            )
        }
        items(extras, key = { "x" + it.first }) { (rotulo, remover) ->
            InputChip(
                selected = true,
                onClick = remover,
                label = { Text(rotulo) },
                trailingIcon = { Icon(Icons.Filled.Close, "Remover filtro", Modifier.size(16.dp)) },
            )
        }
        item {
            FilterChip(
                selected = filtros.status == null,
                onClick = { vm.filtrarStatus(null) },
                label = { Text("Todos (${ui.total})") },
            )
        }
        items(RAPIDOS) { st ->
            FilterChip(
                selected = filtros.status == st,
                onClick = { vm.filtrarStatus(if (filtros.status == st) null else st) },
                label = { Text("${st.rotulo} (${ui.contagem[st] ?: 0})") },
            )
        }
        if (ui.totalLc > 0 || filtros.apenasLc) {
            item {
                FilterChip(
                    selected = filtros.apenasLc,
                    onClick = vm::alternarLc,
                    label = { Text("LC (${ui.totalLc})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                )
            }
        }
    }

    val filtrando = filtros.status != null || filtros.genero != null || filtros.apenasLc || filtros.termo.isNotBlank()
    if (ui.livros.isEmpty()) {
        Column(
            Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Nenhum livro encontrado.", textAlign = TextAlign.Center)
            if (filtrando) {
                TextButton(onClick = vm::limparFiltros) {
                    Icon(Icons.Filled.FilterAltOff, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Limpar filtros")
                }
            }
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(ui.livros, key = { it.isbn }) { livro ->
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

/** Filtros ativos que não aparecem nos atalhos (status raros, gênero, ordem diferente). */
private fun contarFiltros(f: Filtros): Int =
    listOfNotNull(f.status?.takeIf { it !in RAPIDOS }, f.genero).size + if (f.ordem != Ordem.RECENTES) 1 else 0

/** Grade do layout Grimório: cabeçalho que rola junto, chips com a cor de cada status e capas com fita. */
@Composable
private fun LivrosGrimorio(
    ui: BibliotecaUi,
    filtros: Filtros,
    selecionados: Set<String>,
    vm: BibliotecaViewModel,
    abrirLivro: (String) -> Unit,
    cabecalho: LazyGridScope.() -> Unit,
) {
    val extras = listOfNotNull(
        filtros.status?.takeIf { it !in RAPIDOS }?.let { it.rotulo to { vm.filtrarStatus(null) } },
        filtros.genero?.let { it to { vm.filtrarGenero(null) } },
    )
    val filtrando = filtros.status != null || filtros.genero != null || filtros.apenasLc || filtros.termo.isNotBlank()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 100.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        cabecalho()
        item(span = { GridItemSpan(maxLineSpan) }, key = "chips") {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                extras.forEach { (rotulo, remover) ->
                    InputChip(
                        selected = true,
                        onClick = remover,
                        label = { Text(rotulo) },
                        trailingIcon = { Icon(Icons.Filled.Close, "Remover filtro", Modifier.size(16.dp)) },
                    )
                }
                ChipGrimorio("Todos ${ui.total}", filtros.status == null) { vm.filtrarStatus(null) }
                RAPIDOS.forEach { st ->
                    ChipGrimorio("${st.rotulo} ${ui.contagem[st] ?: 0}", filtros.status == st, ponto = corStatus(st)) {
                        vm.filtrarStatus(if (filtros.status == st) null else st)
                    }
                }
                if (ui.totalLc > 0 || filtros.apenasLc) {
                    ChipGrimorio("LC ${ui.totalLc}", filtros.apenasLc, aoClicar = vm::alternarLc)
                }
            }
        }
        if (ui.livros.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "vazio") {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Nenhum livro encontrado.", textAlign = TextAlign.Center)
                    if (filtrando) {
                        TextButton(onClick = vm::limparFiltros) {
                            Icon(Icons.Filled.FilterAltOff, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Limpar filtros")
                        }
                    }
                }
            }
        }
        items(ui.livros, key = { it.isbn }) { livro ->
            val selecionando = selecionados.isNotEmpty()
            CartaoLivroGrimorio(
                livro = livro,
                selecionado = livro.isbn in selecionados,
                aoClicar = { if (selecionando) vm.alternarSelecao(livro.isbn) else abrirLivro(livro.isbn) },
                aoSegurar = { vm.alternarSelecao(livro.isbn) },
            )
        }
    }
}

@Composable
private fun Pastas(
    ui: BibliotecaUi,
    agrupamento: Agrupamento,
    aoAgrupar: (Agrupamento) -> Unit,
    selecionadas: Set<String>,
    aoClicarPasta: (Grupo) -> Unit,
    aoSegurarPasta: (Grupo) -> Unit,
    novaPasta: () -> Unit,
    criarPorGenero: () -> Unit,
    cabecalho: LazyGridScope.() -> Unit = {},
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        cabecalho()
        item(span = { GridItemSpan(maxLineSpan) }) {
            Titulo("Minhas pastas", if (ui.pastas.isNotEmpty()) "Toque e segure para selecionar várias" else null) {
                TextButton(onClick = novaPasta) {
                    Icon(Icons.Filled.CreateNewFolder, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nova")
                }
            }
        }
        if (ui.pastas.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text("Organize do seu jeito", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Crie pastas como \"Favoritos\" ou \"Emprestados\", ou gere uma pasta para cada gênero da estante.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = novaPasta) { Text("Criar pasta") }
                            FilledTonalButton(onClick = criarPorGenero, enabled = ui.generos.isNotEmpty()) {
                                Text("Pastas por gênero")
                            }
                        }
                    }
                }
            }
        } else {
            items(ui.pastas, key = { "p${it.pastaId}" }) { g ->
                CartaoPasta(g, { aoClicarPasta(g) }, selecionado = chave(g) in selecionadas, aoSegurar = { aoSegurarPasta(g) })
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Spacer(Modifier.height(8.dp))
                Titulo("Organização automática")
                Text(
                    "Agrupadas pelos dados dos livros. Toque e segure para selecionar várias e salvá-las, juntá-las ou mudar o status dos livros.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Agrupamento.entries.forEach { a ->
                        FilterChip(
                            selected = a == agrupamento,
                            onClick = { aoAgrupar(a) },
                            label = { Text(a.rotulo) },
                        )
                    }
                }
            }
        }
        items(ui.automaticas, key = { "a${agrupamento.name}${it.nome}" }) { g ->
            CartaoPasta(g, { aoClicarPasta(g) }, selecionado = chave(g) in selecionadas, aoSegurar = { aoSegurarPasta(g) })
        }
    }
}

@Composable
private fun Titulo(texto: String, dica: String? = null, acao: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(texto, style = MaterialTheme.typography.titleLarge)
            if (dica != null) {
                Text(dica, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        acao()
    }
}

@Composable
private fun EstanteVazia(abrirScanner: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(120.dp)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                Box(Modifier.size(112.dp).padding(28.dp)) {
                    Icon(
                        io.github.luizfns.estante.ui.theme.Icones.Grimorio, null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxSize().aspectRatio(1f),
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Sua estante está vazia", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Escaneie o código de barras de um livro para começar a sua coleção.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = abrirScanner) {
            Icon(Icons.Filled.QrCodeScanner, null)
            Spacer(Modifier.width(8.dp))
            Text("Escanear livro")
        }
    }
}

private enum class Submenu { PRINCIPAL, ORGANIZAR, BACKUP }

/** Status com atalho direto na tela; os outros ficam no painel de filtros. */
private val RAPIDOS = listOf(StatusLeitura.LENDO, StatusLeitura.QUERO_LER, StatusLeitura.LIDO)

@Composable
private fun VoltarSubmenu(titulo: String, aoVoltar: () -> Unit) {
    DropdownMenuItem(
        text = { Text(titulo, fontWeight = FontWeight.Bold) },
        leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") },
        onClick = aoVoltar,
    )
    HorizontalDivider()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PainelFiltros(ui: BibliotecaUi, filtros: Filtros, vm: BibliotecaViewModel, aoFechar: () -> Unit) {
    ModalBottomSheet(onDismissRequest = aoFechar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filtros", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = vm::limparFiltros) { Text("Limpar") }
            }
            SecaoFiltro("Ordenar por")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ordem.entries.forEach { o ->
                    FilterChip(selected = filtros.ordem == o, onClick = { vm.ordenar(o) }, label = { Text(o.rotulo) })
                }
            }
            SecaoFiltro("Status")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusLeitura.entries.forEach { st ->
                    FilterChip(
                        selected = filtros.status == st,
                        onClick = { vm.filtrarStatus(if (filtros.status == st) null else st) },
                        label = { Text("${st.rotulo} (${ui.contagem[st] ?: 0})") },
                    )
                }
            }
            if (ui.generos.isNotEmpty()) {
                SecaoFiltro("Gênero")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ui.generos.forEach { (g, n) ->
                        val ativo = filtros.genero.equals(g, ignoreCase = true)
                        FilterChip(
                            selected = ativo,
                            onClick = { vm.filtrarGenero(if (ativo) null else g) },
                            label = { Text("$g ($n)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = aoFechar, modifier = Modifier.fillMaxWidth()) { Text("Ver ${quantidade(ui.livros.size)}") }
        }
    }
}

@Composable
private fun SecaoFiltro(titulo: String) {
    Text(
        titulo,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}
