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
/** Valor de [Livro.CAPA_NUNCA_BUSCAR] (Long.MAX_VALUE) para usar dentro do SQL. */
private const val NUNCA = "9223372036854775807"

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
           paginas = :paginas, generos = :generos, sinopse = :sinopse,
           tem_capa = CASE WHEN capa_url IS :capaUrl THEN tem_capa ELSE 0 END,
           capa_local = CASE WHEN capa_url IS :capaUrl THEN capa_local ELSE NULL END,
           capa_verificada_em = CASE WHEN capa_url IS :capaUrl THEN capa_verificada_em ELSE NULL END,
           capa_url = :capaUrl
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

    @Query("UPDATE livros SET pagina_atual = :pagina, progresso = :progresso WHERE isbn = :isbn")
    suspend fun definirProgresso(isbn: String, pagina: Int?, progresso: Int?)

    @Query("UPDATE livros SET lc = :lc, lc_data = :data, lc_nome = :nome, lc_lembrete = :lembrete WHERE isbn = :isbn")
    suspend fun definirLc(isbn: String, lc: Boolean, data: Long?, nome: String?, lembrete: Boolean)

    /** LCs com lembrete marcado para o futuro (para reagendar). */
    @Query("SELECT * FROM livros WHERE lc = 1 AND lc_lembrete = 1 AND lc_data > :agora")
    suspend fun lembretesFuturos(agora: Long): List<Livro>

    /**
     * Grava a capa e a tag interna. No SQLite, o lado direito de cada SET usa os
     * valores antigos da linha. Por isso, trocar o endereço da capa em definirDados
     * zera a tag e a miniatura.
     */
    @Query(
        """UPDATE livros SET capa_url = :capa, tem_capa = :temCapa, capa_local = :local,
           capa_verificada_em = :verificadaEm WHERE isbn = :isbn"""
    )
    suspend fun definirCapa(isbn: String, capa: String?, temCapa: Boolean, local: String?, verificadaEm: Long?)

    /** Contador dos livros sem a tag de capa (fora os que o usuário deixou sem capa de propósito). */
    @Query("SELECT COUNT(*) FROM livros WHERE tem_capa = 0 AND (capa_verificada_em IS NULL OR capa_verificada_em != $NUNCA)")
    fun contarSemCapa(): Flow<Int>

    @Query("SELECT * FROM livros WHERE tem_capa = 0 AND (capa_verificada_em IS NULL OR capa_verificada_em != $NUNCA)")
    suspend fun semCapa(): List<Livro>

    @Delete
    suspend fun remover(livro: Livro)
}
