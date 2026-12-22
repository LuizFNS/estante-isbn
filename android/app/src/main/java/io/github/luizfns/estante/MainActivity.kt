package io.github.luizfns.estante

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.Lembretes
import io.github.luizfns.estante.ui.EstanteNavHost
import io.github.luizfns.estante.ui.theme.EstanteTheme
import io.github.luizfns.estante.ui.theme.deveSerEscuro

class MainActivity : ComponentActivity() {
    private fun precisaPermissaoNotificacao() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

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
        // Pede a permissão de notificação logo ao abrir (Android 13+), para os lembretes de LC.
        val pedirNotificacao = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
        if (savedInstanceState == null && precisaPermissaoNotificacao()) {
            pedirNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val tema by preferencias.tema.collectAsStateWithLifecycle()
            val modo by preferencias.modoEscuro.collectAsStateWithLifecycle()
            val layoutClassico by preferencias.layoutClassico.collectAsStateWithLifecycle()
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
            EstanteTheme(tema, modo, layoutNovo = !layoutClassico) {
                EstanteNavHost(abrirLivro = livroNotificacao, aoAbrirLivro = { abrirLivro.value = null })
            }
        }
    }
}
