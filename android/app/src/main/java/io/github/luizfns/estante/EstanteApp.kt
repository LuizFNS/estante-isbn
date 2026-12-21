package io.github.luizfns.estante

import android.app.Application
import io.github.luizfns.estante.data.EstanteDatabase
import io.github.luizfns.estante.data.LivroApi
import io.github.luizfns.estante.data.LivroRepository

class EstanteApp : Application() {
    val repositorio: LivroRepository by lazy {
        LivroRepository(EstanteDatabase.criar(this).livroDao(), LivroApi())
    }
}
