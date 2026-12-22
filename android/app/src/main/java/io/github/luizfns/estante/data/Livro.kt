package io.github.luizfns.estante.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** [frase] é usada na imagem de compartilhamento ("Terminei de ler" + título). */
enum class StatusLeitura(val rotulo: String, val frase: String) {
    QUERO_LER("Quero ler", "Entrou na minha lista"),
    LENDO("Lendo", "Comecei a ler"),
    LIDO("Lido", "Terminei de ler"),
    PAUSADO("Pausado", "Dei uma pausa em"),
    ABANDONADO("Abandonado", "Abandonei"),
}

/** Mesmas colunas da tabela `livros` do scanner desktop (desktop/banco.py). */
@Entity(tableName = "livros", indices = [Index("status"), Index("autor")])
data class Livro(
    @PrimaryKey val isbn: String,
    val titulo: String,
    val autor: String,
    val editora: String? = null,
    val ano: Int? = null,
    val paginas: Int? = null,
    val generos: List<String> = emptyList(),
    @ColumnInfo(name = "capa_url") val capaUrl: String? = null,
    val sinopse: String? = null,
    val status: StatusLeitura = StatusLeitura.LIDO,
    val avaliacao: Int? = null,
    val notas: String? = null,
    @ColumnInfo(name = "adicionado_em") val adicionadoEm: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "lido_em") val lidoEm: Long? = null,
    /** Tag de Leitura Coletiva (v1.5). */
    @ColumnInfo(defaultValue = "0") val lc: Boolean = false,
    /** Data/hora do encontro da LC, em milissegundos. */
    @ColumnInfo(name = "lc_data") val lcData: Long? = null,
    /** Nome do grupo ou observação da LC. */
    @ColumnInfo(name = "lc_nome") val lcNome: String? = null,
    /** Avisar com notificação quando chegar [lcData]. */
    @ColumnInfo(name = "lc_lembrete", defaultValue = "0") val lcLembrete: Boolean = false,
    /** Uso interno (v1.8): a capa foi conferida e a miniatura está salva no aparelho. */
    @ColumnInfo(name = "tem_capa", defaultValue = "0") val temCapa: Boolean = false,
    /** Caminho da miniatura da capa no aparelho (não vai para o backup). */
    @ColumnInfo(name = "capa_local") val capaLocal: String? = null,
    /** Última busca automática de capa; [CAPA_NUNCA_BUSCAR] = o usuário removeu a capa. */
    @ColumnInfo(name = "capa_verificada_em") val capaVerificadaEm: Long? = null,
    /** Página em que a leitura parou (v1.9). */
    @ColumnInfo(name = "pagina_atual") val paginaAtual: Int? = null,
    /** Percentual lido, de 0 a 100 (v1.9). Calculado pela página quando o livro tem o total de páginas. */
    val progresso: Int? = null,
) {
    /** O que a tela deve mostrar: a miniatura local, se houver, senão o endereço da capa. */
    val imagemCapa: String? get() = capaLocal ?: capaUrl

    /** Percentual para exibir: o gravado ou, se faltar, o calculado pela página. */
    val percentualLido: Int?
        get() = progresso ?: percentual(paginaAtual, paginas)

    companion object {
        const val CAPA_NUNCA_BUSCAR = Long.MAX_VALUE

        /** Percentual (0–100) da página [pagina] num livro de [total] páginas. */
        fun percentual(pagina: Int?, total: Int?): Int? {
            if (pagina == null || total == null || total <= 0) return null
            return (pagina.coerceIn(0, total) * 100 / total)
        }
    }
}
