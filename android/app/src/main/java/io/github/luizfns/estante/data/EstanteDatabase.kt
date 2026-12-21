package io.github.luizfns.estante.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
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

@Database(entities = [Livro::class], version = 1, exportSchema = true)
@TypeConverters(Conversores::class)
abstract class EstanteDatabase : RoomDatabase() {
    abstract fun livroDao(): LivroDao

    companion object {
        fun criar(context: Context): EstanteDatabase =
            Room.databaseBuilder(context, EstanteDatabase::class.java, "biblioteca.db").build()
    }
}
