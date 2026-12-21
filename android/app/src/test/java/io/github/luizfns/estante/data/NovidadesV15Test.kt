package io.github.luizfns.estante.data

import io.github.luizfns.estante.util.Isbn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NovidadesV15Test {

    @Test
    fun idSemIsbnNaoEMostradoComoIsbn() {
        val a = Isbn.novoIdSemIsbn()
        val b = Isbn.novoIdSemIsbn()
        assertNotEquals(a, b)
        assertFalse(Isbn.temIsbn(a))
        assertEquals("Sem ISBN", Isbn.rotulo(a))
        assertTrue(Isbn.temIsbn("9788533613379"))
        assertEquals("ISBN 9788533613379", Isbn.rotulo("9788533613379"))
    }

    @Test
    fun novosStatusTemRotuloEFrase() {
        assertEquals(
            listOf("QUERO_LER", "LENDO", "LIDO", "PAUSADO", "ABANDONADO"),
            StatusLeitura.entries.map { it.name },
        )
        assertTrue(StatusLeitura.entries.all { it.rotulo.isNotBlank() && it.frase.isNotBlank() })
    }

    @Test
    fun juntarResultadosDaBuscaPorNome() {
        val google = listOf(
            Livro(isbn = "9788595084742", titulo = "O Hobbit", autor = "J.R.R. Tolkien", editora = "HarperCollins"),
            Livro(isbn = Isbn.novoIdSemIsbn(), titulo = "Dom Casmurro", autor = "Machado de Assis"),
        )
        val ol = listOf(
            // mesmo livro por título+autor: completa o ano e não duplica
            Livro(isbn = "9788595084742", titulo = "O hobbit", autor = "J.R.R. Tolkien", ano = 1937),
            // o resultado sem ISBN do Google ganha o ISBN da Open Library
            Livro(isbn = "9788535914849", titulo = "Dom Casmurro", autor = "Machado de Assis, Outro"),
            Livro(isbn = "9788532530783", titulo = "Outro livro", autor = "Fulana"),
        )
        val r = LivroApi.juntarResultados(google, ol)
        assertEquals(listOf("O Hobbit", "Dom Casmurro", "Outro livro"), r.map { it.titulo })
        assertEquals(1937, r[0].ano)
        assertEquals("HarperCollins", r[0].editora)
        assertEquals("9788535914849", r[1].isbn)
    }

    @Test
    fun exportacaoLevaALeituraColetiva() {
        val livro = Livro(
            isbn = "9788533613379", titulo = "O Senhor dos Anéis", autor = "Tolkien",
            status = StatusLeitura.PAUSADO, lc = true, lcData = 1_800_000_000_000L,
            lcNome = "Clube de sexta", lcLembrete = true,
        )
        val semLc = Livro(isbn = Isbn.novoIdSemIsbn(), titulo = "Caderno", autor = "Eu", status = StatusLeitura.ABANDONADO)
        val lido = ExportacaoJson.ler(ExportacaoJson.exportar(listOf(livro, semLc))).livros
        assertEquals(StatusLeitura.PAUSADO, lido[0].status)
        assertTrue(lido[0].lc)
        assertEquals(1_800_000_000_000L, lido[0].lcData)
        assertEquals("Clube de sexta", lido[0].lcNome)
        assertTrue(lido[0].lcLembrete)
        assertFalse(lido[1].lc)
        assertEquals(StatusLeitura.ABANDONADO, lido[1].status)
        assertEquals(semLc.isbn, lido[1].isbn)
    }
}
