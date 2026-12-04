package br.com.plateview.app

import br.com.plateview.app.dados.Objetivo
import br.com.plateview.app.dados.Perfil
import br.com.plateview.app.dados.Sexo
import br.com.plateview.app.dados.Treino
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfilTest {
    @Test
    fun tmbHomem() {
        // 10*80 + 6,25*180 - 5*30 + 5 = 1780
        assertEquals(1780.0, Perfil(Sexo.MASCULINO, 30, 80.0, 180).tmb, 0.01)
    }

    @Test
    fun tmbMulher() {
        // 10*60 + 6,25*165 - 5*28 - 161 = 1330,25
        assertEquals(1330.25, Perfil(Sexo.FEMININO, 28, 60.0, 165).tmb, 0.01)
    }

    @Test
    fun metaConsideraTreinoEObjetivo() {
        val base = Perfil(Sexo.MASCULINO, 30, 80.0, 180, Treino.MODERADO, Objetivo.MANTER)
        assertEquals(2760, base.metaKcal) // 1780 * 1,55 = 2759
        assertEquals(2350, base.copy(objetivo = Objetivo.EMAGRECER).metaKcal) // 2759 * 0,85
        assertEquals(3030, base.copy(objetivo = Objetivo.GANHAR).metaKcal) // 2759 * 1,10
    }

    @Test
    fun validaFaixas() {
        assertTrue(Perfil().valido)
        assertFalse(Perfil(idade = 5).valido)
        assertFalse(Perfil(pesoKg = 10.0).valido)
    }
}
