package br.app.pratocerto.api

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
)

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
private data class PedidoAnalise(val imagem_base64: String, val tipo: String)

@Serializable
private data class RespostaErro(val erro: String = "", val mensagem: String? = null)

/** Erro com mensagem pronta para mostrar ao usuário. */
class ErroApi(mensagem: String, val semAssinatura: Boolean = false) : Exception(mensagem)

class ApiAnalise(private val baseUrl: String) {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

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

    suspend fun analisar(comprovante: String?, jpegBase64: String): RespostaAnalise =
        enviarFoto("/v1/analisar", comprovante, jpegBase64) { json.decodeFromString<RespostaAnalise>(it) }

    /** Lê a tabela nutricional de uma embalagem fotografada. */
    suspend fun lerRotulo(comprovante: String?, jpegBase64: String): RespostaRotulo =
        enviarFoto("/v1/rotulo", comprovante, jpegBase64) { json.decodeFromString<RespostaRotulo>(it) }

    private suspend fun <T> enviarFoto(caminho: String, comprovante: String?, jpegBase64: String, ler: (String) -> T): T =
        withContext(Dispatchers.IO) {
            val corpo = json.encodeToString(PedidoAnalise(jpegBase64, "image/jpeg"))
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
