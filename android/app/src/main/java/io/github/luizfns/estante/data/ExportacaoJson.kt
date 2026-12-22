package io.github.luizfns.estante.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Formato de troca entre o app e o scanner desktop:
 * { "versao": 1, "exportado_em": "...", "livros": [ {isbn, titulo, autor, ...} ] }
 * Desde a v1.3 o app também grava "pastas": [ {nome, isbns: [...]} ] (o desktop ignora).
 * A importação também aceita o antigo barcodes.json (uma lista de livros).
 */
object ExportacaoJson {
    private const val VERSAO = 1

    data class Importacao(val livros: List<Livro>, val pastas: Map<String, List<String>>)

    fun exportar(livros: List<Livro>, pastas: Map<String, List<String>> = emptyMap()): String {
        val arr = JSONArray()
        livros.forEach { l ->
            arr.put(
                JSONObject()
                    .put("isbn", l.isbn)
                    .put("titulo", l.titulo)
                    .put("autor", l.autor)
                    .put("editora", l.editora ?: JSONObject.NULL)
                    .put("ano", l.ano ?: JSONObject.NULL)
                    .put("paginas", l.paginas ?: JSONObject.NULL)
                    .put("generos", JSONArray(l.generos))
                    .put("capa_url", l.capaUrl ?: JSONObject.NULL)
                    .put("sinopse", l.sinopse ?: JSONObject.NULL)
                    .put("status", l.status.name)
                    .put("avaliacao", l.avaliacao ?: JSONObject.NULL)
                    .put("notas", l.notas ?: JSONObject.NULL)
                    .put("adicionado_em", iso(l.adicionadoEm))
                    .put("lido_em", l.lidoEm?.let(::iso) ?: JSONObject.NULL)
                    .apply {
                        // Progresso (v1.9); o desktop ignora
                        l.paginaAtual?.let { put("pagina_atual", it) }
                        l.progresso?.let { put("progresso", it) }
                        // Leitura Coletiva (v1.5); o desktop ignora
                        if (l.lc) put(
                            "lc",
                            JSONObject()
                                .put("data", l.lcData?.let(::iso) ?: JSONObject.NULL)
                                .put("nome", l.lcNome ?: JSONObject.NULL)
                                .put("lembrete", l.lcLembrete),
                        )
                    }
            )
        }
        val raiz = JSONObject()
            .put("versao", VERSAO)
            .put("exportado_em", iso(System.currentTimeMillis()))
            .put("livros", arr)
        if (pastas.isNotEmpty()) {
            val p = JSONArray()
            pastas.forEach { (nome, isbns) -> p.put(JSONObject().put("nome", nome).put("isbns", JSONArray(isbns))) }
            raiz.put("pastas", p)
        }
        return raiz.toString(2)
    }

    fun importar(texto: String): List<Livro> = ler(texto).livros

    fun ler(texto: String): Importacao {
        val t = texto.trim()
        if (t.startsWith("[")) return Importacao(livros(JSONArray(t)), emptyMap())
        val raiz = JSONObject(t)
        val pastas = LinkedHashMap<String, List<String>>()
        raiz.optJSONArray("pastas")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val nome = o.texto("nome") ?: continue
                pastas[nome] = o.optJSONArray("isbns")?.let { a ->
                    (0 until a.length()).mapNotNull { a.optString(it).takeIf(String::isNotBlank) }
                }.orEmpty()
            }
        }
        return Importacao(livros(raiz.getJSONArray("livros")), pastas)
    }

    private fun livros(arr: JSONArray): List<Livro> =
        (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::paraLivro) }

    private fun paraLivro(o: JSONObject): Livro? {
        val isbn = o.optString("isbn").takeIf(String::isNotBlank) ?: return null
        val generos = o.optJSONArray("generos")
        val status = runCatching { StatusLeitura.valueOf(o.optString("status")) }
            .getOrDefault(StatusLeitura.LIDO)
        val adicionado = data(o.texto("adicionado_em")) ?: System.currentTimeMillis()
        val lc = o.optJSONObject("lc")
        return Livro(
            isbn = isbn,
            titulo = o.texto("titulo") ?: "Título não encontrado",
            autor = o.texto("autor") ?: "Autor desconhecido",
            editora = o.texto("editora"),
            ano = o.inteiro("ano"),
            paginas = o.inteiro("paginas"),
            generos = (0 until (generos?.length() ?: 0)).mapNotNull { generos!!.optString(it).takeIf(String::isNotBlank) },
            capaUrl = o.texto("capa_url") ?: o.texto("capa"),
            sinopse = o.texto("sinopse"),
            status = status,
            avaliacao = o.inteiro("avaliacao")?.takeIf { it in 1..5 },
            notas = o.texto("notas"),
            adicionadoEm = adicionado,
            lidoEm = data(o.texto("lido_em")) ?: if (status == StatusLeitura.LIDO) adicionado else null,
            lc = lc != null,
            lcData = lc?.let { data(it.texto("data")) },
            lcNome = lc?.texto("nome"),
            lcLembrete = lc?.optBoolean("lembrete") ?: false,
            paginaAtual = o.inteiro("pagina_atual")?.takeIf { it >= 0 },
            progresso = o.inteiro("progresso")?.takeIf { it in 0..100 },
        )
    }

    private fun JSONObject.texto(k: String): String? =
        if (isNull(k)) null else optString(k).takeIf(String::isNotBlank)

    private fun JSONObject.inteiro(k: String): Int? =
        if (isNull(k) || !has(k)) null else optInt(k, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }

    private fun iso(millis: Long): String =
        Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    private fun data(texto: String?): Long? = texto?.let {
        runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull()
    }
}
