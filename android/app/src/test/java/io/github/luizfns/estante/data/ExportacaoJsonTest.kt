package io.github.luizfns.estante.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportacaoJsonTest {
    @Test
    fun idaEVoltaComPastas() {
        val livros = listOf(
            Livro(isbn = "9788533613379", titulo = "O Senhor dos Anéis", autor = "Tolkien",
                generos = listOf("Fantasia"), status = StatusLeitura.LENDO, avaliacao = 5),
            Livro(isbn = "9788535914849", titulo = "Dom Casmurro", autor = "Machado de Assis"),
        )
        val json = ExportacaoJson.exportar(livros, mapOf("Favoritos" to listOf("9788533613379")))
        val lido = ExportacaoJson.ler(json)
        assertEquals(livros.map { it.isbn }, lido.livros.map { it.isbn })
        assertEquals(StatusLeitura.LENDO, lido.livros[0].status)
        assertEquals(listOf("Fantasia"), lido.livros[0].generos)
        assertEquals(mapOf("Favoritos" to listOf("9788533613379")), lido.pastas)
    }

    @Test
    fun aceitaListaAntigaSemPastas() {
        val lido = ExportacaoJson.ler("""[{"isbn":"9788535914849","titulo":"Dom Casmurro","generos":[1, "Romance"]}]""")
        assertEquals(1, lido.livros.size)
        assertTrue(lido.pastas.isEmpty())
        assertEquals(listOf("1", "Romance"), lido.livros[0].generos)
    }
}
