package br.app.pratocerto.dados

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Normalizer

@Serializable
data class Alimento(
    val id: Int,
    val nome: String,
    val categoria: String,
    val kcal: Double? = null,
    val proteina_g: Double? = null,
    val carboidrato_g: Double? = null,
    val gordura_g: Double? = null,
    val fibra_g: Double? = null,
    val sodio_mg: Double? = null,
)

@Serializable
private data class ArquivoTaco(val alimentos: List<Alimento>)

/** Nutrientes de uma porção. Valores ausentes na TACO contam como 0. */
data class Nutrientes(
    val kcal: Double = 0.0,
    val proteinaG: Double = 0.0,
    val carboidratoG: Double = 0.0,
    val gorduraG: Double = 0.0,
    val fibraG: Double = 0.0,
) {
    operator fun plus(o: Nutrientes) = Nutrientes(
        kcal + o.kcal, proteinaG + o.proteinaG, carboidratoG + o.carboidratoG,
        gorduraG + o.gorduraG, fibraG + o.fibraG,
    )
}

fun Alimento.porcao(gramas: Double): Nutrientes {
    val f = gramas / 100.0
    return Nutrientes(
        kcal = (kcal ?: 0.0) * f,
        proteinaG = (proteina_g ?: 0.0) * f,
        carboidratoG = (carboidrato_g ?: 0.0) * f,
        gorduraG = (gordura_g ?: 0.0) * f,
        fibraG = (fibra_g ?: 0.0) * f,
    )
}

class Taco(val alimentos: List<Alimento>) {
    private val porId = alimentos.associateBy { it.id }
    private val nomesNormalizados = alimentos.map { normalizar(it.nome) }

    fun porId(id: Int): Alimento? = porId[id]

    /** Busca sem acento e sem diferenciar maiúsculas; todas as palavras digitadas precisam aparecer. */
    fun buscar(texto: String, limite: Int = 50): List<Alimento> {
        val palavras = normalizar(texto).split(" ").filter { it.isNotBlank() }
        if (palavras.isEmpty()) return emptyList()
        return alimentos.indices
            .filter { i -> palavras.all { nomesNormalizados[i].contains(it) } }
            .sortedWith(compareBy({ !nomesNormalizados[it].startsWith(palavras[0]) }, { alimentos[it].nome.length }))
            .take(limite)
            .map { alimentos[it] }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun deJson(texto: String) = Taco(json.decodeFromString<ArquivoTaco>(texto).alimentos + Extras.todos)

        fun normalizar(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .replace(Regex("[^a-z0-9 ]"), " ")
                .replace(Regex(" +"), " ")
                .trim()
    }
}
