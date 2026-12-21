package io.github.luizfns.estante.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.luizfns.estante.ui.biblioteca.BibliotecaScreen
import io.github.luizfns.estante.ui.detalhe.DetalheScreen
import io.github.luizfns.estante.ui.estatisticas.EstatisticasScreen
import io.github.luizfns.estante.ui.scanner.ScannerScreen

private enum class Aba(val rota: String, val rotulo: String, val icone: ImageVector) {
    BIBLIOTECA("biblioteca", "Estante", Icons.AutoMirrored.Filled.MenuBook),
    SCANNER("scanner", "Escanear", Icons.Filled.QrCodeScanner),
    ESTATISTICAS("estatisticas", "Estatísticas", Icons.Filled.BarChart),
}

@Composable
fun EstanteNavHost() {
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val rotaAtual = entrada?.destination?.route

    Scaffold(
        bottomBar = {
            if (Aba.entries.any { it.rota == rotaAtual }) {
                NavigationBar {
                    Aba.entries.forEach { aba ->
                        NavigationBarItem(
                            selected = rotaAtual == aba.rota,
                            onClick = { nav.irParaAba(aba.rota) },
                            icon = { Icon(aba.icone, null) },
                            label = { Text(aba.rotulo) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Aba.BIBLIOTECA.rota,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Aba.BIBLIOTECA.rota) {
                BibliotecaScreen(
                    vm = viewModel(factory = Fabricas.todas),
                    abrirLivro = { nav.navigate("livro/$it") },
                    abrirScanner = { nav.irParaAba(Aba.SCANNER.rota) },
                )
            }
            composable(Aba.SCANNER.rota) {
                ScannerScreen(
                    vm = viewModel(factory = Fabricas.todas),
                    abrirLivro = { nav.navigate("livro/$it") },
                )
            }
            composable(Aba.ESTATISTICAS.rota) {
                EstatisticasScreen(vm = viewModel(factory = Fabricas.todas))
            }
            composable(
                "livro/{isbn}",
                arguments = listOf(navArgument("isbn") { type = NavType.StringType }),
            ) {
                DetalheScreen(vm = viewModel(factory = Fabricas.todas), voltar = { nav.popBackStack() })
            }
        }
    }
}

private fun NavHostController.irParaAba(rota: String) = navigate(rota) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
