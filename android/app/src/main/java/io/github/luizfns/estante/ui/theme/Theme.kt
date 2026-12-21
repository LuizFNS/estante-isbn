package io.github.luizfns.estante.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Claro = lightColorScheme(
    primary = Color(0xFF6B3F1F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC4),
    onPrimaryContainer = Color(0xFF2B1300),
    secondary = Color(0xFF755846),
    secondaryContainer = Color(0xFFFFDCC4),
    tertiary = Color(0xFF5E6135),
    background = Color(0xFFFBF7F2),
    surface = Color(0xFFFBF7F2),
)

private val Escuro = darkColorScheme(
    primary = Color(0xFFFFB783),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF6B3F1F),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFFE5BFA9),
    tertiary = Color(0xFFC8CA94),
)

@Composable
fun EstanteTheme(content: @Composable () -> Unit) {
    val escuro = isSystemInDarkTheme()
    val cores = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (escuro) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        escuro -> Escuro
        else -> Claro
    }
    MaterialTheme(colorScheme = cores, content = content)
}
