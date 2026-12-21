package io.github.luizfns.estante.ui.ajustes

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luizfns.estante.data.Fonte
import io.github.luizfns.estante.data.FonteCapa
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesScreen(vm: AjustesViewModel) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val fontes by vm.fontes.collectAsStateWithLifecycle()
    val verificarAoAbrir by vm.verificarAoAbrir.collectAsStateWithLifecycle()
    val fontesCapa by vm.fontesCapa.collectAsStateWithLifecycle()
    val chaveGoogle by vm.chaveGoogle.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val links = LocalUriHandler.current
    val atualizador = vm.atualizador
    var aguardandoPermissao by remember { mutableStateOf<File?>(null) }

    fun instalar(apk: File) {
        try {
            ctx.startActivity(atualizador.intentInstalar(apk))
        } catch (_: ActivityNotFoundException) {
            links.openUri(atualizador.paginaDoProjeto + "/releases/latest")
        }
    }

    // Volta da tela "instalar apps desconhecidos": se liberou, segue para a instalação.
    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val apk = aguardandoPermissao
        aguardandoPermissao = null
        if (apk != null && atualizador.podeInstalar()) instalar(apk)
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Ajustes") }) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---------- Atualizações ----------
            Secao("Atualizações") {
                Text("Versão instalada: ${atualizador.versaoInstalada}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))

                when (val e = estado) {
                    EstadoAtualizacao.Ocioso -> Button(onClick = { vm.verificar() }) {
                        Icon(Icons.Filled.SystemUpdate, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Procurar atualização")
                    }

                    EstadoAtualizacao.Verificando -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Consultando as releases…")
                    }

                    EstadoAtualizacao.EmDia -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Você está na versão mais recente.")
                        }
                        TextButton(onClick = { vm.verificar() }) { Text("Procurar de novo") }
                    }

                    is EstadoAtualizacao.Disponivel -> {
                        Text(
                            "Nova versão ${e.release.versao} disponível (${megas(e.release.tamanho)})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Notas(e.release.notas)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = vm::baixar) { Text("Baixar e instalar") }
                            OutlinedButton(onClick = { links.openUri(e.release.pagina) }) { Text("Ver no GitHub") }
                        }
                    }

                    is EstadoAtualizacao.Baixando -> {
                        Text("Baixando versão ${e.release.versao}… ${(e.progresso * 100).toInt()}%")
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { e.progresso }, modifier = Modifier.fillMaxWidth())
                    }

                    is EstadoAtualizacao.Baixado -> {
                        Text("Versão ${e.release.versao} baixada.")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (atualizador.podeInstalar()) {
                                instalar(e.apk)
                            } else {
                                aguardandoPermissao = e.apk
                                permissao.launch(atualizador.intentPermissao())
                            }
                        }) { Text("Instalar") }
                        if (!atualizador.podeInstalar()) {
                            Text(
                                "O Android vai pedir para permitir a instalação de apps pela Estante ISBN.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is EstadoAtualizacao.Erro -> {
                        Text(e.mensagem, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { vm.verificar() }) { Text("Tentar de novo") }
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                LinhaSwitch(
                    titulo = "Procurar ao abrir o app",
                    descricao = "Mostra um aviso na aba Ajustes quando houver versão nova",
                    marcado = verificarAoAbrir,
                    aoMudar = vm::definirVerificarAoAbrir,
                )
            }

            // ---------- Fontes ----------
            Secao("Fontes de consulta do ISBN") {
                Text(
                    "As fontes ativas são consultadas ao mesmo tempo e os dados se completam. " +
                        "Em ISBNs brasileiros a BrasilAPI tem prioridade.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Fonte.entries.forEach { f ->
                    LinhaSwitch(f.nome, f.descricao, f in fontes) { vm.ativarFonte(f, it) }
                }
                if (fontes.isEmpty()) {
                    Text(
                        "Ative ao menos uma fonte de dados.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // ---------- Capa ----------
            Secao("Busca de capa") {
                Text(
                    "Quando as fontes de dados não trazem capa, ela é procurada à parte, " +
                        "nesta ordem, até encontrar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FonteCapa.entries.forEach { f ->
                    LinhaSwitch(f.nome, f.descricao, f in fontesCapa) { vm.ativarFonteCapa(f, it) }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                ChaveGoogle(chaveGoogle, vm::definirChaveGoogle) {
                    links.openUri("https://developers.google.com/books/docs/v1/using#APIKey")
                }
            }

            // ---------- Sobre ----------
            Secao("Sobre") {
                Text("Estante ISBN é software livre.", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { links.openUri(atualizador.paginaDoProjeto) }) {
                    Text("Código-fonte no GitHub")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(16.dp))
                }
                Text(
                    "Dados: Open Library, Google Books e BrasilAPI (CBL / Mercado Editorial).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Secao(titulo: String, conteudo: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            conteudo()
        }
    }
}

@Composable
private fun LinhaSwitch(titulo: String, descricao: String, marcado: Boolean, aoMudar: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(
                descricao, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = marcado, onCheckedChange = aoMudar)
    }
}

@Composable
private fun Notas(texto: String) {
    if (texto.isBlank()) return
    var expandido by remember { mutableStateOf(false) }
    Text(
        texto.replace(Regex("[#*`]"), "").trim(),
        style = MaterialTheme.typography.bodySmall,
        maxLines = if (expandido) Int.MAX_VALUE else 6,
    )
    TextButton(onClick = { expandido = !expandido }) { Text(if (expandido) "Mostrar menos" else "Ver novidades") }
}

private fun megas(bytes: Long) = if (bytes <= 0) "?" else String.format(Locale("pt", "BR"), "%.1f MB", bytes / 1_048_576.0)

@Composable
private fun ChaveGoogle(salva: String, salvar: (String) -> Unit, comoObter: () -> Unit) {
    var texto by remember(salva) { mutableStateOf(salva) }
    Text("Chave da API do Google Books (opcional)", style = MaterialTheme.typography.bodyLarge)
    Text(
        "Sem chave, o Google Books tem um limite diário compartilhado e às vezes recusa consultas. " +
            "Uma chave gratuita resolve; ela fica só neste aparelho.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = texto,
        onValueChange = { texto = it },
        label = { Text("Chave") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = comoObter) { Text("Como obter") }
        if (texto.trim() != salva) {
            TextButton(onClick = { salvar(texto) }) { Text("Salvar") }
        }
    }
}
