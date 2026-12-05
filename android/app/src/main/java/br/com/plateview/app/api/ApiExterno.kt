package br.com.plateview.app.api

import br.com.plateview.app.dados.AlimentoProprio
import br.com.plateview.app.dados.ehLiquido
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Um produto vindo de fora da TACO, ainda não salvo. Valores por 100 g. */
@kotlinx.serialization.Serializable
data class ProdutoExterno(
    val nome: String,
    val marca: String = "",
    val codigo: String? = null,
    val kcal: Double,
    val proteinaG: Double = 0.0,
    val carboidratoG: Double = 0.0,
    val gorduraG: Double = 0.0,
    val fibraG: Double = 0.0,
    val sodioMg: Double? = null,
    val porcaoG: Double? = null,
    val origem: String = "Open Food Facts",
    val liquido: Boolean = false,
) {
    /** "Lasanha bolonhesa (Sadia)". */
    val titulo: String get() = if (marca.isBlank() || nome.contains(marca, ignoreCase = true)) nome else "$nome ($marca)"

    fun paraProprio() = AlimentoProprio(
        nome = titulo, categoria = if (origem == "Open Food Facts") "Produto de marca" else "Meus alimentos",
        kcal = kcal, proteinaG = proteinaG, carboidratoG = carboidratoG, gorduraG = gorduraG, fibraG = fibraG,
        sodioMg = sodioMg, porcaoG = br.com.plateview.app.dados.porcaoDoProduto(titulo, liquido || ehLiquido(titulo, ""), porcaoG), origem = origem, codigo = codigo,
        liquido = liquido || ehLiquido(titulo, ""),
    )
}

/** Falha ao consultar o Open Food Facts, com mensagem pronta para a pessoa. */
class ErroExterno(mensagem: String) : Exception(mensagem)

/** Busca produtos no Open Food Facts (banco aberto e colaborativo). Não envia nenhum dado da pessoa. */
class ApiExterno(private val baseUrl: String = "https://world.openfoodfacts.org") {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        // O site às vezes fica fora do ar: melhor desistir rápido (e mostrar o que já foi consultado) do que prender a pessoa.
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    private suspend fun pegar(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("User-Agent", "PlateView/0.1 (app Android)").build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw ErroExterno("O Open Food Facts respondeu com erro ${resp.code}. Tente de novo em instantes.")
            resp.body?.string().orEmpty()
        }
    }

    suspend fun buscar(texto: String): List<ProdutoExterno> {
        val url = "$baseUrl/cgi/search.pl".toHttpUrl().newBuilder()
            .addQueryParameter("search_terms", texto)
            .addQueryParameter("search_simple", "1")
            .addQueryParameter("action", "process")
            .addQueryParameter("json", "1")
            .addQueryParameter("page_size", "24")
            .addQueryParameter("sort_by", "unique_scans_n")
            .addQueryParameter("lc", "pt")
            .addQueryParameter("cc", "br")
            .addQueryParameter("fields", CAMPOS)
            .build()
        return OpenFoodFacts.produtosDaBusca(json.parseToJsonElement(pegar(url.toString())))
    }

    suspend fun porCodigo(codigo: String): ProdutoExterno? {
        val limpo = codigo.filter { it.isDigit() }
        if (limpo.length < 8) return null
        val url = "$baseUrl/api/v2/product/$limpo.json?fields=$CAMPOS"
        return OpenFoodFacts.produtoDoCodigo(json.parseToJsonElement(pegar(url)))
    }

    private companion object {
        const val CAMPOS = "code,product_name,product_name_pt,brands,nutriments,serving_quantity,serving_size,quantity"
    }
}

/** Leitura da resposta do Open Food Facts. Separada da rede para poder testar. */
object OpenFoodFacts {
    private fun JsonElement?.numero(): Double? =
        (this as? JsonPrimitive)?.content?.replace(',', '.')?.toDoubleOrNull()

