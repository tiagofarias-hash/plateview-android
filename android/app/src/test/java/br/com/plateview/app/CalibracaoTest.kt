package br.com.plateview.app

import br.com.plateview.app.dados.Calibracao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibracaoTest {
    @Test
    fun aprendeAosPoucosComACorrecao() {
        // Foto disse 90 g, balança deu 62 g: o fator cai, mas não de uma vez.
        val f1 = Calibracao.novoFator(1.0, 90.0, 62.0)
        assertEquals(0.876, f1, 0.01)
        // Na próxima foto de 90 g, o app já sugere uns 79 g; se a pessoa corrigir de novo, chega mais perto.
        assertEquals(79.0, Calibracao.aplicar(90.0, f1), 0.1)
        val f2 = Calibracao.novoFator(f1, 90.0, 62.0)
        assertTrue(f2 < f1)
        assertTrue(Calibracao.mudouBastante(f1))
    }

    @Test
    fun correcaoAbsurdaTemLimite() {
        assertEquals(0.8, Calibracao.novoFator(1.0, 100.0, 1.0), 0.001) // 1% vira 50%, e só 40% disso entra
        assertEquals(1.0, Calibracao.novoFator(1.0, 0.0, 50.0), 0.001)
        assertFalse(Calibracao.mudouBastante(1.02))
    }

    @Test
    fun correcaoVaiSoComAlimentoEPesos() {
        val texto = kotlinx.serialization.json.Json.encodeToString(
            br.com.plateview.app.api.CorrecaoPeso.serializer(),
            br.com.plateview.app.api.CorrecaoPeso(182, 90.0, 41.0),
        )
        assertEquals("""{"taco_id":182,"bruto":90.0,"final":41.0}""", texto)
    }
}
