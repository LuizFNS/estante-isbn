package io.github.luizfns.estante.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Paletas do app (as cores ficam em ui/theme/Temas.kt). */
enum class Tema(val rotulo: String, val descricao: String) {
    GRIMORIO("Grimório", "Noite índigo e dourado; pergaminho no modo claro"),
    CEREJEIRA("Cerejeira", "Rosa sakura e tons de casca"),
    PESSEGO("Pêssego", "Pêssego, coral e mel"),
    NATUREZA("Natureza", "Verde folha e madeira"),
    INSTAGRAM("Instagram", "Degradê roxo, magenta e laranja"),
    CLASSICO("Clássico", "Couro e papel envelhecido"),
    SISTEMA("Do sistema", "Cores do papel de parede (Android 12+)"),
}

enum class ModoEscuro(val rotulo: String) {
    SISTEMA("Automático"),
    CLARO("Claro"),
    ESCURO("Escuro"),
}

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

    private val _tema = MutableStateFlow(lerEnum(TEMA, Tema.GRIMORIO))
    val tema: StateFlow<Tema> = _tema.asStateFlow()

    private val _modoEscuro = MutableStateFlow(lerEnum(MODO_ESCURO, ModoEscuro.SISTEMA))
    val modoEscuro: StateFlow<ModoEscuro> = _modoEscuro.asStateFlow()

    private val _statusAutomatico = MutableStateFlow(
        prefs.getString(STATUS_AUTO, null)?.let { n -> StatusLeitura.entries.firstOrNull { it.name == n } }
    )
    /** Escaneamento rápido: livros encontrados entram direto com este status (null = perguntar). */
    val statusAutomatico: StateFlow<StatusLeitura?> = _statusAutomatico.asStateFlow()

    private val _recentes = MutableStateFlow(prefs.getInt(RECENTES, 10))
    /** Quantos livros escaneados ficam na lista abaixo da câmera. */
    val recentes: StateFlow<Int> = _recentes.asStateFlow()

    private val _lcPrimeiro = MutableStateFlow(prefs.getBoolean(LC_PRIMEIRO, true))
    /** Leituras coletivas sem data ou de hoje em diante aparecem no topo da estante. */
    val lcPrimeiro: StateFlow<Boolean> = _lcPrimeiro.asStateFlow()

    private val _layoutClassico = MutableStateFlow(prefs.getBoolean(LAYOUT_CLASSICO, false))
    /** true = telas da v1.8 (cabeçalho em degradê, botão Adicionar, aba Escanear), sem mudanças. */
    val layoutClassico: StateFlow<Boolean> = _layoutClassico.asStateFlow()

    fun definirLayoutClassico(valor: Boolean) {
        prefs.edit().putBoolean(LAYOUT_CLASSICO, valor).apply()
        _layoutClassico.value = valor
    }

    fun definirLcPrimeiro(valor: Boolean) {
        prefs.edit().putBoolean(LC_PRIMEIRO, valor).apply()
        _lcPrimeiro.value = valor
    }

    fun definirStatusAutomatico(status: StatusLeitura?) {
        prefs.edit().putString(STATUS_AUTO, status?.name).apply()
        _statusAutomatico.value = status
    }

    fun definirRecentes(n: Int) {
        prefs.edit().putInt(RECENTES, n).apply()
        _recentes.value = n
    }

    /** Último estilo usado na imagem de compartilhamento (nome do enum). */
    var estiloCompartilhar: String?
        get() = prefs.getString(ESTILO_COMPARTILHAR, null)
        set(v) = prefs.edit().putString(ESTILO_COMPARTILHAR, v).apply()

    private inline fun <reified E : Enum<E>> lerEnum(chave: String, padrao: E): E =
        prefs.getString(chave, null)?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: padrao

    fun definirTema(tema: Tema) {
        prefs.edit().putString(TEMA, tema.name).apply()
        _tema.value = tema
    }

    fun definirModoEscuro(modo: ModoEscuro) {
        prefs.edit().putString(MODO_ESCURO, modo.name).apply()
        _modoEscuro.value = modo
    }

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
        const val TEMA = "tema"
        const val MODO_ESCURO = "modo_escuro"
        const val STATUS_AUTO = "status_automatico"
        const val RECENTES = "recentes_scanner"
        const val ESTILO_COMPARTILHAR = "estilo_compartilhar"
        const val LC_PRIMEIRO = "lc_primeiro"
        const val LAYOUT_CLASSICO = "layout_classico"
    }
}
