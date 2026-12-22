package io.github.luizfns.estante.data

import java.text.Normalizer

/** Como as pastas automáticas são montadas a partir dos dados dos livros. */
enum class Agrupamento(val rotulo: String, val vazio: String) {
    GENERO("Gênero", "Sem gênero"),
    AUTOR("Autor", "Autor desconhecido"),
    EDITORA("Editora", "Sem editora"),
    DECADA("Década", "Sem ano"),
}

/** Um conjunto de livros: pasta do usuário (com [pastaId]) ou automática. */
data class Grupo(
    val nome: String,
    val livros: List<Livro>,
    val pastaId: Long? = null,
    val agrupamento: Agrupamento? = null,
)

object Organizacao {

    /**
     * LCs ativas primeiro: as sem data e as com encontro a partir de [desde]
     * (início do dia de hoje, para a LC do dia não sumir do topo depois do horário).
     * As com data vêm na ordem do encontro mais próximo e as sem data depois delas.
     * O resto mantém a ordem recebida.
     */
    fun priorizarLc(livros: List<Livro>, desde: Long): List<Livro> {
        val (ativas, resto) = livros.partition { it.lc && (it.lcData == null || it.lcData >= desde) }
        return ativas.sortedWith(compareBy(nullsLast()) { it.lcData }) + resto
    }

    /**
     * A leitura coletiva do cartão no topo da estante: o encontro mais próximo
     * de [desde] em diante; sem nenhum marcado, a primeira LC sem data.
     */
    fun proximaLc(livros: List<Livro>, desde: Long): Livro? =
        livros.filter { it.lc && it.lcData != null && it.lcData >= desde }.minByOrNull { it.lcData!! }
            ?: livros.firstOrNull { it.lc && it.lcData == null }

    /** Livros com status "Lendo" para a prateleira, os mais adiantados primeiro. */
    fun lendoAgora(livros: List<Livro>): List<Livro> =
        livros.filter { it.status == StatusLeitura.LENDO }
            .sortedWith(compareByDescending<Livro> { it.percentualLido ?: -1 }.thenByDescending { it.adicionadoEm })


    /** Texto sem acentos e em minúsculas, para busca e comparação. */
    fun normalizar(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

    /** Autores de um livro ("A, B" vira ["A", "B"]). */
    fun autores(livro: Livro): List<String> =
        livro.autor.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }

    private fun chaves(livro: Livro, tipo: Agrupamento): List<String> = when (tipo) {
        Agrupamento.GENERO -> livro.generos
        Agrupamento.AUTOR -> autores(livro)
        Agrupamento.EDITORA -> listOfNotNull(livro.editora?.trim()?.takeIf { it.isNotEmpty() })
        Agrupamento.DECADA -> listOfNotNull(livro.ano?.let { "Anos ${it / 10 * 10}" })
    }.ifEmpty { listOf(tipo.vazio) }

    /**
     * Agrupa os livros. Nomes que só diferem em maiúsculas/acentos viram um grupo
     * só (vale a primeira grafia). Ordem: maiores grupos primeiro, o grupo
     * "sem valor" sempre no fim.
     */
    fun agrupar(livros: List<Livro>, tipo: Agrupamento): List<Grupo> {
        val nomes = LinkedHashMap<String, String>()
        val membros = LinkedHashMap<String, MutableList<Livro>>()
        livros.forEach { livro ->
            chaves(livro, tipo).map { it to normalizar(it) }.distinctBy { it.second }.forEach { (nome, chave) ->
                nomes.putIfAbsent(chave, nome)
                membros.getOrPut(chave) { mutableListOf() } += livro
            }
        }
        val semValor = normalizar(tipo.vazio)
        return membros.entries
            .sortedWith(
                compareBy<Map.Entry<String, MutableList<Livro>>> { it.key == semValor }
                    .thenByDescending { it.value.size }
                    .thenBy { it.key }
            )
            .map { Grupo(nomes.getValue(it.key), it.value, agrupamento = tipo) }
    }

    /** Livros de um grupo automático específico (tela da pasta). */
    fun livrosDoGrupo(livros: List<Livro>, tipo: Agrupamento, nome: String): List<Livro> {
        val alvo = normalizar(nome)
        return livros.filter { l -> chaves(l, tipo).any { normalizar(it) == alvo } }
    }

