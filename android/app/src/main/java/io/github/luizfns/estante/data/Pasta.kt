package io.github.luizfns.estante.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Pasta criada pelo usuário para organizar a estante (ex.: "Fantasia", "Emprestados"). */
@Entity(tableName = "pastas", indices = [Index(value = ["nome"], unique = true)])
data class Pasta(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    @ColumnInfo(name = "criada_em") val criadaEm: Long = System.currentTimeMillis(),
)

/** Um livro pode estar em várias pastas. */
@Entity(
    tableName = "livro_pasta",
    primaryKeys = ["pasta_id", "isbn"],
    foreignKeys = [
        ForeignKey(
            entity = Pasta::class, parentColumns = ["id"], childColumns = ["pasta_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Livro::class, parentColumns = ["isbn"], childColumns = ["isbn"],
            onDelete = ForeignKey.CASCADE, onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("isbn")],
)
data class LivroPasta(
    @ColumnInfo(name = "pasta_id") val pastaId: Long,
    val isbn: String,
)
