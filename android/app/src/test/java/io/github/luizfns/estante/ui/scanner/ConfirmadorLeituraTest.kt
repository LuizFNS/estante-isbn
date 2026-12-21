package io.github.luizfns.estante.ui.scanner

import org.junit.Assert.assertEquals
import org.junit.Test

class ConfirmadorLeituraTest {
    private fun ConfirmadorLeitura.quadros(vararg isbns: String?) = isbns.map { quadro(it) }

    @Test
    fun confirmaDepoisDeTresQuadrosSeguidos() {
        val c = ConfirmadorLeitura(3)
        assertEquals(listOf(null, null, "A"), c.quadros("A", "A", "A"))
    }

    @Test
    fun codigoQueContinuaNaFrenteEConfirmadoDeNovo() {
        // Era o erro: depois da 1ª confirmação o mesmo código nunca mais era entregue.
        val c = ConfirmadorLeitura(3)
        assertEquals(listOf(null, null, "A", null, null, "A"), c.quadros("A", "A", "A", "A", "A", "A"))
    }

    @Test
    fun trocaDeCodigoOuQuadroVazioReiniciaAContagem() {
        val c = ConfirmadorLeitura(3)
        assertEquals(
            listOf(null, null, null, null, null, null, "B"),
            c.quadros("A", "A", "B", null, "B", "B", "B"),
        )
    }
}
