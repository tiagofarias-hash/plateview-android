package br.app.pratocerto

import br.app.pratocerto.dados.Taco
import br.app.pratocerto.dados.porcao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TacoTest {
    // Os testes rodam a partir de android/app; a tabela fica em /data na raiz do repositório.
    private val taco = Taco.deJson(File("../../data/taco.json").readText())

    @Test
    fun carregaTodosOsAlimentos() {
        assertEquals(597, taco.alimentos.count { it.id < 1000 })
        assertEquals(5, taco.alimentos.count { it.id >= 1000 }) // suplementos extras
    }

    @Test
    fun calculaPorcao() {
        val arroz = taco.porId(3)!! // Arroz, tipo 1, cozido: ~128 kcal em 100 g
        val n = arroz.porcao(150.0)
        assertEquals(192.4, n.kcal, 0.5)
        assertEquals(3.8, n.proteinaG, 0.1)
    }

    @Test
    fun buscaIgnoraAcentoEMaiusculas() {
        val r = taco.buscar("FEIJAO carioca")
        assertTrue(r.isNotEmpty())
        assertTrue(r.all { it.nome.startsWith("Feijão, carioca") })
    }

    @Test
    fun buscaVaziaNaoRetornaNada() {
        assertTrue(taco.buscar("   ").isEmpty())
    }

    @Test
    fun refeicaoPeloHorario() {
        assertEquals("Café da manhã", refeicaoPeloHorario(7))
        assertEquals("Almoço", refeicaoPeloHorario(12))
        assertEquals("Lanche", refeicaoPeloHorario(16))
        assertEquals("Jantar", refeicaoPeloHorario(20))
        assertEquals("Lanche da noite", refeicaoPeloHorario(22))
        assertEquals("Lanche da noite", refeicaoPeloHorario(2))
    }
}
