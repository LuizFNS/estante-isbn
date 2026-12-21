package io.github.luizfns.estante.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import io.github.luizfns.estante.data.Agrupamento
import io.github.luizfns.estante.data.Grupo
import io.github.luizfns.estante.ui.adicionar.BuscaNomeScreen
import io.github.luizfns.estante.ui.adicionar.NovoLivroScreen
import io.github.luizfns.estante.ui.compartilhar.CompartilharScreen
import io.github.luizfns.estante.ui.editar.EditarLivroScreen
import io.github.luizfns.estante.ui.pasta.PastaScreen
import io.github.luizfns.estante.ui.pasta.PastaViewModel
import io.github.luizfns.estante.ui.ajustes.AjustesScreen
import io.github.luizfns.estante.ui.ajustes.AjustesViewModel
import io.github.luizfns.estante.ui.ajustes.EstadoAtualizacao
import io.github.luizfns.estante.ui.biblioteca.BibliotecaScreen
import io.github.luizfns.estante.ui.detalhe.DetalheScreen
import io.github.luizfns.estante.ui.estatisticas.EstatisticasScreen
import io.github.luizfns.estante.ui.scanner.ScannerScreen

private enum class Aba(val rota: String, val rotulo: String, val icone: ImageVector) {
    BIBLIOTECA("biblioteca", "Estante", Icons.AutoMirrored.Filled.MenuBook),
    SCANNER("scanner", "Escanear", Icons.Filled.QrCodeScanner),
    ESTATISTICAS("estatisticas", "Estatísticas", Icons.Filled.BarChart),
    AJUSTES("ajustes", "Ajustes", Icons.Filled.Settings),
}

