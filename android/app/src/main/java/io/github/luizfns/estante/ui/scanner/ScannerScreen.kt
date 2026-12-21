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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import io.github.luizfns.estante.ui.componentes.Capa
import io.github.luizfns.estante.util.Isbn
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(vm: ScannerViewModel, abrirLivro: (String) -> Unit) {
    val estado by vm.estado.collectAsStateWithLifecycle()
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
                IconButton(onClick = { digitar = true }) { Icon(Icons.Filled.Keyboard, "Digitar ISBN") }
            },
        )

        PainelResultado(
            estado = estado,
            vm = vm,
            abrirLivro = abrirLivro,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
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
                EstadoScanner.Aguardando -> Text(
                    "Aponte a câmera para o código de barras (ISBN) no verso do livro.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )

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
        Capa(livro.capaUrl, livro.titulo, Modifier.size(width = 64.dp, height = 96.dp))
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
                "ISBN ${livro.isbn}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeletorStatus(atual: StatusLeitura, aoMudar: (StatusLeitura) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        StatusLeitura.entries.forEachIndexed { i, s ->
            SegmentedButton(
                selected = s == atual,
                onClick = { aoMudar(s) },
                shape = SegmentedButtonDefaults.itemShape(i, StatusLeitura.entries.size),
            ) { Text(s.rotulo) }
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
