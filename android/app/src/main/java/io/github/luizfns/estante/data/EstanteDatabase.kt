package io.github.luizfns.estante.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray

class Conversores {
    // Gêneros ficam como texto JSON, igual ao banco do desktop.
    @TypeConverter
    fun deLista(lista: List<String>): String = JSONArray(lista).toString()

    @TypeConverter
    fun paraLista(texto: String?): List<String> {
        if (texto.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(texto) }.getOrNull() ?: return listOf(texto)
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
    }
}

@Database(entities = [Livro::class, Pasta::class, LivroPasta::class], version = 6, exportSchema = true)
@TypeConverters(Conversores::class)
abstract class EstanteDatabase : RoomDatabase() {
    abstract fun livroDao(): LivroDao
    abstract fun pastaDao(): PastaDao

    companion object {
        fun criar(context: Context): EstanteDatabase =
            Room.databaseBuilder(context, EstanteDatabase::class.java, "biblioteca.db")
                .addMigrations(MIGRACAO_1_2, MIGRACAO_2_3, MIGRACAO_3_4, MIGRACAO_4_5, MIGRACAO_5_6)
                .build()

        /** v1.1: coluna de sinopse. */
        val MIGRACAO_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE livros ADD COLUMN sinopse TEXT")
            }
        }

        /** v1.3: pastas. O SQL é o mesmo do schema gerado pelo Room (schemas/.../3.json). */
        val MIGRACAO_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pastas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`nome` TEXT NOT NULL, `criada_em` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_pastas_nome` ON `pastas` (`nome`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `livro_pasta` (`pasta_id` INTEGER NOT NULL, `isbn` TEXT NOT NULL, " +
                        "PRIMARY KEY(`pasta_id`, `isbn`), " +
                        "FOREIGN KEY(`pasta_id`) REFERENCES `pastas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`isbn`) REFERENCES `livros`(`isbn`) ON UPDATE CASCADE ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_livro_pasta_isbn` ON `livro_pasta` (`isbn`)")
            }
        }

        /** v1.5: tag de Leitura Coletiva. */
        val MIGRACAO_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE livros ADD COLUMN `lc` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE livros ADD COLUMN `lc_data` INTEGER")
                db.execSQL("ALTER TABLE livros ADD COLUMN `lc_nome` TEXT")
                db.execSQL("ALTER TABLE livros ADD COLUMN `lc_lembrete` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v1.8: tag interna de capa, miniatura local e data da última busca de capa. */
        val MIGRACAO_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE livros ADD COLUMN `tem_capa` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE livros ADD COLUMN `capa_local` TEXT")
                db.execSQL("ALTER TABLE livros ADD COLUMN `capa_verificada_em` INTEGER")
            }
        }

        /** v1.9: progresso da leitura (página atual e percentual). */
        val MIGRACAO_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE livros ADD COLUMN `pagina_atual` INTEGER")
                db.execSQL("ALTER TABLE livros ADD COLUMN `progresso` INTEGER")
            }
        }
    }
}
