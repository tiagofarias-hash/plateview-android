package br.com.plateview.app.assinatura

import android.app.Activity
import android.content.Context
import br.com.plateview.app.api.ApiAnalise
import br.com.plateview.app.ui.Plano
import br.com.plateview.app.ui.Precos
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.OffsetDateTime
import kotlin.coroutines.resume

/**
 * Assinatura pelo Google Play.
 *
 * Configuração no Play Console (Monetizar → Assinaturas):
 * - produto  "plateview_premium"
 * - planos   "mensal" (R$ 7,90) e "anual" (R$ 69,90)
 * - oferta   "teste-7-dias" (7 dias grátis, só para novos assinantes) nos dois planos
 *
 * O app guarda o comprovante (purchase token) e o servidor confere o estado real no Google.
 */
class Cobranca(
    contexto: Context,
    private val api: ApiAnalise,
    private val escopo: CoroutineScope,
) {
    companion object {
        const val PRODUTO = "plateview_premium"
        const val OFERTA_TESTE = "teste-7-dias"
        private const val PACOTE = "br.com.plateview.app"
        /** Central de ajuda do Google Play sobre assinaturas (cobrança, reembolso, cancelamento). */
        const val LINK_AJUDA_PAGAMENTO = "https://support.google.com/googleplay/answer/7018481?hl=pt-BR"
        /** Página do app na Play Store, onde fica o contato do desenvolvedor. */
        const val LINK_PAGINA_LOJA = "https://play.google.com/store/apps/details?id=$PACOTE"
        fun linkGerenciar() =
            "https://play.google.com/store/account/subscriptions?sku=$PRODUTO&package=$PACOTE"
    }

    private val prefs = contexto.getSharedPreferences("assinatura", Context.MODE_PRIVATE)
    private var detalhes: ProductDetails? = null

    private val _estado = MutableStateFlow(EstadoAssinatura())
    val estado: StateFlow<EstadoAssinatura> = _estado.asStateFlow()

    private val _precos = MutableStateFlow(Precos())
    val precos: StateFlow<Precos> = _precos.asStateFlow()

    /** Erro da última tentativa de compra, para mostrar na tela de assinatura. */
    private val _erroCompra = MutableStateFlow<String?>(null)
    val erroCompra: StateFlow<String?> = _erroCompra.asStateFlow()

    private val cliente: BillingClient = BillingClient.newBuilder(contexto.applicationContext)
        .setListener { resultado, compras ->
            when (resultado.responseCode) {
                BillingResponseCode.OK -> escopo.launch { processar(compras.orEmpty()) }
                BillingResponseCode.USER_CANCELED -> _erroCompra.value = null
                else -> _erroCompra.value = "Não foi possível concluir a assinatura. Tente de novo."
            }
        }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    /** Identificador anônimo deste aparelho (só para prender um código de acesso a um celular). */
    private val aparelho: String
        get() = prefs.getString("aparelho", null) ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString("aparelho", it).apply() }

    /** Resgata um código de acesso gratuito. Devolve null se deu certo, ou a mensagem para mostrar. */
    suspend fun resgatarCodigo(codigo: String): String? {
        return try {
            val ficha = api.resgatarCodigo(codigo, aparelho)
            prefs.edit().putString("codigo", ficha).apply()
            atualizarPeloServidor(testeDisponivel = false)
            null
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message ?: "Não consegui conferir o código. Tente de novo."
        }
    }

    /** Comprovante salvo (compra no Google Play ou código de acesso), enviado ao servidor junto com cada foto. */
    val comprovante: String? get() = prefs.getString("comprovante", null)
        ?: prefs.getString("codigo", null)
        // Só no APK de teste: chave combinada com o servidor para analisar fotos sem assinatura real.
        ?: br.com.plateview.app.BuildConfig.CHAVE_TESTE.takeIf { br.com.plateview.app.BuildConfig.DEBUG && it.length > 10 }

    fun atualizar() = escopo.launch { atualizarAgora() }

    /** Consulta o Google Play (e o servidor) e atualiza o estado. Devolve false se o Google Play não respondeu. */
    suspend fun atualizarAgora(): Boolean {
        if (!conectar()) {
            // Sem Google Play (ex.: emulador sem Play Store): usa só o que o servidor disser.
            atualizarPeloServidor(testeDisponivel = false)
            return false
        }
        carregarDetalhes()
        val compras = consultarCompras()
        processar(compras)
        return true
    }

    fun assinar(atividade: Activity, plano: Plano) {
        _erroCompra.value = null
        val produto = detalhes
        if (produto == null) {
            _erroCompra.value = "A loja ainda não carregou. Confira a internet e tente de novo."
            atualizar()
            return
        }
        val basePlano = if (plano == Plano.ANUAL) "anual" else "mensal"
        val ofertas = produto.subscriptionOfferDetails.orEmpty().filter { it.basePlanId == basePlano }
        // Se a conta ainda pode usar o teste grátis, o Google devolve a oferta; senão, usamos o plano normal.
        val oferta = ofertas.firstOrNull { it.offerId == OFERTA_TESTE } ?: ofertas.firstOrNull { it.offerId == null }
        if (oferta == null) {
            _erroCompra.value = "Plano indisponível no momento."
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(produto)
                        .setOfferToken(oferta.offerToken)
                        .build(),
                ),
            )
            .build()
        cliente.launchBillingFlow(atividade, params)
    }

    private suspend fun processar(compras: List<Purchase>) {
        val nossa = compras.firstOrNull { PRODUTO in it.products }
        if (nossa != null) {
            prefs.edit().putString("comprovante", nossa.purchaseToken).apply()
            if (nossa.purchaseState == Purchase.PurchaseState.PENDING) {
                _estado.value = EstadoAssinatura(TipoAssinatura.PENDENTE)
                return
            }
            if (nossa.purchaseState == Purchase.PurchaseState.PURCHASED && !nossa.isAcknowledged) {
                // Sem confirmação em 3 dias, o Google devolve o dinheiro automaticamente.
                reconhecer(nossa.purchaseToken)
            }
        }
        atualizarPeloServidor(testeDisponivel = ofertaTesteDisponivel(), compraLocalAtiva = nossa?.purchaseState == Purchase.PurchaseState.PURCHASED)
    }

    private suspend fun atualizarPeloServidor(testeDisponivel: Boolean, compraLocalAtiva: Boolean = false) {
        if (br.com.plateview.app.BuildConfig.DEBUG && detalhes == null) {
            // Build de teste sem o produto cadastrado no Play Console: libera tudo para dar para testar o app.
            _estado.value = EstadoAssinatura(TipoAssinatura.ATIVA, expiraEm = java.time.LocalDate.now().plusDays(23), plano = "mensal")
            return
        }
        val token = comprovante
        if (token == null) {
            _estado.value = EstadoAssinatura(TipoAssinatura.SEM_ASSINATURA, testeDisponivel = testeDisponivel)
            return
        }
        val r = runCatching { api.consultarAssinatura(token) }.getOrNull()
        _estado.value = when {
            r != null -> EstadoAssinatura(
                tipo = TipoAssinatura.doServidor(r.estado),
                expiraEm = r.expiraEm?.let { runCatching { OffsetDateTime.parse(it).toLocalDate() }.getOrNull() },
                testeDisponivel = testeDisponivel,
                plano = r.plano,
            )
            // Servidor fora do ar: confia no Google Play local para não bloquear quem pagou.
            compraLocalAtiva -> EstadoAssinatura(TipoAssinatura.ATIVA)
            else -> EstadoAssinatura(TipoAssinatura.CARREGANDO)
        }
    }

    private fun ofertaTesteDisponivel() =
        detalhes?.subscriptionOfferDetails.orEmpty().any { it.offerId == OFERTA_TESTE }

    private fun carregarPrecos(p: ProductDetails) {
        fun preco(base: String) = p.subscriptionOfferDetails.orEmpty()
            .firstOrNull { it.basePlanId == base && it.offerId == null }
            ?.pricingPhases?.pricingPhaseList?.lastOrNull()
        val mensal = preco("mensal")
        val anual = preco("anual")
        if (mensal == null || anual == null) return
        val porMes = anual.priceAmountMicros / 12.0 / 1_000_000
        val desconto = 100 - (anual.priceAmountMicros * 100 / (mensal.priceAmountMicros * 12)).toInt()
        _precos.value = Precos(
            anual = anual.formattedPrice,
            anualPorMes = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("pt-BR")).apply {
                currency = java.util.Currency.getInstance(anual.priceCurrencyCode)
            }.format(porMes),
            mensal = mensal.formattedPrice,
            descontoAnual = desconto,
        )
    }

    private suspend fun conectar(): Boolean {
        if (cliente.isReady) return true
        return suspendCancellableCoroutine { cont ->
            cliente.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(resultado: BillingResult) {
                    if (cont.isActive) cont.resume(resultado.responseCode == BillingResponseCode.OK)
                }

                override fun onBillingServiceDisconnected() {
                    if (cont.isActive) cont.resume(false)
                }
            })
        }
    }

    private suspend fun carregarDetalhes() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUTO)
                        .setProductType(ProductType.SUBS)
                        .build(),
                ),
            )
            .build()
        val lista = suspendCancellableCoroutine { cont ->
            cliente.queryProductDetailsAsync(params) { resultado, retorno ->
                cont.resume(if (resultado.responseCode == BillingResponseCode.OK) retorno.productDetailsList else emptyList())
            }
        }
        detalhes = lista.firstOrNull()
        detalhes?.let(::carregarPrecos)
    }

    private suspend fun consultarCompras(): List<Purchase> = suspendCancellableCoroutine { cont ->
        cliente.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.SUBS).build()) { _, compras ->
            cont.resume(compras)
        }
    }

    private suspend fun reconhecer(token: String) = suspendCancellableCoroutine { cont ->
        cliente.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()) { cont.resume(Unit) }
    }
}
