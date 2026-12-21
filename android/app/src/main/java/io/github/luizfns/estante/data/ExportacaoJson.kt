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
 * A importação também aceita o antigo barcodes.json (uma lista de livros).
 */
object ExportacaoJson {
    private const val VERSAO = 1

    fun exportar(livros: List<Livro>): String {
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
            )
        }
        return JSONObject()
            .put("versao", VERSAO)
            .put("exportado_em", iso(System.currentTimeMillis()))
            .put("livros", arr)
            .toString(2)
    }

    fun importar(texto: String): List<Livro> {
        val t = texto.trim()
        val arr = if (t.startsWith("[")) JSONArray(t) else JSONObject(t).getJSONArray("livros")
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::paraLivro) }
    }

    private fun paraLivro(o: JSONObject): Livro? {
        val isbn = o.optString("isbn").takeIf(String::isNotBlank) ?: return null
        val generos = o.optJSONArray("generos")
        val status = runCatching { StatusLeitura.valueOf(o.optString("status")) }
            .getOrDefault(StatusLeitura.LIDO)
        val adicionado = data(o.texto("adicionado_em")) ?: System.currentTimeMillis()
        return Livro(
            isbn = isbn,
            titulo = o.texto("titulo") ?: "Título não encontrado",
            autor = o.texto("autor") ?: "Autor desconhecido",
            editora = o.texto("editora"),
            ano = o.inteiro("ano"),
            paginas = o.inteiro("paginas"),
            generos = (0 until (generos?.length() ?: 0)).map { generos!!.getString(it) }.take(5),
            capaUrl = o.texto("capa_url") ?: o.texto("capa"),
            sinopse = o.texto("sinopse"),
            status = status,
            avaliacao = o.inteiro("avaliacao")?.takeIf { it in 1..5 },
            notas = o.texto("notas"),
            adicionadoEm = adicionado,
            lidoEm = data(o.texto("lido_em")) ?: if (status == StatusLeitura.LIDO) adicionado else null,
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
