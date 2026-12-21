package io.github.luizfns.estante.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * As alterações são feitas coluna a coluna (UPDATE ... SET status = ...), nunca
 * regravando o livro inteiro: assim uma tela com dados antigos não apaga o que
 * outra acabou de salvar.
 */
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

    @Query("SELECT isbn FROM livros")
    suspend fun isbns(): List<String>

    /** Devolve -1 quando o ISBN já existe. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserir(livro: Livro): Long

    @Query("UPDATE livros SET status = :status, lido_em = :lidoEm WHERE isbn = :isbn")
    suspend fun definirStatus(isbn: String, status: String, lidoEm: Long?)

    @Query("UPDATE livros SET avaliacao = :nota WHERE isbn = :isbn")
    suspend fun definirAvaliacao(isbn: String, nota: Int?)

    @Query("UPDATE livros SET notas = :notas WHERE isbn = :isbn")
    suspend fun definirNotas(isbn: String, notas: String?)

    /** Dados bibliográficos (edição manual ou "completar pelas fontes"). */
    @Query(
        """UPDATE livros SET titulo = :titulo, autor = :autor, editora = :editora, ano = :ano,
           paginas = :paginas, generos = :generos, capa_url = :capaUrl, sinopse = :sinopse
           WHERE isbn = :isbn"""
    )
    suspend fun definirDados(
        isbn: String,
        titulo: String,
        autor: String,
        editora: String?,
        ano: Int?,
        paginas: Int?,
        generos: List<String>,
        capaUrl: String?,
        sinopse: String?,
    )

    @Query("UPDATE livros SET lc = :lc, lc_data = :data, lc_nome = :nome, lc_lembrete = :lembrete WHERE isbn = :isbn")
    suspend fun definirLc(isbn: String, lc: Boolean, data: Long?, nome: String?, lembrete: Boolean)

    /** LCs com lembrete marcado para o futuro (para reagendar). */
    @Query("SELECT * FROM livros WHERE lc = 1 AND lc_lembrete = 1 AND lc_data > :agora")
    suspend fun lembretesFuturos(agora: Long): List<Livro>

    @Query("UPDATE livros SET capa_url = :capa WHERE isbn = :isbn")
    suspend fun definirCapa(isbn: String, capa: String?)

    @Delete
    suspend fun remover(livro: Livro)
}
