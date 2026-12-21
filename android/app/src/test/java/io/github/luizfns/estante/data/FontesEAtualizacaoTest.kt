package io.github.luizfns.estante.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FontesEAtualizacaoTest {
    @Test
    fun comparaVersoes() {
        assertTrue(Atualizador.compararVersoes("1.1.0", "1.0.0") > 0)
        assertTrue(Atualizador.compararVersoes("v1.10.0", "1.9.2") > 0)
        assertEquals(0, Atualizador.compararVersoes("1.1", "1.1.0"))
        assertTrue(Atualizador.compararVersoes("1.0.0", "1.0.1") < 0)
        assertEquals(0, Atualizador.compararVersoes("2.0.0-beta", "2.0.0"))
    }

    @Test
    fun brasilApiPrimeiroEmIsbnBrasileiro() {
        val todas = Fonte.entries.toSet()
        assertEquals(Fonte.BRASIL_API, LivroApi.ordemDasFontes("9788535914849", todas).first())
        assertEquals(Fonte.OPEN_LIBRARY, LivroApi.ordemDasFontes("9780306406157", todas).first())
        assertEquals(
            listOf(Fonte.GOOGLE_BOOKS),
            LivroApi.ordemDasFontes("9788535914849", setOf(Fonte.GOOGLE_BOOKS)),
        )
    }

    @Test
    fun mesclaRespeitaPrioridadeERemoveGenerosRepetidos() {
        val m = LivroApi.mesclar(
            listOf(
                DadosLivro(titulo = "1984", generos = listOf("Literatura", "literatura")),
                DadosLivro(titulo = "Nineteen", autor = "George Orwell", paginas = 416, generos = listOf("Distopia")),
                DadosLivro(capaUrl = "https://capa"),
            )
        )
        assertEquals("1984", m.titulo)
        assertEquals("George Orwell", m.autor)
        assertEquals(416, m.paginas)
        assertEquals("https://capa", m.capaUrl)
        assertEquals(listOf("Literatura", "Distopia"), m.generos)
    }
}
