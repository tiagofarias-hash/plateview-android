package br.com.plateview.app.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class ItemAnalisado(
    val taco_id: Int? = null,
    val nome: String,
    val gramas: Double,
    val confianca: String = "media",
    /** Como a foto chegou no peso (ex.: "1 banana prata pequena, sem casca"). */
    val base: String = "",
)

/** Uma correção de peso: a foto disse [bruto] gramas e a pessoa salvou [pesoFinal]. Não leva nada que identifique a pessoa. */
@Serializable
data class CorrecaoPeso(
    val taco_id: Int,
    val bruto: Double,
    @kotlinx.serialization.SerialName("final") val pesoFinal: Double,
)

@Serializable
private data class PedidoCorrecoes(val itens: List<CorrecaoPeso>)

@Serializable
private data class RespostaCorrecoes(val ok: Boolean = false, val aceitos: Int = 0)

@Serializable
data class RespostaAnalise(
    val eh_comida: Boolean = true,
    val itens: List<ItemAnalisado> = emptyList(),
    val observacao: String = "",
    val fotos_restantes_hoje: Int? = null,
)

@Serializable
data class RespostaRotulo(
    val tem_tabela: Boolean = false,
    val nome: String = "",
    val marca: String = "",
    val porcao_g: Double = 0.0,
    val kcal_100g: Double = 0.0,
    val proteina_100g: Double = 0.0,
    val carboidrato_100g: Double = 0.0,
    val gordura_100g: Double = 0.0,
    val fibra_100g: Double = 0.0,
    val sodio_mg_100g: Double = 0.0,
)

@Serializable
data class RespostaAssinatura(
    val estado: String = "sem_assinatura",
    val temAcesso: Boolean = false,
    val expiraEm: String? = null,
    val plano: String? = null,
)

@Serializable
private data class RespostaProdutos(val produtos: List<ProdutoExterno> = emptyList())

@Serializable
private data class RespostaProduto(val produto: ProdutoExterno? = null)

@Serializable
private data class PedidoAnalise(val imagem_base64: String, val tipo: String, val descricao: String? = null)

@Serializable
data class RelatorioErro(val tipo: String, val mensagem: String, val tela: String, val versao: String, val aparelho: String)

@Serializable
private data class PedidoCodigo(val codigo: String, val aparelho: String)

@Serializable
private data class RespostaCodigo(val comprovante: String = "")

@Serializable
private data class RespostaErro(val erro: String = "", val mensagem: String? = null, val nome: String? = null)

/** Erro com mensagem pronta para mostrar ao usuário. */
class ErroApi(mensagem: String, val semAssinatura: Boolean = false, val naoEncontrado: Boolean = false, val nome: String? = null) : Exception(mensagem)

class ApiAnalise(private val baseUrl: String) {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    // Busca de produtos: o servidor já tem tempo limite próprio (8 s por fonte); aqui desiste em 12 s.
    private val produtosHttp = http.newBuilder().callTimeout(12, TimeUnit.SECONDS).build()

