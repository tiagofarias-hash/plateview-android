package br.com.plateview.app.dados

import kotlin.math.roundToInt

enum class Sexo(val rotulo: String) { MASCULINO("Masculino"), FEMININO("Feminino") }

/** Quantas vezes por semana a pessoa treina; vira o fator de atividade sobre a TMB. */
enum class Treino(val rotulo: String, val detalhe: String, val fator: Double) {
    NAO("Não treino", "Dia a dia sem exercício", 1.2),
    POUCO("1 a 3 vezes", "por semana", 1.375),
    MODERADO("4 a 5 vezes", "por semana", 1.55),
    INTENSO("6 a 7 vezes", "por semana", 1.725),
}

enum class Objetivo(val rotulo: String, val ajuste: Double) {
    EMAGRECER("Emagrecer", 0.85),
    MANTER("Manter o peso", 1.0),
    GANHAR("Ganhar massa", 1.10),
}

data class Perfil(
    val sexo: Sexo = Sexo.MASCULINO,
    val idade: Int = 30,
    val pesoKg: Double = 70.0,
    val alturaCm: Int = 170,
    val treino: Treino = Treino.POUCO,
    val objetivo: Objetivo = Objetivo.MANTER,
) {
    /** Taxa metabólica basal pela equação de Mifflin-St Jeor (kcal/dia em repouso). */
    val tmb: Double
        get() = 10 * pesoKg + 6.25 * alturaCm - 5 * idade + if (sexo == Sexo.MASCULINO) 5 else -161

    /** Gasto total estimado: TMB x fator de atividade. */
    val gastoTotal: Double get() = tmb * treino.fator

    /** Meta de calorias: gasto total ajustado pelo objetivo, arredondada de 10 em 10. */
    val metaKcal: Int get() = ((gastoTotal * objetivo.ajuste) / 10).roundToInt() * 10

    val valido: Boolean
        get() = idade in 14..100 && pesoKg in 30.0..300.0 && alturaCm in 120..230
}

/** Meta de água do dia em ml: 35 ml por kg (arredondada de 50 em 50); sem peso informado, 2.000 ml. */
fun metaDeAgua(perfil: Perfil?): Int = perfil?.let { ((it.pesoKg * 35) / 50).roundToInt() * 50 } ?: 2000
