package br.com.plateview.app

import br.com.plateview.app.atividade.Atividade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AtividadeTest {
    @Test
    fun `estimativa por passos fica numa faixa razoavel`() {
        // 6.420 passos, 70 kg, 170 cm: cerca de 4,5 km e uns 170 kcal.
        val kcal = Atividade.estimarKcal(6420, 70.0, 170)
        assertTrue("kcal=$kcal", kcal in 140..200)
        val km = Atividade.estimarKm(6420, 170)
        assertTrue("km=$km", km in 4.2..4.8)
        assertEquals(0, Atividade.estimarKcal(0, 70.0, 170))
    }

    @Test
    fun `mais peso gasta mais`() {
        assertTrue(Atividade.estimarKcal(8000, 90.0, 175) > Atividade.estimarKcal(8000, 60.0, 175))
    }

    @Test
    fun `reconhece o app de origem`() {
        assertEquals("Samsung Health", Atividade.nomeDaOrigem("com.sec.android.app.shealth"))
        assertEquals("Strava", Atividade.nomeDaOrigem("com.strava"))
        assertEquals("Garmin", Atividade.nomeDaOrigem("com.garmin.android.apps.connectmobile"))
        assertNull(Atividade.nomeDaOrigem("com.exemplo.outro"))
        assertNull(Atividade.nomeDaOrigem(null))
    }

    @Test
    fun `usa o titulo do treino quando existe`() {
        assertEquals("Spinning", Atividade.nomeDoExercicio(0, "Spinning"))
        assertEquals("Treino", Atividade.nomeDoExercicio(9999, null))
        assertEquals("Outro exercício", Atividade.nomeDoExercicio(0, null))
    }
}
