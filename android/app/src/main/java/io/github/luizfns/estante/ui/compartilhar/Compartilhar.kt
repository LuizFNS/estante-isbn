package io.github.luizfns.estante.ui.compartilhar

import io.github.luizfns.estante.data.https

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Preferencias
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CompartilharViewModel(
    private val repo: LivroRepository,
    private val preferencias: Preferencias,
    estado: SavedStateHandle,
) : ViewModel() {
    private val isbn: String = checkNotNull(estado["isbn"])
    private val modoInicial = ModoImagem.entries.firstOrNull { it.name == estado.get<String>("modo") } ?: ModoImagem.STATUS

    private val _livro = MutableStateFlow<Livro?>(null)
    val livro: StateFlow<Livro?> = _livro.asStateFlow()

    private val _config = MutableStateFlow(
        ConfigImagem(
            modo = modoInicial,
            fundo = Fundo.entries.firstOrNull { it.name == preferencias.estiloCompartilhar } ?: Fundo.CEREJEIRA,
        )
    )
    val config: StateFlow<ConfigImagem> = _config.asStateFlow()

    private val capa = MutableStateFlow<Bitmap?>(null)
    private val capaCarregada = MutableStateFlow(false)

    private val _imagem = MutableStateFlow<Bitmap?>(null)
    val imagem: StateFlow<Bitmap?> = _imagem.asStateFlow()

    fun carregar(context: Context) {
        if (_livro.value != null) return
        viewModelScope.launch {
            val l = repo.obterLocal(isbn) ?: return@launch
            _config.value = _config.value.copy(texto = textoPadrao(l, _config.value.modo))
            _livro.value = l
            // Capa em boa resolução pela internet; sem conexão, a miniatura salva no aparelho.
            capa.value = l.capaUrl?.let { url -> baixarCapa(context, https(url)) }
                ?: l.capaLocal?.let { baixarCapa(context, File(it)) }
            capaCarregada.value = true
        }
    }

    init {
        // Regera a prévia quando algo muda (o texto digitado espera uma pausa curta).
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            combine(_livro.filterNotNull(), _config.debounce(150), capa, capaCarregada) { l, c, b, _ -> Triple(l, c, b) }
                .collectLatest { (l, c, b) ->
                    _imagem.value = withContext(Dispatchers.Default) { GeradorImagem.gerar(l, b, c) }
                }
        }
    }

    private fun textoPadrao(l: Livro, modo: ModoImagem) = when (modo) {
        ModoImagem.STATUS -> l.status.frase
        ModoImagem.NOTA -> l.notas.orEmpty()
    }

    fun mudar(f: (ConfigImagem) -> ConfigImagem) {
        val antes = _config.value
        var novo = f(antes)
        // ao trocar de modo, o texto volta ao padrão daquele modo
        if (novo.modo != antes.modo) _livro.value?.let { novo = novo.copy(texto = textoPadrao(it, novo.modo)) }
        if (novo.fundo != antes.fundo) preferencias.estiloCompartilhar = novo.fundo.name
        _config.value = novo
    }

    private suspend fun baixarCapa(context: Context, url: Any): Bitmap? = runCatching {
        val r = ImageLoader(context).execute(
            ImageRequest.Builder(context).data(url).allowHardware(false).size(800).build()
        )
        ((r as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
    }.getOrNull()

    /** Grava a imagem no cache e devolve o endereço para o Intent de compartilhar. */
    suspend fun arquivo(context: Context): Uri? = withContext(Dispatchers.IO) {
        val bmp = _imagem.value ?: return@withContext null
        val pasta = File(context.cacheDir, "compartilhar").apply { mkdirs() }
        pasta.listFiles()?.forEach { it.delete() }
        val f = File(pasta, "estante-${System.currentTimeMillis()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.arquivos", f)
    }

    /** Salva em Imagens/MyGrimoire (Android 10+, sem pedir permissão). */
    suspend fun salvarNaGaleria(context: Context): Boolean = withContext(Dispatchers.IO) {
        val bmp = _imagem.value ?: return@withContext false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
        val valores = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "estante-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MyGrimoire")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, valores) ?: return@withContext false
        runCatching {
            resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: error("sem saída")
        }.isSuccess
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompartilharScreen(vm: CompartilharViewModel, voltar: () -> Unit) {
    val ctx = LocalContext.current
    val livro by vm.livro.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val imagem by vm.imagem.collectAsStateWithLifecycle()
    val escopo = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.carregar(ctx) }

    fun compartilhar() = escopo.launch {
        val uri = vm.arquivo(ctx) ?: return@launch
        val envio = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(envio, "Compartilhar no…"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Compartilhar") },
                navigationIcon = { IconButton(onClick = voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    OutlinedButton(
                        onClick = {
                            escopo.launch {
                                snackbar.showSnackbar(
                                    if (vm.salvarNaGaleria(ctx)) "Imagem salva em Imagens/MyGrimoire" else "Não foi possível salvar"
                                )
                            }
                        },
                        enabled = imagem != null,
                    ) {
                        Icon(Icons.Filled.Download, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Salvar")
                    }
                }
                Button(onClick = { compartilhar() }, enabled = imagem != null, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Share, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Compartilhar")
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---- prévia ----
            Box(
                Modifier.fillMaxWidth().heightIn(max = 460.dp),
                contentAlignment = Alignment.Center,
            ) {
                val proporcao = config.formato.largura.toFloat() / config.formato.altura
                Box(
                    Modifier
                        .aspectRatio(proporcao)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    val img = imagem
                    if (img == null || livro == null) CircularProgressIndicator()
                    else Image(img.asImageBitmap(), "Prévia da imagem", Modifier.fillMaxSize())
                }
            }

            Rotulo("Conteúdo")
            Segmentos(ModoImagem.entries, config.modo, { it.rotulo }) { m -> vm.mudar { it.copy(modo = m) } }

            Rotulo("Fundo")
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Fundo.entries.forEach { f ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(f.cores.map { Color(it) }))
                                .then(
                                    if (f == config.fundo) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                )
                                .clickable { vm.mudar { it.copy(fundo = f) } },
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(f.rotulo, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Rotulo("Formato")
            Segmentos(Formato.entries, config.formato, { it.rotulo }) { f -> vm.mudar { it.copy(formato = f) } }

            OutlinedTextField(
                value = config.texto,
                onValueChange = { t -> vm.mudar { it.copy(texto = t) } },
                label = { Text(if (config.modo == ModoImagem.STATUS) "Frase" else "Trecho da anotação") },
                minLines = if (config.modo == ModoImagem.NOTA) 3 else 1,
                modifier = Modifier.fillMaxWidth(),
            )
            if (config.modo == ModoImagem.STATUS) {
                OutlinedTextField(
                    value = config.avaliacao,
                    onValueChange = { t -> vm.mudar { it.copy(avaliacao = t) } },
                    label = { Text("Sua avaliação") },
                    supportingText = { Text("Aparece logo abaixo das estrelas") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(config.mostrarCapa, { vm.mudar { it.copy(mostrarCapa = !it.mostrarCapa) } }, { Text("Capa") })
                FilterChip(config.mostrarAutor, { vm.mudar { it.copy(mostrarAutor = !it.mostrarAutor) } }, { Text("Autor") })
                if (config.modo == ModoImagem.STATUS && livro?.avaliacao != null) {
                    FilterChip(config.mostrarEstrelas, { vm.mudar { it.copy(mostrarEstrelas = !it.mostrarEstrelas) } }, { Text("Estrelas") })
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Rotulo(texto: String) = Text(texto, style = MaterialTheme.typography.titleSmall)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmentos(opcoes: List<T>, atual: T, rotulo: (T) -> String, aoMudar: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        opcoes.forEachIndexed { i, o ->
            SegmentedButton(
                selected = o == atual,
                onClick = { aoMudar(o) },
                shape = SegmentedButtonDefaults.itemShape(i, opcoes.size),
            ) { Text(rotulo(o)) }
        }
    }
}
