package io.github.luizfns.estante.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.luizfns.estante.EstanteApp
import io.github.luizfns.estante.MainActivity
import io.github.luizfns.estante.R
import java.util.concurrent.TimeUnit

/** Agenda e cancela o aviso da Leitura Coletiva de cada livro. */
class Lembretes(private val context: Context) {

    private val work get() = WorkManager.getInstance(context)

    /** Agenda (ou reagenda) o aviso; cancela se a LC não tiver lembrete ou a data já passou. */
    fun atualizar(livro: Livro) {
        val data = livro.lcData
        val atraso = (data ?: 0L) - System.currentTimeMillis()
        if (!livro.lc || !livro.lcLembrete || data == null || atraso <= 0) {
            cancelar(livro.isbn)
            return
        }
        val pedido = OneTimeWorkRequestBuilder<AvisoLcWorker>()
            .setInitialDelay(atraso, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(CHAVE_ISBN to livro.isbn))
            .addTag(TAG)
            .build()
        work.enqueueUniqueWork(nome(livro.isbn), ExistingWorkPolicy.REPLACE, pedido)
    }

    fun cancelar(isbn: String) {
        work.cancelUniqueWork(nome(isbn))
    }

    fun podeNotificar(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    companion object {
        const val CANAL = "leitura_coletiva"
        const val CHAVE_ISBN = "isbn"
        const val EXTRA_ABRIR_LIVRO = "abrir_livro"
        private const val TAG = "lembrete_lc"
        private fun nome(isbn: String) = "lc-$isbn"

        fun criarCanal(context: Context) {
            val canal = NotificationChannel(CANAL, "Leitura coletiva", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Aviso no dia marcado de uma leitura coletiva"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
    }
}

/** Mostra a notificação no horário marcado. O livro é relido: se a LC mudou ou saiu, não avisa. */
class AvisoLcWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val isbn = inputData.getString(Lembretes.CHAVE_ISBN) ?: return Result.success()
        val app = applicationContext as EstanteApp
        val livro = app.repositorio.obterLocal(isbn) ?: return Result.success()
        if (!livro.lc || !livro.lcLembrete) return Result.success()
        if (!app.lembretes.podeNotificar()) return Result.success()

        val abrir = PendingIntent.getActivity(
            applicationContext, isbn.hashCode(),
            Intent(applicationContext, MainActivity::class.java)
                .putExtra(Lembretes.EXTRA_ABRIR_LIVRO, isbn)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val texto = livro.lcNome?.let { "$it · ${livro.titulo}" } ?: livro.titulo
        val notificacao = NotificationCompat.Builder(applicationContext, Lembretes.CANAL)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle("Hoje tem leitura coletiva 📚")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify(isbn.hashCode(), notificacao)
        } catch (_: SecurityException) {
            // permissão retirada entre a verificação e o aviso
        }
        return Result.success()
    }
}
