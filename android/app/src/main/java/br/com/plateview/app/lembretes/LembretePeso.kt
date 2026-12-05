package br.com.plateview.app.lembretes

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.com.plateview.app.MainActivity
import br.com.plateview.app.R
import br.com.plateview.app.dados.BancoApp
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Com que frequência o app lembra de pesar. Vem em "toda semana"; a pessoa muda ou desliga em Conta. */
enum class FrequenciaPeso(val rotulo: String, val dias: Int) {
    SEMANAL("Toda semana", 7),
    QUINZENAL("A cada 15 dias", 15),
    MENSAL("Todo mês", 30),
    DESLIGADO("Desligado", 0),
}

/**
 * Lembrete de pesagem: roda todo domingo de manhã e só avisa se a última pesagem já passou do prazo escolhido
 * (quem se pesou há pouco não é incomodado).
 */
object LembretePeso {
    const val CANAL = "lembrete_pesagem"
    private const val TRABALHO = "lembrete_pesagem"
    private const val PREFS = "config"
    private const val CHAVE = "lembrete_peso_freq"
    private val HORA = LocalTime.of(9, 30)

    fun frequencia(ctx: Context): FrequenciaPeso {
        val nome = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CHAVE, null)
        return runCatching { FrequenciaPeso.valueOf(nome ?: "") }.getOrDefault(FrequenciaPeso.SEMANAL)
    }

    fun definir(ctx: Context, f: FrequenciaPeso) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CHAVE, f.name).apply()
        if (f == FrequenciaPeso.DESLIGADO) WorkManager.getInstance(ctx).cancelUniqueWork(TRABALHO)
        else agendar(ctx, ExistingWorkPolicy.REPLACE)
    }

    fun agendarSeLigado(ctx: Context) {
        if (frequencia(ctx) != FrequenciaPeso.DESLIGADO) agendar(ctx, ExistingWorkPolicy.KEEP)
    }

    /** Tempo até o próximo domingo de manhã. */
    fun esperaAte(agora: LocalDateTime = LocalDateTime.now()): Duration {
        var alvo = agora.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(HORA)
        if (!alvo.isAfter(agora.plusSeconds(30))) alvo = alvo.plusWeeks(1)
        return Duration.between(agora, alvo)
    }

    /** Já passou do prazo desde a última pesagem? (um dia de folga, para o domingo cair certo) */
    fun precisaAvisar(f: FrequenciaPeso, ultima: LocalDate?, hoje: LocalDate = LocalDate.now()): Boolean {
        if (f == FrequenciaPeso.DESLIGADO) return false
        if (ultima == null) return true
        return ChronoUnit.DAYS.between(ultima, hoje) >= f.dias - 1
    }

    private fun agendar(ctx: Context, politica: ExistingWorkPolicy) {
        val pedido = OneTimeWorkRequestBuilder<TrabalhoLembretePeso>().setInitialDelay(esperaAte()).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(TRABALHO, politica, pedido)
    }

    internal fun notificar(ctx: Context) {
        if (!Lembretes.podeNotificar(ctx)) return
        if (Build.VERSION.SDK_INT >= 26) {
            val canal = NotificationChannel(CANAL, "Lembrete de pesagem", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Convida a atualizar o peso de tempos em tempos"
            }
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
        val pi = PendingIntent.getActivity(
            ctx, 7001, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle("Hora de se pesar")
            .setContentText("Atualize seu peso em Conta › Meu corpo. As medidas são opcionais.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(7001, n)
        } catch (e: SecurityException) {
            // Permissão retirada pela pessoa: só não avisa.
        }
    }
}

class TrabalhoLembretePeso(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val f = LembretePeso.frequencia(applicationContext)
        if (f == FrequenciaPeso.DESLIGADO) return Result.success()
        val ultima = BancoApp.obter(applicationContext).diario().ultimaPesagem()?.let { runCatching { LocalDate.parse(it.data) }.getOrNull() }
        if (LembretePeso.precisaAvisar(f, ultima)) LembretePeso.notificar(applicationContext)
        LembretePeso.definir(applicationContext, f)
        return Result.success()
    }
}
