package br.com.plateview.app.lembretes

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
import br.com.plateview.app.MainActivity
import br.com.plateview.app.R
import br.com.plateview.app.dados.BancoApp
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Lembretes nos horários das refeições. Só avisa se a pessoa ainda NÃO registrou aquela refeição no dia,
 * para não incomodar quem já está em dia. Usa o WorkManager (funciona mesmo depois de reiniciar o celular).
 * Vem ligado; o app pede a permissão de notificação na primeira abertura e de novo a cada versão nova, se ainda não tiver.
 */
object Lembretes {
    /** Refeição e horário do lembrete. */
    val HORARIOS = listOf(
        "Café da manhã" to LocalTime.of(9, 0),
        "Almoço" to LocalTime.of(13, 0),
        "Lanche" to LocalTime.of(16, 30),
        "Jantar" to LocalTime.of(20, 30),
    )

    const val CANAL = "lembretes_refeicoes"
    const val EXTRA_REFEICAO = "refeicao"
    private const val PREFS = "config"
    private const val CHAVE = "lembretes_ligados"

    fun ligados(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(CHAVE, true)

    fun podeNotificar(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ligar(ctx: Context, ligado: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(CHAVE, ligado).apply()
        if (ligado) agendarTodos(ctx) else HORARIOS.forEach { (r, _) -> WorkManager.getInstance(ctx).cancelUniqueWork(nomeTrabalho(r)) }
    }

    /** Agenda (ou reagenda) todos os lembretes; chamado ao abrir o app para garantir que continuam ativos. */
    fun agendarTodos(ctx: Context) {
        LembretePeso.agendarSeLigado(ctx)
        if (!ligados(ctx)) return
        HORARIOS.forEach { (refeicao, hora) -> agendar(ctx, refeicao, hora, ExistingWorkPolicy.KEEP) }
    }

    /** Tempo até a próxima vez que dá [hora] (hoje, se ainda não passou; senão amanhã). */
    fun esperaAte(hora: LocalTime, agora: LocalDateTime = LocalDateTime.now()): Duration {
        var alvo = agora.toLocalDate().atTime(hora)
        if (!alvo.isAfter(agora.plusSeconds(30))) alvo = alvo.plusDays(1)
        return Duration.between(agora, alvo)
    }

    internal fun agendar(ctx: Context, refeicao: String, hora: LocalTime, politica: ExistingWorkPolicy) {
        val pedido = OneTimeWorkRequestBuilder<TrabalhoLembrete>()
            .setInitialDelay(esperaAte(hora))
            .setInputData(workDataOf(EXTRA_REFEICAO to refeicao))
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(nomeTrabalho(refeicao), politica, pedido)
    }

    private fun nomeTrabalho(refeicao: String) = "lembrete_$refeicao"

    fun criarCanal(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val canal = NotificationChannel(CANAL, "Lembretes das refeições", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Avisa quando uma refeição ainda não foi registrada"
        }
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    fun textoDo(refeicao: String): String = when (refeicao) {
        "Café da manhã" -> "Bom dia! Registre seu café e ganhe +10 pontos 🌱"
        "Almoço" -> "Hora do almoço! Uma foto do prato vale +10 pontos 🌱"
        "Lanche" -> "Fez um lanche? Registre e ganhe +10 pontos 🌱"
        "Jantar" -> "Registre o jantar: +10 pontos, e com café, almoço e jantar o dia completo vale +20 🎉"
        else -> "Registre sua refeição."
    }

    internal fun notificar(ctx: Context, refeicao: String) {
        if (!podeNotificar(ctx)) return
        criarCanal(ctx)
        val abrir = Intent(ctx, MainActivity::class.java)
            .putExtra(EXTRA_REFEICAO, refeicao)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            ctx, refeicao.hashCode(), abrir, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle("$refeicao ainda não registrado")
            .setContentText(textoDo(refeicao))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(refeicao.hashCode(), n)
        } catch (e: SecurityException) {
            // Permissão retirada pela pessoa: só não avisa.
        }
    }
}

/** Roda no horário: se a refeição de hoje está vazia, avisa; depois agenda o de amanhã. */
class TrabalhoLembrete(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val refeicao = inputData.getString(Lembretes.EXTRA_REFEICAO) ?: return Result.success()
        if (!Lembretes.ligados(applicationContext)) return Result.success()
        val registrados = BancoApp.obter(applicationContext).diario().contarRefeicao(LocalDate.now().toString(), refeicao)
        if (registrados == 0) Lembretes.notificar(applicationContext, refeicao)
        Lembretes.HORARIOS.firstOrNull { it.first == refeicao }?.let { (_, hora) ->
            Lembretes.agendar(applicationContext, refeicao, hora, ExistingWorkPolicy.REPLACE)
        }
        return Result.success()
    }
}
