package br.com.plateview.app

import br.com.plateview.app.api.OpenFoodFacts
import br.com.plateview.app.api.ProdutoExterno
import br.com.plateview.app.dados.AlimentoProprio
import br.com.plateview.app.dados.Taco
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExternoTest {
    private val busca = """
        {"count": 3, "products": [
          {"code":"7891515901356","product_name":"Lasanha bolonhesa","brands":"Sadia,Perdigão","serving_quantity":"300",
           "nutriments":{"energy-kcal_100g":146,"proteins_100g":6.2,"carbohydrates_100g":17.5,"fat_100g":5.4,"fiber_100g":1.1,"sodium_100g":0.35}},
          {"code":"1","product_name":"Sem calorias","nutriments":{}},
          {"code":"2","product_name":"","nutriments":{"energy-kcal_100g":100}},
          {"code":"3","product_name":"Biscoito","brands":"","nutriments":{"energy_100g":1883,"proteins_100g":"7,5"}}
        ]}
    """.trimIndent()

    @Test
    fun leBuscaEIgnoraProdutosSemDados() {
        val r = OpenFoodFacts.produtosDaBusca(Json.parseToJsonElement(busca))
        assertEquals(2, r.size)
        val lasanha = r[0]
        assertEquals("Lasanha bolonhesa (Sadia)", lasanha.titulo)
        assertEquals(146.0, lasanha.kcal, 0.01)
        assertEquals(350.0, lasanha.sodioMg!!, 0.01)
        assertEquals(300.0, lasanha.porcaoG!!, 0.01)
        // Só energia em kJ: converte para kcal; vírgula decimal em texto também vale.
        assertEquals(450.0, r[1].kcal, 1.0)
        assertEquals(7.5, r[1].proteinaG, 0.01)
    }

    @Test
    fun reconheceBebidaPelaEmbalagem() {
        val suco = """{"code":"9","product_name":"Suco de uva","serving_size":"200 ml","nutriments":{"energy-kcal_100g":60}}"""
        val p = OpenFoodFacts.produto(Json.parseToJsonElement(suco) as kotlinx.serialization.json.JsonObject)!!
        assertTrue(p.liquido)
        assertTrue(p.paraProprio().liquido)
        assertEquals("ml", p.paraProprio().paraAlimento().unidade)
        val barra = """{"code":"8","product_name":"Barra de cereal","serving_size":"25 g","quantity":"75 g","nutriments":{"energy-kcal_100g":390}}"""
        assertTrue(!OpenFoodFacts.produto(Json.parseToJsonElement(barra) as kotlinx.serialization.json.JsonObject)!!.liquido)
        // Sem informação de embalagem, o nome decide ("Leite semidesnatado Parmalat").
        assertTrue(ProdutoExterno(nome = "Leite semidesnatado", marca = "Parmalat", kcal = 46.0).paraProprio().liquido)
    }

    @Test
    fun leProdutoPorCodigo() {
        val achou = """{"status":1,"product":{"code":"7891","product_name":"Danone natural","nutriments":{"energy-kcal_100g":60}}}"""
        assertEquals("Danone natural", OpenFoodFacts.produtoDoCodigo(Json.parseToJsonElement(achou))?.titulo)
        assertNull(OpenFoodFacts.produtoDoCodigo(Json.parseToJsonElement("""{"status":0,"status_verbose":"product not found"}""")))
    }

    @Test
    fun alimentoProprioEntraNaBusca() {
        val taco = Taco.deJson(File("../../data/taco.json").readText())
        val p = ProdutoExterno(nome = "Biscoitinho exótico do mercado", kcal = 400.0, proteinaG = 8.0, carboidratoG = 40.0, gorduraG = 22.0, origem = "Criado por você")
            .paraProprio().copy(id = 7)
        val comProprio = taco.comProprios(listOf(p.paraAlimento()))
        val achado = comProprio.buscar("exotico").single()
        assertEquals(AlimentoProprio.ID_BASE + 7, achado.id)
        assertEquals(comProprio.porId(AlimentoProprio.ID_BASE + 7)!!.kcal!!, 400.0, 0.01)
        // Trocar a lista não duplica o anterior.
        assertTrue(comProprio.comProprios(emptyList()).buscar("exotico").isEmpty())
    }

    private class Mapa : br.com.plateview.app.api.Armazem {
        val m = LinkedHashMap<String, String>()
        override fun ler(chave: String) = m[chave]
        override fun gravar(chave: String, valor: String) { m[chave] = valor }
        override fun chaves(): Set<String> = m.keys
        override fun remover(chave: String) { m.remove(chave) }
    }

    @Test
    fun cacheLembraBuscasEExpira() {
        var agora = 1_000_000L
        val cache = br.com.plateview.app.api.CacheExterno(Mapa(), { agora })
        val p = ProdutoExterno(nome = "Lasanha", marca = "Sadia", kcal = 146.0)
        assertNull(cache.ler("lasanha"))
        cache.guardar("lasanha", listOf(p))
        assertTrue(cache.ler("lasanha")!!.recente)
        assertEquals("Lasanha (Sadia)", cache.ler("lasanha")!!.produtos.single().titulo)
        // Passou uma semana: ainda serve se o site estiver fora, mas não é mais "recente".
        agora += br.com.plateview.app.api.CacheExterno.VALIDADE_MS + 1
        val velho = cache.ler("lasanha")!!
        assertTrue(!velho.recente && velho.produtos.size == 1)
    }

    @Test
    fun cacheGuardaSoAsUltimasBuscas() {
        var agora = 1L
        val mapa = Mapa()
        val cache = br.com.plateview.app.api.CacheExterno(mapa, { agora++ })
        repeat(br.com.plateview.app.api.CacheExterno.MAXIMO + 5) { cache.guardar("busca$it", listOf(ProdutoExterno(nome = "x", kcal = 1.0))) }
        assertEquals(br.com.plateview.app.api.CacheExterno.MAXIMO, mapa.m.size)
        assertNull(cache.ler("busca0"))
        assertTrue(cache.ler("busca${br.com.plateview.app.api.CacheExterno.MAXIMO + 4}") != null)
    }
}
