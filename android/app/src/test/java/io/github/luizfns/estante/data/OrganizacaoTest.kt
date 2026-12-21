package io.github.luizfns.estante.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrganizacaoTest {
    private fun livro(isbn: String, autor: String = "Fulano", generos: List<String> = emptyList(),
                      editora: String? = null, ano: Int? = null) =
        Livro(isbn = isbn, titulo = "Livro $isbn", autor = autor, generos = generos, editora = editora, ano = ano)

    private val estante = listOf(
        livro("1", "J.R.R. Tolkien", listOf("Fantasia", "Aventura"), "HarperCollins", 1954),
        livro("2", "Ursula K. Le Guin, Outro Autor", listOf("fantasia"), "Arqueiro", 1968),
        livro("3", "Machado de Assis", listOf("Romance"), null, 1899),
        livro("4", "Autor desconhecido"),
    )

    @Test
    fun agrupaPorGeneroIgnorandoMaiusculasEColocaSemGeneroNoFim() {
        val grupos = Organizacao.agrupar(estante, Agrupamento.GENERO)
        assertEquals(listOf("Fantasia", "Aventura", "Romance", "Sem gênero"), grupos.map { it.nome })
        assertEquals(listOf("1", "2"), grupos.first().livros.map { it.isbn })
    }

    @Test
    fun agrupaCadaAutorSeparadamente() {
        val nomes = Organizacao.agrupar(estante, Agrupamento.AUTOR).map { it.nome }
        assertTrue("Ursula K. Le Guin" in nomes)
        assertTrue("Outro Autor" in nomes)
    }

    @Test
    fun agrupaPorDecadaEEditora() {
        val decadas = Organizacao.agrupar(estante, Agrupamento.DECADA).map { it.nome }
        assertEquals(listOf("Anos 1890", "Anos 1950", "Anos 1960", "Sem ano"), decadas)
        val editoras = Organizacao.agrupar(estante, Agrupamento.EDITORA)
        assertEquals("Sem editora", editoras.last().nome)
        assertEquals(2, editoras.last().livros.size)
    }

    @Test
    fun livrosDoGrupoEFiltroPorGeneroIgnoramAcentoECaixa() {
        val livros = listOf(livro("9", generos = listOf("Ficção científica")))
        assertEquals(1, Organizacao.livrosDoGrupo(livros, Agrupamento.GENERO, "ficcao CIENTIFICA").size)
        assertTrue(Organizacao.temGenero(livros[0], "FICÇÃO científica"))
        assertEquals(listOf("Fantasia" to 2, "Aventura" to 1, "Romance" to 1), Organizacao.generos(estante))
    }

    @Test
    fun completarNaoSobrescreveDadosDoUsuario() {
        val atual = livro("5", "Autor desconhecido").copy(
            status = StatusLeitura.LENDO, avaliacao = 4, notas = "ótimo", editora = "Minha editora",
        )
        val dasFontes = livro("5", "Fulana", listOf("Drama"), "Outra editora", 2001).copy(sinopse = "...")
        val r = Organizacao.completar(atual, dasFontes)
        assertEquals("Fulana", r.autor)
        assertEquals("Minha editora", r.editora)
        assertEquals(2001, r.ano)
        assertEquals(listOf("Drama"), r.generos)
        assertEquals(StatusLeitura.LENDO, r.status)
        assertEquals(4, r.avaliacao)
        assertEquals("ótimo", r.notas)
    }

    @Test
    fun pastasPorGeneroUsaSoOsDoisPrimeirosGenerosDeCadaLivro() {
        val livros = listOf(
            livro("1", generos = listOf("Fantasia", "Aventura", "Ficção juvenil", "Dragões")),
            livro("2", generos = listOf("aventura", "Romance", "Fantasia")),
            livro("3"),
        )
        val pastas = Organizacao.pastasPorGenero(livros).toMap()
        assertEquals(setOf("Aventura", "Fantasia", "Romance"), pastas.keys)
        assertEquals(listOf("1", "2"), pastas["Aventura"])
        // o livro 2 tem Fantasia só como 3º gênero: não entra
        assertEquals(listOf("1"), pastas["Fantasia"])
        assertEquals(listOf("2"), pastas["Romance"])
    }
}
