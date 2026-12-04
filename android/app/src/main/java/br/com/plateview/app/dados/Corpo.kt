package br.com.plateview.app.dados

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.roundToInt

/**
 * Uma pesagem: peso e, se a pessoa quiser, cintura e quadril (em cm).
 * [figuras] guarda as escolhas ("peito,quadril,barriga", de 1 a 4) quando as medidas vieram das figuras e não da fita.
 */
@kotlinx.serialization.Serializable
@Entity(tableName = "pesagens")
data class Pesagem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val data: String, // AAAA-MM-DD
    val pesoKg: Double,
    val cinturaCm: Double? = null,
    val quadrilCm: Double? = null,
    val figuras: String? = null,
) {
    val rcq: Double? get() = Corpo.rcq(cinturaCm, quadrilCm)
    val estimada: Boolean get() = figuras != null
}

/** Relação cintura-quadril (RCQ), com a referência da OMS. É um acompanhamento, não um diagnóstico. */
object Corpo {
    fun rcq(cintura: Double?, quadril: Double?): Double? =
        if (cintura != null && quadril != null && cintura > 0 && quadril > 0) cintura / quadril else null

    /** Acima desse valor a OMS considera risco aumentado: 0,90 (homens) e 0,85 (mulheres). */
    fun limite(sexo: Sexo) = if (sexo == Sexo.MASCULINO) 0.90 else 0.85

    fun acimaDoLimite(rcq: Double, sexo: Sexo) = rcq >= limite(sexo)

    fun formato(rcq: Double, sexo: Sexo) =
        if (acimaDoLimite(rcq, sexo)) "Formato de maçã (mais volume na barriga)" else "Formato de pêra ou equilibrado"

    val ROTULOS_PEITO = listOf("Estreito", "Médio", "Largo", "Bem largo")
    val ROTULOS_QUADRIL = listOf("Estreito", "Médio", "Largo", "Bem largo")
    val ROTULOS_BARRIGA = listOf("Reta", "Pouca", "Média", "Grande")

    // Proporções em relação à altura, usadas só para estimar as medidas quando a pessoa escolhe pelas figuras.
    private val CINTURA_ALTURA = doubleArrayOf(0.42, 0.48, 0.55, 0.63)
    private val QUADRIL_ALTURA = doubleArrayOf(0.50, 0.54, 0.58, 0.63)

    /** Estima (cintura, quadril) em cm a partir das figuras (1 a 4) e da altura. */
    fun estimar(quadril: Int, barriga: Int, alturaCm: Int): Pair<Double, Double> {
        val cintura = CINTURA_ALTURA[(barriga - 1).coerceIn(0, 3)] * alturaCm
        val quad = QUADRIL_ALTURA[(quadril - 1).coerceIn(0, 3)] * alturaCm
        return cintura.roundToInt().toDouble() to quad.roundToInt().toDouble()
    }

    fun codificarFiguras(peito: Int, quadril: Int, barriga: Int) = "$peito,$quadril,$barriga"
}
