package io.github.luizfns.estante.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ajustes do app guardados em SharedPreferences. */
class Preferencias(context: Context) {
    private val prefs = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    private val _fontes = MutableStateFlow(lerFontes())
    val fontes: StateFlow<Set<Fonte>> = _fontes.asStateFlow()

    private val _verificarAoAbrir = MutableStateFlow(prefs.getBoolean(VERIFICAR, true))
    val verificarAoAbrir: StateFlow<Boolean> = _verificarAoAbrir.asStateFlow()

    private fun lerFontes(): Set<Fonte> {
        val salvas = prefs.getStringSet(FONTES, null) ?: return Fonte.entries.toSet()
        return salvas.mapNotNull { runCatching { Fonte.valueOf(it) }.getOrNull() }.toSet()
    }

    fun ativarFonte(fonte: Fonte, ativa: Boolean) {
        val novas = if (ativa) _fontes.value + fonte else _fontes.value - fonte
        prefs.edit().putStringSet(FONTES, novas.map { it.name }.toSet()).apply()
        _fontes.value = novas
    }

    fun definirVerificarAoAbrir(valor: Boolean) {
        prefs.edit().putBoolean(VERIFICAR, valor).apply()
        _verificarAoAbrir.value = valor
    }

    private companion object {
        const val FONTES = "fontes"
        const val VERIFICAR = "verificar_atualizacao"
    }
}
