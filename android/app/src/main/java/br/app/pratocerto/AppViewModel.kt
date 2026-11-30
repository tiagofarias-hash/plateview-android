package br.app.pratocerto

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.app.pratocerto.api.ApiAnalise
import br.app.pratocerto.api.ErroApi
import br.app.pratocerto.dados.Alimento
import br.app.pratocerto.dados.BancoApp
import br.app.pratocerto.dados.ItemDiario
import br.app.pratocerto.dados.Nutrientes
import br.app.pratocerto.dados.Taco
import br.app.pratocerto.dados.porcao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Um alimento na tela de revisão, antes de salvar no diário. */
data class ItemRevisao(
    val chave: Long,
    val alimento: Alimento?,
    val nome: String,
    val gramas: Double,
    val confianca: String = "alta",
) {
    val nutrientes: Nutrientes get() = alimento?.porcao(gramas) ?: Nutrientes()
}

data class Revisao(
    val foto: Uri? = null,
    val carregando: Boolean = false,
    val erro: String? = null,
    val itens: List<ItemRevisao> = emptyList(),
    val observacao: String = "",
    val fotosRestantes: Int? = null,
    val refeicao: String = refeicaoPeloHorario(),
) {
    val total: Nutrientes get() = itens.fold(Nutrientes()) { acc, i -> acc + i.nutrientes }
}

val REFEICOES = listOf("Café da manhã", "Almoço", "Lanche", "Jantar")

fun refeicaoPeloHorario(hora: Int = java.time.LocalTime.now().hour): String = when (hora) {
    in 4..10 -> "Café da manhã"
    in 11..14 -> "Almoço"
    in 15..17 -> "Lanche"
    else -> "Jantar"
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = BancoApp.obter(app).diario()
    private val api = ApiAnalise(BuildConfig.API_URL)
    private val login = Login(BuildConfig.GOOGLE_CLIENT_ID)
    private val prefs = app.getSharedPreferences("config", Context.MODE_PRIVATE)
    private var proximaChave = 1L

    private val _taco = MutableStateFlow<Taco?>(null)
    val taco: StateFlow<Taco?> = _taco.asStateFlow()

    private val _dia = MutableStateFlow(LocalDate.now())
    val dia: StateFlow<LocalDate> = _dia.asStateFlow()

    val itensDoDia: StateFlow<List<ItemDiario>> = _dia
        .flatMapLatest { dao.doDia(it.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _meta = MutableStateFlow(prefs.getInt("meta_kcal", 2000))
    val meta: StateFlow<Int> = _meta.asStateFlow()

    private val _revisao = MutableStateFlow<Revisao?>(null)
    val revisao: StateFlow<Revisao?> = _revisao.asStateFlow()

    init {
        viewModelScope.launch {
            _taco.value = withContext(Dispatchers.IO) {
                Taco.deJson(app.assets.open("taco.json").bufferedReader().use { it.readText() })
            }
        }
    }

    fun mudarDia(dias: Long) = _dia.update { it.plusDays(dias) }

    fun definirMeta(kcal: Int) {
        val valor = kcal.coerceIn(800, 6000)
        prefs.edit().putInt("meta_kcal", valor).apply()
        _meta.value = valor
    }

    /** [activityContext] precisa ser a Activity, porque o login com Google abre uma janela. */
    fun analisarFoto(activityContext: Context, uri: Uri) {
        _revisao.value = Revisao(foto = uri, carregando = true)
        viewModelScope.launch {
            try {
                val imagem = withContext(Dispatchers.Default) { Fotos.paraJpegBase64(activityContext, uri) }
                val token = login.token(activityContext)
                val r = api.analisar(token, imagem)
                val tabela = _taco.value
                val itens = r.itens.map {
                    val alimento = it.taco_id?.let { id -> tabela?.porId(id) }
                    ItemRevisao(proximaChave++, alimento, it.nome, it.gramas, it.confianca)
                }
                val aviso = when {
                    !r.eh_comida -> "Não encontramos comida nesta foto. Tente de novo ou adicione os alimentos à mão."
                    itens.isEmpty() -> "Não reconhecemos os alimentos. Adicione à mão."
                    else -> r.observacao
                }
                _revisao.update { it?.copy(carregando = false, itens = itens, observacao = aviso, fotosRestantes = r.fotos_restantes_hoje) }
            } catch (e: ErroApi) {
                if (e.precisaLogin) login.esquecer()
                _revisao.update { it?.copy(carregando = false, erro = e.message) }
            } catch (e: Exception) {
                _revisao.update { it?.copy(carregando = false, erro = e.message ?: "Algo deu errado. Tente de novo.") }
            }
        }
    }

    fun iniciarManual() {
        _revisao.value = Revisao()
    }

    fun adicionar(alimento: Alimento, gramas: Double = 100.0) = _revisao.update {
        (it ?: Revisao()).copy(itens = (it?.itens ?: emptyList()) + ItemRevisao(proximaChave++, alimento, nomeCurto(alimento), gramas))
    }

    fun trocar(chave: Long, alimento: Alimento) = editar(chave) { it.copy(alimento = alimento, nome = nomeCurto(alimento)) }

    fun mudarGramas(chave: Long, gramas: Double) = editar(chave) { it.copy(gramas = gramas.coerceIn(0.0, 5000.0)) }

    fun remover(chave: Long) = _revisao.update { r -> r?.copy(itens = r.itens.filterNot { it.chave == chave }) }

    fun escolherRefeicao(refeicao: String) = _revisao.update { it?.copy(refeicao = refeicao) }

    fun cancelarRevisao() {
        _revisao.value = null
    }

    fun salvar() {
        val r = _revisao.value ?: return
        val data = _dia.value.toString()
        val itens = r.itens.filter { it.gramas > 0 }.map {
            val n = it.nutrientes
            ItemDiario(
                data = data, refeicao = r.refeicao, tacoId = it.alimento?.id, nome = it.nome, gramas = it.gramas,
                kcal = n.kcal, proteinaG = n.proteinaG, carboidratoG = n.carboidratoG, gorduraG = n.gorduraG, fibraG = n.fibraG,
            )
        }
        viewModelScope.launch {
            dao.inserir(itens)
            _revisao.value = null
        }
    }

    fun apagar(item: ItemDiario) {
        viewModelScope.launch { dao.apagar(item) }
    }

    private fun editar(chave: Long, f: (ItemRevisao) -> ItemRevisao) =
        _revisao.update { r -> r?.copy(itens = r.itens.map { if (it.chave == chave) f(it) else it }) }

    private fun nomeCurto(a: Alimento) = a.nome.split(",").take(2).joinToString(",").trim()
}
