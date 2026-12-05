package br.com.plateview.app.dados

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Alimento que não vem da tabela TACO: produto de marca (Open Food Facts), foto do rótulo
 * ou cadastro da própria pessoa. Fica no celular e entra na busca como qualquer outro alimento.
 * Valores por 100 g. O id do [Alimento] é [ID_BASE] + id, para nunca bater com a TACO nem com os extras.
 */
@Serializable
@Entity(tableName = "alimentos_proprios")
data class AlimentoProprio(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val categoria: String,
    val kcal: Double,
    val proteinaG: Double,
    val carboidratoG: Double,
    val gorduraG: Double,
    val fibraG: Double,
    val sodioMg: Double? = null,
    /** Porção que entra já preenchida ao escolher o alimento. */
    val porcaoG: Double = 100.0,
    val origem: String,
    val codigo: String? = null,
    @androidx.room.ColumnInfo(defaultValue = "0") val liquido: Boolean = false,
    val criadoEm: Long = System.currentTimeMillis(),
) {
    fun paraAlimento() = Alimento(ID_BASE + id.toInt(), nome, categoria, kcal, proteinaG, carboidratoG, gorduraG, fibraG, sodioMg, liquido)

    companion object {
        const val ID_BASE = 100_000
    }
}
