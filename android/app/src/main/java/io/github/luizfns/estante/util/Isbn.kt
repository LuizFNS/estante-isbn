package io.github.luizfns.estante.util

object Isbn {
    /**
     * Livros sem ISBN (adicionados por nome ou à mão) recebem um identificador
     * próprio, já que o ISBN é a chave da tabela. Ele nunca é mostrado como ISBN.
     */
    const val PREFIXO_SEM_ISBN = "SEMISBN-"

    fun novoIdSemIsbn(): String =
        PREFIXO_SEM_ISBN + java.util.UUID.randomUUID().toString().replace("-", "").take(12)

    fun temIsbn(id: String): Boolean = !id.startsWith(PREFIXO_SEM_ISBN)

    /** Texto para exibir: "ISBN 978…" ou "Sem ISBN". */
    fun rotulo(id: String): String = if (temIsbn(id)) "ISBN $id" else "Sem ISBN"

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