@Composable
fun EstanteNavHost(abrirLivro: String? = null, aoAbrirLivro: () -> Unit = {}) {
    val nav = rememberNavController()
    // vindo da notificação da Leitura Coletiva
    LaunchedEffect(abrirLivro) {
        abrirLivro?.let { nav.navigate("livro/${Uri.encode(it)}"); aoAbrirLivro() }
    }
    val entrada by nav.currentBackStackEntryAsState()
    val rotaAtual = entrada?.destination?.route

    // Criado fora do NavHost: fica no escopo da Activity e é compartilhado com a aba Ajustes.
    val ajustes: AjustesViewModel = viewModel(factory = Fabricas.todas)
    val atualizacao by ajustes.estado.collectAsStateWithLifecycle()
    val temAtualizacao = atualizacao is EstadoAtualizacao.Disponivel || atualizacao is EstadoAtualizacao.Baixado
    LaunchedEffect(Unit) { ajustes.verificarAoAbrirSeAtivo() }

    Scaffold(
        bottomBar = {
            if (Aba.entries.any { it.rota == rotaAtual }) {
                NavigationBar {
                    Aba.entries.forEach { aba ->
                        NavigationBarItem(
                            selected = rotaAtual == aba.rota,
                            onClick = { nav.irParaAba(aba.rota) },
                            icon = {
                                if (aba == Aba.AJUSTES && temAtualizacao) {
                                    BadgedBox(badge = { Badge() }) { Icon(aba.icone, "Atualização disponível") }
                                } else {
                                    Icon(aba.icone, null)
                                }
                            },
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
                    abrirLivro = { nav.navigate("livro/${Uri.encode(it)}") },
                    abrirScanner = { nav.irParaAba(Aba.SCANNER.rota) },
                    abrirPasta = { nav.navigate(rotaPasta(it)) },
                    buscarPorNome = { nav.navigate("buscar") },
                    novoLivro = { nav.navigate(rotaNovo(null, null)) },
                )
            }
            composable(Aba.SCANNER.rota) {
                ScannerScreen(
                    vm = viewModel(factory = Fabricas.todas),
                    abrirLivro = { nav.navigate("livro/${Uri.encode(it)}") },
                    buscarPorNome = { nav.navigate("buscar") },
                    novoLivro = { isbn, titulo -> nav.navigate(rotaNovo(isbn, titulo)) },
                )
            }
            composable("buscar") { entrada ->
                BuscaNomeScreen(
                    vm = viewModel(factory = Fabricas.todas),
                    voltar = { nav.voltarDe(entrada) },
                    cadastrarManual = { titulo -> nav.navigate(rotaNovo(null, titulo)) },
                )
            }
            composable(
                "novo?isbn={isbn}&titulo={titulo}",
                arguments = listOf(
                    navArgument("isbn") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("titulo") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entrada ->
                NovoLivroScreen(
                    vm = viewModel(factory = Fabricas.todas),
                    voltar = { nav.voltarDe(entrada) },
                    aoSalvar = { id ->
                        // troca o formulário pela tela do livro recém-criado
                        nav.navigate("livro/${Uri.encode(id)}") { popUpTo(entrada.destination.id) { inclusive = true } }
                    },
                )
            }
            composable(
                "livro/{isbn}/compartilhar?modo={modo}",
                arguments = listOf(
                    navArgument("isbn") { type = NavType.StringType },
                    navArgument("modo") { type = NavType.StringType; defaultValue = "STATUS" },
                ),
            ) { entrada ->
                CompartilharScreen(vm = viewModel(factory = Fabricas.todas), voltar = { nav.voltarDe(entrada) })
            }
            composable(Aba.ESTATISTICAS.rota) {
                EstatisticasScreen(vm = viewModel(factory = Fabricas.todas))
            }
            composable(Aba.AJUSTES.rota) {
                AjustesScreen(vm = ajustes)
            }
            composable(
                "livro/{isbn}",
                arguments = listOf(navArgument("isbn") { type = NavType.StringType }),
            ) { entrada ->
                DetalheScreen(
                    vm = viewModel(factory = Fabricas.todas),
                    voltar = { nav.voltarDe(entrada) },
                    editar = { nav.navigate("livro/${Uri.encode(entrada.arguments?.getString("isbn"))}/editar") },
                    abrirGrupo = { tipo, nome -> nav.navigate("pasta/${tipo.name}/${Uri.encode(nome)}") },
                    abrirPasta = { nav.navigate("pasta/${PastaViewModel.MANUAL}/$it") },
                    compartilhar = { modo ->
                        nav.navigate("livro/${Uri.encode(entrada.arguments?.getString("isbn"))}/compartilhar?modo=$modo")
                    },
                )
            }
            composable(
                "livro/{isbn}/editar",
                arguments = listOf(navArgument("isbn") { type = NavType.StringType }),
            ) { entrada ->
                EditarLivroScreen(vm = viewModel(factory = Fabricas.todas), voltar = { nav.voltarDe(entrada) })
            }
            composable(
                "pasta/{tipo}/{chave}",
                arguments = listOf(
                    navArgument("tipo") { type = NavType.StringType },
                    navArgument("chave") { type = NavType.StringType },
                ),
            ) { entrada ->
                PastaScreen(
                    vm = viewModel(factory = Fabricas.todas),
                    voltar = { nav.voltarDe(entrada) },
                    abrirLivro = { nav.navigate("livro/${Uri.encode(it)}") },
                )
            }
        }
    }
}

private fun rotaNovo(isbn: String?, titulo: String?): String =
    "novo?isbn=${Uri.encode(isbn.orEmpty())}&titulo=${Uri.encode(titulo.orEmpty())}"

private fun rotaPasta(g: Grupo): String = when {
    g.pastaId != null -> "pasta/${PastaViewModel.MANUAL}/${g.pastaId}"
    else -> "pasta/${(g.agrupamento ?: Agrupamento.GENERO).name}/${Uri.encode(g.nome)}"
}

/**
 * Volta só se a tela ainda for a atual. Antes, dois toques rápidos em "voltar"
 * (ou voltar + o retorno automático depois de remover um livro) tiravam também
 * a aba Estante da pilha e o app ficava numa tela em branco, sem barra inferior.
 */
private fun NavHostController.voltarDe(entrada: NavBackStackEntry) {
    if (entrada.lifecycle.currentState == Lifecycle.State.RESUMED) popBackStack()
}

private fun NavHostController.irParaAba(rota: String) = navigate(rota) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
