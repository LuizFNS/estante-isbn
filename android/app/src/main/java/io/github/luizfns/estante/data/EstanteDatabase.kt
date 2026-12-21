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
        val arr = JSONArray(texto)
        return List(arr.length()) { arr.getString(it) }
    }
}

@Database(entities = [Livro::class], version = 2, exportSchema = true)
@TypeConverters(Conversores::class)
abstract class EstanteDatabase : RoomDatabase() {
    abstract fun livroDao(): LivroDao

    companion object {
        fun criar(context: Context): EstanteDatabase =
            Room.databaseBuilder(context, EstanteDatabase::class.java, "biblioteca.db")
                .addMigrations(MIGRACAO_1_2)
                .build()

        /** v1.1: coluna de sinopse. */
        val MIGRACAO_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE livros ADD COLUMN sinopse TEXT")
            }
        }
    }
}
