package io.github.luizfns.estante.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class StatusLeitura(val rotulo: String) {
    QUERO_LER("Quero ler"),
    LENDO("Lendo"),
    LIDO("Lido"),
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
)
