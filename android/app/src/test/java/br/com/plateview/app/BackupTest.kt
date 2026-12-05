package br.com.plateview.app

import br.com.plateview.app.dados.ArquivoBackup
import br.com.plateview.app.dados.Combo
import br.com.plateview.app.dados.ItemCombo
import br.com.plateview.app.dados.ItemDiario
import br.com.plateview.app.dados.Perfil
import br.com.plateview.app.dados.PerfilBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupTest {
    @Test
    fun voltaIgualDepoisDeSalvarELer() {
        val original = ArquivoBackup(
            geradoEm = "2026-12-01T00:00:00",
            metaKcal = 2760,
            perfil = PerfilBackup.de(Perfil(idade = 31)),
            itens = listOf(ItemDiario(1, "2026-11-30", "Almoço", 3, "Arroz", 150.0, 192.0, 3.8, 41.0, 0.4, 1.0)),
            combos = listOf(Combo.de("Whey + banana", listOf(ItemCombo(1001, "Whey", 30.0), ItemCombo(182, "Banana", 100.0)))),
        )
        val lido = ArquivoBackup.deTexto(original.paraTexto())
        assertEquals(original, lido)
        assertEquals(2, lido.combos.single().itens.size)
        assertEquals(31, lido.perfil!!.paraPerfil().idade)
    }

    @Test
    fun recusaArquivoDeOutroApp() {
        try {
            ArquivoBackup.deTexto("""{"app":"Outro","versao":1}""")
            fail("devia recusar")
        } catch (e: IllegalArgumentException) {
            // esperado
        }
    }
}
