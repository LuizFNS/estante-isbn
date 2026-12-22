package io.github.luizfns.estante.ui.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.Atualizador
import io.github.luizfns.estante.data.Fonte
import io.github.luizfns.estante.data.FonteCapa
import io.github.luizfns.estante.data.ModoEscuro
import io.github.luizfns.estante.data.Tema
import io.github.luizfns.estante.data.Preferencias
import io.github.luizfns.estante.data.Release
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface EstadoAtualizacao {
    data object Ocioso : EstadoAtualizacao
    data object Verificando : EstadoAtualizacao
    data object EmDia : EstadoAtualizacao
    data class Disponivel(val release: Release) : EstadoAtualizacao
    data class Baixando(val release: Release, val progresso: Float) : EstadoAtualizacao
    data class Baixado(val release: Release, val apk: File) : EstadoAtualizacao
    data class Erro(val mensagem: String) : EstadoAtualizacao
}

/** Fica no escopo da Activity: a verificação ao abrir o app e a aba Ajustes compartilham o estado. */
class AjustesViewModel(
    private val preferencias: Preferencias,
    val atualizador: Atualizador,
) : ViewModel() {

    val fontes: StateFlow<Set<Fonte>> = preferencias.fontes
    val verificarAoAbrir: StateFlow<Boolean> = preferencias.verificarAoAbrir
    val fontesCapa: StateFlow<Set<FonteCapa>> = preferencias.fontesCapa
    val chaveGoogle: StateFlow<String> = preferencias.chaveGoogle

    val tema: StateFlow<Tema> = preferencias.tema
    val modoEscuro: StateFlow<ModoEscuro> = preferencias.modoEscuro

    val statusAutomatico: StateFlow<io.github.luizfns.estante.data.StatusLeitura?> = preferencias.statusAutomatico
    val recentes: StateFlow<Int> = preferencias.recentes
    fun definirStatusAutomatico(s: io.github.luizfns.estante.data.StatusLeitura?) = preferencias.definirStatusAutomatico(s)
    fun definirRecentes(n: Int) = preferencias.definirRecentes(n)
    val lcPrimeiro: StateFlow<Boolean> = preferencias.lcPrimeiro
    fun definirLcPrimeiro(v: Boolean) = preferencias.definirLcPrimeiro(v)

    fun definirTema(t: Tema) = preferencias.definirTema(t)

    val layoutClassico: StateFlow<Boolean> = preferencias.layoutClassico

    /**
     * Troca o layout e leva junto o tema de cada um, para o clássico voltar
     * exatamente como era: Grimório ↔ Cerejeira. Outro tema escolhido fica como está.
     */
    fun definirLayoutClassico(classico: Boolean) {
        preferencias.definirLayoutClassico(classico)
        val tema = preferencias.tema.value
        if (classico && tema == Tema.GRIMORIO) preferencias.definirTema(Tema.CEREJEIRA)
        if (!classico && tema == Tema.CEREJEIRA) preferencias.definirTema(Tema.GRIMORIO)
    }
    fun definirModoEscuro(m: ModoEscuro) = preferencias.definirModoEscuro(m)

    fun ativarFonteCapa(fonte: FonteCapa, ativa: Boolean) = preferencias.ativarFonteCapa(fonte, ativa)

    fun definirChaveGoogle(chave: String) = preferencias.definirChaveGoogle(chave)

    private val _estado = MutableStateFlow<EstadoAtualizacao>(EstadoAtualizacao.Ocioso)
    val estado: StateFlow<EstadoAtualizacao> = _estado.asStateFlow()

    private var tarefa: Job? = null
    private var verificouAoAbrir = false

    fun ativarFonte(fonte: Fonte, ativa: Boolean) = preferencias.ativarFonte(fonte, ativa)

    fun definirVerificarAoAbrir(valor: Boolean) = preferencias.definirVerificarAoAbrir(valor)

    /** Chamado quando o app abre: verifica em silêncio, uma vez, se o ajuste estiver ligado. */
    fun verificarAoAbrirSeAtivo() {
        if (verificouAoAbrir || !verificarAoAbrir.value) return
        verificouAoAbrir = true
        verificar(silencioso = true)
    }

    fun verificar(silencioso: Boolean = false) {
        if (tarefa?.isActive == true) return
        tarefa = viewModelScope.launch {
            if (!silencioso) _estado.value = EstadoAtualizacao.Verificando
            _estado.value = try {
                val release = atualizador.ultimaRelease()
                when {
                    release != null && atualizador.eMaisNova(release) -> EstadoAtualizacao.Disponivel(release)
                    silencioso -> EstadoAtualizacao.Ocioso
                    else -> EstadoAtualizacao.EmDia
                }
            } catch (e: Exception) {
                if (silencioso) EstadoAtualizacao.Ocioso
                else EstadoAtualizacao.Erro("Não foi possível consultar as releases: ${e.message}")
            }
        }
    }

    fun baixar() {
        val release = when (val e = _estado.value) {
            is EstadoAtualizacao.Disponivel -> e.release
            else -> return
        }
        tarefa = viewModelScope.launch {
            _estado.value = EstadoAtualizacao.Baixando(release, 0f)
            _estado.value = try {
                val apk = atualizador.baixar(release) { p ->
                    _estado.value = EstadoAtualizacao.Baixando(release, p)
                }
                EstadoAtualizacao.Baixado(release, apk)
            } catch (e: Exception) {
                EstadoAtualizacao.Erro("Falha no download: ${e.message}")
            }
        }
    }
}
