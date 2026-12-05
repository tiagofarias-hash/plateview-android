package br.com.plateview.app

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.plateview.app.api.ApiAnalise
import br.com.plateview.app.api.ErroApi
import br.com.plateview.app.assinatura.Cobranca
import br.com.plateview.app.assinatura.EstadoAssinatura
import br.com.plateview.app.assinatura.TipoAssinatura
import br.com.plateview.app.ui.Plano
import br.com.plateview.app.ui.Precos
import br.com.plateview.app.dados.Alimento
import br.com.plateview.app.dados.BancoApp
import br.com.plateview.app.dados.ItemDiario
import br.com.plateview.app.dados.Nutrientes
import br.com.plateview.app.dados.Objetivo
import br.com.plateview.app.dados.Perfil
import br.com.plateview.app.dados.Sexo
import br.com.plateview.app.dados.Treino
import br.com.plateview.app.dados.Taco
import br.com.plateview.app.dados.porcao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import br.com.plateview.app.dados.metaDeAgua
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import br.com.plateview.app.dados.Calibracao
import java.time.LocalDate

/** Um alimento na tela de revisão, antes de salvar no diário. */
data class ItemRevisao(
    val chave: Long,
    val alimento: Alimento?,
    val nome: String,
    val gramas: Double,
    val confianca: String = "alta",
    /** Peso que a foto estimou, antes da calibração pessoal; nulo quando o item não veio da foto. */
    val gramasFoto: Double? = null,
    /** Alimento que a foto escolheu; só aprende a calibração se a pessoa não trocou o alimento. */
    val idFoto: Int? = null,
    /** Como a foto chegou no peso. */
    val base: String = "",
    /** Nutrientes por grama já registrados (para editar itens cujo alimento não está mais na lista). */
    val porGrama: Nutrientes? = null,
    val liquidoFixo: Boolean = false,
) {
    val nutrientes: Nutrientes get() = alimento?.porcao(gramas) ?: porGrama?.times(gramas) ?: Nutrientes()
}

data class Revisao(
    val foto: Uri? = null,
    val carregando: Boolean = false,
    val erro: String? = null,
    val itens: List<ItemRevisao> = emptyList(),
    val observacao: String = "",
    val fotosRestantes: Int? = null,
    val refeicao: String = refeicaoPeloHorario(),
    /** Preenchido quando a tela está montando ou editando um combo (em vez de uma refeição do diário). */
    val combo: EdicaoCombo? = null,
    /** Editando uma refeição já registrada: ids dos itens do diário que serão substituídos, e o dia deles. */
    val editandoIds: List<Long>? = null,
    val dataEdicao: String? = null,
) {
    val total: Nutrientes get() = itens.fold(Nutrientes()) { acc, i -> acc + i.nutrientes }
}

/** Combo sendo criado ([id] nulo) ou editado. */
data class EdicaoCombo(val id: Long?, val nome: String)

/** Resultado da busca em produtos de marca (Open Food Facts). */
data class EstadoExterno(
    val consulta: String = "",
    val carregando: Boolean = false,
    val produtos: List<br.com.plateview.app.api.ProdutoExterno> = emptyList(),
    val erro: String? = null,
    /** Aviso quando a lista veio da memória do app (sem internet ou site fora do ar). */
    val nota: String? = null,
)

val REFEICOES = listOf("Café da manhã", "Almoço", "Lanche", "Jantar", "Lanche da noite")

