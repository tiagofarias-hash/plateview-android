package br.com.plateview.app.atividade

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.units.Energy
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import kotlin.coroutines.resume

/** De onde vêm os passos e o gasto do exercício. */
enum class Fonte { HEALTH, SENSOR, NENHUMA }

/** Um treino registrado pelo relógio, pelo Samsung Health, pelo Strava etc. */
data class TreinoFeito(val nome: String, val minutos: Int, val kcal: Int?, val origem: String?)

/** O que se sabe de um dia. Calorias são as que o relógio ou o celular calcularam (ou uma estimativa marcada como tal). */
data class AtividadeDia(
    val passos: Int = 0,
    val kcal: Int? = null,
    val km: Double? = null,
    val treinos: List<TreinoFeito> = emptyList(),
    val estimado: Boolean = false,
)

data class EstadoAtividade(
    /** null = a pessoa ainda não escolheu nada. */
    val fonte: Fonte? = null,
    val conectada: Boolean = false,
    /** Health Connect pronto para usar neste celular. */
    val healthDisponivel: Boolean = false,
    /** Android antigo sem o app Health Connect: precisa instalar (grátis). */
    val precisaInstalarHealth: Boolean = false,
    /** Conectado, mas falta liberar alguma leitura (ex.: calorias do treino). */
    val faltaPermissao: Boolean = false,
    /** Estava ligado e a permissão foi tirada. */
    val precisaReconectar: Boolean = false,
    val conviteDispensado: Boolean = false,
    /** O aviso na tela (popup) já foi mostrado alguma vez. */
    val avisoVisto: Boolean = false,
    val dias: Map<LocalDate, AtividadeDia> = emptyMap(),
    val atualizadoEm: String? = null,
    val carregando: Boolean = false,
    val erro: String? = null,
)

/**
 * Passos e gasto do exercício, só para mostrar (não mexe na meta de calorias).
 *
 * Duas fontes:
 * - Health Connect (recomendado): central do Android onde Samsung Health, Strava, Garmin, Fitbit e Google Fit
 *   gravam. Usa o número que o relógio ou o app já calculou.
 * - Sensor de passos do celular: só passos, sem histórico antes de ligar; as calorias são uma estimativa.
 *
 * Os dados ficam só no celular: nada daqui vai para o servidor.
 */
