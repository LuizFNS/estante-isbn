package io.github.luizfns.estante.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PastaDao {
    @Query("SELECT * FROM pastas ORDER BY nome COLLATE NOCASE")
    fun observarPastas(): Flow<List<Pasta>>

    @Query("SELECT * FROM livro_pasta")
    fun observarVinculos(): Flow<List<LivroPasta>>

    @Query("SELECT * FROM pastas ORDER BY nome COLLATE NOCASE")
    suspend fun pastas(): List<Pasta>

    @Query("SELECT * FROM livro_pasta")
    suspend fun vinculos(): List<LivroPasta>

    @Query("SELECT * FROM pastas WHERE nome = :nome COLLATE NOCASE LIMIT 1")
    suspend fun porNome(nome: String): Pasta?

    /** Devolve -1 se já existir uma pasta com o mesmo nome. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserir(pasta: Pasta): Long

    @Query("UPDATE pastas SET nome = :nome WHERE id = :id")
    suspend fun renomear(id: Long, nome: String)

    @Query("DELETE FROM livro_pasta WHERE pasta_id = :id")
    suspend fun esvaziar(id: Long)

    @Query("DELETE FROM pastas WHERE id = :id")
    suspend fun remover(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun vincular(vinculos: List<LivroPasta>)

    @Query("DELETE FROM livro_pasta WHERE pasta_id = :pastaId AND isbn IN (:isbns)")
    suspend fun desvincular(pastaId: Long, isbns: List<String>)

    @Query("DELETE FROM livro_pasta WHERE isbn = :isbn")
    suspend fun desvincularLivro(isbn: String)
}
