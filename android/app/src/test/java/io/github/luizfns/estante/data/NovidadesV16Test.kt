package io.github.luizfns.estante.data

import io.github.luizfns.estante.ui.scanner.Escaneado
import io.github.luizfns.estante.ui.scanner.Resultado
import io.github.luizfns.estante.ui.scanner.ScannerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovidadesV16Test {

    @Test
    fun releituraDeLivroRecenteEIgnorada() {
        val recentes = listOf(
            Escaneado("9788535914849", Resultado.ADICIONADO),
            Escaneado("9788525056009", Resultado.JA_NA_ESTANTE),
            Escaneado("9788501112514", Resultado.NAO_ENCONTRADO),
        )
        assertTrue(ScannerViewModel.jaEscaneado("9788535914849", recentes))
        assertTrue(ScannerViewModel.jaEscaneado("9788525056009", recentes))
        assertTrue(ScannerViewModel.jaEscaneado("9788501112514", recentes))
        assertFalse(ScannerViewModel.jaEscaneado("9780000000002", recentes))
    }

    @Test
    fun erroDeConexaoPermiteLerDeNovo() {
        val recentes = listOf(Escaneado("9788535914849", Resultado.ERRO))
        assertFalse(ScannerViewModel.jaEscaneado("9788535914849", recentes))
    }

    @Test
    fun capaViraHttpsSemCantoDobrado() {
        assertEquals(
            "https://books.google.com/books/content?id=x&printsec=frontcover&img=1&zoom=1",
            https("http://books.google.com/books/content?id=x&printsec=frontcover&img=1&zoom=1&edge=curl"),
        )
        assertEquals("https://covers.openlibrary.org/b/id/1-L.jpg", https("  HTTP://covers.openlibrary.org/b/id/1-L.jpg "))
        assertEquals("https://ja.seguro/capa.jpg", https("https://ja.seguro/capa.jpg"))
    }
}
