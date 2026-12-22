package io.github.luizfns.estante.ui.componentes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.StatusLeitura

// Componentes do layout Grimório (v1.9). O layout clássico não usa nada daqui.

/** Cor de cada status no layout Grimório (pontinhos, fitas e botões). */
@Composable
fun corStatus(status: StatusLeitura): Color = when (status) {
    StatusLeitura.LIDO -> MaterialTheme.colorScheme.primary
    StatusLeitura.LENDO -> MaterialTheme.colorScheme.tertiary
    StatusLeitura.QUERO_LER -> MaterialTheme.colorScheme.secondary
    StatusLeitura.PAUSADO -> MaterialTheme.colorScheme.outline
    StatusLeitura.ABANDONADO -> MaterialTheme.colorScheme.error
}

/** Rótulo pequeno em caixa alta com a estrelinha: "✦ LEITURA COLETIVA". */
@Composable
fun RotuloGrimorio(texto: String, modifier: Modifier = Modifier, cor: Color = MaterialTheme.colorScheme.primary) {
    Text(
        "✦ ${texto.uppercase()}",
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.ExtraBold),
        color = cor,
        modifier = modifier,
    )
}

/**
 * Cabeçalho das telas principais no layout Grimório: um brilho vinho no topo,
 * a assinatura ✦ MYGRIMOIRE, título serifado grande e o resumo.
 */
@Composable
fun CabecalhoGrimorio(
    titulo: String,
    subtitulo: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    abaixo: @Composable ColumnScope.() -> Unit = {},
) {
    val brilho = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
    Column(
        Modifier
            .background(Brush.verticalGradient(listOf(brilho, Color.Transparent)))
            .statusBarsPadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 4.dp)) {
                RotuloGrimorio("MyGrimoire")
                Text(
                    titulo, style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (subtitulo != null) {
                    Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        abaixo()
    }
}

/** Barra fina de progresso com degradê vinho → dourado. */
@Composable
fun BarraProgresso(percentual: Int, modifier: Modifier = Modifier) {
    val fracao = percentual.coerceIn(0, 100) / 100f
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        if (fracao > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(fracao)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.primary)))
            )
        }
    }
}

/** "62% · pág. 158 de 256" (ou só a parte que existir). */
fun textoProgresso(livro: Livro): String? {
    val pct = livro.percentualLido
    val pag = livro.paginaAtual?.let { p -> if (livro.paginas != null) "pág. $p de ${livro.paginas}" else "pág. $p" }
    return listOfNotNull(pct?.let { "$it%" }, pag).joinToString(" · ").ifEmpty { null }
}

/** Formato da fita de marcador: retângulo com um "V" recortado embaixo. */
private val FormaFita = GenericShape { s, _ ->
    moveTo(0f, 0f)
    lineTo(s.width, 0f)
    lineTo(s.width, s.height)
    lineTo(s.width / 2f, s.height * 0.75f)
    lineTo(0f, s.height)
    close()
}

