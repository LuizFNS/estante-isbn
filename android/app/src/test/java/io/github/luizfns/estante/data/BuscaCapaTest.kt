package io.github.luizfns.estante.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BuscaCapaTest {
    @Test
    fun termoDeBuscaUsaTituloSemSubtituloEPrimeiroAutor() {
        assertEquals(
            "Box Harry Potter J.K. Rowling",
            BuscaCapa.termoDeBusca("Box Harry Potter: Edição Ilustrada", "J.K. Rowling"),
        )
        assertEquals("1984 George Orwell", BuscaCapa.termoDeBusca("1984", "George Orwell, Outro"))
        assertEquals("1984", BuscaCapa.termoDeBusca("1984", "Autor desconhecido"))
    }

    @Test
    fun chaveGoogleOpcional() {
        assertEquals("", parametroChaveGoogle(null))
        assertEquals("", parametroChaveGoogle("  "))
        assertEquals("&key=abc", parametroChaveGoogle(" abc "))
    }
}