    private fun JsonElement?.texto(): String = (this as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty().trim()

    fun produtosDaBusca(raiz: JsonElement): List<ProdutoExterno> {
        val lista = runCatching { raiz.jsonObject["products"] as? kotlinx.serialization.json.JsonArray }.getOrNull() ?: return emptyList()
        return lista.mapNotNull { (it as? JsonObject)?.let(::produto) }
            .distinctBy { it.codigo ?: it.titulo }
    }

    fun produtoDoCodigo(raiz: JsonElement): ProdutoExterno? {
        val o = runCatching { raiz.jsonObject }.getOrNull() ?: return null
        if (o["status"].numero() == 0.0) return null
        return (o["product"] as? JsonObject)?.let(::produto)
    }

    private val LIQUIDO = Regex("\\d\\s*(ml|cl|l)\\b", RegexOption.IGNORE_CASE)

    /** Devolve null se o produto não tem nome ou calorias (não dá para usar). */
    fun produto(o: JsonObject): ProdutoExterno? {
        val nome = o["product_name_pt"].texto().ifBlank { o["product_name"].texto() }
        if (nome.isBlank()) return null
        val n = o["nutriments"] as? JsonObject ?: return null
        val kcal = n["energy-kcal_100g"].numero() ?: n["energy_100g"].numero()?.div(4.184) ?: return null
        if (kcal < 0 || kcal > 900) return null
        val marca = o["brands"].texto().substringBefore(",").trim()
        return ProdutoExterno(
            nome = nome,
            marca = marca,
            codigo = o["code"].texto().ifBlank { null },
            kcal = kcal,
            proteinaG = n["proteins_100g"].numero() ?: 0.0,
            carboidratoG = n["carbohydrates_100g"].numero() ?: 0.0,
            gorduraG = n["fat_100g"].numero() ?: 0.0,
            fibraG = n["fiber_100g"].numero() ?: 0.0,
            sodioMg = n["sodium_100g"].numero()?.times(1000),
            porcaoG = o["serving_quantity"].numero()?.takeIf { it > 0 },
            // Embalagem ou porção em ml/L = bebida.
            liquido = LIQUIDO.containsMatchIn(o["serving_size"].texto() + " " + o["quantity"].texto()),
        )
    }
}

/** Onde o cache guarda texto. No app é o SharedPreferences; nos testes, um mapa. */
interface Armazem {
    fun ler(chave: String): String?
    fun gravar(chave: String, valor: String)
    fun chaves(): Set<String>
    fun remover(chave: String)
}

/**
 * Lembra o que já foi consultado no Open Food Facts: a mesma busca não vai ao site de novo por [VALIDADE_MS] (30 dias),
 * e, se o site estiver fora do ar ou o celular sem internet, mostra o que já tinha sido guardado.
 */
class CacheExterno(private val armazem: Armazem, private val agora: () -> Long = System::currentTimeMillis) {
    @kotlinx.serialization.Serializable
    private data class Entrada(val t: Long, val p: List<ProdutoExterno>)

    private val json = Json { ignoreUnknownKeys = true }

    class Resultado(val produtos: List<ProdutoExterno>, val recente: Boolean)

    fun ler(consulta: String): Resultado? {
        val texto = armazem.ler(PREFIXO + consulta) ?: return null
        val e = runCatching { json.decodeFromString<Entrada>(texto) }.getOrNull() ?: return null
        return Resultado(e.p, recente = agora() - e.t < VALIDADE_MS)
    }

    fun guardar(consulta: String, produtos: List<ProdutoExterno>) {
        armazem.gravar(PREFIXO + consulta, json.encodeToString(Entrada.serializer(), Entrada(agora(), produtos)))
        // Guarda só as últimas buscas, para não crescer sem limite.
        val todas = armazem.chaves().filter { it.startsWith(PREFIXO) }
        if (todas.size > MAXIMO) {
            todas.map { it to (armazem.ler(it)?.let { t -> runCatching { json.decodeFromString<Entrada>(t).t }.getOrNull() } ?: 0L) }
                .sortedBy { it.second }
                .take(todas.size - MAXIMO)
                .forEach { armazem.remover(it.first) }
        }
    }

    companion object {
        const val VALIDADE_MS = 30L * 24 * 60 * 60 * 1000
        const val MAXIMO = 300
        private const val PREFIXO = "q:"
    }
}
