package io.github.luizfns.estante

import android.app.Application
import io.github.luizfns.estante.data.Atualizador
import io.github.luizfns.estante.data.EstanteDatabase
import io.github.luizfns.estante.data.LivroApi
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Preferencias

class EstanteApp : Application() {
    val preferencias: Preferencias by lazy { Preferencias(this) }
    val atualizador: Atualizador by lazy { Atualizador(this) }
    val repositorio: LivroRepository by lazy {
        LivroRepository(
            EstanteDatabase.criar(this).livroDao(),
            LivroApi { preferencias.fontes.value },
        )
    }
}
