package io.github.luizfns.estante.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Utilitários HTTP/JSON das fontes de livros e de capas. */
internal object Http {
    fun abrir(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("User-Agent", "MyGrimoire (Android)")
    }

    /** null em 404 (não encontrado); exceção em falha de rede ou erro HTTP (ex.: cota esgotada). */
    fun getJson(url: String): JSONObject? {
        val con = abrir(url)
        try {
            if (con.responseCode == 404) return null
            if (con.responseCode !in 200..299) throw IOException("HTTP ${con.responseCode}")
            return JSONObject(con.inputStream.bufferedReader().use { it.readText() })
        } finally {
            con.disconnect()
        }
    }

    /** true se a URL existe (200 ou redirecionamento), sem baixar o corpo. */
    fun existe(url: String): Boolean {
        val con = abrir(url).apply {
            requestMethod = "HEAD"
            instanceFollowRedirects = false
        }
        try {
            return con.responseCode == 200 || con.responseCode == 302
        } finally {
            con.disconnect()
        }
    }

    /**
     * true se a URL entrega uma imagem de capa de verdade: resposta 200, tipo
     * imagem (content-type image) e pelo menos 50×70 px. Descarta o GIF de 1 px e as miniaturas de
     * "sem imagem" que algumas bases devolvem no lugar da capa.
     */
    fun imagemValida(url: String): Boolean = baixarImagem(url) != null

    /** Baixa a imagem da capa com as mesmas regras de [imagemValida]; null se não servir. */
    fun baixarImagem(url: String): ByteArray? = runCatching {
        val con = abrir(https(url)).apply { instanceFollowRedirects = true }
        try {
            if (con.responseCode != 200) return@runCatching null
            if (con.contentType?.startsWith("image/") != true) return@runCatching null
            val bytes = con.inputStream.use { it.readBytes() }
            val opcoes = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opcoes)
            bytes.takeIf { opcoes.outWidth >= 50 && opcoes.outHeight >= 70 }
        } finally {
            con.disconnect()
        }
    }.getOrNull()

    fun codificar(texto: String): String = URLEncoder.encode(texto, "UTF-8")
}

internal fun JSONObject.texto(k: String): String? =
    if (isNull(k)) null else optString(k).trim().takeIf(String::isNotBlank)

internal fun JSONArray.strings(): List<String> =
    (0 until length()).mapNotNull { optString(it).trim().takeIf(String::isNotBlank) }

internal fun JSONArray.nomes(): List<String> =
    (0 until length()).mapNotNull { optJSONObject(it)?.texto("name") }

/** Parâmetro &key= do Google Books quando o usuário configurou uma chave. */
internal fun parametroChaveGoogle(chave: String?): String =
    chave?.trim()?.takeIf(String::isNotEmpty)?.let { "&key=${Http.codificar(it)}" } ?: ""

/**
 * O Android bloqueia http sem criptografia: toda URL de capa passa para https.
 * Tira também o "edge=curl" (canto dobrado) das miniaturas do Google Books.
 */
fun https(url: String): String =
    url.trim().replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://").replace("&edge=curl", "")

/** Miniatura do Google Books em https, ou null. */
internal fun JSONObject.capaGoogle(): String? =
    optJSONObject("imageLinks")?.let { it.texto("thumbnail") ?: it.texto("smallThumbnail") }?.let(::https)