/** Livro na grade do layout Grimório: o status vira uma fita pendurada na capa. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CartaoLivroGrimorio(
    livro: Livro,
    selecionado: Boolean = false,
    aoClicar: () -> Unit,
    aoSegurar: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = aoClicar, onLongClick = aoSegurar, onLongClickLabel = "Selecionar")
            .padding(2.dp)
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
                sombra = 6.dp,
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp)
                    .size(width = 12.dp, height = 28.dp)
                    .background(corStatus(livro.status), FormaFita)
            )
            if (selecionado) {
                Icon(
                    Icons.Filled.CheckCircle, "Selecionado",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                )
            }
            livro.percentualLido?.takeIf { livro.status == StatusLeitura.LENDO }?.let { pct ->
                BarraProgresso(pct, Modifier.align(Alignment.BottomCenter).padding(horizontal = 6.dp, vertical = 6.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(livro.titulo, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            livro.autor, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (livro.avaliacao != null) Estrelas(livro.avaliacao, tamanho = 12.dp)
        if (livro.lc) LinhaLc(livro)
    }
}

/** Cartão da próxima leitura coletiva, no topo da estante. */
@Composable
fun CartaoProximaLc(livro: Livro, aoClicar: () -> Unit, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    val hora = livro.lcData?.let {
        val t = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
        val hoje = java.time.LocalDate.now()
        val dia = when (t.toLocalDate()) {
            hoje -> "hoje"
            hoje.plusDays(1) -> "amanhã"
            else -> t.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM"))
        }
        val hh = if (t.hour == 0 && t.minute == 0) null else t.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        hh to dia
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(Brush.horizontalGradient(listOf(cores.secondaryContainer, cores.surfaceContainerHigh)))
            .border(1.dp, cores.primary.copy(alpha = 0.25f), MaterialTheme.shapes.medium)
            .clickable(onClickLabel = "Abrir livro", onClick = aoClicar)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Capa(livro.imagemCapa, livro.titulo, Modifier.width(40.dp).aspectRatio(2f / 3f), sombra = 4.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            RotuloGrimorio("Leitura coletiva", cor = cores.onSecondaryContainer)
            Text(
                livro.lcNome?.trim()?.ifEmpty { null } ?: livro.titulo,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MaterialTheme.typography.titleLarge.fontFamily),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (!livro.lcNome.isNullOrBlank()) {
                Text(
                    livro.titulo, style = MaterialTheme.typography.bodySmall,
                    color = cores.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (hora != null) {
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(hora.first ?: hora.second, style = MaterialTheme.typography.titleLarge, color = cores.primary)
                if (hora.first != null) {
                    Text(hora.second, style = MaterialTheme.typography.labelSmall, color = cores.onSurfaceVariant)
                }
            }
        }
    }
}

/** Prateleira horizontal "Lendo agora", com a barra de progresso de cada livro. */
@Composable
fun PrateleiraLendo(livros: List<Livro>, aoClicar: (Livro) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✦", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(6.dp))
            Text("Lendo agora", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text(quantidade(livros.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 4.dp)) {
            items(livros, key = { it.isbn }) { l ->
                Column(
                    Modifier
                        .width(96.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { aoClicar(l) }
                ) {
                    Capa(l.imagemCapa, l.titulo, Modifier.fillMaxWidth().aspectRatio(2f / 3f), sombra = 6.dp)
                    Spacer(Modifier.height(6.dp))
                    BarraProgresso(l.percentualLido ?: 0)
                    Spacer(Modifier.height(4.dp))
                    Text(l.titulo, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        l.percentualLido?.let { "$it% lido" } ?: "sem progresso",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Abas Livros/Pastas sublinhadas em dourado, com o atalho de filtros à direita. */
@Composable
fun AbasGrimorio(
    abas: List<String>,
    selecionada: Int,
    aoMudar: (Int) -> Unit,
    filtrosAtivos: Int?,
    aoAbrirFiltros: () -> Unit,
) {
    val cores = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            abas.forEachIndexed { i, rotulo ->
                val ativa = i == selecionada
                Column(
                    Modifier
                        .padding(end = 20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { aoMudar(i) }
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        rotulo, style = MaterialTheme.typography.titleSmall,
                        color = if (ativa) cores.onSurface else cores.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .width(if (ativa) 40.dp else 0.dp)
                            .height(3.dp)
                            .background(cores.primary, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (filtrosAtivos != null) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = aoAbrirFiltros)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Tune, null, Modifier.size(18.dp), tint = cores.primary)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (filtrosAtivos > 0) "Filtros ($filtrosAtivos)" else "Filtros",
                        style = MaterialTheme.typography.labelLarge, color = cores.primary,
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(cores.primary.copy(alpha = 0.2f)))
    }
}

/** Chip arredondado do layout Grimório; o selecionado fica dourado. */
@Composable
fun ChipGrimorio(rotulo: String, selecionado: Boolean, ponto: Color? = null, aoClicar: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selecionado) cores.primary else cores.surfaceContainerHigh)
            .clickable(onClick = aoClicar)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ponto != null) {
            Box(Modifier.size(8.dp).background(if (selecionado) cores.onPrimary else ponto, CircleShape))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            rotulo, style = MaterialTheme.typography.labelLarge,
            color = if (selecionado) cores.onPrimary else cores.onSurfaceVariant,
        )
    }
}

/** Escolha de status em cinco botões de um toque (tela do livro). */
@Composable
fun SeletorStatusGrimorio(atual: StatusLeitura, aoEscolher: (StatusLeitura) -> Unit) {
    val cores = MaterialTheme.colorScheme
    val ordem = listOf(StatusLeitura.LENDO, StatusLeitura.QUERO_LER, StatusLeitura.LIDO, StatusLeitura.PAUSADO, StatusLeitura.ABANDONADO)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ordem.forEach { st ->
            val ativo = st == atual
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .background(if (ativo) cores.surfaceContainerHighest else cores.surfaceContainer)
                    .border(1.dp, if (ativo) cores.primary else Color.Transparent, MaterialTheme.shapes.small)
                    .clickable(onClickLabel = "Marcar como ${st.rotulo}") { aoEscolher(st) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(10.dp).background(corStatus(st), CircleShape))
                Spacer(Modifier.height(6.dp))
                Text(
                    st.rotulo, style = MaterialTheme.typography.labelSmall,
                    color = if (ativo) cores.onSurface else cores.onSurfaceVariant,
                    fontWeight = if (ativo) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
