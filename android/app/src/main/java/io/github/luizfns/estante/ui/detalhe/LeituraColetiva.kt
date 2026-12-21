package io.github.luizfns.estante.ui.detalhe

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.luizfns.estante.EstanteApp
import io.github.luizfns.estante.data.Livro
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val formatoData = DateTimeFormatter.ofPattern("EEE, d 'de' MMMM 'às' HH:mm", Locale("pt", "BR"))

fun textoDataLc(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatoData)

/** Resumo da LC na tela do livro. */
@Composable
fun CartaoLc(livro: Livro, aoConfigurar: () -> Unit) {
    Surface(
        onClick = aoConfigurar,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Groups, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    livro.lcNome ?: "Leitura coletiva",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                val data = livro.lcData
                Text(
                    when {
                        data == null -> "Toque para marcar a data"
                        data < System.currentTimeMillis() -> "Foi em ${textoDataLc(data)}"
                        else -> textoDataLc(data).replaceFirstChar { it.uppercase() }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            Icon(
                if (livro.lcLembrete) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                if (livro.lcLembrete) "Lembrete ligado" else "Sem lembrete",
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

/** Configura a LC: nome do grupo, data/hora do encontro e lembrete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoLc(
    livro: Livro,
    aoSalvar: (data: Long?, nome: String, lembrete: Boolean) -> Unit,
    aoRemover: () -> Unit,
    aoCancelar: () -> Unit,
) {
    val ctx = LocalContext.current
    val lembretes = remember { (ctx.applicationContext as EstanteApp).lembretes }
    val zona = ZoneId.systemDefault()
    val inicial = livro.lcData?.let { Instant.ofEpochMilli(it).atZone(zona).toLocalDateTime() }

    var nome by rememberSaveable { mutableStateOf(livro.lcNome.orEmpty()) }
    var dia by rememberSaveable { mutableStateOf(inicial?.toLocalDate()?.toEpochDay()) }
    var hora by rememberSaveable { mutableStateOf(inicial?.hour ?: 20) }
    var minuto by rememberSaveable { mutableStateOf(inicial?.minute ?: 0) }
    var lembrete by rememberSaveable { mutableStateOf(livro.lcLembrete || livro.lcData == null) }
    var escolherDia by remember { mutableStateOf(false) }
    var escolherHora by remember { mutableStateOf(false) }
    var semPermissao by remember { mutableStateOf(false) }

    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        lembrete = ok
        semPermissao = !ok
    }
    fun ligarLembrete(v: Boolean) {
        if (v && !lembretes.podeNotificar() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissao.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            lembrete = v
        }
    }

    val dataHora: Long? = dia?.let {
        LocalDateTime.of(LocalDate.ofEpochDay(it), LocalTime.of(hora, minuto)).atZone(zona).toInstant().toEpochMilli()
    }

    AlertDialog(
        onDismissRequest = aoCancelar,
        icon = { Icon(Icons.Filled.Groups, null) },
        title = { Text("Leitura coletiva") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Grupo ou observação") },
                    placeholder = { Text("Ex.: Clube do livro, cap. 1 a 10") },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { escolherDia = true }, modifier = Modifier.weight(1.4f)) {
                        Icon(Icons.Filled.CalendarMonth, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dia?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) } ?: "Data")
                    }
                    OutlinedButton(onClick = { escolherHora = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Schedule, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("%02d:%02d".format(hora, minuto))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Avisar com notificação", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            when {
                                semPermissao -> "Permita as notificações do app nos ajustes do Android"
                                dataHora != null && dataHora < System.currentTimeMillis() -> "Essa data já passou"
                                dataHora != null -> "Na data e hora marcadas"
                                else -> "Escolha a data acima"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (semPermissao) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(lembrete, onCheckedChange = ::ligarLembrete)
                }
            }
        },
        confirmButton = { TextButton(onClick = { aoSalvar(dataHora, nome, lembrete) }) { Text("Salvar") } },
        dismissButton = {
            Row {
                TextButton(onClick = aoRemover) { Text("Tirar LC", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = aoCancelar) { Text("Cancelar") }
            }
        },
    )

    if (escolherDia) {
        // o DatePicker trabalha com meia-noite em UTC
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = (dia ?: LocalDate.now().toEpochDay()) * 86_400_000L,
        )
        DatePickerDialog(
            onDismissRequest = { escolherDia = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let {
                        dia = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    escolherDia = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { escolherDia = false }) { Text("Cancelar") } },
        ) { DatePicker(estado) }
    }
    if (escolherHora) {
        val estado = rememberTimePickerState(initialHour = hora, initialMinute = minuto, is24Hour = true)
        AlertDialog(
            onDismissRequest = { escolherHora = false },
            title = { Text("Horário") },
            text = { TimePicker(estado) },
            confirmButton = {
                TextButton(onClick = { hora = estado.hour; minuto = estado.minute; escolherHora = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { escolherHora = false }) { Text("Cancelar") } },
        )
    }
}
