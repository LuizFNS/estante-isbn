package io.github.luizfns.estante.ui.componentes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import io.github.luizfns.estante.data.Grupo
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.Organizacao
import io.github.luizfns.estante.data.Pasta
import io.github.luizfns.estante.data.StatusLeitura
import io.github.luizfns.estante.ui.theme.LocalEstilo

/** Capa do livro; sem URL (ou se falhar) mostra um marcador com o título. */
@Composable
fun Capa(url: String?, titulo: String, modifier: Modifier = Modifier, sombra: Dp = 3.dp) {
    val forma = RoundedCornerShape(8.dp)
    val semCapa = @Composable {
        Box(
            Modifier
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.tertiaryContainer)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                io.github.luizfns.estante.ui.theme.Icones.Grimorio, null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f),
                modifier = Modifier.padding(8.dp).fillMaxWidth(0.6f).aspectRatio(1f),
            )
            Text(
                titulo, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(8.dp),
            )
        }
    }
    Box(modifier.shadow(sombra, forma).clip(forma)) {
        if (url == null) {
            Box(Modifier.matchParentSize()) { semCapa() }
        } else {
            SubcomposeAsyncImage(
                // Miniatura salva no aparelho (caminho absoluto) ou endereço da internet.
                model = if (url.startsWith("/")) java.io.File(url) else io.github.luizfns.estante.data.https(url),
                contentDescription = "Capa de $titulo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
                error = { Box(Modifier.matchParentSize()) { semCapa() } },
            )
        }
    }
}

@Composable
fun Estrelas(nota: Int?, tamanho: Dp = 20.dp, aoMudar: ((Int?) -> Unit)? = null) {
    Row {
        for (i in 1..5) {
            val cheia = (nota ?: 0) >= i
            val icone = @Composable {
                Icon(
                    if (cheia) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (aoMudar != null) "$i estrela(s)" else null,
                    tint = if (cheia) Ouro else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(tamanho),
                )
            }
            if (aoMudar != null) {
                // tocar de novo na nota atual limpa a avaliação
                IconButton(onClick = { aoMudar(if (nota == i) null else i) }) { icone() }
            } else {
                icone()
            }
        }
    }
}

