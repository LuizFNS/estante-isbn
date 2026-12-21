package io.github.luizfns.estante.ui.compartilhar

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import io.github.luizfns.estante.data.Livro
import kotlin.math.min
import kotlin.random.Random

enum class Formato(val rotulo: String, val largura: Int, val altura: Int) {
    STORY("Story", 1080, 1920),
    RETRATO("Feed 4:5", 1080, 1350),
    QUADRADO("Post 1:1", 1080, 1080),
}

enum class ModoImagem(val rotulo: String) { STATUS("Status"), NOTA("Anotação") }

/** Fundos da imagem: cores dos temas do app, mais "Noite" e a capa desfocada. */
enum class Fundo(
    val rotulo: String,
    val cores: IntArray,
    val destaque: Int,
    val cartaoEscuro: Boolean = false,
) {
    CEREJEIRA("Cerejeira", intArrayOf(0xFFFFC6D9.toInt(), 0xFFFFE4EC.toInt(), 0xFFF7B2C8.toInt()), 0xFFB4386B.toInt()),
    PESSEGO("Pêssego", intArrayOf(0xFFFFC9A8.toInt(), 0xFFFFE3D2.toInt(), 0xFFFFB38A.toInt()), 0xFFB5562D.toInt()),
    NATUREZA("Natureza", intArrayOf(0xFFC3E6B4.toInt(), 0xFFE2F1D8.toInt(), 0xFF9FCF8E.toInt()), 0xFF3F6B3A.toInt()),
    INSTAGRAM(
        "Instagram",
        intArrayOf(0xFF833AB4.toInt(), 0xFFC13584.toInt(), 0xFFE1306C.toInt(), 0xFFF56040.toInt(), 0xFFFCAF45.toInt()),
        0xFFC13584.toInt(),
    ),
    PAPEL("Papel", intArrayOf(0xFFF5E8DC.toInt(), 0xFFFBF7F2.toInt(), 0xFFE9CDB5.toInt()), 0xFF6B3F1F.toInt()),
    NOITE("Noite", intArrayOf(0xFF1B1F3B.toInt(), 0xFF2D2654.toInt(), 0xFF0F1226.toInt()), 0xFFFFC86B.toInt(), cartaoEscuro = true),
    CAPA("Capa", intArrayOf(0xFF3A2A30.toInt(), 0xFF1C1216.toInt()), 0xFFFFC86B.toInt(), cartaoEscuro = true),
}

data class ConfigImagem(
    val modo: ModoImagem = ModoImagem.STATUS,
    val fundo: Fundo = Fundo.CEREJEIRA,
    val formato: Formato = Formato.STORY,
    /** Frase do status ("Terminei de ler") ou o trecho da anotação. */
    val texto: String = "",
    /** Avaliação escrita (modo Status): fica logo abaixo das estrelas. */
    val avaliacao: String = "",
    val mostrarCapa: Boolean = true,
    val mostrarEstrelas: Boolean = true,
    val mostrarAutor: Boolean = true,
)

/**
 * Desenha a imagem com android.graphics (não depende de uma tela aberta):
 * fundo em degradê com bolhas de luz, um cartão translúcido com a capa,
 * o texto e a assinatura do app.
 */
object GeradorImagem {

