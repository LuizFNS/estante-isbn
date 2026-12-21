package io.github.luizfns.estante.ui.adicionar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.luizfns.estante.data.FormLivro
import io.github.luizfns.estante.data.Livro
import io.github.luizfns.estante.data.LivroRepository
import io.github.luizfns.estante.data.Preferencias
import io.github.luizfns.estante.data.StatusLeitura
import io.github.luizfns.estante.ui.componentes.Capa
import io.github.luizfns.estante.ui.editar.CamposLivro
import io.github.luizfns.estante.ui.scanner.SeletorStatus
import io.github.luizfns.estante.util.Isbn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Formulário de cadastro manual: só o título é obrigatório; o ISBN é opcional. */
data class Cadastro(
    val form: FormLivro = FormLivro(),
    val isbn: String = "",
    val status: StatusLeitura = StatusLeitura.LIDO,
    val mostrarErros: Boolean = false,
    val erroIsbn: String? = null,
) {
    /** ISBN digitado já normalizado (ISBN-10 vira 13); null se vazio ou inválido. */
    val isbnNormalizado: String? get() = isbn.trim().takeIf { it.isNotEmpty() }?.let(Isbn::normalizar)
    val isbnInvalido: Boolean get() = isbn.isNotBlank() && isbnNormalizado == null

    /** Monta o livro; sem ISBN recebe um identificador próprio. */
    fun paraLivro(): Livro = form.aplicarEm(
        Livro(isbn = isbnNormalizado ?: Isbn.novoIdSemIsbn(), titulo = "", autor = "")
    )
}

class NovoLivroViewModel(
    private val repo: LivroRepository,
    preferencias: Preferencias,
    estado: SavedStateHandle,
) : ViewModel() {

    private val _cadastro = MutableStateFlow(
        Cadastro(
            form = FormLivro(titulo = estado.get<String>("titulo").orEmpty()),
            isbn = estado.get<String>("isbn").orEmpty(),
            status = preferencias.statusAutomatico.value ?: StatusLeitura.LIDO,
        )
    )
    val cadastro: StateFlow<Cadastro> = _cadastro.asStateFlow()
    val novoGenero = MutableStateFlow("")

    /** Id do livro salvo (a tela abre os detalhes dele). */
    private val _salvo = MutableStateFlow<String?>(null)
    val salvo: StateFlow<String?> = _salvo.asStateFlow()

    fun mudarForm(f: (FormLivro) -> FormLivro) { _cadastro.value = _cadastro.value.let { it.copy(form = f(it.form)) } }
    fun mudarIsbn(v: String) { _cadastro.value = _cadastro.value.copy(isbn = v, erroIsbn = null) }
    fun mudarStatus(s: StatusLeitura) { _cadastro.value = _cadastro.value.copy(status = s) }

    fun adicionarGenero() {
        mudarForm { it.comGenero(novoGenero.value) }
        novoGenero.value = ""
    }

    fun salvar() {
        val c = _cadastro.value.let { it.copy(form = it.form.comGenero(novoGenero.value)) }
        if (!c.form.valido || c.isbnInvalido) {
            _cadastro.value = c.copy(mostrarErros = true, erroIsbn = if (c.isbnInvalido) "ISBN inválido" else null)
            return
        }
        viewModelScope.launch {
            val livro = c.paraLivro()
            if (repo.adicionar(livro, c.status)) {
                _salvo.value = livro.isbn
            } else {
                _cadastro.value = c.copy(mostrarErros = true, erroIsbn = "Este ISBN já está na estante")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovoLivroScreen(vm: NovoLivroViewModel, voltar: () -> Unit, aoSalvar: (String) -> Unit) {
    val c by vm.cadastro.collectAsStateWithLifecycle()
    val novoGenero by vm.novoGenero.collectAsStateWithLifecycle()
    val salvo by vm.salvo.collectAsStateWithLifecycle()
    LaunchedEffect(salvo) { salvo?.let(aoSalvar) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cadastrar livro") },
                navigationIcon = { IconButton(onClick = voltar) { Icon(Icons.Filled.Close, "Cancelar") } },
                actions = {
                    Button(onClick = vm::salvar, modifier = Modifier.padding(end = 8.dp)) { Text("Adicionar") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Capa(
                    c.form.capaUrl.trim().ifEmpty { null }, c.form.titulo.ifBlank { "Novo livro" },
                    Modifier.size(width = 84.dp, height = 126.dp),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    "Só o título é obrigatório. O resto você pode completar depois pelo lápis na tela do livro.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("Status", style = MaterialTheme.typography.titleSmall)
            SeletorStatus(c.status, vm::mudarStatus)
            CamposLivro(
                f = c.form,
                mostrarErros = c.mostrarErros,
                novoGenero = novoGenero,
                aoMudar = vm::mudarForm,
                aoNovoGenero = { vm.novoGenero.value = it },
                aoAdicionarGenero = vm::adicionarGenero,
                aoRemoverGenero = { g -> vm.mudarForm { it.copy(generos = it.generos - g) } },
            )
            OutlinedTextField(
                value = c.isbn,
                onValueChange = vm::mudarIsbn,
                label = { Text("ISBN (opcional)") },
                isError = c.erroIsbn != null,
                supportingText = { Text(c.erroIsbn ?: "ISBN-10 ou ISBN-13; deixe em branco se não tiver") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
