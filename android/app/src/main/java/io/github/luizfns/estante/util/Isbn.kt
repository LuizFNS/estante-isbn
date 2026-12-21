package io.github.luizfns.estante.util

object Isbn {
    fun limpar(codigo: String): String = codigo.uppercase().filter { it.isDigit() || it == 'X' }

    fun isbn13Valido(isbn: String): Boolean {
        if (isbn.length != 13 || !isbn.all(Char::isDigit)) return false
        if (!isbn.startsWith("978") && !isbn.startsWith("979")) return false
        val soma = isbn.take(12).mapIndexed { i, c -> c.digitToInt() * if (i % 2 == 0) 1 else 3 }.sum()
        return (10 - soma % 10) % 10 == isbn[12].digitToInt()
    }

    fun isbn10Valido(isbn: String): Boolean {
        if (isbn.length != 10 || !isbn.take(9).all(Char::isDigit)) return false
        if (!isbn[9].isDigit() && isbn[9] != 'X') return false
        val soma = isbn.mapIndexed { i, c -> (10 - i) * if (c == 'X') 10 else c.digitToInt() }.sum()
        return soma % 11 == 0
    }

    private fun isbn10Para13(isbn10: String): String {
        val base = "978" + isbn10.take(9)
        val soma = base.mapIndexed { i, c -> c.digitToInt() * if (i % 2 == 0) 1 else 3 }.sum()
        return base + (10 - soma % 10) % 10
    }

    /** ISBN-13 correspondente ao código digitado/lido, ou null se for inválido. */
    fun normalizar(codigo: String): String? {
        val c = limpar(codigo)
        return when {
            isbn13Valido(c) -> c
            isbn10Valido(c) -> isbn10Para13(c)
            else -> null
        }
    }
}