    /** Gêneros da estante com a contagem, do mais comum ao menos comum. */
    fun generos(livros: List<Livro>): List<Pair<String, Int>> =
        agrupar(livros, Agrupamento.GENERO)
            .filter { it.nome != Agrupamento.GENERO.vazio }
            .map { it.nome to it.livros.size }

    /**
     * Pastas de "Criar pastas por gênero": só os [porLivro] primeiros gêneros de
     * cada livro contam (os primeiros são os mais relevantes nas fontes; os
     * demais costumam ser classificações muito específicas). Devolve nome → ISBNs.
     */
    fun pastasPorGenero(livros: List<Livro>, porLivro: Int = 2): List<Pair<String, List<String>>> =
        agrupar(livros.map { it.copy(generos = it.generos.take(porLivro)) }, Agrupamento.GENERO)
            .filter { it.nome != Agrupamento.GENERO.vazio }
            .map { g -> g.nome to g.livros.map { it.isbn } }

    fun temGenero(livro: Livro, genero: String): Boolean {
        val alvo = normalizar(genero)
        return livro.generos.any { normalizar(it) == alvo }
    }

    /**
     * Completa [atual] com o que veio das fontes, sem tocar no que o usuário já
     * tem (status, avaliação, anotações e campos preenchidos).
     */
    fun completar(atual: Livro, novo: Livro): Livro = atual.copy(
        autor = if (atual.autor == "Autor desconhecido") novo.autor else atual.autor,
        editora = atual.editora ?: novo.editora,
        ano = atual.ano ?: novo.ano,
        paginas = atual.paginas ?: novo.paginas,
        generos = atual.generos.ifEmpty { novo.generos },
        capaUrl = atual.capaUrl ?: novo.capaUrl,
        sinopse = atual.sinopse ?: novo.sinopse,
    )
}

/** Formulário de edição dos dados do livro, com validação. */
data class FormLivro(
    val titulo: String = "",
    val autor: String = "",
    val editora: String = "",
    val ano: String = "",
    val paginas: String = "",
    val generos: List<String> = emptyList(),
    val capaUrl: String = "",
    val sinopse: String = "",
) {
    val erroTitulo: String? get() = if (titulo.isBlank()) "Informe o título" else null
    val erroAno: String?
        get() = ano.trim().takeIf { it.isNotEmpty() }?.let { a ->
            val n = a.toIntOrNull()
            if (n == null || n !in 1000..2100) "Ano inválido" else null
        }
    val erroPaginas: String?
        get() = paginas.trim().takeIf { it.isNotEmpty() }?.let { p ->
            val n = p.toIntOrNull()
            if (n == null || n !in 1..20000) "Número inválido" else null
        }
    val erroCapa: String?
        get() = capaUrl.trim().takeIf { it.isNotEmpty() }?.let { u ->
            if (u.startsWith("https://") || u.startsWith("http://")) null else "Use um endereço http(s)"
        }
    val valido: Boolean get() = listOf(erroTitulo, erroAno, erroPaginas, erroCapa).all { it == null }

    /** Acrescenta um gênero (ignora vazio e repetido). */
    fun comGenero(g: String): FormLivro {
        val novo = g.trim()
        if (novo.isEmpty() || generos.any { Organizacao.normalizar(it) == Organizacao.normalizar(novo) }) return this
        return copy(generos = generos + novo)
    }

    fun aplicarEm(livro: Livro): Livro = livro.copy(
        titulo = titulo.trim(),
        autor = autor.trim().ifEmpty { "Autor desconhecido" },
        editora = editora.trim().ifEmpty { null },
        ano = ano.trim().toIntOrNull(),
        paginas = paginas.trim().toIntOrNull(),
        generos = generos,
        capaUrl = capaUrl.trim().ifEmpty { null },
        sinopse = sinopse.trim().ifEmpty { null },
    )

    companion object {
        fun de(livro: Livro) = FormLivro(
            titulo = livro.titulo,
            autor = livro.autor.takeUnless { it == "Autor desconhecido" }.orEmpty(),
            editora = livro.editora.orEmpty(),
            ano = livro.ano?.toString().orEmpty(),
            paginas = livro.paginas?.toString().orEmpty(),
            generos = livro.generos,
            capaUrl = livro.capaUrl.orEmpty(),
            sinopse = livro.sinopse.orEmpty(),
        )
    }
}
