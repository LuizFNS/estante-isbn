package io.github.luizfns.estante.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LivroDao {
    @Query("SELECT * FROM livros ORDER BY adicionado_em DESC")
    fun observarTodos(): Flow<List<Livro>>

    @Query("SELECT * FROM livros WHERE isbn = :isbn")
    fun observar(isbn: String): Flow<Livro?>

    @Query("SELECT * FROM livros WHERE isbn = :isbn")
    suspend fun obter(isbn: String): Livro?

    @Query("SELECT * FROM livros ORDER BY adicionado_em DESC")
    suspend fun todos(): List<Livro>

    /** Devolve -1 quando o ISBN já existe. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserir(livro: Livro): Long

    @Update
    suspend fun atualizar(livro: Livro)

    @Delete
    suspend fun remover(livro: Livro)
}
