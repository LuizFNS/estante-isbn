package io.github.luizfns.estante.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IsbnTest {
    @Test
    fun isbn13() {
        assertTrue(Isbn.isbn13Valido("9788533608818"))
        assertFalse(Isbn.isbn13Valido("9788533608817"))
        assertFalse(Isbn.isbn13Valido("7891234567895")) // EAN de produto, não de livro
    }

    @Test
    fun normalizar() {
        assertEquals("9788533608818", Isbn.normalizar("978-85-336-0881-8"))
        assertEquals("9780306406157", Isbn.normalizar("0-306-40615-2"))
        assertNull(Isbn.normalizar("123"))
    }
}
