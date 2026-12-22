package io.github.luizfns.estante.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import io.github.luizfns.estante.data.Tema

class Paleta(
    val claro: ColorScheme,
    val escuro: ColorScheme,
    val degradeClaro: List<Color>,
    val degradeEscuro: List<Color>,
    val sobreDegradeClaro: Color,
    val sobreDegradeEscuro: Color,
    /** Cores mostradas na amostra do seletor de tema. */
    val amostra: List<Color>,
)

object Paletas {

    /**
     * Cores do ícone: noite índigo com dourado e vinho; no claro, pergaminho e tinta.
     * As superfícies são trocadas à mão para ficarem índigo/papel, e não tingidas de dourado.
     */
    val grimorio = Paleta(
        claro = claro(
            Color(0xFF8A5A10), Color(0xFFF6DFA8), Color(0xFF2B1A00),
            Color(0xFF7B2D4F), Color(0xFFF7D9E3), Color(0xFF3A0A22),
            Color(0xFF4A3F7A), Color(0xFFE3DEFF), Color(0xFF1A1240),
            fundo = Color(0xFFF4ECDA), texto = Color(0xFF2A2140),
        ).copy(
            surfaceVariant = Color(0xFFEADFC3),
            surfaceContainerLowest = Color(0xFFFFFBF2),
            surfaceContainerLow = Color(0xFFF8F1E1),
            surfaceContainer = Color(0xFFF0E6CF),
            surfaceContainerHigh = Color(0xFFEADFC3),
            surfaceContainerHighest = Color(0xFFE4D7B8),
        ),
        escuro = escuro(
            Color(0xFFE8B954), Color(0xFF1B1430), Color(0xFF5A4210), Color(0xFFFFE6A8),
            Color(0xFFE3A9C2), Color(0xFF4A1430), Color(0xFF5E2442), Color(0xFFFFD9E6),
            Color(0xFFC8BFFF), Color(0xFF2A2160), Color(0xFF3F3577), Color(0xFFE5DEFF),
            fundo = Color(0xFF15102A), texto = Color(0xFFF3E6C8),
        ).copy(
            surfaceVariant = Color(0xFF2A2149),
            surfaceContainerLowest = Color(0xFF0F0B1F),
            surfaceContainerLow = Color(0xFF1B1533),
            surfaceContainer = Color(0xFF1F1838),
            surfaceContainerHigh = Color(0xFF2A2149),
            surfaceContainerHighest = Color(0xFF322852),
            surfaceBright = Color(0xFF3A2F5C),
            // vermelho mais vivo que o padrão, para "Abandonado" não se confundir com o rosé de "Quero ler"
            error = Color(0xFFFF7A6E),
        ),
        degradeClaro = listOf(Color(0xFFEBD9AE), Color(0xFFF1E4C6), Color(0xFFF4ECDA)),
        degradeEscuro = listOf(Color(0xFF4A1F45), Color(0xFF261A44), Color(0xFF15102A)),
        sobreDegradeClaro = Color(0xFF2A2140),
        sobreDegradeEscuro = Color(0xFFF3E6C8),
        amostra = listOf(Color(0xFF15102A), Color(0xFFE8B954), Color(0xFF7B2D4F)),
    )

    /** Rosa das flores de cerejeira com o marrom do galho e um verde de folha nova. */
    val cerejeira = Paleta(
        claro = claro(
            Color(0xFFB4386B), Color(0xFFFFD9E4), Color(0xFF3F0020),
            Color(0xFF8A4D62), Color(0xFFFFE3EB), Color(0xFF381022),
            Color(0xFF7B5747), Color(0xFFFFDCCD), Color(0xFF2E150A),
            fundo = Color(0xFFFFF7F9), texto = Color(0xFF2B1A20),
        ),
        escuro = escuro(
            Color(0xFFFFB0C9), Color(0xFF5E1137), Color(0xFF8F2052), Color(0xFFFFD9E4),
            Color(0xFFE8B8C8), Color(0xFF452532), Color(0xFF5E3A48), Color(0xFFFFE3EB),
            Color(0xFFEBBDA9), Color(0xFF47281A), Color(0xFF60402F), Color(0xFFFFDCCD),
            fundo = Color(0xFF1C1216), texto = Color(0xFFF3DDE3),
        ),
        degradeClaro = listOf(Color(0xFFFFC6D9), Color(0xFFFFE4EC), Color(0xFFFFF7F9)),
        degradeEscuro = listOf(Color(0xFF5A2440), Color(0xFF331A26), Color(0xFF1C1216)),
        sobreDegradeClaro = Color(0xFF4A1430),
        sobreDegradeEscuro = Color(0xFFFFE3EB),
        amostra = listOf(Color(0xFFFFC6D9), Color(0xFFB4386B), Color(0xFF7B5747)),
    )

    /** Pêssego maduro, coral e um dourado de mel. */
    val pessego = Paleta(
        claro = claro(
            Color(0xFFB5562D), Color(0xFFFFDBCB), Color(0xFF3A0E00),
            Color(0xFF8B5A44), Color(0xFFFFE5D8), Color(0xFF341100),
            Color(0xFF7C6A2A), Color(0xFFF8E59E), Color(0xFF241A00),
            fundo = Color(0xFFFFF8F4), texto = Color(0xFF2A1D17),
        ),
        escuro = escuro(
            Color(0xFFFFB592), Color(0xFF5A1C00), Color(0xFF7F3415), Color(0xFFFFDBCB),
            Color(0xFFE6BEAA), Color(0xFF432A1C), Color(0xFF5C4031), Color(0xFFFFE5D8),
            Color(0xFFDBC96F), Color(0xFF3A3000), Color(0xFF544600), Color(0xFFF8E59E),
            fundo = Color(0xFF1E1510), texto = Color(0xFFF2DFD6),
        ),
        degradeClaro = listOf(Color(0xFFFFC9A8), Color(0xFFFFE3D2), Color(0xFFFFF8F4)),
        degradeEscuro = listOf(Color(0xFF5E2E17), Color(0xFF3A2116), Color(0xFF1E1510)),
        sobreDegradeClaro = Color(0xFF4A1A04),
        sobreDegradeEscuro = Color(0xFFFFE5D8),
        amostra = listOf(Color(0xFFFFC9A8), Color(0xFFB5562D), Color(0xFFE6C35C)),
    )

