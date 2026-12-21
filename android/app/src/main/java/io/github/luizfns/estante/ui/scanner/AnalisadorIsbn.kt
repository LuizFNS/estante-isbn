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
 * Lê EAN-13 dos quadros da câmera e só confirma um ISBN depois de vê-lo em
 * [LEITURAS_PARA_CONFIRMAR] quadros seguidos (mesma ideia do scanner desktop),
 * o que evita leituras falsas.
 */
class AnalisadorIsbn(
    private val aoConfirmar: (String) -> Unit,
    private val aoDetectar: (Boolean) -> Unit = {},
) : ImageAnalysis.Analyzer {

    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13).build()
    )
    private var candidato: String? = null
    private var vezes = 0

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
                when {
                    isbn == null -> { candidato = null; vezes = 0 }
                    isbn == candidato -> {
                        vezes++
                        if (vezes == LEITURAS_PARA_CONFIRMAR) aoConfirmar(isbn)
                    }
                    else -> { candidato = isbn; vezes = 1 }
                }
            }
            .addOnCompleteListener { imagem.close() }
    }

    fun fechar() = scanner.close()

    companion object {
        const val LEITURAS_PARA_CONFIRMAR = 3
    }
}
