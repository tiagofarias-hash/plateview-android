package br.com.plateview.app.dados

import kotlin.math.abs

/**
 * Calibração pessoal da foto: quando a pessoa corrige o peso que a foto estimou (ex.: a foto disse 90 g e a
 * balança deu 62 g), o app aprende a diferença daquele alimento e já ajusta as próximas fotos.
 * Aprende aos poucos (40% a cada correção) e nunca muda mais que pela metade ou 50% para cima, para uma
 * correção errada não estragar as próximas.
 */
object Calibracao {
    const val MIN = 0.5
    const val MAX = 1.5
    private const val PESO_NOVO = 0.4

    /** Novo fator depois de a pessoa salvar [final] gramas para um item que a foto estimou em [bruto] gramas. */
    fun novoFator(antigo: Double, bruto: Double, final: Double): Double {
        if (bruto <= 0 || final <= 0) return antigo
        val visto = (final / bruto).coerceIn(MIN, MAX)
        return (antigo * (1 - PESO_NOVO) + visto * PESO_NOVO).coerceIn(MIN, MAX)
    }

    /** Peso que vai para a tela: o da foto corrigido pelo fator e arredondado. */
    fun aplicar(bruto: Double, fator: Double): Double = Math.round(bruto * fator).toDouble()

    /** Se vale avisar a pessoa que o peso foi ajustado pelo histórico dela. */
    fun mudouBastante(fator: Double) = abs(fator - 1.0) >= 0.05
}