class Atividade(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("atividade", Context.MODE_PRIVATE)

    companion object {
        val PERMISSOES: Set<String> = setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        )
        private val PERMISSAO_PASSOS = HealthPermission.getReadPermission(StepsRecord::class)
        private val PERMISSAO_CALORIAS = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
        private val PERMISSAO_TREINOS = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        private val PERMISSAO_TOTAL = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
        const val DIAS_HISTORICO = 14
        const val PACOTE_HEALTH_CONNECT = "com.google.android.apps.healthdata"

        /** Calorias estimadas só pelos passos (quando não há relógio): distância × peso × 0,53 kcal por kg por km. */
        fun estimarKcal(passos: Int, pesoKg: Double, alturaCm: Int): Int {
            val passoM = alturaCm * 0.415 / 100.0
            val km = passos * passoM / 1000.0
            return (km * 0.53 * pesoKg).toInt()
        }

        fun estimarKm(passos: Int, alturaCm: Int): Double = passos * (alturaCm * 0.415 / 100.0) / 1000.0

        /** Nome de quem gravou o dado, pelo pacote do app. */
        fun nomeDaOrigem(pacote: String?): String? = when {
            pacote == null -> null
            pacote.contains("shealth") || pacote.contains("samsung", true) -> "Samsung Health"
            pacote.contains("strava") -> "Strava"
            pacote.contains("garmin") -> "Garmin"
            pacote.contains("fitbit") -> "Fitbit"
            pacote.contains("google.android.apps.fitness") -> "Google Fit"
            pacote.contains("xiaomi") || pacote.contains("mi.health") -> "Xiaomi"
            else -> null
        }

        fun nomeDoExercicio(tipo: Int, titulo: String?): String {
            if (!titulo.isNullOrBlank()) return titulo
            return when (tipo) {
                ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Caminhada"
                ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Corrida"
                ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Pedal"
                ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Natação"
                ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Musculação"
                ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Trilha"
                ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
                ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT -> "Outro exercício"
                else -> "Treino"
            }
        }
    }

    var fonte: Fonte?
        get() = prefs.getString("fonte", null)?.let { runCatching { Fonte.valueOf(it) }.getOrNull() }
        private set(v) = prefs.edit().apply { if (v == null) remove("fonte") else putString("fonte", v.name) }.apply()

    var conviteDispensado: Boolean
        get() = prefs.getBoolean("convite_dispensado", false)
        set(v) = prefs.edit().putBoolean("convite_dispensado", v).apply()

    /** "Agora não": esconde o convite por 7 dias; depois o cartão volta (o aviso na tela só aparece uma vez). */
    var conviteAdiadoAte: Long
        get() = prefs.getLong("convite_adiado_ate", 0L)
        set(v) = prefs.edit().putLong("convite_adiado_ate", v).apply()

    val conviteEscondido: Boolean get() = conviteDispensado || System.currentTimeMillis() < conviteAdiadoAte

    fun adiarConvite() {
        conviteAdiadoAte = System.currentTimeMillis() + 7L * 24 * 3600 * 1000
    }

    var avisoVisto: Boolean
        get() = prefs.getBoolean("aviso_visto", false)
        set(v) = prefs.edit().putBoolean("aviso_visto", v).apply()

    /** Pede sozinho, uma única vez, permissões que surgiram numa versão nova (quem já tinha conectado). */
    fun devePedirNovasPermissoes(): Boolean = prefs.getInt("perm_pedidas", 0) != PERMISSOES.sorted().hashCode()
    fun marcarNovasPermissoesPedidas() = prefs.edit().putInt("perm_pedidas", PERMISSOES.sorted().hashCode()).apply()

    fun escolher(f: Fonte) {
        fonte = f
        if (f != Fonte.NENHUMA) conviteDispensado = true
    }

    fun desconectar() {
        fonte = Fonte.NENHUMA
        conviteDispensado = true
    }

    private fun statusHealth(): Int = HealthConnectClient.getSdkStatus(ctx, PACOTE_HEALTH_CONNECT)
    private fun healthPronto() = statusHealth() == HealthConnectClient.SDK_AVAILABLE
    private fun cliente() = HealthConnectClient.getOrCreate(ctx, PACOTE_HEALTH_CONNECT)

    private suspend fun permissoesHealth(): Set<String> =
        runCatching { cliente().permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    /**
     * Roda toda vez que o app abre (inclusive depois de uma atualização): vê se o Health Connect já está liberado.
     * Se já estiver, passa a usá-lo sem pedir nada. Só avisa quando algo que estava ligado deixou de funcionar.
     */
    suspend fun verificar(): EstadoAtividade {
        val status = statusHealth()
        val pronto = status == HealthConnectClient.SDK_AVAILABLE
        val concedidas = if (pronto) permissoesHealth() else emptySet()
        val temPassos = PERMISSAO_PASSOS in concedidas
        var atual = fonte
        // Já tinha liberado (por aqui ou direto no Health Connect) e ainda não escolheu: liga sozinho.
        if (pronto && temPassos && (atual == null || atual == Fonte.NENHUMA && !conviteDispensado)) {
            escolher(Fonte.HEALTH)
            atual = Fonte.HEALTH
        }
        val conectada = when (atual) {
            Fonte.HEALTH -> pronto && temPassos
            Fonte.SENSOR -> sensorPermitido() && temSensor()
            else -> false
        }
        return EstadoAtividade(
            fonte = atual,
            conectada = conectada,
            healthDisponivel = pronto,
            precisaInstalarHealth = status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED,
            precisaReconectar = atual == Fonte.HEALTH && !conectada,
            faltaPermissao = atual == Fonte.HEALTH && conectada && !concedidas.containsAll(PERMISSOES),
            conviteDispensado = conviteEscondido,
            avisoVisto = avisoVisto,
        )
    }

    /** Lê os últimos [DIAS_HISTORICO] dias da fonte escolhida. */
    suspend fun carregar(pesoKg: Double, alturaCm: Int): Map<LocalDate, AtividadeDia> = when (fonte) {
        Fonte.HEALTH -> carregarHealth()
        Fonte.SENSOR -> carregarSensor(pesoKg, alturaCm)
        else -> emptyMap()
    }

    private suspend fun carregarHealth(): Map<LocalDate, AtividadeDia> {
        val concedidas = permissoesHealth()
        if (PERMISSAO_PASSOS !in concedidas) return emptyMap()
        val c = cliente()
        val zona = ZoneId.systemDefault()
        val hoje = LocalDate.now()
        val inicio = hoje.minusDays((DIAS_HISTORICO - 1).toLong())
        val metricas = buildSet {
            add(StepsRecord.COUNT_TOTAL)
            if (PERMISSAO_CALORIAS in concedidas) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
        }
        val porDia = c.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = metricas,
                timeRangeFilter = TimeRangeFilter.between(inicio.atStartOfDay(), hoje.plusDays(1).atStartOfDay()),
                timeRangeSlicer = Period.ofDays(1),
            ),
        )
        val dias = HashMap<LocalDate, AtividadeDia>()
        for (g in porDia) {
            val dia = g.startTime.toLocalDate()
            val passos = (g.result[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
            val kcal = g.result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories?.toInt()
            dias[dia] = AtividadeDia(passos = passos, kcal = kcal)
        }
        if (PERMISSAO_TREINOS in concedidas) {
            val sessoes = runCatching {
                c.readRecords(
                    ReadRecordsRequest(
                        ExerciseSessionRecord::class,
                        TimeRangeFilter.between(inicio.atStartOfDay(zona).toInstant(), hoje.plusDays(1).atStartOfDay(zona).toInstant()),
                    ),
                ).records
            }.getOrDefault(emptyList())
            for (s in sessoes.take(60)) {
                val dia = s.startTime.atZone(zona).toLocalDate()
                val minutos = java.time.Duration.between(s.startTime, s.endTime).toMinutes().toInt()
                // Calorias do treino: o que o mesmo app gravou nesse intervalo (ativas e, se faltar, as totais).
                val origem = s.metadata.dataOrigin.packageName
                val kcalTreino = (if (PERMISSAO_CALORIAS in concedidas) energia(c, ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL, s.startTime, s.endTime, origem) else null)
                    ?: (if (PERMISSAO_TOTAL in concedidas) energia(c, TotalCaloriesBurnedRecord.ENERGY_TOTAL, s.startTime, s.endTime, origem) else null)
                val treino = TreinoFeito(
                    nome = nomeDoExercicio(s.exerciseType, s.title),
                    minutos = minutos,
                    kcal = kcalTreino,
                    origem = nomeDaOrigem(s.metadata.dataOrigin.packageName),
                )
                val d = dias[dia] ?: AtividadeDia()
                dias[dia] = d.copy(treinos = d.treinos + treino)
            }
            // O gasto do dia nunca fica abaixo do que os treinos do dia somam (o relógio costuma gravar o treino à parte).
            for ((dia, d) in dias.entries.toList()) {
                val somaTreinos = d.treinos.sumOf { it.kcal ?: 0 }
                if (somaTreinos > (d.kcal ?: 0)) dias[dia] = d.copy(kcal = somaTreinos)
            }
        }
        return dias
    }

    private suspend fun energia(
        c: HealthConnectClient,
        metrica: AggregateMetric<Energy>,
        inicio: java.time.Instant,
        fim: java.time.Instant,
        origem: String,
    ): Int? = runCatching {
        c.aggregate(
            AggregateRequest(
                metrics = setOf(metrica),
                timeRangeFilter = TimeRangeFilter.between(inicio, fim),
                dataOriginFilter = setOf(DataOrigin(origem)),
            ),
        )[metrica]?.inKilocalories?.toInt()
    }.getOrNull()?.takeIf { it > 0 }

    // ---------- Sensor de passos do celular ----------

    private fun temSensor(): Boolean =
        (ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null

    fun sensorPermitido(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    /** Uma leitura do contador de passos (acumulado desde que o celular ligou). */
    private suspend fun lerContador(): Long? {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return null
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return null
        return kotlinx.coroutines.withTimeoutOrNull(3000) {
            suspendCancellableCoroutine<Long> { cont ->
                val ouvinte = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        sm.unregisterListener(this)
                        if (cont.isActive) cont.resume(e.values[0].toLong())
                    }
                    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
                }
                sm.registerListener(ouvinte, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                cont.invokeOnCancellation { sm.unregisterListener(ouvinte) }
            }
        }
    }

    private suspend fun carregarSensor(pesoKg: Double, alturaCm: Int): Map<LocalDate, AtividadeDia> {
        if (!sensorPermitido()) return emptyMap()
        val hoje = LocalDate.now()
        val agora = lerContador()
        if (agora != null) {
            val ultimoDia = prefs.getString("s_dia", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val ultimo = prefs.getLong("s_ultimo", -1L)
            // Base do dia: a última leitura do dia anterior (se foi ontem); senão começa do zero hoje.
            var base = prefs.getLong("s_base", -1L)
            if (ultimoDia != hoje) {
                base = if (ultimoDia == hoje.minusDays(1) && ultimo in 0..agora) ultimo else agora
            }
            // O contador volta a zero quando o celular reinicia.
            if (base < 0 || base > agora) base = 0
            prefs.edit()
                .putString("s_dia", hoje.toString())
                .putLong("s_base", base)
                .putLong("s_ultimo", agora)
                .putInt("s_passos_$hoje", (agora - base).toInt())
                .apply()
        }
        val dias = HashMap<LocalDate, AtividadeDia>()
        for (i in 0 until DIAS_HISTORICO) {
            val d = hoje.minusDays(i.toLong())
            val p = prefs.getInt("s_passos_$d", -1)
            if (p >= 0) {
                dias[d] = AtividadeDia(
                    passos = p,
                    kcal = estimarKcal(p, pesoKg, alturaCm),
                    km = estimarKm(p, alturaCm),
                    estimado = true,
                )
            }
        }
        return dias
    }
}
