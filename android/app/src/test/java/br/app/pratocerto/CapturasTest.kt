package br.app.pratocerto

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.runtime.Composable
import br.app.pratocerto.dados.Alimento
import br.app.pratocerto.dados.ItemDiario
import br.app.pratocerto.dados.Taco
import br.app.pratocerto.dados.porcao
import br.app.pratocerto.ui.TelaBusca
import br.app.pratocerto.ui.TelaDiario
import br.app.pratocerto.ui.TelaRevisao
import br.app.pratocerto.ui.TemaPratoCerto
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Capturas de tela das telas principais, em modo claro e escuro.
 * Rode `./gradlew recordPaparazziDebug`; as imagens ficam em app/src/test/snapshots/images.
 */
class CapturasTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, maxPercentDifference = 0.1)

    private val taco = Taco.deJson(File("../../data/taco.json").readText())
    private val hoje = LocalDate.of(2026, 11, 30)

    private fun item(id: Long, refeicao: String, tacoId: Int, gramas: Double): ItemDiario {
        val a = taco.porId(tacoId)!!
        val n = a.porcao(gramas)
        return ItemDiario(
            id = id, data = hoje.toString(), refeicao = refeicao, tacoId = tacoId,
            nome = a.nome.split(",").take(2).joinToString(","), gramas = gramas,
            kcal = n.kcal, proteinaG = n.proteinaG, carboidratoG = n.carboidratoG, gorduraG = n.gorduraG, fibraG = n.fibraG,
        )
    }

    private fun buscarId(prefixo: String): Alimento = taco.alimentos.first { it.nome.startsWith(prefixo) }

    private val itensDia by lazy {
        listOf(
            item(1, "Café da manhã", buscarId("Pão, trigo, francês").id, 50.0),
            item(2, "Café da manhã", buscarId("Banana, prata").id, 90.0),
            item(3, "Almoço", 3, 150.0),
            item(4, "Almoço", buscarId("Feijão, carioca, cozido").id, 120.0),
            item(5, "Almoço", buscarId("Frango, peito, sem pele, grelhado").id, 120.0),
        )
    }

    private fun revisao() = Revisao(
        itens = listOf(
            ItemRevisao(1, taco.porId(3), "Arroz branco", 150.0, "alta"),
            ItemRevisao(2, buscarId("Feijão, carioca, cozido"), "Feijão carioca", 100.0, "alta"),
            ItemRevisao(3, buscarId("Frango, peito, sem pele, grelhado"), "Peito de frango grelhado", 120.0, "media"),
            ItemRevisao(4, null, "Molho da casa", 30.0, "baixa"),
        ),
        observacao = "A farofa ficou parcialmente escondida. Confira se ela está na lista.",
        refeicao = "Almoço",
    )

    private fun captura(escuro: Boolean, conteudo: @Composable () -> Unit) =
        paparazzi.snapshot { TemaPratoCerto(escuro = escuro) { conteudo() } }

    @Composable
    private fun Diario(vazio: Boolean = false) = TelaDiario(
        dia = hoje, hoje = hoje, itens = if (vazio) emptyList() else itensDia, meta = 2000,
        onDiaAnterior = {}, onProximoDia = {}, onEditarMeta = {}, onApagar = {}, onCamera = {}, onGaleria = {}, onBuscar = {},
    )

    @Composable
    private fun Revisao_(carregando: Boolean = false) = TelaRevisao(
        r = if (carregando) Revisao(carregando = true) else revisao(), foto = null,
        onCancelar = {}, onSalvar = {}, onRefeicao = {}, onGramas = { _, _ -> }, onRemover = {}, onTrocar = {}, onAdicionar = {},
    )

    @Composable
    private fun Busca(texto: String) = TelaBusca(
        texto = texto, onTexto = {}, resultados = taco.buscar(texto), onEscolher = {}, onFechar = {}, focarAoAbrir = false,
    )

    @Test fun diarioClaro() = captura(false) { Diario() }
    @Test fun diarioEscuro() = captura(true) { Diario() }
    @Test fun diarioVazio() = captura(false) { Diario(vazio = true) }
    @Test fun revisaoClaro() = captura(false) { Revisao_() }
    @Test fun revisaoEscuro() = captura(true) { Revisao_() }
    @Test fun revisaoCarregando() = captura(false) { Revisao_(carregando = true) }
    @Test fun buscaClaro() = captura(false) { Busca("feijao") }
    @Test fun buscaSugestoesEscuro() = captura(true) { Busca("") }
}