    suspend fun consultarAssinatura(comprovante: String): RespostaAssinatura = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/v1/assinatura")
            .header("X-Comprovante", comprovante)
            .post("{}".toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("assinatura ${resp.code}")
            json.decodeFromString<RespostaAssinatura>(resp.body?.string().orEmpty())
        }
    }

    /** Resgata um código de acesso gratuito. Devolve o comprovante do código, ou lança [ErroApi] com o motivo. */
    suspend fun resgatarCodigo(codigo: String, aparelho: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/v1/codigo")
            .post(json.encodeToString(PedidoCodigo(codigo, aparelho)).toRequestBody("application/json".toMediaType()))
            .build()
        try {
            http.newCall(req).execute().use { resp ->
                val texto = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    return@withContext json.decodeFromString<RespostaCodigo>(texto).comprovante.ifBlank { throw ErroApi("Resposta inesperada do servidor.") }
                }
                val erro = runCatching { json.decodeFromString<RespostaErro>(texto) }.getOrNull()
                throw ErroApi(erro?.mensagem ?: "Não consegui conferir o código (erro ${resp.code}).")
            }
        } catch (e: IOException) {
            throw ErroApi("Sem conexão com o servidor. Confira a internet e tente de novo.")
        }
    }

    suspend fun analisar(comprovante: String?, jpegBase64: String, descricao: String? = null): RespostaAnalise =
        enviarFoto("/v1/analisar", comprovante, jpegBase64, descricao) { json.decodeFromString<RespostaAnalise>(it) }

    /** Produtos de marca: o servidor consulta o Open Food Facts e guarda o resultado para todos. */
    suspend fun buscarProdutos(comprovante: String?, texto: String): List<ProdutoExterno> =
        pegar("/v1/produtos?q=${java.net.URLEncoder.encode(texto, "UTF-8")}", comprovante) {
            json.decodeFromString<RespostaProdutos>(it).produtos
        }

    /** Nome do produto quando o código existe na base mas sem tabela nutricional (da última consulta sem resultado). */
    var nomeSemTabela: String? = null
        private set

    /** Produto pelo código de barras; null se ninguém cadastrou (ou se cadastrou sem tabela: veja [nomeSemTabela]). */
    suspend fun produtoPorCodigo(comprovante: String?, codigo: String): ProdutoExterno? {
        nomeSemTabela = null
        return try {
            pegar("/v1/produto?codigo=${codigo.filter { it.isDigit() }}", comprovante) { json.decodeFromString<RespostaProduto>(it).produto }
        } catch (e: ErroApi) {
            if (!e.naoEncontrado) throw e
            nomeSemTabela = e.nome
            null
        }
    }

    private suspend fun <T> pegar(caminho: String, comprovante: String?, ler: (String) -> T): T = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$baseUrl$caminho").header("X-Comprovante", comprovante.orEmpty()).get().build()
        try {
            produtosHttp.newCall(req).execute().use { resp ->
                val texto = resp.body?.string().orEmpty()
                if (resp.isSuccessful) return@withContext ler(texto)
                val erro = runCatching { json.decodeFromString<RespostaErro>(texto) }.getOrNull()
                throw ErroApi(
                    erro?.mensagem ?: "O servidor respondeu com erro ${resp.code}.",
                    semAssinatura = resp.code == 402,
                    naoEncontrado = resp.code == 404,
                    nome = erro?.nome,
                )
            }
        } catch (e: IOException) {
            throw ErroApi("Sem conexão com o servidor. Confira a internet e tente de novo.")
        }
    }

    /** Lê a tabela nutricional de uma embalagem fotografada. */
    /** Lê a tabela da embalagem. Com [codigo], o servidor guarda o produto para o próximo que escanear o mesmo código. */
    suspend fun lerRotulo(comprovante: String?, jpegBase64: String, codigo: String? = null): RespostaRotulo =
        enviarFoto("/v1/rotulo" + (codigo?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() }?.let { "?codigo=$it" } ?: ""), comprovante, jpegBase64) {
            json.decodeFromString<RespostaRotulo>(it)
        }

    /**
     * Envia as correções de peso, anônimas (alimento, peso da foto, peso salvo), para melhorar a foto de todos.
     * Devolve quantas o servidor aceitou, ou null se não deu para enviar agora.
     */
    suspend fun enviarCorrecoes(comprovante: String?, itens: List<CorrecaoPeso>): Int? = withContext(Dispatchers.IO) {
        val corpo = json.encodeToString(PedidoCorrecoes(itens))
        val req = Request.Builder()
            .url("$baseUrl/v1/correcoes")
            .header("X-Comprovante", comprovante.orEmpty())
            .post(corpo.toRequestBody("application/json".toMediaType()))
            .build()
        try {
            produtosHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                runCatching { json.decodeFromString<RespostaCorrecoes>(resp.body?.string().orEmpty()).aceitos }.getOrNull()
            }
        } catch (e: IOException) {
            null
        }
    }

    /** Relatório de erro que a pessoa escolheu enviar (sem fotos nem refeições). true se o servidor recebeu. */
    suspend fun enviarRelatorio(comprovante: String?, r: RelatorioErro): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/v1/erros")
            .header("X-Comprovante", comprovante.orEmpty())
            .post(json.encodeToString(r).toRequestBody("application/json".toMediaType()))
            .build()
        try {
            produtosHttp.newCall(req).execute().use { it.isSuccessful }
        } catch (e: IOException) {
            false
        }
    }

    private suspend fun <T> enviarFoto(caminho: String, comprovante: String?, jpegBase64: String, descricao: String? = null, ler: (String) -> T): T =
        withContext(Dispatchers.IO) {
            val corpo = json.encodeToString(PedidoAnalise(jpegBase64, "image/jpeg", descricao?.takeIf { it.isNotBlank() }))
            val req = Request.Builder()
                .url("$baseUrl$caminho")
                .header("X-Comprovante", comprovante.orEmpty())
                .post(corpo.toRequestBody("application/json".toMediaType()))
                .build()
            try {
                http.newCall(req).execute().use { resp ->
                    val texto = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) return@withContext ler(texto)
                    val erro = runCatching { json.decodeFromString<RespostaErro>(texto) }.getOrNull()
                    throw ErroApi(
                        erro?.mensagem ?: "Não conseguimos analisar agora (erro ${resp.code}).",
                        semAssinatura = resp.code == 402,
                    )
                }
            } catch (e: IOException) {
                throw ErroApi("Sem conexão com o servidor. Confira a internet e tente de novo.")
            }
        }
}
