package io.github.luizfns.estante.data

import io.github.luizfns.estante.ui.componentes.textoProgresso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NovidadesV19Test {

    private fun livro(
        isbn: String,
        status: StatusLeitura = StatusLeitura.LIDO,
        paginas: Int? = null,
        paginaAtual: Int? = null,
        progresso: Int? = null,
        lc: Boolean = false,
        lcData: Long? = null,
        adicionadoEm: Long = 0,
    ) = Livro(
        isbn = isbn, titulo = isbn, autor = "", status = status, paginas = paginas,
        paginaAtual = paginaAtual, progresso = progresso, lc = lc, lcData = lcData, adicionadoEm = adicionadoEm,
    )

    @Test
    fun progressoPelaPaginaCalculaOPercentual() {
        assertEquals(158 to 61, LivroRepository.calcularProgresso(EntradaProgresso.Pagina(158), 256))
        // além do total, fica no total
        assertEquals(256 to 100, LivroRepository.calcularProgresso(EntradaProgresso.Pagina(400), 256))
        // sem o total de páginas, guarda só a página
        assertEquals(158 to null, LivroRepository.calcularProgresso(EntradaProgresso.Pagina(158), null))
        assertEquals(0 to 0, LivroRepository.calcularProgresso(EntradaProgresso.Pagina(-3), 100))
    }

    @Test
    fun progressoPeloPercentualLimpaAPagina() {
        assertEquals(null to 40, LivroRepository.calcularProgresso(EntradaProgresso.Percentual(40), 256))
        assertEquals(null to 100, LivroRepository.calcularProgresso(EntradaProgresso.Percentual(130), null))
        assertEquals(null to null, LivroRepository.calcularProgresso(null, 256))
    }

    @Test
    fun percentualLidoUsaOGravadoOuCalculaPelaPagina() {
        assertEquals(40, livro("a", paginas = 200, progresso = 40).percentualLido)
        // gravado antes do total de páginas existir: calcula na hora
        assertEquals(50, livro("b", paginas = 200, paginaAtual = 100).percentualLido)
        assertNull(livro("c", paginaAtual = 100).percentualLido)
        assertNull(Livro.percentual(10, 0))
    }

    @Test
    fun textoDoProgresso() {
        assertEquals("61% · pág. 158 de 256", textoProgresso(livro("a", paginas = 256, paginaAtual = 158, progresso = 61)))
        assertEquals("pág. 30", textoProgresso(livro("b", paginaAtual = 30)))
        assertEquals("40%", textoProgresso(livro("c", progresso = 40)))
        assertNull(textoProgresso(livro("d")))
    }

    @Test
    fun proximaLcEhOEncontroMaisProximoDeHojeEmDiante() {
        val hoje = 1_000_000L
        val lista = listOf(
            livro("passada", lc = true, lcData = hoje - 1),
            livro("semData", lc = true),
            livro("depois", lc = true, lcData = hoje + 500),
            livro("logo", lc = true, lcData = hoje + 10),
        )
        assertEquals("logo", Organizacao.proximaLc(lista, hoje)?.isbn)
        // sem encontro marcado, vale a LC sem data
        assertEquals("semData", Organizacao.proximaLc(lista.take(2), hoje)?.isbn)
        assertNull(Organizacao.proximaLc(listOf(livro("x"), livro("passada", lc = true, lcData = 1)), hoje))
    }

    @Test
    fun lendoAgoraMostraOsMaisAdiantadosPrimeiro() {
        val lista = listOf(
            livro("lido"),
            livro("semProgressoNovo", StatusLeitura.LENDO, adicionadoEm = 9),
            livro("metade", StatusLeitura.LENDO, progresso = 50),
            livro("quase", StatusLeitura.LENDO, progresso = 90),
            livro("semProgressoVelho", StatusLeitura.LENDO, adicionadoEm = 1),
        )
        assertEquals(
            listOf("quase", "metade", "semProgressoNovo", "semProgressoVelho"),
            Organizacao.lendoAgora(lista).map { it.isbn },
        )
    }

    @Test
    fun progressoVaiEVoltaNoBackup() {
        val json = ExportacaoJson.exportar(
            listOf(livro("1", paginas = 256, paginaAtual = 158, progresso = 61), livro("2")),
        )
        val (a, b) = ExportacaoJson.importar(json)
        assertEquals(158, a.paginaAtual)
        assertEquals(61, a.progresso)
        assertNull(b.paginaAtual)
        assertNull(b.progresso)
    }
}
