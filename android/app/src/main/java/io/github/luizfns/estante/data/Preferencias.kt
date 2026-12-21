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

    private val _fontesCapa = MutableStateFlow(lerFontesCapa())
    val fontesCapa: StateFlow<Set<FonteCapa>> = _fontesCapa.asStateFlow()

    private val _chaveGoogle = MutableStateFlow(prefs.getString(CHAVE_GOOGLE, "").orEmpty())
    /** Chave opcional da API do Google Books (evita o limite diário do acesso anônimo). */
    val chaveGoogle: StateFlow<String> = _chaveGoogle.asStateFlow()

    private val _verificarAoAbrir = MutableStateFlow(prefs.getBoolean(VERIFICAR, true))
    val verificarAoAbrir: StateFlow<Boolean> = _verificarAoAbrir.asStateFlow()

    private fun lerFontes(): Set<Fonte> {
        val salvas = prefs.getStringSet(FONTES, null) ?: return Fonte.entries.toSet()
        return salvas.mapNotNull { runCatching { Fonte.valueOf(it) }.getOrNull() }.toSet()
    }

    private fun lerFontesCapa(): Set<FonteCapa> {
        val salvas = prefs.getStringSet(FONTES_CAPA, null) ?: return FonteCapa.entries.toSet()
        return salvas.mapNotNull { runCatching { FonteCapa.valueOf(it) }.getOrNull() }.toSet()
    }

    fun ativarFonteCapa(fonte: FonteCapa, ativa: Boolean) {
        val novas = if (ativa) _fontesCapa.value + fonte else _fontesCapa.value - fonte
        prefs.edit().putStringSet(FONTES_CAPA, novas.map { it.name }.toSet()).apply()
        _fontesCapa.value = novas
    }

    fun definirChaveGoogle(chave: String) {
        prefs.edit().putString(CHAVE_GOOGLE, chave.trim()).apply()
        _chaveGoogle.value = chave.trim()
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
        const val FONTES_CAPA = "fontes_capa"
        const val CHAVE_GOOGLE = "chave_google_books"
        const val VERIFICAR = "verificar_atualizacao"
    }
}
