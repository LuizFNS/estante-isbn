package io.github.luizfns.estante.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.luizfns.estante.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Release(
    val versao: String,
    val notas: String,
    val urlApk: String,
    val tamanho: Long,
    val pagina: String,
)

/** Atualização pelo próprio app a partir das releases do GitHub. */
class Atualizador(private val context: Context) {

    val versaoInstalada: String = BuildConfig.VERSION_NAME
    val paginaDoProjeto = "https://github.com/${BuildConfig.REPOSITORIO}"

    /** Última release publicada com um APK anexado, ou null se não houver. */
    suspend fun ultimaRelease(): Release? = withContext(Dispatchers.IO) {
        val con = abrir("https://api.github.com/repos/${BuildConfig.REPOSITORIO}/releases/latest")
        con.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (con.responseCode == 404) return@withContext null
            if (con.responseCode !in 200..299) throw IOException("GitHub respondeu ${con.responseCode}")
            val o = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
            val assets = o.optJSONArray("assets")
            val apk = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk") } ?: return@withContext null
            Release(
                versao = o.optString("tag_name").removePrefix("v"),
                notas = o.optString("body"),
                urlApk = apk.getString("browser_download_url"),
                tamanho = apk.optLong("size"),
                pagina = o.optString("html_url"),
            )
        } finally {
            con.disconnect()
        }
    }

    fun eMaisNova(release: Release) = compararVersoes(release.versao, versaoInstalada) > 0

    /** Baixa o APK para o cache do app, informando o progresso de 0 a 1. */
    suspend fun baixar(release: Release, progresso: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val pasta = File(context.cacheDir, "atualizacoes").apply { mkdirs() }
        pasta.listFiles()?.forEach { it.delete() }
        val destino = File(pasta, "estante-isbn-${release.versao}.apk")
        val con = abrir(release.urlApk)
        try {
            if (con.responseCode !in 200..299) throw IOException("Download falhou (${con.responseCode})")
            val total = con.contentLengthLong.takeIf { it > 0 } ?: release.tamanho
            con.inputStream.use { entrada ->
                destino.outputStream().use { saida ->
                    val buffer = ByteArray(64 * 1024)
                    var lidos = 0L
                    while (true) {
                        val n = entrada.read(buffer)
                        if (n < 0) break
                        saida.write(buffer, 0, n)
                        lidos += n
                        if (total > 0) progresso((lidos.toFloat() / total).coerceAtMost(1f))
                    }
                }
            }
        } finally {
            con.disconnect()
        }
        destino
    }

    /** No Android 8+ o usuário precisa liberar a instalação de apps para este app. */
    fun podeInstalar(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun intentPermissao(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    fun intentInstalar(apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.arquivos", apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun abrir(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 30_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "EstanteISBN/${BuildConfig.VERSION_NAME} (Android)")
    }

    companion object {
        /** Compara "1.10.0" com "1.9.2" numericamente; sufixos como "-beta" são ignorados. */
        fun compararVersoes(a: String, b: String): Int {
            fun partes(v: String) = v.removePrefix("v").substringBefore('-').split('.')
                .map { it.toIntOrNull() ?: 0 }
            val pa = partes(a)
            val pb = partes(b)
            for (i in 0 until maxOf(pa.size, pb.size)) {
                val c = (pa.getOrElse(i) { 0 }).compareTo(pb.getOrElse(i) { 0 })
                if (c != 0) return c
            }
            return 0
        }
    }
}
