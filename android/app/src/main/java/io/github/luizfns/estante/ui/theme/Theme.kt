package io.github.luizfns.estante.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.luizfns.estante.data.ModoEscuro
import io.github.luizfns.estante.data.Tema

/** Extras do tema além do ColorScheme: o degradê dos cabeçalhos. */
@Immutable
data class Estilo(
    val degrade: List<Color>,
    val sobreDegrade: Color,
    val escuro: Boolean,
) {
    val pincel: Brush get() = Brush.linearGradient(degrade)
}

val LocalEstilo = staticCompositionLocalOf {
    Estilo(listOf(Color(0xFFFFD9E4), Color(0xFFFFF7F9)), Color(0xFF2B1A20), false)
}

/** false = layout clássico (v1.8); true = layout Grimório (v1.9). */
val LocalLayoutNovo = staticCompositionLocalOf { true }

/** Paleta clara montada a partir de poucas cores; as superfícies recebem um leve tom da cor principal. */
internal fun claro(
    primaria: Color, container: Color, sobreContainer: Color,
    secundaria: Color, secContainer: Color, sobreSecContainer: Color,
    terciaria: Color, terContainer: Color, sobreTerContainer: Color,
    fundo: Color, texto: Color,
): ColorScheme {
    fun tom(k: Float) = lerp(fundo, primaria, k)
    return lightColorScheme(
        primary = primaria, onPrimary = Color.White,
        primaryContainer = container, onPrimaryContainer = sobreContainer,
        secondary = secundaria, onSecondary = Color.White,
        secondaryContainer = secContainer, onSecondaryContainer = sobreSecContainer,
        tertiary = terciaria, onTertiary = Color.White,
        tertiaryContainer = terContainer, onTertiaryContainer = sobreTerContainer,
        background = fundo, onBackground = texto,
        surface = fundo, onSurface = texto,
        surfaceVariant = tom(0.10f), onSurfaceVariant = lerp(texto, primaria, 0.25f).copy(alpha = 0.78f),
        surfaceTint = primaria,
        outline = lerp(texto, fundo, 0.55f), outlineVariant = lerp(texto, fundo, 0.82f),
        inverseSurface = texto, inverseOnSurface = fundo, inversePrimary = container,
        surfaceBright = fundo, surfaceDim = tom(0.14f),
        surfaceContainerLowest = lerp(fundo, Color.White, 0.7f),
        surfaceContainerLow = tom(0.035f), surfaceContainer = tom(0.06f),
        surfaceContainerHigh = tom(0.09f), surfaceContainerHighest = tom(0.12f),
    )
}

internal fun escuro(
    primaria: Color, sobrePrimaria: Color, container: Color, sobreContainer: Color,
    secundaria: Color, sobreSecundaria: Color, secContainer: Color, sobreSecContainer: Color,
    terciaria: Color, sobreTerciaria: Color, terContainer: Color, sobreTerContainer: Color,
    fundo: Color, texto: Color,
): ColorScheme {
    fun tom(k: Float) = lerp(fundo, primaria, k)
    return darkColorScheme(
        primary = primaria, onPrimary = sobrePrimaria,
        primaryContainer = container, onPrimaryContainer = sobreContainer,
        secondary = secundaria, onSecondary = sobreSecundaria,
        secondaryContainer = secContainer, onSecondaryContainer = sobreSecContainer,
        tertiary = terciaria, onTertiary = sobreTerciaria,
        tertiaryContainer = terContainer, onTertiaryContainer = sobreTerContainer,
        background = fundo, onBackground = texto,
        surface = fundo, onSurface = texto,
        surfaceVariant = tom(0.16f), onSurfaceVariant = lerp(texto, primaria, 0.2f).copy(alpha = 0.8f),
        surfaceTint = primaria,
        outline = lerp(texto, fundo, 0.5f), outlineVariant = lerp(texto, fundo, 0.78f),
        inverseSurface = texto, inverseOnSurface = fundo, inversePrimary = container,
        surfaceBright = tom(0.2f), surfaceDim = fundo,
        surfaceContainerLowest = lerp(fundo, Color.Black, 0.4f),
        surfaceContainerLow = tom(0.05f), surfaceContainer = tom(0.08f),
        surfaceContainerHigh = tom(0.12f), surfaceContainerHighest = tom(0.16f),
    )
}

private val Serifa = FontFamily.Serif

/** Títulos com serifa (cara de livro), corpo de texto sem serifa para leitura fácil. */
private val Tipografia = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontFamily = Serifa, fontWeight = FontWeight.SemiBold),
        headlineLarge = headlineLarge.copy(fontFamily = Serifa, fontWeight = FontWeight.SemiBold),
        headlineMedium = headlineMedium.copy(fontFamily = Serifa, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = Serifa, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Serifa, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun deveSerEscuro(modo: ModoEscuro): Boolean = when (modo) {
    ModoEscuro.SISTEMA -> isSystemInDarkTheme()
    ModoEscuro.CLARO -> false
    ModoEscuro.ESCURO -> true
}

@Composable
fun EstanteTheme(
    tema: Tema = Tema.GRIMORIO,
    modo: ModoEscuro = ModoEscuro.SISTEMA,
    layoutNovo: Boolean = true,
    content: @Composable () -> Unit,
) {
    val escuro = deveSerEscuro(modo)
    val paleta = Paletas.de(tema)
    val cores = if (tema == Tema.SISTEMA && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val ctx = LocalContext.current
        if (escuro) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else {
        if (escuro) paleta.escuro else paleta.claro
    }
    val estilo = when {
        tema == Tema.SISTEMA -> Estilo(
            listOf(cores.primaryContainer, cores.surface), cores.onPrimaryContainer, escuro,
        )
        escuro -> Estilo(paleta.degradeEscuro, paleta.sobreDegradeEscuro, true)
        else -> Estilo(paleta.degradeClaro, paleta.sobreDegradeClaro, false)
    }
    CompositionLocalProvider(LocalEstilo provides estilo, LocalLayoutNovo provides layoutNovo) {
        MaterialTheme(colorScheme = cores, typography = Tipografia, shapes = Formas, content = content)
    }
}