    fun gerar(livro: Livro, capa: Bitmap?, c: ConfigImagem): Bitmap {
        val w = c.formato.largura
        val h = c.formato.altura
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        desenharFundo(cv, w, h, c.fundo, capa, livro.isbn.hashCode())

        val escuro = c.fundo.cartaoEscuro
        val corTexto = if (escuro) Color.WHITE else 0xFF2B1A20.toInt()
        val corSuave = if (escuro) 0xCCFFFFFF.toInt() else 0xB32B1A20.toInt()

        // ---- cartão ----
        val margem = 72f
        val compacto = c.formato != Formato.STORY
        val cartao = RectF(margem, if (compacto) 64f else 220f, w - margem, h - (if (compacto) 120f else 300f))
        val sombra = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x40000000
            maskFilter = BlurMaskFilter(40f, BlurMaskFilter.Blur.NORMAL)
        }
        cv.drawRoundRect(RectF(cartao).apply { offset(0f, 16f) }, 56f, 56f, sombra)
        cv.drawRoundRect(cartao, 56f, 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (escuro) 0x8C10121F.toInt() else 0xE6FFFFFF.toInt()
        })

        val interno = RectF(cartao.left + 64f, cartao.top + 64f, cartao.right - 64f, cartao.bottom - 56f)
        var y = interno.top

        // ---- capa ----
        if (c.mostrarCapa) {
            val alturaCapa = when (c.formato) {
                Formato.STORY -> if (c.modo == ModoImagem.NOTA) 420f else 600f
                Formato.RETRATO -> 340f
                Formato.QUADRADO -> 250f
            }
            val larguraCapa = alturaCapa * 2f / 3f
            val r = RectF(w / 2f - larguraCapa / 2, y, w / 2f + larguraCapa / 2, y + alturaCapa)
            desenharCapa(cv, r, capa, livro.titulo, c.fundo.destaque)
            y = r.bottom + if (compacto) 36f else 56f
        }

        val largura = interno.width().toInt()
        val espacoTexto = interno.bottom - y - 70f
        when (c.modo) {
            ModoImagem.STATUS -> {
                // frase do status em versalete espaçado
                val frase = c.texto.ifBlank { livro.status.frase }.uppercase()
                y += desenharTexto(cv, frase, interno.left, y, largura, sans(34f, c.fundo.destaque, true, 0.18f), 2)
                y += 20f
                val titulo = serif(if (compacto) 64f else 80f, corTexto, Typeface.BOLD)
                y += desenharAjustado(cv, livro.titulo, interno.left, y, largura, titulo, 3, espacoTexto * 0.55f)
                if (c.mostrarAutor) {
                    y += 14f
                    y += desenharTexto(cv, livro.autor, interno.left, y, largura, sans(38f, corSuave), 2)
                }
                if (c.mostrarEstrelas && livro.avaliacao != null) {
                    y += 24f
                    y += desenharTexto(
                        cv, "★".repeat(livro.avaliacao) + "☆".repeat(5 - livro.avaliacao),
                        interno.left, y, largura, sans(64f, 0xFFF2A900.toInt()), 1,
                    )
                }
                // avaliação escrita, sempre abaixo das estrelas
                val avaliacao = c.avaliacao.trim()
                if (avaliacao.isNotEmpty()) {
                    y += if (compacto) 20f else 32f
                    val resto = interno.bottom - y - 40f
                    if (resto > 60f) {
                        desenharAjustado(
                            cv, "“$avaliacao”", interno.left, y, largura,
                            serif(if (compacto) 40f else 48f, corTexto, Typeface.ITALIC), if (compacto) 3 else 5, resto,
                        )
                    }
                }
            }
            ModoImagem.NOTA -> {
                val aspas = serif(200f, c.fundo.destaque, Typeface.BOLD)
                cv.drawText("“", w / 2f - aspas.measureText("“") / 2, y + 150f, aspas)
                y += 120f
                val nota = c.texto.ifBlank { livro.notas.orEmpty() }.ifBlank { "Escreva um trecho ou uma impressão sobre o livro." }
                val corpo = serif(if (compacto) 48f else 60f, corTexto, Typeface.ITALIC)
                y += desenharAjustado(cv, nota, interno.left, y, largura, corpo, if (compacto) 7 else 10, espacoTexto - 220f)
                y += 36f
                y += desenharTexto(cv, "— ${livro.titulo}", interno.left, y, largura, serif(40f, corTexto, Typeface.BOLD), 2)
                if (c.mostrarAutor) desenharTexto(cv, livro.autor, interno.left, y + 8f, largura, sans(34f, corSuave), 1)
            }
        }

        // ---- assinatura ----
        val assinatura = sans(30f, if (escuro || c.fundo == Fundo.INSTAGRAM) 0xE6FFFFFF.toInt() else 0x992B1A20.toInt(), true, 0.12f)
        val marca = "✦  MYGRIMOIRE  ✦"
        cv.drawText(marca, w / 2f - assinatura.measureText(marca) / 2, h - (if (compacto) 52f else 150f), assinatura)
        return bmp
    }

    // ---------- fundo ----------

    private fun desenharFundo(cv: Canvas, w: Int, h: Int, fundo: Fundo, capa: Bitmap?, semente: Int) {
        if (fundo == Fundo.CAPA && capa != null) {
            // "desfoque" barato: reduz a capa para poucos pixels e amplia com filtro
            val mini = Bitmap.createScaledBitmap(capa, 12, 18, true)
            val escala = maxOf(w / 12f, h / 18f)
            val dw = (12 * escala).toInt()
            val dh = (18 * escala).toInt()
            cv.drawBitmap(mini, null, Rect((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            cv.drawColor(0x73000000)
        } else {
            val p = Paint().apply {
                shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), fundo.cores, null, Shader.TileMode.CLAMP)
            }
            cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        }
        // bolhas de luz suaves, sempre iguais para o mesmo livro
        val rnd = Random(semente)
        repeat(7) {
            val cx = rnd.nextFloat() * w
            val cy = rnd.nextFloat() * h
            val raio = (0.12f + rnd.nextFloat() * 0.22f) * w
            cv.drawCircle(cx, cy, raio, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, raio, 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
            })
        }
        if (fundo == Fundo.CEREJEIRA) desenharPetalas(cv, w, h, rnd)
    }

    /** Pétalas de cerejeira caindo nas bordas. */
    private fun desenharPetalas(cv: Canvas, w: Int, h: Int, rnd: Random) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(14) {
            val borda = rnd.nextBoolean()
            val x = if (borda) rnd.nextFloat() * 160f else w - rnd.nextFloat() * 160f
            val y = rnd.nextFloat() * h
            val tam = 22f + rnd.nextFloat() * 26f
            p.color = if (rnd.nextBoolean()) 0xCCFFFFFF.toInt() else 0xB3F48FB1.toInt()
            cv.save()
            cv.rotate(rnd.nextFloat() * 360f, x, y)
            val petala = Path().apply {
                moveTo(x, y - tam)
                quadTo(x + tam * 0.8f, y, x, y + tam)
                quadTo(x - tam * 0.8f, y, x, y - tam)
            }
            cv.drawPath(petala, p)
            cv.restore()
        }
    }

    private fun desenharCapa(cv: Canvas, r: RectF, capa: Bitmap?, titulo: String, destaque: Int) {
        val sombra = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66000000
            maskFilter = BlurMaskFilter(28f, BlurMaskFilter.Blur.NORMAL)
        }
        cv.drawRoundRect(RectF(r).apply { offset(0f, 18f) }, 20f, 20f, sombra)
        cv.save()
        cv.clipPath(Path().apply { addRoundRect(r, 20f, 20f, Path.Direction.CW) })
        if (capa != null) {
            // recorte "centerCrop"
            val proporcao = r.width() / r.height()
            val (cw, ch) = capa.width.toFloat() to capa.height.toFloat()
            val src = if (cw / ch > proporcao) {
                val nw = ch * proporcao
                Rect(((cw - nw) / 2).toInt(), 0, ((cw + nw) / 2).toInt(), ch.toInt())
            } else {
                val nh = cw / proporcao
                Rect(0, ((ch - nh) / 2).toInt(), cw.toInt(), ((ch + nh) / 2).toInt())
            }
            cv.drawBitmap(capa, src, r, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        } else {
            cv.drawRect(r, Paint().apply {
                shader = LinearGradient(r.left, r.top, r.right, r.bottom, destaque, 0xFF2B1A20.toInt(), Shader.TileMode.CLAMP)
            })
            val t = serif(min(r.width() / 7f, 44f), Color.WHITE, Typeface.BOLD)
            val l = layout(titulo, t, (r.width() - 48f).toInt(), 5)
            cv.save()
            cv.translate(r.left + 24f, r.centerY() - l.height / 2f)
            l.draw(cv)
            cv.restore()
        }
        cv.restore()
    }

    // ---------- texto ----------

    private fun serif(tam: Float, cor: Int, estilo: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, estilo)
        textSize = tam
        color = cor
    }

    private fun sans(tam: Float, cor: Int, negrito: Boolean = false, espaco: Float = 0f) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, if (negrito) Typeface.BOLD else Typeface.NORMAL)
            textSize = tam
            color = cor
            letterSpacing = espaco
        }

    private fun layout(texto: String, p: TextPaint, largura: Int, linhas: Int): StaticLayout =
        StaticLayout.Builder.obtain(texto, 0, texto.length, p, largura.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.12f)
            .setMaxLines(linhas)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

    /** Desenha centralizado e devolve a altura usada. */
    private fun desenharTexto(cv: Canvas, texto: String, x: Float, y: Float, largura: Int, p: TextPaint, linhas: Int): Float {
        val l = layout(texto, p, largura, linhas)
        cv.save()
        cv.translate(x, y)
        l.draw(cv)
        cv.restore()
        return l.height.toFloat()
    }

    /** Diminui a fonte até o texto caber em [alturaMax] (mínimo de 60% do tamanho). */
    private fun desenharAjustado(
        cv: Canvas, texto: String, x: Float, y: Float, largura: Int, p: TextPaint, linhas: Int, alturaMax: Float,
    ): Float {
        val inicial = p.textSize
        while (p.textSize > inicial * 0.6f) {
            val l = layout(texto, p, largura, linhas)
            if (l.height <= alturaMax && (l.lineCount < linhas || l.getEllipsisCount(linhas - 1) == 0)) break
            p.textSize -= 4f
        }
        return desenharTexto(cv, texto, x, y, largura, p, linhas)
    }
}
