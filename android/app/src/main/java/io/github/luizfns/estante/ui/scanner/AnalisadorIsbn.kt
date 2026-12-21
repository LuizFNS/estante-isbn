package io.github.luizfns.estante.ui.scanner

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import io.github.luizfns.estante.util.Isbn

/**
 * Só confirma um ISBN depois de vê-lo em [leiturasParaConfirmar] quadros
 * seguidos (mesma ideia do scanner desktop), o que evita leituras falsas.
 *
 * Enquanto o código continua na frente da câmera, ele é confirmado de novo a
 * cada [leiturasParaConfirmar] quadros. Antes a confirmação acontecia uma vez
 * só: se o resultado do livro anterior ainda estava na tela, a leitura era
 * descartada e o livro seguinte nunca era lido sem tirar e pôr de volta.
 */
class ConfirmadorLeitura(private val leiturasParaConfirmar: Int = 3) {
    private var candidato: String? = null
    private var vezes = 0

    /** Recebe o ISBN visto no quadro (ou null) e devolve o ISBN confirmado, se houver. */
    fun quadro(isbn: String?): String? {
        if (isbn == null) {
            candidato = null
            vezes = 0
            return null
        }
        if (isbn != candidato) {
            candidato = isbn
            vezes = 0
        }
        vezes++
        if (vezes < leiturasParaConfirmar) return null
        vezes = 0
        return isbn
    }
}

/** Lê EAN-13 dos quadros da câmera e repassa os ISBNs confirmados. */
class AnalisadorIsbn(
    private val aoConfirmar: (String) -> Unit,
    private val aoDetectar: (Boolean) -> Unit = {},
) : ImageAnalysis.Analyzer {

    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13).build()
    )
    private val confirmador = ConfirmadorLeitura()

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imagem: ImageProxy) {
        val media = imagem.image
        if (media == null) {
            imagem.close()
            return
        }
        val entrada = InputImage.fromMediaImage(media, imagem.imageInfo.rotationDegrees)
        scanner.process(entrada)
            .addOnSuccessListener { codigos ->
                val isbn = codigos.mapNotNull { it.rawValue }.firstOrNull(Isbn::isbn13Valido)
                aoDetectar(isbn != null)
                confirmador.quadro(isbn)?.let(aoConfirmar)
            }
            .addOnCompleteListener { imagem.close() }
    }

    fun fechar() = scanner.close()
}
