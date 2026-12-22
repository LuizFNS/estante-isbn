package io.github.luizfns.estante.data

import io.github.luizfns.estante.ui.componentes.textoLc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class NovidadesV18Test {

    private fun livro(isbn: String, lc: Boolean = false, lcData: Long? = null, lcNome: String? = null) =
        Livro(isbn = isbn, titulo = isbn, autor = "", lc = lc, lcData = lcData, lcNome = lcNome)

    @Test
    fun lcsAtivasVemPrimeiroNaOrdemDoEncontro() {
        val hoje = 1_000_000L
        val lista = listOf(
            livro("comum"),
            livro("passada", lc = true, lcData = hoje - 1),
            livro("semData", lc = true),
            livro("depois", lc = true, lcData = hoje + 500),
            livro("logo", lc = true, lcData = hoje + 10),
        )
        val r = Organizacao.priorizarLc(lista, hoje).map { it.isbn }
        assertEquals(listOf("logo", "depois", "semData", "comum", "passada"), r)
    }

    @Test
    fun buscaAutomaticaDeCapaRespeitaEsperaETagDoUsuario() {
        val agora = LivroRepository.ESPERA_CAPA * 3
        val nunca = livro("a").copy(capaVerificadaEm = Livro.CAPA_NUNCA_BUSCAR)
        val recente = livro("b").copy(capaVerificadaEm = agora - 1000)
        val antiga = livro("c").copy(capaVerificadaEm = agora - LivroRepository.ESPERA_CAPA)
        val pronta = livro("d").copy(temCapa = true)
        val nova = livro("e")

        assertFalse(LivroRepository.precisaBuscarCapa(nunca, agora, automatica = false))
        assertFalse(LivroRepository.precisaBuscarCapa(pronta, agora, automatica = false))
        assertFalse(LivroRepository.precisaBuscarCapa(recente, agora, automatica = true))
        assertTrue(LivroRepository.precisaBuscarCapa(recente, agora, automatica = false))
        assertTrue(LivroRepository.precisaBuscarCapa(antiga, agora, automatica = true))
        assertTrue(LivroRepository.precisaBuscarCapa(nova, agora, automatica = true))
    }

    @Test
    fun miniaturaLocalTemPreferenciaNaTela() {
        val l = livro("x").copy(capaUrl = "https://exemplo/capa.jpg")
        assertEquals("https://exemplo/capa.jpg", l.imagemCapa)
        assertEquals("/data/capas/x-1.jpg", l.copy(capaLocal = "/data/capas/x-1.jpg").imagemCapa)
    }

    @Test
    fun textoDaLcMostraDataHoraENome() {
        fun ms(d: LocalDateTime) = d.toInstant(ZoneOffset.UTC).toEpochMilli()
        val comHora = livro("x", lc = true, lcData = ms(LocalDateTime.of(2027, 1, 12, 19, 30)), lcNome = " Clube ")
        assertEquals("12/01 19:30 · Clube", textoLc(comHora, ZoneOffset.UTC))
        val semHora = livro("y", lc = true, lcData = ms(LocalDateTime.of(2027, 3, 5, 0, 0)))
        assertEquals("05/03", textoLc(semHora, ZoneOffset.UTC))
        assertEquals("Só nome", textoLc(livro("z", lc = true, lcNome = "Só nome"), ZoneOffset.UTC))
        assertNull(textoLc(livro("w", lc = true), ZoneOffset.UTC))
    }
}
