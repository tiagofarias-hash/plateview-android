package br.com.plateview.app

import br.com.plateview.app.dados.Taco
import br.com.plateview.app.dados.ordenarPorUso
import br.com.plateview.app.dados.porcao
import br.com.plateview.app.dados.porcaoDoProduto
import br.com.plateview.app.dados.porcaoPadrao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TacoTest {
    // Os testes rodam a partir de android/app; a tabela fica em /data na raiz do repositório.
    private val taco = Taco.deJson(File("../../data/taco.json").readText())

    @Test
    fun carregaTodosOsAlimentos() {
        assertEquals(593, taco.alimentos.count { it.id < 1000 }) // 597 menos 4 itens sem calorias na tabela original
        assertEquals(395, taco.alimentos.count { it.id in 1000..9999 }) // suplementos e comidas extras
        assertEquals(658, taco.alimentos.count { it.rede != null }) // cardápios oficiais das redes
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
        assertTrue(r.all { Taco.normalizar(it.nome).let { n -> n.contains("feijao") && n.contains("carioca") } })
    }

    @Test
    fun buscaEntendeNomesRegionais() {
        assertTrue(taco.buscar("cacetinho").any { it.nome == "Pão, trigo, francês" })
        assertTrue(taco.buscar("branquinho").any { it.nome.startsWith("Beijinho") })
        assertTrue(taco.buscar("negrinho").any { it.nome == "Brigadeiro" })
        assertTrue(taco.buscar("acarajé quente").any { it.nome == "Acarajé" })
        assertTrue(taco.buscar("queijo minas padrão").any { it.nome == "Queijo minas padrão" })
        assertTrue(taco.buscar("careca").any { it.nome == "Pão, trigo, francês" })
        assertTrue(taco.buscar("pão de água").any { it.nome == "Pão, trigo, francês" })
        assertTrue(taco.buscar("massinha").any { it.nome == "Pão doce, massinha" })
        assertTrue(taco.buscar("macaxeira").any { it.nome.startsWith("Mandioca") })
        assertTrue(taco.buscar("aipim cozido").any { it.nome == "Mandioca, cozida" })
        assertTrue(taco.buscar("bolacha").any { it.nome.startsWith("Biscoito") })
        assertTrue(taco.buscar("carne seca").any { it.nome.contains("charque") })
        assertTrue(taco.buscar("macarrão cozido").any { it.nome.startsWith("Macarrão, espaguete") })
        assertTrue(taco.buscar("pizza").isNotEmpty())
        for (grafia in listOf("mussarela", "muçarela", "mozzarella", "queijo mussarela")) {
            assertTrue(grafia, taco.buscar(grafia).any { it.nome == "Queijo, mozarela" })
        }
        assertTrue(taco.buscar("peito de peru").any { it.nome.startsWith("Peru") })
        assertTrue(taco.buscar("linguiça calabresa").any { it.nome.startsWith("Linguiça calabresa") })
    }

    @Test
    fun nenhumAlimentoDaBuscaFicaSemCalorias() {
        assertTrue(taco.alimentos.filter { it.kcal == null }.all { it.nome.startsWith("Sal") })
        // O id antigo do leite (usado pela análise de foto) aponta para a versão com calorias.
        assertEquals(61.0, taco.porId(458)!!.kcal!!, 0.01)
        assertEquals(35.0, taco.porId(457)!!.kcal!!, 0.01)
    }

    @Test
    fun nomesSemVirgulaEEmPortuguesDoBrasil() {
        assertEquals("Queijo mussarela", taco.porId(463)!!.nomeExibido)
        assertEquals("Pão francês", taco.porId(53)!!.nomeExibido)
        assertEquals("Leite de vaca integral UHT", taco.porId(458)!!.nomeExibido)
        assertEquals("Feijão carioca cozido", taco.porId(561)!!.nomeExibido)
        assertTrue(taco.alimentos.none { ',' in it.nomeExibido })
    }

    @Test
    fun bebidasSaoMedidasEmMl() {
        for (id in listOf(458, 457, 1141, 1142, 480, 478, 471, 209)) assertEquals("id $id", "ml", taco.porId(id)!!.unidade)
        // Pós, queijos e comidas continuam em g.
        for (id in listOf(456, 459, 453, 463, 3, 53, 511)) assertEquals("id $id", "g", taco.porId(id)!!.unidade)
    }

    @Test
    fun achaCafesEVariacoesRegionais() {
        assertTrue(taco.buscar("café preto").any { it.nome == "Café preto, coado, sem açúcar" })
        assertTrue(taco.buscar("cafezinho").any { it.nome.startsWith("Café preto") })
        assertTrue(taco.buscar("café com leite").any { it.nome == "Café com leite, sem açúcar" })
        assertTrue(taco.buscar("café com leite").any { it.nome == "Café com leite, com açúcar" })
        assertTrue(taco.buscar("pingado").any { it.nome.startsWith("Pingado") })
        assertTrue(taco.buscar("pingo").any { it.nome.startsWith("Pingado") })
        assertTrue(taco.buscar("média").any { it.nome.startsWith("Café com leite") })
        assertTrue(taco.buscar("capuccino").any { it.nome.startsWith("Cappuccino") })
        assertTrue(taco.buscar("nescau").any { it.nome.startsWith("Achocolatado") })
        assertTrue(taco.buscar("whey isolado").isNotEmpty())
        assertTrue(taco.buscar("whey").size >= 3)
        // Laranja de umbigo = laranja-baía, mesmo digitada errada.
        assertTrue(taco.buscar("laranja de umbigo").any { it.nome.startsWith("Laranja, baía, crua") })
        assertTrue(taco.buscar("laranja imbigo").any { it.nome.startsWith("Laranja, baía, crua") })
        assertTrue(taco.buscar("umbigo").any { it.nome.startsWith("Laranja, baía") })
        assertTrue(taco.buscar("laranja do céu").any { it.nome.startsWith("Laranja, lima, crua") })
        assertTrue(taco.buscar("enroladinho de queijo").any { it.nome == "Enroladinho de queijo" })
        assertTrue(taco.buscar("enroladinho queijo").any { it.nome == "Enroladinho de queijo" })
        assertTrue(taco.buscar("matambrito").any { it.id == 1350 })
        assertTrue(taco.buscar("matambre de porco").any { it.id == 1351 })
        assertTrue(taco.buscar("matambre suíno").any { it.id == 1351 })
        assertTrue(taco.buscar("vazio").any { it.id == 1352 })
        assertTrue(taco.buscar("fraldão").any { it.id == 1352 })
        assertTrue(taco.buscar("entrecot").any { it.nome.contains("contra-filé") })
        assertTrue(taco.buscar("bife de chorizo").any { it.nome.contains("contra-filé") })
        assertTrue(taco.buscar("tira de assado").any { it.nome.contains("ostela") })
        assertTrue(taco.buscar("linguiça toscana").any { it.nome.contains("porco") })
        assertTrue(taco.buscar("cordeiro").size >= 2)
        assertTrue(taco.buscar("bolo formigueiro").any { it.nome.startsWith("Bolo formigueiro") })
        assertTrue(taco.buscar("bolo de banana").any { it.nome == "Bolo de banana" })
        assertTrue(taco.buscar("bolo de milho").size >= 2)
        assertTrue(taco.buscar("milho verde").any { it.nome.startsWith("Milho verde cozido") })
        assertTrue(taco.buscar("pamonha").size >= 3)
        assertTrue(taco.buscar("pipoca").size >= 3)
        assertTrue(taco.buscar("torresmo").isNotEmpty())
        assertTrue(taco.buscar("espetinho").size >= 3)
        assertTrue(taco.buscar("espetinho de queijo").any { it.nome.startsWith("Espetinho de queijo coalho") })
        assertTrue(taco.buscar("pastel de camarão").isNotEmpty())
        assertTrue(taco.buscar("croissant").size >= 2)
        assertTrue(taco.buscar("matambre assado").any { it.id == 1349 })
        // Pastéis doces: a pessoa digita sem acento e com "e" no meio.
        assertTrue(taco.buscar("maca e canela").any { it.nome.startsWith("Pastel de maçã") })
        assertTrue(taco.buscar("pastel de banana").any { it.nome.startsWith("Pastel de banana") })
        assertTrue(taco.buscar("pastel doce de leite").any { it.nome.startsWith("Pastel de doce de leite") })
        assertTrue(taco.buscar("cafe").any { it.nome.startsWith("Café") })
        for (id in listOf(1150, 1152, 1154, 1155, 1156)) assertEquals("ml", taco.porId(id)!!.unidade)
    }

    @Test
    fun sugereOQueAPessoaUsaNaRefeicao() {
        val leites = taco.buscar("leite")
        val integral = leites.first { it.nome.contains("integral") && !it.nome.contains("pó") }
        val desnatado = leites.first { it.nome.contains("desnatado") && !it.nome.contains("pó") }
        // Quem toma desnatado no café da manhã vê o desnatado primeiro, mesmo que use mais o integral no resto do dia.
        val r = ordenarPorUso(leites, naRefeicao = mapOf(desnatado.id to 4), geral = mapOf(integral.id to 9, desnatado.id to 4))
        assertEquals(desnatado.id, r.first().id)
        // Sem uso na refeição, vale o uso geral; sem nenhum uso, a ordem da busca fica.
        assertEquals(integral.id, ordenarPorUso(leites, emptyMap(), mapOf(integral.id to 9)).first().id)
        assertEquals(leites, ordenarPorUso(leites, emptyMap(), emptyMap()))
    }

    @Test
    fun achaOsTiposDeLeite() {
        for (tipo in listOf("semidesnatado", "desnatado", "integral", "sem lactose")) {
            assertTrue(tipo, taco.buscar("leite $tipo").isNotEmpty())
        }
        assertTrue(taco.buscar("leite semidesnatado").any { it.nome == "Leite semidesnatado, UHT" })
        assertTrue(taco.buscar("leite sem lactose").size >= 3)
    }

    @Test
    fun sugereEnquantoDigita() {
        assertTrue(taco.buscar("cace").any { it.nome == "Pão, trigo, francês" })
        assertTrue(taco.buscar("care").any { it.nome == "Pão, trigo, francês" })
        assertTrue(taco.buscar("cacetin").any { it.nome == "Pão, trigo, francês" })
        assertTrue(taco.buscar("mass").any { it.nome == "Pão doce, massinha" })
        assertTrue(taco.buscar("muss").any { it.nome == "Queijo, mozarela" })
        assertTrue(taco.buscar("macax").any { it.nome.startsWith("Mandioca") })
        // Resultado direto continua na frente das sugestões.
        assertTrue(taco.buscar("pao").first().nome.startsWith("Pão"))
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

    @Test
    fun porcoesPadraoCoerentes() {
        assertEquals(30.0, porcaoPadrao("Whey protein", "", false), 0.1)
        assertEquals(40.0, porcaoPadrao("Queijo mussarela", "", false), 0.1)
        assertEquals(50.0, porcaoPadrao("Pão francês", "", false), 0.1)
        assertEquals(200.0, porcaoPadrao("Leite integral", "", true), 0.1)
        assertEquals(50.0, porcaoPadrao("Café preto", "", true), 0.1)
    }

    @Test
    fun embalagemGrandeNaoViraPorcaoDeSuplemento() {
        assertEquals(30.0, porcaoDoProduto("Whey protein", false, 400.0), 0.1)
    }

    @Test
    fun achaArrozBrancoEGraos() {
        assertEquals("Arroz branco cozido", taco.buscar("arroz branco cozido").first().nomeExibido)
        assertTrue(taco.buscar("arroz branco cru").any { it.nomeExibido == "Arroz branco cru" })
        assertTrue(taco.buscar("psyllium").any { it.id == 1160 })
        assertTrue(taco.buscar("psilio").any { it.id == 1160 })
        assertTrue(taco.buscar("chia").isNotEmpty())
        assertTrue(taco.buscar("quinoa").isNotEmpty())
        assertTrue(taco.buscar("panqueca").any { it.id == 1185 })
        assertTrue(taco.buscar("panq").any { it.id == 1185 })
        assertTrue(taco.buscar("nhoque").isNotEmpty())
        assertTrue(taco.buscar("sushi").isNotEmpty())
        assertTrue(taco.buscar("x tudo").isNotEmpty())
        assertTrue(taco.buscar("canja").isNotEmpty())
        assertEquals(5.0, porcaoPadrao("Psyllium, casca em pó", "Sementes", false), 0.1)
    }

    @Test
    fun achaItensDasRedesPeloNomeEPelaRede() {
        val bigMac = taco.buscar("big mac").first()
        assertEquals("McDonald's", bigMac.rede)
        assertTrue(taco.buscar("kfc").size >= 40)
        assertTrue(taco.buscar("mcdonalds").any { it.rede == "McDonald's" })
        assertTrue(taco.buscar("bobs").any { it.rede == "Bob's" })
        assertTrue(taco.buscar("whopper").any { it.rede == "Burger King" })
        assertTrue(taco.buscar("coxa crocante").any { it.rede == "KFC" })
    }

    @Test
    fun itensDeRedeTemPorcaoOficialEIdsUnicos() {
        val redes = taco.alimentos.filter { it.rede != null }
        assertEquals(redes.size, redes.map { it.id }.toSet().size)
        assertTrue(redes.all { it.id in 20000..89999 && (it.porcaoPadraoG ?: 0.0) > 0.0 })
        val coca = redes.first { it.rede == "KFC" && it.nome.startsWith("Coca-Cola 400") }
        assertEquals(400.0, porcaoPadrao(coca), 0.1)
        assertEquals(168.0, coca.porcao(porcaoPadrao(coca)).kcal, 1.0) // 168 kcal no copo de 400 ml, como no site da KFC
    }
}