fun refeicaoPeloHorario(hora: Int = java.time.LocalTime.now().hour): String = when (hora) {
    in 4..10 -> "Café da manhã"
    in 11..14 -> "Almoço"
    in 15..17 -> "Lanche"
    in 18..20 -> "Jantar"
    else -> "Lanche da noite"
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = BancoApp.obter(app).diario()
    private val api = ApiAnalise(BuildConfig.API_URL)
    private val cacheExterno = br.com.plateview.app.api.CacheExterno(object : br.com.plateview.app.api.Armazem {
        private val p = app.getSharedPreferences("cache_externo", Context.MODE_PRIVATE)
        override fun ler(chave: String) = p.getString(chave, null)
        override fun gravar(chave: String, valor: String) = p.edit().putString(chave, valor).apply()
        override fun chaves(): Set<String> = p.all.keys
        override fun remover(chave: String) = p.edit().remove(chave).apply()
    })
    // Passos e gasto do exercício (Health Connect ou sensor do celular). Só mostra; não mexe na meta.
    private val atividadeRepo = br.com.plateview.app.atividade.Atividade(app)
    private val _atividade = MutableStateFlow(
        br.com.plateview.app.atividade.EstadoAtividade(
            fonte = atividadeRepo.fonte, conviteDispensado = atividadeRepo.conviteEscondido, avisoVisto = atividadeRepo.avisoVisto, carregando = true,
        ),
    )
    val atividade: StateFlow<br.com.plateview.app.atividade.EstadoAtividade> = _atividade.asStateFlow()
    private var jobAtividade: Job? = null

    /** Roda ao abrir o app (e ao voltar para ele): vê se o Health Connect já está liberado e lê os dados, sem pedir nada. */
    fun atualizarAtividade() {
        jobAtividade?.cancel()
        jobAtividade = viewModelScope.launch {
            _atividade.update { it.copy(carregando = true, erro = null) }
            val base = runCatching { atividadeRepo.verificar() }.getOrElse {
                br.com.plateview.app.atividade.EstadoAtividade(
                    fonte = atividadeRepo.fonte, conviteDispensado = atividadeRepo.conviteEscondido, avisoVisto = atividadeRepo.avisoVisto,
                    erro = "Não consegui ler a atividade agora.",
                )
            }
            val p = _perfil.value
            val dias = if (base.conectada) {
                runCatching { atividadeRepo.carregar(p?.pesoKg ?: 70.0, p?.alturaCm ?: 170) }.getOrDefault(emptyMap())
            } else emptyMap()
            val hora = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
            _atividade.value = base.copy(dias = dias, atualizadoEm = hora, carregando = false)
        }
    }

    private val _atualizando = MutableStateFlow(false)
    val atualizando: StateFlow<Boolean> = _atualizando.asStateFlow()

    /** Puxar para atualizar: confere assinatura e atividade de novo (o diário já se atualiza sozinho). */
    fun atualizarTudo() {
        if (_atualizando.value) return
        viewModelScope.launch {
            _atualizando.value = true
            runCatching { cobranca.atualizarAgora() }
            atualizarAtividade()
            jobAtividade?.join()
            kotlinx.coroutines.delay(400)
            _atualizando.value = false
        }
    }

    fun usarSensorDeAtividade() {
        atividadeRepo.escolher(br.com.plateview.app.atividade.Fonte.SENSOR)
        atualizarAtividade()
    }

    fun sensorDeAtividadePermitido() = atividadeRepo.sensorPermitido()

    /** true uma única vez quando falta uma permissão nova do Health Connect para quem já tinha conectado. */
    fun pedirPermissoesNovasAgora(): Boolean {
        if (!atividadeRepo.devePedirNovasPermissoes()) return false
        atividadeRepo.marcarNovasPermissoesPedidas()
        return true
    }

    /** "Agora não": esconde o convite por 7 dias; depois só o cartão volta. */
    fun dispensarConviteAtividade() {
        atividadeRepo.adiarConvite()
        atualizarAtividade()
    }

    fun marcarAvisoAtividadeVisto() {
        atividadeRepo.avisoVisto = true
        _atividade.update { it.copy(avisoVisto = true) }
    }

    fun desconectarAtividade() {
        atividadeRepo.desconectar()
        atualizarAtividade()
    }

    val cobranca = Cobranca(app, api, viewModelScope)
    val assinatura: StateFlow<EstadoAssinatura> = cobranca.estado
    val precos: StateFlow<Precos> = cobranca.precos
    val erroCompra: StateFlow<String?> = cobranca.erroCompra

    /** Tela de assinatura aberta? */
    private val _mostrarAssinatura = MutableStateFlow(false)
    val mostrarAssinatura: StateFlow<Boolean> = _mostrarAssinatura.asStateFlow()

    private val _plano = MutableStateFlow(Plano.ANUAL)
    val plano: StateFlow<Plano> = _plano.asStateFlow()
    private val prefs = app.getSharedPreferences("config", Context.MODE_PRIVATE)
    private var proximaChave = 1L

    private val _taco = MutableStateFlow<Taco?>(null)
    val taco: StateFlow<Taco?> = _taco.asStateFlow()

    private val _dia = MutableStateFlow(LocalDate.now())
    val dia: StateFlow<LocalDate> = _dia.asStateFlow()

    val itensDoDia: StateFlow<List<ItemDiario>> = _dia
        .flatMapLatest { dao.doDia(it.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val maisUsados: StateFlow<List<br.com.plateview.app.dados.AlimentoFrequente>> = dao.maisUsados()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Quantas vezes cada alimento foi registrado: a busca mostra primeiro o que a pessoa já usa. */
    val uso: StateFlow<Map<Int, Int>> = dao.usoPorAlimento().map { l -> l.associate { it.tacoId to it.vezes } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val combos: StateFlow<List<br.com.plateview.app.dados.Combo>> = dao.combos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val resumoDias: StateFlow<List<br.com.plateview.app.dados.ResumoDia>> = dao.resumoDosDias()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _meta = MutableStateFlow(prefs.getInt("meta_kcal", 2000))
    val meta: StateFlow<Int> = _meta.asStateFlow()

    /** A meta é a primeira coisa que a pessoa define; enquanto não definir, o app mostra essa tela. */
    private val _metaDefinida = MutableStateFlow(prefs.getBoolean("meta_definida", false))
    val metaDefinida: StateFlow<Boolean> = _metaDefinida.asStateFlow()

    private val _perfil = MutableStateFlow(lerPerfil())
    val perfil: StateFlow<Perfil?> = _perfil.asStateFlow()

    /** Meta de água do dia: 35 ml por kg se a pessoa informou o peso; senão, 2.000 ml. */
    val metaAguaMl: StateFlow<Int> = _perfil.map { metaDeAgua(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, metaDeAgua(_perfil.value))

    val aguaDoDia: StateFlow<Int> = _dia
        .flatMapLatest { dao.aguaDoDia(it.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun adicionarAgua(ml: Int) {
        val data = _dia.value.toString()
        viewModelScope.launch { dao.inserirAgua(br.com.plateview.app.dados.AguaRegistro(data = data, ml = ml)) }
    }

    fun desfazerAgua() {
        val data = _dia.value.toString()
        viewModelScope.launch { dao.desfazerUltimaAgua(data) }
    }

    /** Pontos, nível, sequência e conquistas (calculados no celular). */
    val progresso: StateFlow<br.com.plateview.app.dados.Progresso?> =
        kotlinx.coroutines.flow.combine(
            dao.linhasPorRefeicao(), dao.combos(), _meta, dao.aguaPorDia(), _perfil,
        ) { linhas, combos, metaKcal, agua, perfilAtual ->
            br.com.plateview.app.dados.Jogo.calcular(
                linhas, LocalDate.now(), metaKcal, combos.size,
                aguaPorDia = agua.associate { it.data to it.ml }, metaAguaMl = metaDeAgua(perfilAtual),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun lerPerfil(): Perfil? {
        if (!prefs.contains("perfil_peso")) return null
        return Perfil(
            sexo = runCatching { Sexo.valueOf(prefs.getString("perfil_sexo", "") ?: "") }.getOrDefault(Sexo.MASCULINO),
            idade = prefs.getInt("perfil_idade", 30),
            pesoKg = prefs.getFloat("perfil_peso", 70f).toDouble(),
            alturaCm = prefs.getInt("perfil_altura", 170),
            treino = runCatching { Treino.valueOf(prefs.getString("perfil_treino", "") ?: "") }.getOrDefault(Treino.POUCO),
            objetivo = runCatching { Objetivo.valueOf(prefs.getString("perfil_objetivo", "") ?: "") }.getOrDefault(Objetivo.MANTER),
        )
    }

    /** Meta calculada pelo perfil (Mifflin-St Jeor). O peso informado também entra no histórico de pesagens. */
    fun definirPerfil(p: Perfil) {
        aplicarPerfil(p)
        viewModelScope.launch { registrarPesoDoPerfil(p.pesoKg) }
    }

    private fun aplicarPerfil(p: Perfil) {
        prefs.edit()
            .putString("perfil_sexo", p.sexo.name).putInt("perfil_idade", p.idade)
            .putFloat("perfil_peso", p.pesoKg.toFloat()).putInt("perfil_altura", p.alturaCm)
            .putString("perfil_treino", p.treino.name).putString("perfil_objetivo", p.objetivo.name)
            .apply()
        _perfil.value = p
        definirMeta(p.metaKcal)
    }

    /** Peso vindo da tela "Minha meta": atualiza a pesagem de hoje, ou cria uma se o peso mudou desde a última. */
    private suspend fun registrarPesoDoPerfil(pesoKg: Double) {
        val hoje = LocalDate.now().toString()
        val doDia = dao.pesagemDoDia(hoje)
        val ultima = dao.ultimaPesagem()
        if (doDia != null) {
            if (doDia.pesoKg != pesoKg) {
                dao.apagarPesagensDoDia(hoje)
                dao.inserirPesagem(doDia.copy(id = 0, pesoKg = pesoKg))
            }
        } else if (ultima == null || ultima.pesoKg != pesoKg) {
            dao.inserirPesagem(br.com.plateview.app.dados.Pesagem(data = hoje, pesoKg = pesoKg))
        }
    }

    /** Histórico de peso e medidas (mais recente primeiro). */
    val pesagens: StateFlow<List<br.com.plateview.app.dados.Pesagem>> = dao.pesagens()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Nova pesagem (hoje). O peso passa a ser o do perfil e, se a meta vinha do perfil, ela e a água são recalculadas.
     * Cintura e quadril são opcionais e só servem para acompanhar: não mudam a meta.
     */
    fun registrarPesagem(pesoKg: Double, cinturaCm: Double?, quadrilCm: Double?, figuras: String?) {
        if (pesoKg !in 30.0..300.0) return
        viewModelScope.launch {
            val hoje = LocalDate.now().toString()
            dao.apagarPesagensDoDia(hoje)
            dao.inserirPesagem(br.com.plateview.app.dados.Pesagem(data = hoje, pesoKg = pesoKg, cinturaCm = cinturaCm, quadrilCm = quadrilCm, figuras = figuras))
            val p = _perfil.value
            if (p != null) {
                val vinhaDoPerfil = _meta.value == p.metaKcal
                val novo = p.copy(pesoKg = pesoKg)
                if (vinhaDoPerfil) aplicarPerfil(novo) else {
                    prefs.edit().putFloat("perfil_peso", pesoKg.toFloat()).apply()
                    _perfil.value = novo
                }
            }
        }
    }

    /** Só medidas (etapa "Seu corpo" do começo): juntam-se à pesagem de hoje. */
    fun registrarMedidasDeHoje(cinturaCm: Double?, quadrilCm: Double?, figuras: String?) {
        viewModelScope.launch {
            val hoje = LocalDate.now().toString()
            val base = dao.pesagemDoDia(hoje) ?: dao.ultimaPesagem()?.copy(data = hoje)
                ?: _perfil.value?.let { br.com.plateview.app.dados.Pesagem(data = hoje, pesoKg = it.pesoKg) } ?: return@launch
            dao.apagarPesagensDoDia(hoje)
            dao.inserirPesagem(base.copy(id = 0, data = hoje, cinturaCm = cinturaCm, quadrilCm = quadrilCm, figuras = figuras))
        }
    }

    fun apagarPesagem(p: br.com.plateview.app.dados.Pesagem) {
        viewModelScope.launch { dao.apagarPesagem(p.id) }
    }

    /** Quem já tinha perfil antes do histórico existir ganha a primeira pesagem com o peso atual. */
    private suspend fun semearPesagens() {
        val p = _perfil.value ?: return
        if (dao.ultimaPesagem() == null) dao.inserirPesagem(br.com.plateview.app.dados.Pesagem(data = LocalDate.now().toString(), pesoKg = p.pesoKg))
    }

    /** Fila de telas de parabéns (conquistas novas e subidas de nível). */
    private val _celebracoes = MutableStateFlow<List<br.com.plateview.app.dados.Celebracao>>(emptyList())
    val celebracao: StateFlow<br.com.plateview.app.dados.Celebracao?> = _celebracoes.map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun dispensarCelebracao() {
        _celebracoes.update { it.drop(1) }
    }

    /** Até este instante, mudanças grandes no diário (exemplo, restauração) não geram parabéns. */
    private var silenciarAte = 0L

    private fun silenciarCelebracoes() {
        silenciarAte = System.currentTimeMillis() + 4_000
    }

    private fun verificarCelebracoes(p: br.com.plateview.app.dados.Progresso) {
        val desbloqueadas = p.conquistas.filter { it.desbloqueada }.map { it.id }.toSet()
        val vistas = prefs.getStringSet("conquistas_vistas", null)
        val nivelVisto = prefs.getInt("nivel_visto", -1)
        fun guardar() {
            prefs.edit()
                .putStringSet("conquistas_vistas", (vistas.orEmpty() + desbloqueadas).toSet())
                .putInt("nivel_visto", maxOf(nivelVisto, p.nivel.ordinal))
                .apply()
        }
        // Primeira conferência ou mudança em massa: só anota o que já existe, sem comemorar.
        if (vistas == null || nivelVisto < 0 || System.currentTimeMillis() < silenciarAte) {
            guardar()
            return
        }
        val lista = buildList {
            p.conquistas.filter { it.desbloqueada && it.id !in vistas }.forEach {
                add(br.com.plateview.app.dados.Celebracao(it.emoji, "Conquista desbloqueada!", it.titulo, it.descricao, it.mensagem))
            }
            if (p.nivel.ordinal > nivelVisto) {
                add(
                    br.com.plateview.app.dados.Celebracao(
                        p.nivel.emoji, "Você subiu de nível!", "Nível ${p.nivel.ordinal + 1} · ${p.nivel.rotulo}",
                        "${p.pontos} pontos", br.com.plateview.app.dados.Mensagens.nivel(p.nivel),
                    ),
                )
            }
        }
        if (lista.isNotEmpty()) _celebracoes.update { it + lista }
        guardar()
    }

    private val _revisao = MutableStateFlow<Revisao?>(null)
    val revisao: StateFlow<Revisao?> = _revisao.asStateFlow()

    /** Refeição que está sendo montada (a da revisão, ou a do horário se ainda não abriu). */
    private val refeicaoAtual = _revisao.map { it?.refeicao ?: refeicaoInicial() }.distinctUntilChanged()

    /** Quantas vezes cada alimento foi usado nesta refeição. */
    val usoNaRefeicao: StateFlow<Map<Int, Int>> = refeicaoAtual
        .flatMapLatest { r -> dao.usoNaRefeicao(r).map { l -> l.associate { it.tacoId to it.vezes } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** "Seu café da manhã de sempre": o que a pessoa mais repete nesta refeição. */
    val habitosDaRefeicao: StateFlow<List<br.com.plateview.app.dados.AlimentoFrequente>> = refeicaoAtual
        .flatMapLatest { dao.habitosDaRefeicao(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val refeicaoDaBusca: StateFlow<String> = refeicaoAtual
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), refeicaoPeloHorario())

    /** Coloca de uma vez os alimentos que a pessoa costuma comer nesta refeição, nas porções de sempre. */
    fun adicionarHabitos() {
        val tabela = _taco.value ?: return
        val novos = habitosDaRefeicao.value.mapNotNull { h ->
            tabela.porId(h.tacoId)?.let { ItemRevisao(proximaChave++, it, nomeCurto(it), h.gramas) }
        }
        _revisao.update { (it ?: Revisao(refeicao = refeicaoInicial())).let { r -> r.copy(itens = r.itens + novos) } }
    }

    init {
        cobranca.atualizar()
        viewModelScope.launch { semearPesagens() }
        viewModelScope.launch { progresso.collect { it?.let(::verificarCelebracoes) } }
        // Na primeira vez que a pessoa abre o app, mostra a oferta dos 7 dias grátis (uma vez só).
        viewModelScope.launch {
            assinatura.collect { e ->
                if (e.tipo == TipoAssinatura.SEM_ASSINATURA && e.testeDisponivel && !prefs.getBoolean("viu_oferta", false)) {
                    prefs.edit().putBoolean("viu_oferta", true).apply()
                    _mostrarAssinatura.value = true
                }
                if (e.temAcesso && e.tipo != TipoAssinatura.CARREGANDO) {
                    _mostrarAssinatura.value = false
                    enviarCorrecoesPendentes()
                }
            }
        }
        viewModelScope.launch {
            val base = withContext(Dispatchers.IO) {
                Taco.deJson(app.assets.open("taco.json").bufferedReader().use { it.readText() })
            }
            _taco.value = base
            // Alimentos de marca, de rótulo e cadastrados pela pessoa entram na mesma busca.
            launch { dao.proprios().collect { lista -> _taco.value = base.comProprios(lista.map { it.paraAlimento() }) } }
        }
    }

    private val _externo = MutableStateFlow(EstadoExterno())
    val externo: StateFlow<EstadoExterno> = _externo.asStateFlow()
    private var jobExterno: Job? = null

    /** Procura o texto em produtos de marca. Só se chama depois que a TACO não achou (ou a pessoa pediu). */
    fun buscarExternos(texto: String) {
        val t = texto.trim().lowercase()
        if (t.length < 3) return
        val atual = _externo.value
        if (atual.consulta == t && (atual.carregando || atual.erro == null)) return
        val guardado = cacheExterno.ler(t)
        // Já consultou isso há pouco: usa a memória do app, sem ir ao site.
        if (guardado != null && guardado.recente) {
            jobExterno?.cancel()
            _externo.value = EstadoExterno(t, produtos = guardado.produtos)
            return
        }
        jobExterno?.cancel()
        jobExterno = viewModelScope.launch {
            _externo.value = EstadoExterno(t, carregando = true)
            _externo.value = try {
                val r = api.buscarProdutos(cobranca.comprovante, t)
                if (r.isNotEmpty()) cacheExterno.guardar(t, r)
                EstadoExterno(t, produtos = r)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val motivo = when (e) {
                    is ErroApi -> e.message.orEmpty()
                    else -> "Resposta inesperada do servidor (${e.javaClass.simpleName})."
                }
                anotarErro("busca de produtos", e)
                if (guardado != null && guardado.produtos.isNotEmpty()) {
                    EstadoExterno(t, produtos = guardado.produtos, nota = "$motivo Mostrando o que você já tinha consultado.")
                } else {
                    EstadoExterno(t, erro = "$motivo Toque em tentar de novo ou crie o alimento.")
                }
            }
        }
    }

    fun limparExternos() {
        jobExterno?.cancel()
        _externo.value = EstadoExterno()
    }

    private val _ocupadoProduto = MutableStateFlow(false)
    val ocupadoProduto: StateFlow<Boolean> = _ocupadoProduto.asStateFlow()
    private val _ultimoErro = MutableStateFlow<br.com.plateview.app.api.RelatorioErro?>(null)
    /** Último erro que apareceu para a pessoa; habilita o botão "Enviar relatório do erro". */
    val ultimoErro: StateFlow<br.com.plateview.app.api.RelatorioErro?> = _ultimoErro.asStateFlow()

    private fun anotarErro(tela: String, e: Exception) {
        val tipo = if (e is ErroApi) "erro_servidor" else e.javaClass.simpleName.ifBlank { "erro" }
        val msg = (e.message ?: "sem mensagem").take(300)
        _ultimoErro.value = br.com.plateview.app.api.RelatorioErro(
            tipo = tipo, mensagem = msg, tela = tela,
            versao = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            aparelho = android.os.Build.MODEL.orEmpty().take(40),
        )
    }

    /** Envia o último erro ao servidor, só quando a pessoa toca no botão. Devolve se deu certo. */
    fun enviarRelatorio(onFim: (Boolean) -> Unit) {
        val r = _ultimoErro.value ?: return onFim(false)
        viewModelScope.launch {
            val ok = api.enviarRelatorio(cobranca.comprovante, r)
            if (ok) _ultimoErro.value = null
            onFim(ok)
        }
    }

    private val _avisoBusca = MutableStateFlow<String?>(null)
    val avisoBusca: StateFlow<String?> = _avisoBusca.asStateFlow()

    init {
        // O aviso vermelho some sozinho depois de 10 segundos.
        viewModelScope.launch {
            _avisoBusca.collectLatest { texto ->
                if (texto != null) {
                    kotlinx.coroutines.delay(10_000)
                    if (_avisoBusca.compareAndSet(texto, null)) _ultimoErro.value = null
                }
            }
        }
    }

    fun dispensarAvisoBusca() {
        _avisoBusca.value = null
        _ultimoErro.value = null
    }

    /** Guarda o produto no celular (uma vez só por código de barras) e entrega o alimento já com a porção usual. */
    fun usarProduto(p: br.com.plateview.app.api.ProdutoExterno, onPronto: (Alimento, Double) -> Unit) {
        viewModelScope.launch {
            val novo = p.paraProprio()
            val salvo = novo.codigo?.let { dao.proprioPorCodigo(it) } ?: novo.copy(id = dao.inserirProprio(novo))
            onPronto(salvo.paraAlimento(), br.com.plateview.app.dados.porcaoDoProduto(salvo.nome, salvo.liquido, salvo.porcaoG))
        }
    }

    /** Código de barras lido pela câmera: procura no Open Food Facts. */
    fun lerCodigo(codigo: String, onPronto: (Alimento, Double) -> Unit) {
        viewModelScope.launch {
            _ocupadoProduto.value = true
            _ultimoErro.value = null
            try {
                // Produto já consultado antes: está salvo no celular, não precisa de internet.
                val salvo = dao.proprioPorCodigo(codigo.filter { it.isDigit() })
                if (salvo != null) {
                    onPronto(salvo.paraAlimento(), br.com.plateview.app.dados.porcaoDoProduto(salvo.nome, salvo.liquido, salvo.porcaoG))
                    return@launch
                }
                codigoSemCadastro = null
                val p = api.produtoPorCodigo(cobranca.comprovante, codigo)
                if (p == null) {
                    codigoSemCadastro = codigo.filter { it.isDigit() }
                    val achado = api.nomeSemTabela
                    _avisoBusca.value = if (achado != null)
                        "Achamos o produto \"$achado\", mas sem a tabela nutricional. Toque em \"Foto da tabela\" e fotografe a tabela: o produto fica salvo para você e para todos que escanearem este código."
                    else
                        "Ainda não temos o código $codigo. Toque em \"Foto da tabela\" e fotografe a tabela nutricional: o produto fica salvo para você e para todos que escanearem este código."
                } else {
                    usarProduto(p, onPronto)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ErroApi) {
                if (e.semAssinatura) {
                    cobranca.atualizar()
                    _mostrarAssinatura.value = true
                } else {
                    anotarErro("código de barras", e)
                    _avisoBusca.value = e.message
                }
            } catch (e: Exception) {
                anotarErro("código de barras", e)
                _avisoBusca.value = "Não consegui consultar o código de barras (${e.javaClass.simpleName}). Tente de novo."
            } finally {
                _ocupadoProduto.value = false
            }
        }
    }

    /** Último código de barras que ninguém tinha cadastrado: a foto da tabela seguinte fica ligada a ele. */
    private var codigoSemCadastro: String? = null

    /** Foto da tabela nutricional: o servidor lê o rótulo e o app cria o alimento. */
    fun lerRotulo(ctx: Context, uri: Uri, onPronto: (Alimento, Double) -> Unit) {
        viewModelScope.launch {
            _ocupadoProduto.value = true
            _ultimoErro.value = null
            try {
                val imagem = withContext(Dispatchers.Default) { Fotos.paraJpegBase64(ctx, uri, 1600) }
                val codigo = codigoSemCadastro
                codigoSemCadastro = null
                val r = api.lerRotulo(cobranca.comprovante, imagem, codigo)
                if (!r.tem_tabela) {
                    _avisoBusca.value = "Não consegui ler a tabela nutricional. Tente de novo com a tabela inteira, bem iluminada e de frente."
                } else {
                    val nome = r.nome.ifBlank { "Produto da embalagem" }
                    usarProduto(
                        br.com.plateview.app.api.ProdutoExterno(
                            nome = nome, marca = r.marca, kcal = r.kcal_100g, proteinaG = r.proteina_100g,
                            carboidratoG = r.carboidrato_100g, gorduraG = r.gordura_100g, fibraG = r.fibra_100g,
                            sodioMg = r.sodio_mg_100g, porcaoG = r.porcao_g, origem = "Foto do rótulo", codigo = codigo,
                        ),
                        onPronto,
                    )
                }
            } catch (e: ErroApi) {
                if (e.semAssinatura) {
                    cobranca.atualizar()
                    _mostrarAssinatura.value = true
                } else {
                    anotarErro("foto da tabela", e)
                    _avisoBusca.value = e.message
                }
            } catch (e: Exception) {
                anotarErro("foto da tabela", e)
                _avisoBusca.value = e.message ?: "Algo deu errado. Tente de novo."
            } finally {
                _ocupadoProduto.value = false
            }
        }
    }

    fun mudarDia(dias: Long) = _dia.update { it.plusDays(dias) }

    fun irParaDia(d: LocalDate) {
        _dia.value = d
    }

    /** Só no APK de teste: troca o diário por 7 dias de refeições fictícias. */
    fun carregarExemplo() {
        val tabela = _taco.value ?: return
        viewModelScope.launch {
            silenciarCelebracoes()
            dao.apagarTudo()
            dao.apagarCombos()
            dao.apagarAguas()
            dao.inserirAguas(br.com.plateview.app.dados.Exemplo.agua())
            dao.inserir(br.com.plateview.app.dados.Exemplo.semana(tabela))
            br.com.plateview.app.dados.Exemplo.combos().forEach { dao.inserirCombo(it) }
        }
    }

    /** Só no APK de teste: esvazia diário, água e combos (volta ao app limpo). */
    fun limparDados() {
        viewModelScope.launch {
            silenciarCelebracoes()
            dao.apagarTudo()
            dao.apagarCombos()
            dao.apagarAguas()
            dao.apagarPesagens()
        }
    }

    /** Registrar refeições exige assinatura ativa (ou teste). Ver o histórico, não. */
    fun podeRegistrar(): Boolean {
        if (assinatura.value.temAcesso) return true
        _mostrarAssinatura.value = true
        return false
    }

    fun abrirAssinatura() {
        _mostrarAssinatura.value = true
    }

    fun fecharAssinatura() {
        _mostrarAssinatura.value = false
    }

    fun escolherPlano(p: Plano) {
        _plano.value = p
    }

    /** Código de acesso gratuito digitado pela pessoa. [aoTerminar] recebe null se funcionou, ou a mensagem de erro. */
    fun usarCodigo(codigo: String, aoTerminar: (String?) -> Unit) {
        viewModelScope.launch {
            val erro = cobranca.resgatarCodigo(codigo)
            if (erro == null) _mostrarAssinatura.value = false
            aoTerminar(erro)
        }
    }

    fun assinar(atividade: android.app.Activity) = cobranca.assinar(atividade, _plano.value)

    /** Restaurar compra: procura a assinatura na conta Google do celular e avisa o resultado. */
    fun restaurarCompra(aviso: (String) -> Unit) {
        aviso("Procurando sua assinatura no Google Play…")
        viewModelScope.launch {
            val conectou = runCatching { cobranca.atualizarAgora() }.getOrDefault(false)
            val e = cobranca.estado.value
            val ate = e.expiraEm?.let { " até ${it.dayOfMonth.toString().padStart(2, '0')}/${it.monthValue.toString().padStart(2, '0')}" } ?: ""
            aviso(
                (if (BuildConfig.DEBUG) "(APK de teste, tudo liberado) " else "") + when (e.tipo) {
                    TipoAssinatura.ATIVA, TipoAssinatura.TESTE, TipoAssinatura.CANCELADA ->
                        "Assinatura encontrada! Tudo liberado$ate."
                    TipoAssinatura.PROBLEMA_PAGAMENTO ->
                        "Assinatura encontrada, mas o pagamento falhou. Atualize a forma de pagamento no Google Play."
                    TipoAssinatura.PENDENTE -> "Sua compra ainda está sendo processada (ex.: boleto). Assim que compensar, tudo é liberado."
                    TipoAssinatura.SUSPENSA, TipoAssinatura.PAUSADA, TipoAssinatura.EXPIRADA ->
                        "Encontramos uma assinatura, mas ela não está ativa. Toque em Assinar para reativar."
                    else -> if (!conectou) {
                        "Não consegui falar com o Google Play. Confira a internet e se o Play Store está instalado e tente de novo."
                    } else {
                        "Não encontramos assinatura nesta conta Google. Confira se o Play Store está na mesma conta em que você assinou."
                    }
                },
            )
        }
    }

    /** Aparência: automático (igual ao celular), claro ou escuro. */
    private val _tema = MutableStateFlow(prefs.getString("tema", TEMA_AUTO) ?: TEMA_AUTO)
    val tema: StateFlow<String> = _tema.asStateFlow()

    fun mudarTema(t: String) {
        prefs.edit().putString("tema", t).apply()
        _tema.value = t
    }

    fun definirMeta(kcal: Int) {
        val valor = kcal.coerceIn(800, 6000)
        prefs.edit().putInt("meta_kcal", valor).putBoolean("meta_definida", true).apply()
        _meta.value = valor
        _metaDefinida.value = true
    }

    /** Refeição escolhida pelo + do diário; null = decide pelo horário. */
    private var refeicaoEscolhida: String? = null

    fun escolherRefeicaoParaAdicionar(refeicao: String?) {
        refeicaoEscolhida = refeicao
    }

    private fun refeicaoInicial() = refeicaoEscolhida ?: refeicaoPeloHorario()

    /** A pessoa disse o que é o prato: refaz a análise da mesma foto usando o que ela escreveu, no lugar do resultado anterior. */
    fun reanalisarFoto(activityContext: Context, descricao: String) {
        val atual = _revisao.value?.takeIf { !it.carregando } ?: return
        val uri = atual.foto ?: return
        // Mantém só o que a pessoa acrescentou à mão; o que veio da foto (ou tudo, ao editar uma refeição) é refeito.
        val manter = if (atual.itens.any { it.gramasFoto != null }) atual.itens.filter { it.gramasFoto == null } else emptyList()
        analisarFoto(activityContext, uri, descricao, manter)
    }

    fun analisarFoto(activityContext: Context, uri: Uri, descricao: String? = null, itensAnteriores: List<ItemRevisao>? = null) {
        // Já está montando uma refeição (ex.: buscou o arroz e agora fotografa o prato): soma, não apaga o que tinha.
        val anteriores = itensAnteriores ?: _revisao.value?.takeIf { !it.carregando }?.itens.orEmpty()
        val refeicaoAtual = _revisao.value?.refeicao ?: refeicaoInicial()
        val atual = _revisao.value?.takeIf { !it.carregando }
        _revisao.value = Revisao(
            foto = uri, carregando = true, refeicao = refeicaoAtual, itens = anteriores,
            editandoIds = atual?.editandoIds, dataEdicao = atual?.dataEdicao,
        )
        viewModelScope.launch {
            try {
                val imagem = withContext(Dispatchers.Default) { Fotos.paraJpegBase64(activityContext, uri) }
                val r = api.analisar(cobranca.comprovante, imagem, descricao)
                val tabela = _taco.value
                var calibrou = false
                val itens = r.itens.map {
                    val alimento = it.taco_id?.let { id -> tabela?.porId(id) }
                    val fator = alimento?.let { a -> fatorCalibracao(a.id) } ?: 1.0
                    if (Calibracao.mudouBastante(fator)) calibrou = true
                    ItemRevisao(
                        proximaChave++, alimento, it.nome, Calibracao.aplicar(it.gramas, fator), it.confianca,
                        gramasFoto = it.gramas, idFoto = alimento?.id, base = it.base,
                    )
                }
                val aviso = when {
                    !r.eh_comida -> "Não encontramos comida nesta foto. Tente de novo ou adicione os alimentos à mão."
                    itens.isEmpty() -> "Não reconhecemos os alimentos. Adicione à mão."
                    calibrou -> r.observacao + " Ajustei o peso pelas correções que você já fez antes."
                    else -> r.observacao
                }
                _revisao.update { it?.copy(carregando = false, itens = anteriores + itens, observacao = aviso, fotosRestantes = r.fotos_restantes_hoje) }
            } catch (e: ErroApi) {
                if (e.semAssinatura) {
                    _revisao.value = null
                    cobranca.atualizar()
                    _mostrarAssinatura.value = true
                } else {
                    anotarErro("foto do prato", e)
                    _revisao.update { it?.copy(carregando = false, erro = e.message) }
                }
            } catch (e: Exception) {
                anotarErro("foto do prato", e)
                _revisao.update { it?.copy(carregando = false, erro = e.message ?: "Algo deu errado. Tente de novo.") }
            }
        }
    }

    fun iniciarManual() {
        _revisao.value = Revisao(refeicao = refeicaoInicial())
    }

    fun adicionar(alimento: Alimento, gramas: Double = br.com.plateview.app.dados.porcaoPadrao(alimento)) = _revisao.update {
        (it ?: Revisao()).copy(itens = (it?.itens ?: emptyList()) + ItemRevisao(proximaChave++, alimento, nomeCurto(alimento), gramas))
    }

    /** Coloca todos os alimentos de um combo na refeição, já nas porções salvas. */
    fun adicionarCombo(combo: br.com.plateview.app.dados.Combo) {
        val tabela = _taco.value ?: return
        val novos = combo.itens.mapNotNull { i ->
            tabela.porId(i.tacoId)?.let { ItemRevisao(proximaChave++, it, i.nome, i.gramas) }
        }
        _revisao.update { (it ?: Revisao(refeicao = refeicaoInicial())).let { r -> r.copy(itens = r.itens + novos) } }
    }

    /** Guarda os alimentos da refeição atual como um combo para usar de novo. */
    fun salvarComoCombo(nome: String) {
        val itens = _revisao.value?.itens.orEmpty()
            .filter { it.alimento != null && it.gramas > 0 }
            .map { br.com.plateview.app.dados.ItemCombo(it.alimento!!.id, it.nome, it.gramas) }
        if (nome.isBlank() || itens.isEmpty()) return
        viewModelScope.launch { dao.inserirCombo(br.com.plateview.app.dados.Combo.de(nome.trim().take(40), itens)) }
    }

    /** Resultado do último backup/restauração, para mostrar na tela. */
    private val _avisoBackup = MutableStateFlow<String?>(null)
    val avisoBackup: StateFlow<String?> = _avisoBackup.asStateFlow()

    fun fecharAvisoBackup() {
        _avisoBackup.value = null
    }

    fun salvarBackup(ctx: Context, destino: Uri) {
        viewModelScope.launch {
            _avisoBackup.value = try {
                val arquivo = br.com.plateview.app.dados.ArquivoBackup(
                    geradoEm = java.time.LocalDateTime.now().toString(),
                    metaKcal = if (_metaDefinida.value) _meta.value else null,
                    perfil = _perfil.value?.let { br.com.plateview.app.dados.PerfilBackup.de(it) },
                    itens = dao.todosItens(),
                    combos = dao.todosCombos(),
                    agua = dao.todasAguas(),
                    proprios = dao.todosProprios(),
                    pesagens = dao.todasPesagens(),
                )
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(destino, "wt")!!.use { it.write(arquivo.paraTexto().toByteArray()) }
                }
                "Backup salvo: ${arquivo.itens.size} alimentos registrados e ${arquivo.combos.size} combos. Guarde o arquivo no Google Drive ou mande para você mesmo."
            } catch (e: Exception) {
                "Não foi possível salvar o backup. Tente de novo em outro local."
            }
        }
    }

    /** Troca o diário, os combos e a meta pelo conteúdo do arquivo. */
    fun restaurarBackup(ctx: Context, origem: Uri) {
        viewModelScope.launch {
            _avisoBackup.value = try {
                val texto = withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(origem)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                }
                val b = br.com.plateview.app.dados.ArquivoBackup.deTexto(texto)
                silenciarCelebracoes()
                dao.apagarTudo()
                dao.apagarCombos()
                dao.apagarAguas()
                // Mantém os ids: o diário e os combos apontam para eles.
                dao.apagarProprios()
                dao.apagarPesagens()
                dao.inserirPesagens(b.pesagens.map { it.copy(id = 0) })
                dao.inserirProprios(b.proprios)
                dao.inserirAguas(b.agua.map { it.copy(id = 0) })
                dao.inserir(b.itens)
                b.combos.forEach { dao.inserirCombo(it.copy(id = 0)) }
                b.perfil?.let { p ->
                    val perfil = p.paraPerfil()
                    prefs.edit()
                        .putString("perfil_sexo", perfil.sexo.name).putInt("perfil_idade", perfil.idade)
                        .putFloat("perfil_peso", perfil.pesoKg.toFloat()).putInt("perfil_altura", perfil.alturaCm)
                        .putString("perfil_treino", perfil.treino.name).putString("perfil_objetivo", perfil.objetivo.name)
                        .apply()
                    _perfil.value = perfil
                }
                b.metaKcal?.let { definirMeta(it) }
                semearPesagens()
                "Backup restaurado: ${b.itens.size} alimentos registrados e ${b.combos.size} combos."
            } catch (e: IllegalArgumentException) {
                e.message ?: "Arquivo de backup inválido."
            } catch (e: Exception) {
                "Não foi possível ler este arquivo. Ele é mesmo um backup do PlateView?"
            }
        }
    }

    fun apagarCombo(combo: br.com.plateview.app.dados.Combo) {
        viewModelScope.launch { dao.apagarCombo(combo) }
    }

    fun trocar(chave: Long, alimento: Alimento) = editar(chave) { it.copy(alimento = alimento, nome = nomeCurto(alimento)) }

    fun mudarGramas(chave: Long, gramas: Double) = editar(chave) { it.copy(gramas = gramas.coerceIn(0.0, 5000.0)) }

    fun remover(chave: Long) = _revisao.update { r -> r?.copy(itens = r.itens.filterNot { it.chave == chave }) }

    fun escolherRefeicao(refeicao: String) = _revisao.update { it?.copy(refeicao = refeicao) }

    fun cancelarRevisao() {
        _revisao.value = if (_revisao.value?.combo != null) revisaoGuardada else null
        revisaoGuardada = null
    }

    /** Refeição que estava sendo montada quando a pessoa foi criar/editar um combo; volta depois. */
    private var revisaoGuardada: Revisao? = null

    private fun abrirCombo(edicao: EdicaoCombo, itens: List<ItemRevisao>) {
        val atual = _revisao.value
        if (atual != null && atual.combo == null && atual.itens.isNotEmpty()) revisaoGuardada = atual
        _revisao.value = Revisao(itens = itens, combo = edicao)
    }

    private fun itensDoCombo(c: br.com.plateview.app.dados.Combo): List<ItemRevisao> {
        val tabela = _taco.value ?: return emptyList()
        return c.itens.mapNotNull { i -> tabela.porId(i.tacoId)?.let { ItemRevisao(proximaChave++, it, i.nome, i.gramas) } }
    }

    fun criarCombo() = abrirCombo(EdicaoCombo(null, ""), emptyList())

    /** Abre uma refeição já registrada para corrigir quantidades, trocar, tirar ou colocar alimentos. */
    fun editarRefeicao(refeicao: String, itens: List<ItemDiario>) {
        if (itens.isEmpty()) return
        val tabela = _taco.value
        val revisao = itens.map { i ->
            ItemRevisao(
                proximaChave++, i.tacoId?.let { tabela?.porId(it) }, i.nome, i.gramas,
                porGrama = if (i.gramas > 0) i.nutrientes * (1.0 / i.gramas) else null,
                liquidoFixo = i.liquido,
            )
        }
        _revisao.value = Revisao(itens = revisao, refeicao = refeicao, editandoIds = itens.map { it.id }, dataEdicao = itens.first().data)
    }

    fun editarCombo(c: br.com.plateview.app.dados.Combo) = abrirCombo(EdicaoCombo(c.id, c.nome), itensDoCombo(c))

    /** Transforma o "de sempre" da refeição num combo, para a pessoa ajustar e salvar. */
    fun criarComboDosHabitos() {
        val tabela = _taco.value ?: return
        val itens = habitosDaRefeicao.value.mapNotNull { h ->
            tabela.porId(h.tacoId)?.let { ItemRevisao(proximaChave++, it, nomeCurto(it), h.gramas) }
        }
        abrirCombo(EdicaoCombo(null, "Meu ${refeicaoDaBusca.value.lowercase()}"), itens)
    }

    fun mudarNomeCombo(nome: String) = _revisao.update { r -> r?.combo?.let { r.copy(combo = it.copy(nome = nome.take(40))) } ?: r }

    private fun salvarCombo(r: Revisao, edicao: EdicaoCombo) {
        val itens = r.itens.filter { it.alimento != null && it.gramas > 0 }
            .map { br.com.plateview.app.dados.ItemCombo(it.alimento!!.id, it.nome, it.gramas) }
        if (edicao.nome.isBlank() || itens.isEmpty()) return
        val combo = br.com.plateview.app.dados.Combo.de(edicao.nome.trim(), itens)
        viewModelScope.launch {
            if (edicao.id == null) dao.inserirCombo(combo) else dao.atualizarCombo(combo.copy(id = edicao.id))
            _revisao.value = revisaoGuardada
            revisaoGuardada = null
        }
    }

    fun salvar() {
        val r = _revisao.value ?: return
        r.combo?.let { salvarCombo(r, it); return }
        val data = r.dataEdicao ?: _dia.value.toString()
        val itens = r.itens.filter { it.gramas > 0 }.map {
            val n = it.nutrientes
            ItemDiario(
                data = data, refeicao = r.refeicao, tacoId = it.alimento?.id, nome = it.nome, gramas = it.gramas,
                kcal = n.kcal, proteinaG = n.proteinaG, carboidratoG = n.carboidratoG, gorduraG = n.gorduraG, fibraG = n.fibraG,
                liquido = it.alimento?.liquido ?: it.liquidoFixo,
            )
        }
        aprenderCalibracao(r.itens)
        enviarCorrecoesPendentes()
        viewModelScope.launch {
            r.editandoIds?.let { dao.apagarIds(it) }
            dao.inserir(itens)
            _revisao.value = null
        }
    }

    fun apagar(item: ItemDiario) {
        viewModelScope.launch { dao.apagar(item) }
    }

    /** Desfaz um apagar (o item volta igual, com o mesmo id). */
    fun desfazerApagar(item: ItemDiario) {
        viewModelScope.launch { dao.inserir(listOf(item)) }
    }

    private val calibracao by lazy { getApplication<Application>().getSharedPreferences("calibracao", Context.MODE_PRIVATE) }
    private val comunidade by lazy { getApplication<Application>().getSharedPreferences("comunidade", Context.MODE_PRIVATE) }
    private val jsonComunidade = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    /** Ajudar a melhorar as fotos: vem ligado; a pessoa pode desligar na Conta. */
    private val _ajudarFotos by lazy { MutableStateFlow(prefs.getBoolean("ajudar_fotos", true)) }
    val ajudarFotos: StateFlow<Boolean> by lazy { _ajudarFotos.asStateFlow() }

    fun mudarAjudarFotos(ligado: Boolean) {
        prefs.edit().putBoolean("ajudar_fotos", ligado).apply()
        _ajudarFotos.value = ligado
        if (!ligado) comunidade.edit().remove("pendentes").apply()
    }

    private fun pendentes(): List<br.com.plateview.app.api.CorrecaoPeso> =
        comunidade.getString("pendentes", null)?.let {
            runCatching { jsonComunidade.decodeFromString<List<br.com.plateview.app.api.CorrecaoPeso>>(it) }.getOrNull()
        } ?: emptyList()

    /** Manda as correções guardadas no máximo uma vez a cada 20 horas, num pedido só (quase não gasta servidor). */
    private fun enviarCorrecoesPendentes() {
        if (!_ajudarFotos.value) return
        val lista = pendentes()
        if (lista.isEmpty()) return
        val agora = System.currentTimeMillis()
        if (agora - comunidade.getLong("ultimo_envio", 0) < 20 * 60 * 60 * 1000L) return
        val tk = cobranca.comprovante ?: return
        viewModelScope.launch {
            val aceitos = runCatching { api.enviarCorrecoes(tk, lista.take(30)) }.getOrNull() ?: return@launch
            comunidade.edit().putLong("ultimo_envio", agora).apply()
            // Se o servidor já recebeu deste celular hoje (aceitos = 0), guarda para a próxima vez.
            if (aceitos > 0) {
                comunidade.edit().putString("pendentes", jsonComunidade.encodeToString(pendentes().drop(lista.take(30).size))).apply()
            }
        }
    }

    private fun fatorCalibracao(id: Int): Double = calibracao.getFloat("f$id", 1f).toDouble()

    /** Guarda o quanto a pessoa corrigiu o peso que a foto estimou, por alimento. */
    private fun aprenderCalibracao(itens: List<ItemRevisao>) {
        val editor = calibracao.edit()
        val novas = mutableListOf<br.com.plateview.app.api.CorrecaoPeso>()
        for (i in itens) {
            val bruto = i.gramasFoto ?: continue
            val id = i.alimento?.id ?: continue
            if (id != i.idFoto || i.gramas <= 0) continue
            editor.putFloat("f$id", Calibracao.novoFator(fatorCalibracao(id), bruto, i.gramas).toFloat())
            if (id < 100000) novas += br.com.plateview.app.api.CorrecaoPeso(id, bruto, i.gramas)
        }
        editor.apply()
        if (_ajudarFotos.value && novas.isNotEmpty()) {
            val todas = (pendentes() + novas).takeLast(100)
            comunidade.edit().putString("pendentes", jsonComunidade.encodeToString(todas)).apply()
        }
    }

    private fun editar(chave: Long, f: (ItemRevisao) -> ItemRevisao) =
        _revisao.update { r -> r?.copy(itens = r.itens.map { if (it.chave == chave) f(it) else it }) }

    /** Nome completo: cortar em duas partes escondia a variação ("Leite, de vaca" podia ser integral ou desnatado). */
    private fun nomeCurto(a: Alimento) = a.nomeExibido

    companion object {
        const val TEMA_AUTO = "auto"
        const val TEMA_CLARO = "claro"
        const val TEMA_ESCURO = "escuro"
    }
}
