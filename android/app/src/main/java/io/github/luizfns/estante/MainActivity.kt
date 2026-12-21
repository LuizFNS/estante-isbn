package io.github.luizfns.estante

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.luizfns.estante.ui.EstanteNavHost
import io.github.luizfns.estante.ui.theme.EstanteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EstanteTheme { EstanteNavHost() }
        }
    }
}
