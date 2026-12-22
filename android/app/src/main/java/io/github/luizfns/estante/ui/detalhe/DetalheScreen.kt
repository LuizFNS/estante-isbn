package io.github.luizfns.estante.ui.detalhe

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Folder
import androidx.compose.foundation.clickable
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.Agrupamento
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.Organizacao
import io.github.luizfns.estante.ui.componentes.DialogoPastas
import io.github.luizfns.estante.ui.componentes.Capa
import io.github.luizfns.estante.ui.componentes.Estrelas
import io.github.luizfns.estante.ui.scanner.SeletorStatus
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import io.github.luizfns.estante.data.StatusLeitura
import io.github.luizfns.estante.ui.componentes.RotuloGrimorio
import io.github.luizfns.estante.ui.componentes.SeletorStatusGrimorio
import io.github.luizfns.estante.ui.theme.LocalLayoutNovo
import androidx.compose.animation.core.animateFloatAsState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalheScreen(
    vm: DetalheViewModel,
    voltar: () -> Unit,
    editar: () -> Unit,
    abrirGrupo: (Agrupamento, String) -> Unit,
    abrirPasta: (Long) -> Unit,
    compartilhar: (modo: String) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val statusMudou by vm.statusMudou.collectAsStateWithLifecycle()
    var configurarLc by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val capas by vm.capas.collectAsStateWithLifecycle()
    val completando by vm.completando.collectAsStateWithLifecycle()
    val mensagem by vm.mensagem.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmarRemocao by remember { mutableStateOf(false) }
    var escolherPastas by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(mensagem) {
        mensagem?.let {
            snackbar.showSnackbar(it)
            vm.mensagemExibida()
        }
    }

    LaunchedEffect(ui) { if (ui == DetalheUi.Removido) voltar() }

    // depois de mudar o status, oferece compartilhar a novidade
    LaunchedEffect(statusMudou) {
        val s = statusMudou ?: return@LaunchedEffect
        vm.statusMudouExibido()
        val r = snackbar.showSnackbar(
            "Status: ${s.rotulo}", actionLabel = "Compartilhar", withDismissAction = true,
            duration = androidx.compose.material3.SnackbarDuration.Long,
        )
        if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) compartilhar("STATUS")
    }

    var editarProgresso by rememberSaveable { mutableStateOf(false) }
    val menuMais: @Composable () -> Unit = {
        // ações menos usadas ficam no menu
        Box {
            IconButton(onClick = { menu = true }, enabled = ui is DetalheUi.Pronto) {
                Icon(Icons.Filled.MoreVert, "Mais opções")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Buscar capa") },
                    leadingIcon = { Icon(Icons.Filled.Image, null) },
                    onClick = { menu = false; vm.buscarCapas() },
                )
                DropdownMenuItem(
                    text = { Text("Completar dados pelas fontes") },
                    leadingIcon = { Icon(Icons.Filled.CloudDownload, null) },
                    enabled = !completando,
                    onClick = { menu = false; vm.completarDados() },
                )
                DropdownMenuItem(
                    text = { Text("Compartilhar anotação") },
                    leadingIcon = { Icon(Icons.Filled.FormatQuote, null) },
                    onClick = { menu = false; compartilhar("NOTA") },
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Remover da estante", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; confirmarRemocao = true },
                )
            }
        }
    }

    if (LocalLayoutNovo.current) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (ui is DetalheUi.Pronto) {
                    Button(
                        onClick = { compartilhar("STATUS") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .height(52.dp),
                        shape = RoundedCornerShape(50),
                    ) {
                        Icon(Icons.Filled.Share, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Compartilhar leitura", style = MaterialTheme.typography.titleSmall)
                    }
                }
            },
        ) { padding ->
            val rolagem = rememberScrollState()
            // A barra de cima ganha fundo assim que o conteúdo começa a passar por baixo dela.
            val fundoBarra by animateFloatAsState(if (rolagem.value > 24) 0.95f else 0f, label = "fundoBarra")
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (val estado = ui) {
                    is DetalheUi.Pronto -> ConteudoGrimorio(
                        estado, vm, rolagem,
                        abrirGrupo = abrirGrupo,
                        abrirPasta = abrirPasta,
                        escolherPastas = { escolherPastas = true },
                        ligarLc = {
                            if (!estado.livro.lc) vm.definirLc(true)
                            configurarLc = true
                        },
                        editarProgresso = { editarProgresso = true },
                    )
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                // Barra transparente por cima do fundo com as cores da capa.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = fundoBarra))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                    Spacer(Modifier.weight(1f))
                    if (completando) {
                        CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
                    }
                    IconButton(onClick = editar, enabled = ui is DetalheUi.Pronto) {
                        Icon(Icons.Filled.Edit, "Editar informações")
                    }
                    menuMais()
                }
            }
        }
    } else Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                },
                actions = {
                    IconButton(onClick = { compartilhar("STATUS") }, enabled = ui is DetalheUi.Pronto) {
                        Icon(Icons.Filled.Share, "Compartilhar")
                    }
                    IconButton(onClick = editar, enabled = ui is DetalheUi.Pronto) {
                        Icon(Icons.Filled.Edit, "Editar informações")
                    }
                    if (completando) {
                        CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
                    }
                    menuMais()
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when (val estado = ui) {
            is DetalheUi.Pronto -> Conteudo(
                estado, vm, Modifier.padding(padding),
                abrirGrupo = abrirGrupo,
                abrirPasta = abrirPasta,
                escolherPastas = { escolherPastas = true },
                compartilharNota = { compartilhar("NOTA") },
                ligarLc = {
                    if (!estado.livro.lc) vm.definirLc(true)
                    configurarLc = true
                },
            )
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }

    val pronto = ui as? DetalheUi.Pronto
    if (capas != EstadoCapas.Fechado && pronto != null) {
        DialogoCapas(
            titulo = pronto.livro.titulo,
            atual = pronto.livro.capaUrl,
            estado = capas,
            aoEscolher = { vm.escolherCapa(it) },
            aoRemover = { vm.escolherCapa(null) },
            aoTentarDeNovo = vm::buscarCapas,
            aoFechar = vm::fecharCapas,
        )
    }
    if (configurarLc && pronto != null) {
        DialogoLc(
            livro = pronto.livro,
            aoSalvar = { data, nome, lembrete ->
                vm.definirLc(true, data, nome, lembrete)
                configurarLc = false
            },
            aoRemover = { vm.definirLc(false); configurarLc = false },
            aoCancelar = { configurarLc = false },
        )
    }
    if (escolherPastas && pronto != null) {
        DialogoPastas(
            pastas = pronto.todasPastas,
            marcadasInicio = remember { pronto.pastasDoLivro.map { it.id }.toSet() },
            sugestoes = remember { vm.sugestoes() },
            aoConfirmar = { marcadas, novas ->
                vm.definirPastas(marcadas, novas)
                escolherPastas = false
            },
            aoCancelar = { escolherPastas = false },
        )
    }

    if (editarProgresso && pronto != null) {
        DialogoProgresso(
            livro = pronto.livro,
            aoSalvar = { vm.definirProgresso(it); editarProgresso = false },
            aoCancelar = { editarProgresso = false },
        )
    }

    if (confirmarRemocao) {
        AlertDialog(
            onDismissRequest = { confirmarRemocao = false },
            title = { Text("Remover livro?") },
            text = { Text("O livro, a avaliação e as anotações serão apagados da estante.") },
            confirmButton = {
                TextButton(onClick = { confirmarRemocao = false; vm.remover() }) { Text("Remover") }
            },
            dismissButton = { TextButton(onClick = { confirmarRemocao = false }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Conteudo(
    estado: DetalheUi.Pronto,
    vm: DetalheViewModel,
    modifier: Modifier,
    abrirGrupo: (Agrupamento, String) -> Unit,
    abrirPasta: (Long) -> Unit,
    escolherPastas: () -> Unit,
    compartilharNota: () -> Unit,
    ligarLc: () -> Unit,
) {
    val livro = estado.livro
    var notas by rememberSaveable(livro.isbn) { mutableStateOf(livro.notas.orEmpty()) }
    val formato = remember {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
    }
    fun data(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formato)

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Row {
            // tocar na capa abre a escolha de capa
            Box {
                Capa(
                    livro.imagemCapa, livro.titulo,
                    Modifier
                        .size(width = 120.dp, height = 180.dp)
                        .clickable(onClickLabel = "Buscar capa") { vm.buscarCapas() },
                    sombra = 8.dp,
                )
                Icon(
                    Icons.Filled.Image, null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), androidx.compose.foundation.shape.CircleShape)
                        .padding(5.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(livro.titulo, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                val autores = Organizacao.autores(livro)
                autores.forEach { a ->
                    Text(
                        a, style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClickLabel = "Ver livros de $a") {
                            abrirGrupo(Agrupamento.AUTOR, a)
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                listOfNotNull(
                    livro.editora,
                    livro.ano?.toString(),
                    livro.paginas?.let { "$it páginas" },
                    io.github.luizfns.estante.util.Isbn.rotulo(livro.isbn),
                ).forEach {
                    Text(
                        it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (livro.generos.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                livro.generos.forEach { g ->
                    AssistChip(onClick = { abrirGrupo(Agrupamento.GENERO, g) }, label = { Text(g) })
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Pastas", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            estado.pastasDoLivro.forEach { p ->
                InputChip(
                    selected = true,
                    onClick = { abrirPasta(p.id) },
                    label = { Text(p.nome) },
                    leadingIcon = { Icon(Icons.Filled.Folder, null, Modifier.size(InputChipDefaults.IconSize)) },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.Close, "Tirar de ${p.nome}",
                            Modifier.size(InputChipDefaults.IconSize).clickable { vm.tirarDaPasta(p.id) },
                        )
                    },
                )
            }
            AssistChip(
                onClick = escolherPastas,
                label = { Text("Adicionar à pasta") },
                leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) },
            )
        }

        livro.sinopse?.let { Sinopse(it) }

        Spacer(Modifier.height(20.dp))
        Text("Status", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        SeletorStatus(livro.status, vm::mudarStatus)

        Spacer(Modifier.height(12.dp))
        if (livro.lc) {
            CartaoLc(livro, aoConfigurar = ligarLc)
        } else {
            AssistChip(
                onClick = ligarLc,
                label = { Text("LC · Leitura coletiva") },
                leadingIcon = { Icon(Icons.Filled.Groups, null, Modifier.size(18.dp)) },
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("Sua avaliação", style = MaterialTheme.typography.titleSmall)
        Estrelas(livro.avaliacao, tamanho = 32.dp, aoMudar = vm::avaliar)

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = notas,
            onValueChange = { notas = it },
            label = { Text("Anotações") },
            placeholder = { Text("Citações, impressões, quem emprestou…") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        if (notas != livro.notas.orEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { notas = livro.notas.orEmpty() }) { Text("Descartar") }
                TextButton(onClick = { vm.salvarNotas(notas) }) { Text("Salvar anotações") }
            }
        } else if (!livro.notas.isNullOrBlank()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = compartilharNota) {
                    Icon(Icons.Filled.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Compartilhar anotação")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text(
            "Adicionado em ${data(livro.adicionadoEm)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        livro.lidoEm?.let {
            Text(
                "Lido em ${data(it)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Tela do livro no layout Grimório: capa grande sobre um fundo com as cores dela,
 * status em cinco botões, progresso, LC e anotações em cartões.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConteudoGrimorio(
    estado: DetalheUi.Pronto,
    vm: DetalheViewModel,
    rolagem: androidx.compose.foundation.ScrollState,
    abrirGrupo: (Agrupamento, String) -> Unit,
    abrirPasta: (Long) -> Unit,
    escolherPastas: () -> Unit,
    ligarLc: () -> Unit,
    editarProgresso: () -> Unit,
) {
    val livro = estado.livro
    val cores = MaterialTheme.colorScheme
    var notas by rememberSaveable(livro.isbn) { mutableStateOf(livro.notas.orEmpty()) }
    val formato = remember {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
    }
    fun data(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formato)

    Column(Modifier.fillMaxSize().verticalScroll(rolagem)) {
        Box(Modifier.fillMaxWidth()) {
            // Fundo: a própria capa, desfocada (Android 12+) e apagada num degradê até o fundo da tela.
            Box(Modifier.matchParentSize().clipToBounds()) {
                Capa(
                    livro.imagemCapa, livro.titulo,
                    Modifier.fillMaxSize().blur(36.dp).alpha(0.45f),
                    sombra = 0.dp,
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(listOf(cores.secondaryContainer.copy(alpha = 0.55f), cores.background))
                    )
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(top = 56.dp, start = 24.dp, end = 24.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Capa(
                    livro.imagemCapa, livro.titulo,
                    Modifier
                        .size(width = 150.dp, height = 225.dp)
                        .clickable(onClickLabel = "Buscar capa") { vm.buscarCapas() },
                    sombra = 16.dp,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    livro.titulo, style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Organizacao.autores(livro).forEach { a ->
                    Text(
                        a, style = MaterialTheme.typography.titleSmall,
                        color = cores.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable(onClickLabel = "Ver livros de $a") { abrirGrupo(Agrupamento.AUTOR, a) },
                    )
                }
                val meta = listOfNotNull(
                    livro.ano?.toString(),
                    livro.paginas?.let { "$it págs." },
                    livro.editora,
                )
                if (meta.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                        meta.forEach {
                            Text(
                                it, style = MaterialTheme.typography.labelMedium,
                                color = cores.onSurfaceVariant,
                                modifier = Modifier
                                    .border(1.dp, cores.primary.copy(alpha = 0.25f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Estrelas(livro.avaliacao, tamanho = 30.dp, aoMudar = vm::avaliar)
            }
        }

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SeletorStatusGrimorio(livro.status, vm::mudarStatus)

            val mostrarProgresso = livro.status == StatusLeitura.LENDO || livro.status == StatusLeitura.PAUSADO ||
                livro.paginaAtual != null || livro.progresso != null
            if (mostrarProgresso) CartaoProgresso(livro, editarProgresso)

            if (livro.lc) {
                CartaoLc(livro, aoConfigurar = ligarLc)
            } else {
                AssistChip(
                    onClick = ligarLc,
                    label = { Text("LC · Leitura coletiva") },
                    leadingIcon = { Icon(Icons.Filled.Groups, null, Modifier.size(18.dp)) },
                )
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(cores.surfaceContainer, MaterialTheme.shapes.medium)
                    .border(1.dp, cores.primary.copy(alpha = 0.2f), MaterialTheme.shapes.medium)
                    .padding(14.dp),
            ) {
                RotuloGrimorio("Anotações")
                OutlinedTextField(
                    value = notas,
                    onValueChange = { notas = it },
                    placeholder = { Text("Citações, impressões, quem emprestou…") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                        fontStyle = FontStyle.Italic,
                    ),
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = cores.primary.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (notas != livro.notas.orEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { notas = livro.notas.orEmpty() }) { Text("Descartar") }
                        TextButton(onClick = { vm.salvarNotas(notas) }) { Text("Salvar anotações") }
                    }
                }
            }

            if (livro.generos.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    livro.generos.forEach { g ->
                        AssistChip(onClick = { abrirGrupo(Agrupamento.GENERO, g) }, label = { Text(g) })
                    }
                }
            }

            Column {
                RotuloGrimorio("Pastas")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    estado.pastasDoLivro.forEach { p ->
                        InputChip(
                            selected = true,
                            onClick = { abrirPasta(p.id) },
                            label = { Text(p.nome) },
                            leadingIcon = { Icon(Icons.Filled.Folder, null, Modifier.size(InputChipDefaults.IconSize)) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close, "Tirar de ${p.nome}",
                                    Modifier.size(InputChipDefaults.IconSize).clickable { vm.tirarDaPasta(p.id) },
                                )
                            },
                        )
                    }
                    AssistChip(
                        onClick = escolherPastas,
                        label = { Text("Adicionar à pasta") },
                        leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) },
                    )
                }
            }
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            livro.sinopse?.let { Sinopse(it) }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            val rodape = listOfNotNull(
                "Adicionado em ${data(livro.adicionadoEm)}",
                livro.lidoEm?.let { "Lido em ${data(it)}" },
                io.github.luizfns.estante.util.Isbn.rotulo(livro.isbn),
            )
            rodape.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = cores.onSurfaceVariant)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Sinopse(texto: String) {
    var expandida by rememberSaveable { mutableStateOf(false) }
    Spacer(Modifier.height(16.dp))
    Text("Sinopse", style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(4.dp))
    Text(
        texto,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = if (expandida) Int.MAX_VALUE else 5,
        overflow = TextOverflow.Ellipsis,
    )
    TextButton(onClick = { expandida = !expandida }) { Text(if (expandida) "Mostrar menos" else "Ler mais") }
}
