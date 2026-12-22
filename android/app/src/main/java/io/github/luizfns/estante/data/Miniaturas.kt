package io.github.luizfns.estante.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * Miniaturas das capas salvas no aparelho (files/capas), para a estante abrir
 * rápido e funcionar sem internet. Cada arquivo leva a hora no nome: assim o
 * cache de imagens nunca mostra a capa antiga depois de uma troca.
 */
class Miniaturas(private val pasta: File) {

    /** Grava a miniatura e devolve o caminho, ou null se a imagem não puder ser lida. */
    fun salvar(isbn: String, bytes: ByteArray): String? {
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, limites)
        if (limites.outWidth <= 0 || limites.outHeight <= 0) return null
        var amostra = 1
        while (limites.outHeight / (amostra * 2) >= ALTURA) amostra *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = amostra })
            ?: return null
        val final = if (bmp.height > ALTURA) {
            Bitmap.createScaledBitmap(bmp, bmp.width * ALTURA / bmp.height, ALTURA, true).also { if (it !== bmp) bmp.recycle() }
        } else bmp
        pasta.mkdirs()
        apagar(isbn)
        val arquivo = File(pasta, "${prefixo(isbn)}${System.currentTimeMillis()}.jpg")
        arquivo.outputStream().use { final.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        final.recycle()
        return arquivo.absolutePath
    }

    fun apagar(isbn: String) {
        val p = prefixo(isbn)
        pasta.listFiles { f -> f.name.startsWith(p) }?.forEach { it.delete() }
    }

    private fun prefixo(isbn: String) = isbn.replace(Regex("[^A-Za-z0-9]"), "_") + "-"

    companion object {
        /** Altura máxima da miniatura em pixels (nítida na grade e na tela do livro). */
        const val ALTURA = 480
    }
}
