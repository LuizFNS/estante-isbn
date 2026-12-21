package io.github.luizfns.estante.ui.adicionar

import io.github.luizfns.estante.data.FormLivro
import io.github.luizfns.estante.util.Isbn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CadastroTest {
    @Test
    fun soOTituloEObrigatorio() {
        val c = Cadastro(form = FormLivro(titulo = "Meu caderno de receitas"))
        assertTrue(c.form.valido)
        assertFalse(c.isbnInvalido)
        val l = c.paraLivro()
        assertFalse(Isbn.temIsbn(l.isbn))
        assertEquals("Autor desconhecido", l.autor)
        assertFalse(Cadastro().form.valido)
    }

    @Test
    fun isbnOpcionalEValidadoENormalizado() {
        assertTrue(Cadastro(isbn = "123").isbnInvalido)
        // ISBN-10 vira ISBN-13
        val c = Cadastro(form = FormLivro(titulo = "Dom Casmurro"), isbn = "85-359-1484-6")
        assertEquals("9788535914849", c.paraLivro().isbn)
    }
}
