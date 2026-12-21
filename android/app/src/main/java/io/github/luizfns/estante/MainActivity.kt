package io.github.luizfns.estante

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.Lembretes
import io.github.luizfns.estante.ui.EstanteNavHost
import io.github.luizfns.estante.ui.theme.EstanteTheme
import io.github.luizfns.estante.ui.theme.deveSerEscuro

class MainActivity : ComponentActivity() {
    /** Livro a abrir quando o app é aberto pela notificação da Leitura Coletiva. */
    private val abrirLivro = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Lembretes.EXTRA_ABRIR_LIVRO)?.let { abrirLivro.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) abrirLivro.value = intent.getStringExtra(Lembretes.EXTRA_ABRIR_LIVRO)
        enableEdgeToEdge()
        val preferencias = (application as EstanteApp).preferencias
        setContent {
            val tema by preferencias.tema.collectAsStateWithLifecycle()
            val modo by preferencias.modoEscuro.collectAsStateWithLifecycle()
            val escuro = deveSerEscuro(modo)
            // Ícones da barra de status acompanham o modo escolhido no app, não só o do sistema.
            DisposableEffect(escuro) {
                val estilo = if (escuro) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = estilo)
                onDispose {}
            }
            val livroNotificacao by abrirLivro.collectAsStateWithLifecycle()
            EstanteTheme(tema, modo) {
                EstanteNavHost(abrirLivro = livroNotificacao, aoAbrirLivro = { abrirLivro.value = null })
            }
        }
    }
}
