package io.github.luizfns.estante.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ícones próprios do MyGrimoire (mesmo desenho de res/drawable/ic_grimorio.xml). */
object Icones {
    /** Grimório: livro com uma estrela vazada na capa. */
    val Grimorio: ImageVector = ImageVector.Builder(
        name = "Grimorio", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(
            "M7,2h11a2,2 0 0 1 2,2v13H7a1.5,1.5 0 0 0 0,3h13v2H7a3.5,3.5 0 0 1 -3.5,-3.5V5.5A3.5,3.5 0 0 1 7,2z" +
                "M12,5.5L13,8.5L16,9.5L13,10.5L12,13.5L11,10.5L8,9.5L11,8.5Z"
        ),
        pathFillType = PathFillType.EvenOdd,
        fill = SolidColor(Color.Black),
    ).build()
}
