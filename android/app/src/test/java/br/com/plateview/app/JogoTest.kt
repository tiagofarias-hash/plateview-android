package br.com.plateview.app

import br.com.plateview.app.dados.Jogo
import br.com.plateview.app.dados.LinhaRefeicao
import br.com.plateview.app.dados.Nivel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JogoTest {
    private val hoje = LocalDate.of(2026, 12, 1)

    private fun dia(atras: Int, vararg refeicoes: Pair<String, Double>, fibra: Double = 0.0) =
        refeicoes.map { (r, kcal) -> LinhaRefeicao(hoje.minusDays(atras.toLong()).toString(), r, kcal, fibra / refeicoes.size) }

    @Test
    fun semRegistroNaoTemPontosNemSequencia() {
        val p = Jogo.calcular(emptyList(), hoje, 2000, 0)
        assertEquals(0, p.pontos)
        assertEquals(Nivel.SEMENTE, p.nivel)
        assertEquals(0, p.sequenciaAtual)
        assertEquals(0, p.conquistasDesbloqueadas)
    }

    @Test
    fun diaCompletoNaMetaDa80Pontos() {
        // café + almoço + jantar (30) + dia completo (20) + na meta (30) = 80
        val p = Jogo.calcular(dia(0, "Café da manhã" to 500.0, "Almoço" to 800.0, "Jantar" to 700.0), hoje, 2000, 0)
        assertEquals(80, p.pontos)
        assertTrue(p.conquistas.first { it.id == "completo" }.desbloqueada)
        assertTrue(p.conquistas.first { it.id == "meta1" }.desbloqueada)
    }

    @Test
    fun umaRefeicaoSoNaoContaComoNaMeta() {
        val p = Jogo.calcular(dia(0, "Almoço" to 2000.0), hoje, 2000, 0)
        assertEquals(10, p.pontos)
        assertFalse(p.conquistas.first { it.id == "meta1" }.desbloqueada)
    }

    @Test
    fun sequenciaContaDiasSeguidos() {
        val linhas = dia(0, "Almoço" to 600.0) + dia(1, "Almoço" to 600.0) + dia(2, "Almoço" to 600.0) + dia(5, "Almoço" to 600.0)
        val p = Jogo.calcular(linhas, hoje, 2000, 0)
        assertEquals(3, p.sequenciaAtual)
        assertEquals(3, p.melhorSequencia)
        assertTrue(p.conquistas.first { it.id == "seq3" }.desbloqueada)
    }

    @Test
    fun hojeSemRegistroNaoQuebraASequencia() {
        val linhas = dia(1, "Almoço" to 600.0) + dia(2, "Almoço" to 600.0)
        assertEquals(2, Jogo.calcular(linhas, hoje, 2000, 0).sequenciaAtual)
    }

    @Test
    fun pularUmDiaZeraASequenciaAtual() {
        val linhas = dia(2, "Almoço" to 600.0) + dia(3, "Almoço" to 600.0)
        val p = Jogo.calcular(linhas, hoje, 2000, 0)
        assertEquals(0, p.sequenciaAtual)
        assertEquals(2, p.melhorSequencia)
    }

    @Test
    fun nivelSobeComOsPontos() {
        // 25 dias com 5 refeições = 25 * 50 = 1250 pontos, + bônus de dia completo (25 * 20) = 1750 → Árvore
        val linhas = (0 until 25).flatMap {
            dia(it, "Café da manhã" to 300.0, "Almoço" to 300.0, "Lanche" to 100.0, "Jantar" to 300.0, "Lanche da noite" to 100.0)
        }
        val p = Jogo.calcular(linhas, hoje, 5000, 0)
        assertEquals(1750, p.pontos)
        assertEquals(Nivel.ARVORE, p.nivel)
        assertEquals(Nivel.FLORESTA, p.proximoNivel)
    }

    @Test
    fun comboELibradoPeloNumeroDeCombos() {
        assertTrue(Jogo.calcular(emptyList(), hoje, 2000, 1).conquistas.first { it.id == "combo" }.desbloqueada)
    }

    @Test
    fun metaDeAguaBatidaDaPontosEConquista() {
        val dia = hoje.toString()
        val p = Jogo.calcular(emptyList(), hoje, 2000, 0, aguaPorDia = mapOf(dia to 2500), metaAguaMl = 2450)
        assertEquals(10, p.pontos)
        assertTrue(p.conquistas.first { it.id == "agua1" }.desbloqueada)
        assertFalse(p.conquistas.first { it.id == "agua7" }.desbloqueada)
        // sem bater a meta, nada de pontos
        assertEquals(0, Jogo.calcular(emptyList(), hoje, 2000, 0, aguaPorDia = mapOf(dia to 2000), metaAguaMl = 2450).pontos)
    }

    @Test
    fun metaDeAguaPeloPeso() {
        assertEquals(2450, br.com.plateview.app.dados.metaDeAgua(br.com.plateview.app.dados.Perfil(pesoKg = 70.0)))
        assertEquals(2000, br.com.plateview.app.dados.metaDeAgua(null))
    }
}