@Composable
fun SeloStatus(status: StatusLeitura, modifier: Modifier = Modifier) {
    val (fundo, texto) = when (status) {
        StatusLeitura.LIDO -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        StatusLeitura.LENDO -> MaterialTheme.colorScheme.tertiary to MaterialTheme.colorScheme.onTertiary
        StatusLeitura.QUERO_LER -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        StatusLeitura.PAUSADO -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        StatusLeitura.ABANDONADO -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Text(
        status.rotulo,
        style = MaterialTheme.typography.labelSmall,
        color = texto,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(fundo)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Etiqueta "LC" (Leitura Coletiva). */
@Composable
fun SeloLc(modifier: Modifier = Modifier) {
    Text(
        "LC",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onTertiary,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.tertiary)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Livro na grade: toque abre, toque longo seleciona. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CartaoLivro(
    livro: Livro,
    selecionado: Boolean = false,
    aoClicar: () -> Unit,
    aoSegurar: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = aoClicar, onLongClick = aoSegurar, onLongClickLabel = "Selecionar")
            .padding(4.dp)
    ) {
        Box {
            Capa(
                livro.imagemCapa, livro.titulo,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .then(
                        if (selecionado) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                        else Modifier
                    ),
            )
            SeloStatus(livro.status, Modifier.align(Alignment.BottomStart).padding(6.dp))
            if (selecionado) {
                Icon(
                    Icons.Filled.CheckCircle, "Selecionado",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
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
        if (livro.lc) LinhaLc(livro)
    }
}

/** Etiqueta LC com a data e o nome do encontro, logo abaixo do livro na listagem. */
@Composable
fun LinhaLc(livro: Livro, modifier: Modifier = Modifier) {
    val detalhe = textoLc(livro)
    val passou = livro.lcData != null && livro.lcData < System.currentTimeMillis()
    Row(modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SeloLc()
        if (detalhe != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                detalhe,
                style = MaterialTheme.typography.labelSmall,
                color = if (passou) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "12/01 19:00 · Clube do livro" (a hora some quando é meia-noite, isto é, sem horário). */
fun textoLc(livro: Livro, zona: java.time.ZoneId = java.time.ZoneId.systemDefault()): String? {
    val data = livro.lcData?.let {
        val t = java.time.Instant.ofEpochMilli(it).atZone(zona)
        val dia = t.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM"))
        if (t.hour == 0 && t.minute == 0) dia else "$dia ${t.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))}"
    }
    return listOfNotNull(data, livro.lcNome?.trim()?.ifEmpty { null }).joinToString(" · ").ifEmpty { null }
}

/** Cartão de pasta com as capas dos primeiros livros em leque. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CartaoPasta(
    grupo: Grupo,
    aoClicar: () -> Unit,
    modifier: Modifier = Modifier,
    selecionado: Boolean = false,
    aoSegurar: (() -> Unit)? = null,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (selecionado) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selecionado) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onClick = aoClicar, onLongClick = aoSegurar, onLongClickLabel = "Selecionar"),
    ) {
        Column(Modifier.padding(12.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(LocalEstilo.current.pincel),
                contentAlignment = Alignment.Center,
            ) {
                val capas = grupo.livros.take(3)
                if (capas.isEmpty()) {
                    Icon(
                        Icons.Filled.Folder, null,
                        tint = LocalEstilo.current.sobreDegrade.copy(alpha = 0.6f),
                        modifier = Modifier.size(48.dp),
                    )
                } else {
                    val angulos = listOf(-10f, 8f, 0f)
                    val deslocamentos = listOf((-26).dp, 26.dp, 0.dp)
                    // a primeira capa fica na frente, no centro
                    capas.indices.reversed().forEach { i ->
                        val pos = if (capas.size == 1) 2 else listOf(2, 0, 1)[i]
                        Capa(
                            capas[i].imagemCapa, capas[i].titulo,
                            Modifier
                                .offset(x = deslocamentos[pos])
                                .rotate(angulos[pos])
                                .size(width = 56.dp, height = 84.dp),
                            sombra = 6.dp,
                        )
                    }
                }
                if (selecionado) {
                    Icon(
                        Icons.Filled.CheckCircle, "Selecionada",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (grupo.pastaId != null) {
                    Icon(
                        Icons.Filled.Folder, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    grupo.nome, style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                quantidade(grupo.livros.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun quantidade(n: Int) = if (n == 1) "1 livro" else "$n livros"

/** Barra superior com o degradê do tema. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CabecalhoDegrade(
    titulo: String,
    subtitulo: String? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    abaixo: @Composable ColumnScope.() -> Unit = {},
) {
    val estilo = LocalEstilo.current
    Column(Modifier.background(estilo.pincel)) {
        TopAppBar(
            title = {
                Column {
                    Text(titulo, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subtitulo != null) {
                        Text(
                            subtitulo, style = MaterialTheme.typography.bodySmall,
                            color = estilo.sobreDegrade.copy(alpha = 0.8f),
                        )
                    }
                }
            },
            navigationIcon = navigationIcon,
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = estilo.sobreDegrade,
                navigationIconContentColor = estilo.sobreDegrade,
                actionIconContentColor = estilo.sobreDegrade,
            ),
        )
        abaixo()
    }
}

/** Barra que substitui o cabeçalho enquanto há itens selecionados (toque longo). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarraSelecao(
    quantidade: Int,
    aoFechar: () -> Unit,
    acoes: @Composable RowScope.() -> Unit,
) {
    TopAppBar(
        title = { Text(if (quantidade == 1) "1 selecionado" else "$quantidade selecionados") },
        navigationIcon = { IconButton(onClick = aoFechar) { Icon(Icons.Filled.Close, "Cancelar seleção") } },
        actions = acoes,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

/** Botão que abre um menu para mudar o status de vários livros de uma vez. */
@Composable
fun BotaoMudarStatus(aoEscolher: (StatusLeitura) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { aberto = true }) { Icon(Icons.Filled.Bookmarks, "Mudar status") }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            Text(
                "Marcar como",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            StatusLeitura.entries.forEach { s ->
                DropdownMenuItem(text = { Text(s.rotulo) }, onClick = { aberto = false; aoEscolher(s) })
            }
        }
    }
}

/** Confirmação para ações que apagam algo. */
@Composable
fun DialogoConfirmar(
    titulo: String,
    texto: String,
    confirmar: String,
    aoConfirmar: () -> Unit,
    aoCancelar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = aoCancelar,
        icon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(onClick = aoConfirmar) { Text(confirmar, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = aoCancelar) { Text("Cancelar") } },
    )
}

/** Pede o nome de uma pasta (criar ou renomear). */
@Composable
fun DialogoNomePasta(
    titulo: String,
    inicial: String = "",
    confirmar: String = "Criar",
    aoConfirmar: (String) -> Unit,
    aoCancelar: () -> Unit,
) {
    var nome by rememberSaveable { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = aoCancelar,
        icon = { Icon(Icons.Filled.Folder, null) },
        title = { Text(titulo) },
        text = {
            OutlinedTextField(
                value = nome,
                onValueChange = { nome = it },
                label = { Text("Nome da pasta") },
                placeholder = { Text("Ex.: Fantasia, Emprestados, Favoritos") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(enabled = nome.isNotBlank(), onClick = { aoConfirmar(nome.trim()) }) { Text(confirmar) }
        },
        dismissButton = { TextButton(onClick = aoCancelar) { Text("Cancelar") } },
    )
}

/**
 * Escolha de pastas com caixas de marcação. [sugestoes] (gêneros, autor…) viram
 * pastas novas com um toque. Devolve as pastas marcadas e os nomes das novas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoPastas(
    pastas: List<Pasta>,
    marcadasInicio: Set<Long>,
    sugestoes: List<String>,
    aoConfirmar: (marcadas: Set<Long>, novas: List<String>) -> Unit,
    aoCancelar: () -> Unit,
) {
    val marcadas = remember { marcadasInicio.toMutableStateList() }
    val novas = remember { mutableStateListOf<String>() }
    var nome by remember { mutableStateOf("") }
    fun jaExiste(n: String) = pastas.any { Organizacao.normalizar(it.nome) == Organizacao.normalizar(n) } ||
        novas.any { Organizacao.normalizar(it) == Organizacao.normalizar(n) }
    fun adicionarNova(n: String) {
        val limpo = n.trim()
        if (limpo.isEmpty()) return
        val existente = pastas.firstOrNull { Organizacao.normalizar(it.nome) == Organizacao.normalizar(limpo) }
        when {
            existente != null -> if (existente.id !in marcadas) marcadas += existente.id
            !jaExiste(limpo) -> novas += limpo
        }
    }
    val sugestoesLivres = sugestoes.filterNot(::jaExiste).distinctBy(Organizacao::normalizar).take(6)

    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text("Adicionar às pastas") },
        text = {
            Column {
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(pastas, key = { it.id }) { p ->
                        val marcada = p.id in marcadas
                        ListItem(
                            headlineContent = { Text(p.nome) },
                            leadingContent = { Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary) },
                            trailingContent = {
                                Checkbox(marcada, onCheckedChange = { if (it) marcadas += p.id else marcadas -= p.id })
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clip(MaterialTheme.shapes.small).combinedClickableSimples {
                                if (marcada) marcadas -= p.id else marcadas += p.id
                            },
                        )
                    }
                    items(novas.toList(), key = { "nova-$it" }) { n ->
                        ListItem(
                            headlineContent = { Text(n) },
                            supportingContent = { Text("Nova pasta") },
                            leadingContent = { Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary) },
                            trailingContent = { Checkbox(true, onCheckedChange = { novas -= n }) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
                if (pastas.isEmpty() && novas.isEmpty()) {
                    Text(
                        "Você ainda não tem pastas. Crie uma abaixo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (sugestoesLivres.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Sugestões", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sugestoesLivres.forEach { s ->
                            SuggestionChip(
                                onClick = { adicionarNova(s) },
                                label = { Text(s, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(Icons.Filled.Add, null, Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nova pasta") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(enabled = nome.isNotBlank(), onClick = { adicionarNova(nome); nome = "" }) {
                            Icon(Icons.Filled.Add, "Criar pasta")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                adicionarNova(nome)
                aoConfirmar(marcadas.toSet(), novas.toList())
            }) { Text("Concluir") }
        },
        dismissButton = { TextButton(onClick = aoCancelar) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableSimples(aoClicar: () -> Unit) = combinedClickable(onClick = aoClicar)

private val Ouro = Color(0xFFF2A900)
