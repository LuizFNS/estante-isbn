package io.github.luizfns.estante.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.StatusLeitura
import io.github.luizfns.estante.ui.componentes.BotaoMudarStatus
import io.github.luizfns.estante.ui.componentes.Capa
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.text.style.TextOverflow
import io.github.luizfns.estante.util.Isbn
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    vm: ScannerViewModel,
    abrirLivro: (String) -> Unit,
    buscarPorNome: () -> Unit,
    novoLivro: (isbn: String?, titulo: String?) -> Unit,
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val automatico by vm.statusAutomatico.collectAsStateWithLifecycle()
    val recentes by vm.recentes.collectAsStateWithLifecycle()
    var menuRapido by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var temPermissao by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val pedirPermissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        temPermissao = it
    }
    var digitar by rememberSaveable { mutableStateOf(false) }
    var lanterna by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }

    Box(Modifier.fillMaxSize()) {
        if (temPermissao) {
            VisorCamera(
                aoLer = vm::aoLer,
                aoDetectar = vm::aoDetectar,
                aoPronta = { camera = it },
            )
            MiraDeLeitura(Modifier.align(Alignment.Center))
        } else {
            SemPermissao(
                Modifier.align(Alignment.Center),
                pedir = { pedirPermissao.launch(Manifest.permission.CAMERA) },
            )
        }

        TopAppBar(
            title = { Text("Escanear livro") },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Black.copy(alpha = 0.35f),
                titleContentColor = Color.White,
                actionIconContentColor = Color.White,
            ),
            actions = {
                if (camera?.cameraInfo?.hasFlashUnit() == true) {
                    IconButton(onClick = {
                        lanterna = !lanterna
                        camera?.cameraControl?.enableTorch(lanterna)
                    }) {
                        Icon(
                            if (lanterna) Icons.Filled.FlashlightOff else Icons.Filled.FlashlightOn,
                            if (lanterna) "Desligar lanterna" else "Ligar lanterna",
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuRapido = true }) {
                        Icon(
                            if (automatico != null) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                            if (automatico != null) "Escaneamento rápido ligado" else "Escaneamento rápido desligado",
                            tint = if (automatico != null) MaterialTheme.colorScheme.inversePrimary else Color.White,
                        )
                    }
                    DropdownMenu(expanded = menuRapido, onDismissRequest = { menuRapido = false }) {
                        Text(
                            "Ao encontrar um livro",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        DropdownMenuItem(
                            text = { Text("Perguntar antes de adicionar") },
                            leadingIcon = { if (automatico == null) Icon(Icons.Filled.Check, null) },
                            onClick = { vm.definirStatusAutomatico(null); menuRapido = false },
                        )
                        StatusLeitura.entries.forEach { s ->
                            DropdownMenuItem(
                                text = { Text("Adicionar direto como \"${s.rotulo}\"") },
                                leadingIcon = { if (automatico == s) Icon(Icons.Filled.Check, null) },
                                onClick = { vm.definirStatusAutomatico(s); menuRapido = false },
                            )
                        }
                    }
                }
                IconButton(onClick = buscarPorNome) { Icon(Icons.Filled.Search, "Buscar por nome") }
                IconButton(onClick = { digitar = true }) { Icon(Icons.Filled.Keyboard, "Digitar ISBN") }
            },
        )

        val modoRapido = automatico
        if (modoRapido != null) {
            PainelRapido(
                status = modoRapido,
                estado = estado,
                recentes = recentes,
                vm = vm,
                abrirLivro = abrirLivro,
                preencher = { novoLivro(it, null) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            PainelResultado(
                estado = estado,
                vm = vm,
                abrirLivro = abrirLivro,
                buscarPorNome = buscarPorNome,
                novoLivro = novoLivro,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (digitar) {
        DialogoIsbn(
            aoConfirmar = { isbn ->
                digitar = false
                vm.buscarDigitado(isbn)
            },
            aoCancelar = { digitar = false },
        )
    }
}

@Composable
private fun VisorCamera(aoLer: (String) -> Boolean, aoDetectar: (Boolean) -> Unit, aoPronta: (Camera?) -> Unit) {
    val ctx = LocalContext.current
    val dono = LocalLifecycleOwner.current
    val haptico = LocalHapticFeedback.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val analisador = remember {
        AnalisadorIsbn(
            aoConfirmar = { isbn ->
                // vibra só quando a leitura foi aceita (a câmera confirma o mesmo código várias vezes)
                if (aoLer(isbn)) haptico.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            aoDetectar = aoDetectar,
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            aoPronta(null)
            analisador.fechar()
            executor.shutdown()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { c ->
            val previewView = PreviewView(c)
            val futuro = ProcessCameraProvider.getInstance(c)
            futuro.addListener({
                val provedor = futuro.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analise = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(executor, analisador) }
                runCatching {
                    provedor.unbindAll()
                    aoPronta(provedor.bindToLifecycle(dono, CameraSelector.DEFAULT_BACK_CAMERA, preview, analise))
                }.onFailure { aoPronta(null) }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
    )
}

@Composable
private fun MiraDeLeitura(modifier: Modifier) {
    Box(
        modifier
            .padding(bottom = 120.dp)
            .size(width = 280.dp, height = 140.dp)
            .border(BorderStroke(3.dp, Color.White.copy(alpha = 0.85f)), RoundedCornerShape(16.dp))
    )
}

@Composable
private fun SemPermissao(modifier: Modifier, pedir: () -> Unit) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Para ler o código de barras dos livros, o app precisa da câmera.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = pedir) { Text("Permitir câmera") }
        Spacer(Modifier.height(8.dp))
        Text(
            "Você também pode digitar o ISBN pelo ícone de teclado.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PainelResultado(
    estado: EstadoScanner,
    vm: ScannerViewModel,
    abrirLivro: (String) -> Unit,
    buscarPorNome: () -> Unit,
    novoLivro: (isbn: String?, titulo: String?) -> Unit,
    modifier: Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(12.dp),
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Column(
            Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            when (estado) {
                EstadoScanner.Aguardando -> {
                    Text(
                        "Aponte a câmera para o código de barras (ISBN) no verso do livro.",
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        TextButton(onClick = buscarPorNome) {
                            Icon(Icons.Filled.Search, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buscar por nome")
                        }
                        TextButton(onClick = { novoLivro(null, null) }) {
                            Icon(Icons.Filled.EditNote, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cadastrar à mão")
                        }
                    }
                }

                is EstadoScanner.Buscando -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Buscando ISBN ${estado.isbn}…")
                }

                is EstadoScanner.Encontrado -> {
                    var status by rememberSaveable(estado.livro.isbn) { mutableStateOf(StatusLeitura.LIDO) }
                    ResumoLivro(estado.livro)
                    Spacer(Modifier.height(12.dp))
                    SeletorStatus(status) { status = it }
                    Spacer(Modifier.height(12.dp))
                    Botoes(
                        "Adicionar à estante", { vm.adicionar(estado.livro, status) },
                        "Cancelar", vm::escanearOutro,
                    )
                }

                is EstadoScanner.JaNaEstante -> {
                    ResumoLivro(estado.livro)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Este livro já está na sua estante (${estado.livro.status.rotulo.lowercase()}).",
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Botoes(
                        "Ver detalhes", { abrirLivro(estado.livro.isbn) },
                        "Escanear outro", vm::escanearOutro,
                    )
                }

                is EstadoScanner.Adicionado -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Adicionado à estante", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    ResumoLivro(estado.livro)
                    Spacer(Modifier.height(12.dp))
                    Botoes(
                        "Escanear outro", vm::escanearOutro,
                        "Ver detalhes", { abrirLivro(estado.livro.isbn) },
                    )
                }

                is EstadoScanner.NaoEncontrado -> {
                    var titulo by rememberSaveable(estado.isbn) { mutableStateOf("") }
                    var autor by rememberSaveable(estado.isbn) { mutableStateOf("") }
                    var status by rememberSaveable(estado.isbn) { mutableStateOf(StatusLeitura.LIDO) }
                    Text("ISBN ${estado.isbn} não encontrado", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Preencha os dados para adicionar mesmo assim.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(titulo, { titulo = it }, label = { Text("Título") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(autor, { autor = it }, label = { Text("Autor") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    SeletorStatus(status) { status = it }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = buscarPorNome) { Text("Buscar por nome") }
                        TextButton(onClick = { novoLivro(estado.isbn, titulo.ifBlank { null }) }) { Text("Mais campos") }
                    }
                    Botoes(
                        "Adicionar", { vm.adicionarManual(estado.isbn, titulo, autor, status) },
                        "Escanear outro", vm::escanearOutro,
                    )
                }

                is EstadoScanner.Erro -> {
                    Text(estado.mensagem)
                    Spacer(Modifier.height(12.dp))
                    Botoes(
                        "Tentar de novo", vm::tentarDeNovo,
                        "Escanear outro", vm::escanearOutro,
                    )
                }
            }
        }
    }
}

@Composable
private fun ResumoLivro(livro: Livro) {
    Row {
        Capa(livro.imagemCapa, livro.titulo, Modifier.size(width = 64.dp, height = 96.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(livro.titulo, style = MaterialTheme.typography.titleMedium, maxLines = 3)
            Text(livro.autor, style = MaterialTheme.typography.bodyMedium)
            val extra = listOfNotNull(livro.editora, livro.ano?.toString(), livro.paginas?.let { "$it págs." })
            if (extra.isNotEmpty()) {
                Text(
                    extra.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                Isbn.rotulo(livro.isbn),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Os cinco status em chips que quebram linha (não cabem lado a lado em botões segmentados). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeletorStatus(atual: StatusLeitura, aoMudar: (StatusLeitura) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusLeitura.entries.forEach { s ->
            FilterChip(
                selected = s == atual,
                onClick = { aoMudar(s) },
                label = { Text(s.rotulo) },
                leadingIcon = if (s == atual) {
                    { Icon(Icons.Filled.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
            )
        }
    }
}

@Composable
private fun Botoes(principal: String, aoPrincipal: () -> Unit, secundario: String, aoSecundario: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        OutlinedButton(onClick = aoSecundario) { Text(secundario) }
        Button(onClick = aoPrincipal) { Text(principal) }
    }
}

@Composable
private fun DialogoIsbn(aoConfirmar: (String) -> Unit, aoCancelar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    var erro by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text("Digitar ISBN") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it; erro = false },
                label = { Text("ISBN-10 ou ISBN-13") },
                isError = erro,
                supportingText = { if (erro) Text("ISBN inválido") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val isbn = Isbn.normalizar(texto)
                if (isbn == null) erro = true else aoConfirmar(isbn)
            }) { Text("Buscar") }
        },
        dismissButton = { TextButton(onClick = aoCancelar) { Text("Cancelar") } },
    )
}


/** Modo rápido: os livros entram direto; a lista mostra os últimos escaneados. */
@Composable
private fun PainelRapido(
    status: StatusLeitura,
    estado: EstadoScanner,
    recentes: List<Escaneado>,
    vm: ScannerViewModel,
    abrirLivro: (String) -> Unit,
    preencher: (String) -> Unit,
    modifier: Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(12.dp),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.FlashOn, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Escaneamento rápido", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Adicionando como \"${status.rotulo}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (estado is EstadoScanner.Buscando) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else if (recentes.isNotEmpty()) {
                    TextButton(onClick = vm::limparRecentes) { Text("Limpar") }
                }
            }
            if (recentes.isEmpty()) {
                Text(
                    "Aponte para os códigos de barras, um livro depois do outro. Os escaneados aparecem aqui.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(recentes, key = { it.isbn + it.momento }) { item ->
                        ItemEscaneado(
                            item = item,
                            aoTocar = {
                                when (item.resultado) {
                                    Resultado.NAO_ENCONTRADO -> preencher(item.isbn)
                                    Resultado.ERRO -> vm.tentarDeNovo(item)
                                    else -> abrirLivro(item.isbn)
                                }
                            },
                            aoDesfazer = { vm.desfazer(item) },
                            aoMudarStatus = { vm.mudarStatus(item, it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemEscaneado(
    item: Escaneado,
    aoTocar: () -> Unit,
    aoDesfazer: () -> Unit,
    aoMudarStatus: (StatusLeitura) -> Unit,
) {
    val livro = item.livro
    ListItem(
        headlineContent = {
            Text(livro?.titulo ?: Isbn.rotulo(item.isbn), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            val cor = when (item.resultado) {
                Resultado.ADICIONADO -> MaterialTheme.colorScheme.primary
                Resultado.JA_NA_ESTANTE -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.error
            }
            val texto = if (item.resultado == Resultado.ADICIONADO && livro != null) {
                "Adicionado · ${livro.status.rotulo}"
            } else item.resultado.rotulo
            Text(texto, color = cor, style = MaterialTheme.typography.bodySmall)
        },
        leadingContent = {
            if (livro != null) {
                Capa(livro.imagemCapa, livro.titulo, Modifier.size(width = 36.dp, height = 54.dp), sombra = 1.dp)
            } else {
                Icon(
                    if (item.resultado == Resultado.ERRO) Icons.Filled.CloudOff else Icons.AutoMirrored.Filled.HelpOutline,
                    null, tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(width = 36.dp, height = 36.dp),
                )
            }
        },
        trailingContent = {
            if (item.resultado == Resultado.ADICIONADO) {
                Row {
                    BotaoMudarStatus(aoMudarStatus)
                    IconButton(onClick = aoDesfazer) { Icon(Icons.AutoMirrored.Filled.Undo, "Desfazer") }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = aoTocar),
    )
}
