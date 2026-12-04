package br.com.plateview.app

import br.com.plateview.app.dados.Corpo
import br.com.plateview.app.dados.Perfil
import br.com.plateview.app.dados.Pesagem
import br.com.plateview.app.dados.Sexo
import br.com.plateview.app.lembretes.FrequenciaPeso
import br.com.plateview.app.lembretes.LembretePeso
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CorpoTest {
    @Test
    fun rcqEOLimiteDaOms() {
        assertEquals(0.8, Corpo.rcq(80.0, 100.0)!!, 0.0001)
        assertNull(Corpo.rcq(null, 100.0))
        assertNull(Corpo.rcq(80.0, 0.0))
        assertTrue(Corpo.acimaDoLimite(0.90, Sexo.MASCULINO))
        assertFalse(Corpo.acimaDoLimite(0.89, Sexo.MASCULINO))
        assertTrue(Corpo.acimaDoLimite(0.85, Sexo.FEMININO))
        assertFalse(Corpo.acimaDoLimite(0.84, Sexo.FEMININO))
    }

    @Test
    fun figurasGeramMedidasCrescentes() {
        val (c1, q1) = Corpo.estimar(quadril = 2, barriga = 1, alturaCm = 170)
        val (c4, _) = Corpo.estimar(quadril = 2, barriga = 4, alturaCm = 170)
        assertTrue(c4 > c1)
        assertNotNull(Pesagem(data = "2026-12-04", pesoKg = 70.0, cinturaCm = c1, quadrilCm = q1, figuras = "2,2,1").rcq)
        assertTrue(Pesagem(data = "2026-12-04", pesoKg = 70.0, figuras = "1,1,1").estimada)
    }

    @Test
    fun medidasNaoMudamAMetaMasOPesoMuda() {
        val p = Perfil(pesoKg = 80.0)
        assertTrue(p.copy(pesoKg = 75.0).metaKcal < p.metaKcal)
    }

    @Test
    fun lembreteDePesagemRespeitaOPrazo() {
        val hoje = LocalDate.of(2026, 12, 6)
        assertTrue(LembretePeso.precisaAvisar(FrequenciaPeso.SEMANAL, LocalDate.of(2026, 11, 29), hoje))
        assertFalse(LembretePeso.precisaAvisar(FrequenciaPeso.SEMANAL, LocalDate.of(2026, 12, 3), hoje))
        assertFalse(LembretePeso.precisaAvisar(FrequenciaPeso.QUINZENAL, LocalDate.of(2026, 11, 28), hoje))
        assertTrue(LembretePeso.precisaAvisar(FrequenciaPeso.QUINZENAL, LocalDate.of(2026, 11, 21), hoje))
        assertFalse(LembretePeso.precisaAvisar(FrequenciaPeso.DESLIGADO, null, hoje))
        assertTrue(LembretePeso.precisaAvisar(FrequenciaPeso.MENSAL, null, hoje))
    }

    @Test
    fun lembreteCaiNoDomingoDeManha() {
        val quinta = LocalDateTime.of(2026, 12, 3, 23, 0)
        val alvo = quinta.plus(LembretePeso.esperaAte(quinta))
        assertEquals(java.time.DayOfWeek.SUNDAY, alvo.dayOfWeek)
        assertEquals(9, alvo.hour)
    }
}
