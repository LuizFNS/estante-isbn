package io.github.luizfns.estante.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormLivroTest {
    private val original = Livro(
        isbn = "9788533613379", titulo = "O Senhor dos Anéis", autor = "Autor desconhecido",
        status = StatusLeitura.LIDO, avaliacao = 5, notas = "favorito",
    )

    @Test
    fun validaCampos() {
        val ok = FormLivro.de(original)
        assertTrue(ok.valido)
        assertEquals("", ok.autor) // "Autor desconhecido" não aparece no campo
        assertFalse(ok.copy(titulo = "  ").valido)
        assertEquals("Ano inválido", ok.copy(ano = "99").erroAno)
        assertEquals("Número inválido", ok.copy(paginas = "0").erroPaginas)
        assertEquals("Use um endereço http(s)", ok.copy(capaUrl = "capa.jpg").erroCapa)
        assertNull(ok.copy(capaUrl = "https://exemplo.com/c.jpg", ano = "1954", paginas = "1200").let {
            listOf(it.erroAno, it.erroPaginas, it.erroCapa).firstOrNull { e -> e != null }
        })
    }

    @Test
    fun generosSemRepeticao() {
        val f = FormLivro().comGenero("Fantasia").comGenero(" fantasia ").comGenero("").comGenero("Épico")
        assertEquals(listOf("Fantasia", "Épico"), f.generos)
    }

    @Test
    fun aplicarMantemStatusAvaliacaoENotas() {
        val f = FormLivro.de(original).copy(
            titulo = " O Hobbit ", autor = "", editora = " ", ano = "1937", generos = listOf("Fantasia"),
        )
        val l = f.aplicarEm(original)
        assertEquals("O Hobbit", l.titulo)
        assertEquals("Autor desconhecido", l.autor)
        assertNull(l.editora)
        assertEquals(1937, l.ano)
        assertEquals(StatusLeitura.LIDO, l.status)
        assertEquals(5, l.avaliacao)
        assertEquals("favorito", l.notas)
    }
}
