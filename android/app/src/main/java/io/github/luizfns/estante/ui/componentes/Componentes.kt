package io.github.luizfns.estante.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import io.github.luizfns.estante.data.StatusLeitura

/** Capa do livro; sem URL (ou se falhar) mostra um marcador com o título. */
@Composable
fun Capa(url: String?, titulo: String, modifier: Modifier = Modifier) {
    val forma = RoundedCornerShape(6.dp)
    val semCapa = @Composable {
        Box(
            Modifier
                .clip(forma)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .then(modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.MenuBook, null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f),
                modifier = Modifier.padding(8.dp),
            )
            Text(
                titulo, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(8.dp),
            )
        }
    }
    if (url == null) {
        semCapa()
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = "Capa de $titulo",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(forma),
            loading = { Box(Modifier.background(MaterialTheme.colorScheme.surfaceVariant)) },
            error = { semCapa() },
        )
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

private val Ouro = Color(0xFFF2A900)