    /** Verde de folha, musgo e madeira. */
    val natureza = Paleta(
        claro = claro(
            Color(0xFF3F6B3A), Color(0xFFC0EFB3), Color(0xFF002204),
            Color(0xFF55624C), Color(0xFFD9E7CB), Color(0xFF131F0D),
            Color(0xFF7A5A2F), Color(0xFFFFDDB3), Color(0xFF2B1700),
            fundo = Color(0xFFF7FAF0), texto = Color(0xFF1A1C17),
        ),
        escuro = escuro(
            Color(0xFFA5D398), Color(0xFF0F380F), Color(0xFF275024), Color(0xFFC0EFB3),
            Color(0xFFBDCBB0), Color(0xFF283420), Color(0xFF3E4A35), Color(0xFFD9E7CB),
            Color(0xFFEBC08A), Color(0xFF442B06), Color(0xFF5E411A), Color(0xFFFFDDB3),
            fundo = Color(0xFF121510), texto = Color(0xFFE2E4DA),
        ),
        degradeClaro = listOf(Color(0xFFC3E6B4), Color(0xFFE2F1D8), Color(0xFFF7FAF0)),
        degradeEscuro = listOf(Color(0xFF244A22), Color(0xFF1A2B18), Color(0xFF121510)),
        sobreDegradeClaro = Color(0xFF14361A),
        sobreDegradeEscuro = Color(0xFFD9F2CE),
        amostra = listOf(Color(0xFFC3E6B4), Color(0xFF3F6B3A), Color(0xFF7A5A2F)),
    )

    /** O degradê clássico roxo → magenta → laranja → amarelo. */
    private val degradeInsta = listOf(
        Color(0xFF833AB4), Color(0xFFC13584), Color(0xFFE1306C), Color(0xFFF56040), Color(0xFFFCAF45),
    )
    val instagram = Paleta(
        claro = claro(
            Color(0xFFC13584), Color(0xFFFFD8EA), Color(0xFF3D0027),
            Color(0xFF833AB4), Color(0xFFF1DBFF), Color(0xFF2D0050),
            Color(0xFFB5461F), Color(0xFFFFDBCF), Color(0xFF3A0B00),
            fundo = Color(0xFFFFF8FB), texto = Color(0xFF22181D),
        ),
        escuro = escuro(
            Color(0xFFFFAFD3), Color(0xFF610048), Color(0xFF8E1C64), Color(0xFFFFD8EA),
            Color(0xFFDDB8FF), Color(0xFF4A1477), Color(0xFF632D8F), Color(0xFFF1DBFF),
            Color(0xFFFFB59D), Color(0xFF5C1900), Color(0xFF822D0E), Color(0xFFFFDBCF),
            fundo = Color(0xFF1B1117), texto = Color(0xFFF1DEE6),
        ),
        degradeClaro = degradeInsta,
        degradeEscuro = degradeInsta.map { androidx.compose.ui.graphics.lerp(it, Color.Black, 0.25f) },
        sobreDegradeClaro = Color.White,
        sobreDegradeEscuro = Color.White,
        amostra = listOf(Color(0xFF833AB4), Color(0xFFE1306C), Color(0xFFFCAF45)),
    )

    /** O visual original do app: couro e papel. */
    val classico = Paleta(
        claro = claro(
            Color(0xFF6B3F1F), Color(0xFFFFDCC4), Color(0xFF2B1300),
            Color(0xFF755846), Color(0xFFFFDCC4), Color(0xFF2B160A),
            Color(0xFF5E6135), Color(0xFFE4E6AE), Color(0xFF1B1D00),
            fundo = Color(0xFFFBF7F2), texto = Color(0xFF221A15),
        ),
        escuro = escuro(
            Color(0xFFFFB783), Color(0xFF4A2800), Color(0xFF6B3F1F), Color(0xFFFFDCC4),
            Color(0xFFE5BFA9), Color(0xFF432B1C), Color(0xFF5B4131), Color(0xFFFFDCC4),
            Color(0xFFC8CA94), Color(0xFF30330B), Color(0xFF46491F), Color(0xFFE4E6AE),
            fundo = Color(0xFF1A120D), texto = Color(0xFFEFE0D6),
        ),
        degradeClaro = listOf(Color(0xFFE9CDB5), Color(0xFFF5E8DC), Color(0xFFFBF7F2)),
        degradeEscuro = listOf(Color(0xFF4A2E1B), Color(0xFF2C1D13), Color(0xFF1A120D)),
        sobreDegradeClaro = Color(0xFF2B1300),
        sobreDegradeEscuro = Color(0xFFFFDCC4),
        amostra = listOf(Color(0xFFE9CDB5), Color(0xFF6B3F1F), Color(0xFF5E6135)),
    )

    fun de(tema: Tema): Paleta = when (tema) {
        Tema.GRIMORIO -> grimorio
        Tema.CEREJEIRA -> cerejeira
        Tema.PESSEGO -> pessego
        Tema.NATUREZA -> natureza
        Tema.INSTAGRAM -> instagram
        Tema.CLASSICO, Tema.SISTEMA -> classico
    }
}
