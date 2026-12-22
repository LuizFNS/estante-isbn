package io.github.luizfns.estante

import android.app.Application
import io.github.luizfns.estante.data.Atualizador
import io.github.luizfns.estante.data.BuscaCapa
import io.github.luizfns.estante.data.EstanteDatabase
import io.github.luizfns.estante.data.Lembretes
import io.github.luizfns.estante.data.Miniaturas
import io.github.luizfns.estante.data.LivroApi
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Preferencias

class EstanteApp : Application() {
    val preferencias: Preferencias by lazy { Preferencias(this) }
    val atualizador: Atualizador by lazy { Atualizador(this) }
    val lembretes: Lembretes by lazy { Lembretes(this) }

    override fun onCreate() {
        super.onCreate()
        Lembretes.criarCanal(this)
    }
    val repositorio: LivroRepository by lazy {
        LivroRepository(
            EstanteDatabase.criar(this),
            LivroApi(
                fontesAtivas = { preferencias.fontes.value },
                chaveGoogle = { preferencias.chaveGoogle.value },
                buscaCapa = BuscaCapa(
                    ativas = { preferencias.fontesCapa.value },
                    chaveGoogle = { preferencias.chaveGoogle.value },
                ),
            ),
            lembretes = lembretes,
            miniaturas = Miniaturas(java.io.File(filesDir, "capas")),
        )
    }
}
