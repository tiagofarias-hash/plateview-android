package br.com.plateview.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.plateview.app.AppViewModel
import br.com.plateview.app.Fotos
import br.com.plateview.app.assinatura.Cobranca
import br.com.plateview.app.dados.ordenarPorUso
import br.com.plateview.app.assinatura.TipoAssinatura
import br.com.plateview.app.lembretes.Lembretes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class Aba(val rotulo: String) { HOJE("Diário"), HISTORICO("Histórico"), ATIVIDADE("Atividade"), CONTA("Conta") }

/** Para qual item a busca está aberta: null = fechada, -1 = adicionar novo, outro = trocar aquele item. */
private const val BUSCA_NOVO = -1L

/** Tirar foto pedindo a câmera de trás (os aplicativos de câmera costumam respeitar; alguns abriam a de selfie). */
private class FotoTraseira : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: android.content.Context, input: Uri): android.content.Intent =
        super.createIntent(context, input).apply {
            putExtra("android.intent.extras.CAMERA_FACING", 0)
            putExtra("android.intent.extras.LENS_FACING_BACK", 1)
            putExtra("android.intent.extra.USE_FRONT_CAMERA", false)
        }
}

@Composable
fun PlateViewApp(vm: AppViewModel) {
    val ctx = LocalContext.current
    val revisao by vm.revisao.collectAsStateWithLifecycle()
    val taco by vm.taco.collectAsStateWithLifecycle()
    val itens by vm.itensDoDia.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val ajudarFotos by vm.ajudarFotos.collectAsStateWithLifecycle()
    val avisos = remember { androidx.compose.material3.SnackbarHostState() }
    // Lembretes: vêm ligados. Sem permissão de notificação (Android 13+), pede na primeira abertura
    // e de novo a cada versão nova do app; se a pessoa negar, tudo bem, o app funciona igual.
    val prefsUi = remember { ctx.getSharedPreferences("config", android.content.Context.MODE_PRIVATE) }
    var lembretes by remember { mutableStateOf(Lembretes.ligados(ctx) && Lembretes.podeNotificar(ctx)) }
    val pedirNotificacao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            Lembretes.ligar(ctx, true)
            lembretes = true
        }
    }
    LaunchedEffect(Unit) {
        val versao = br.com.plateview.app.BuildConfig.VERSION_CODE
        if (android.os.Build.VERSION.SDK_INT >= 33 && Lembretes.ligados(ctx) && !Lembretes.podeNotificar(ctx) &&
            prefsUi.getInt("notificacao_pedida_versao", -1) != versao
        ) {
            prefsUi.edit().putInt("notificacao_pedida_versao", versao).apply()
            pedirNotificacao.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val mudarLembretes: (Boolean) -> Unit = { ligar ->
        if (!ligar) {
            Lembretes.ligar(ctx, false)
            lembretes = false
        } else if (Lembretes.podeNotificar(ctx)) {
            Lembretes.ligar(ctx, true)
            lembretes = true
            android.widget.Toast.makeText(ctx, "Lembretes ativados ✓", android.widget.Toast.LENGTH_SHORT).show()
        } else if (android.os.Build.VERSION.SDK_INT >= 33) {
            pedirNotificacao.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        Unit
    }
    val escopoAvisos = androidx.compose.runtime.rememberCoroutineScope()
    val tema by vm.tema.collectAsStateWithLifecycle()
    val dia by vm.dia.collectAsStateWithLifecycle()
    val assinatura by vm.assinatura.collectAsStateWithLifecycle()
    val mostrarAssinatura by vm.mostrarAssinatura.collectAsStateWithLifecycle()
    val precos by vm.precos.collectAsStateWithLifecycle()
    val plano by vm.plano.collectAsStateWithLifecycle()
    val erroCompra by vm.erroCompra.collectAsStateWithLifecycle()
    val metaDefinida by vm.metaDefinida.collectAsStateWithLifecycle()
    val perfil by vm.perfil.collectAsStateWithLifecycle()
    val maisUsados by vm.maisUsados.collectAsStateWithLifecycle()
    val uso by vm.uso.collectAsStateWithLifecycle()
    val usoNaRefeicao by vm.usoNaRefeicao.collectAsStateWithLifecycle()
    val habitos by vm.habitosDaRefeicao.collectAsStateWithLifecycle()
    val refeicaoDaBusca by vm.refeicaoDaBusca.collectAsStateWithLifecycle()
    val combos by vm.combos.collectAsStateWithLifecycle()
    val celebracao by vm.celebracao.collectAsStateWithLifecycle()
    val aguaMl by vm.aguaDoDia.collectAsStateWithLifecycle()
    val metaAguaMl by vm.metaAguaMl.collectAsStateWithLifecycle()
    val progresso by vm.progresso.collectAsStateWithLifecycle()
    val resumoDias by vm.resumoDias.collectAsStateWithLifecycle()
    val abrirLink = { link: String ->
        runCatching {
            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link)))
        }
        Unit
    }
    val gerenciar = { abrirLink(Cobranca.linkGerenciar()) }
    var aba by rememberSaveable { mutableStateOf(Aba.HOJE) }

    // Atividade (passos e exercício): ao abrir o app, confere se o Health Connect já está liberado, sem pedir nada de novo.
    val atividade by vm.atividade.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { vm.atualizarAtividade() }
    val pedirHealth = rememberLauncherForActivityResult(
        androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
    ) { vm.atualizarAtividade() }
    val pedirSensor = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) vm.usarSensorDeAtividade() else vm.atualizarAtividade()
    }
    val conectarHealth = {
        runCatching { pedirHealth.launch(br.com.plateview.app.atividade.Atividade.PERMISSOES) }
        Unit
    }
    // Versão nova com uma leitura a mais: abre o pedido do sistema sozinho, uma vez, sem a pessoa procurar o aviso.
    LaunchedEffect(atividade.faltaPermissao) {
        if (atividade.faltaPermissao && vm.pedirPermissoesNovasAgora()) conectarHealth()
    }
    val usarSensor = {
        if (vm.sensorDeAtividadePermitido()) vm.usarSensorDeAtividade()
        else runCatching { pedirSensor.launch(android.Manifest.permission.ACTIVITY_RECOGNITION) }
        Unit
    }

    var busca by rememberSaveable { mutableStateOf<Long?>(null) }
    var textoBusca by rememberSaveable { mutableStateOf("") }
    var editarMeta by remember { mutableStateOf(false) }
    val avisoBackup by vm.avisoBackup.collectAsStateWithLifecycle()
    var backupParaRestaurar by remember { mutableStateOf<Uri?>(null) }
    val salvarBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.salvarBackup(ctx, uri)
    }
    val escolherBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) backupParaRestaurar = uri
    }
    var infoAberta by rememberSaveable { mutableStateOf(false) }
    var adicionarEm by remember { mutableStateOf<String?>(null) }
    var uriFoto by rememberSaveable { mutableStateOf<Uri?>(null) }

    val camera = rememberLauncherForActivityResult(FotoTraseira()) { ok ->
        val uri = uriFoto
        if (ok && uri != null) vm.analisarFoto(ctx, uri)
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.analisarFoto(ctx, uri)
    }
    var uriRotulo by rememberSaveable { mutableStateOf<Uri?>(null) }
    val externo by vm.externo.collectAsStateWithLifecycle()
    val ocupadoProduto by vm.ocupadoProduto.collectAsStateWithLifecycle()
    val avisoBusca by vm.avisoBusca.collectAsStateWithLifecycle()
    val ultimoErro by vm.ultimoErro.collectAsStateWithLifecycle()
    val enviarRelatorio: () -> Unit = {
        vm.enviarRelatorio { ok ->
            android.widget.Toast.makeText(
                ctx,
                if (ok) "Relatório enviado. Obrigado!" else "Não consegui enviar agora. Tente de novo mais tarde.",
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }
    // Produto escolhido (marca, código de barras ou rótulo): entra na refeição ou troca o alimento, já com a porção usual.
    val aoTerProduto: (br.com.plateview.app.dados.Alimento, Double) -> Unit = { alimento, gramas ->
        // Se a tela foi recriada enquanto a câmera estava aberta, o produto ainda entra na refeição que está sendo montada.
        val alvo = busca ?: if (vm.revisao.value != null) BUSCA_NOVO else null
        if (alvo != null) {
            if (alvo == BUSCA_NOVO) vm.adicionar(alimento, gramas) else vm.trocar(alvo, alimento)
        }
        busca = null
        textoBusca = ""
        vm.limparExternos()
    }
    val cameraRotulo = rememberLauncherForActivityResult(FotoTraseira()) { ok ->
        val uri = uriRotulo
        if (ok && uri != null) vm.lerRotulo(ctx, uri, aoTerProduto)
    }
    val abrirCamera: () -> Unit = { if (vm.podeRegistrar()) Fotos.novoArquivo(ctx).also { uriFoto = it; camera.launch(it) } }
    val abrirGaleria: () -> Unit = { if (vm.podeRegistrar()) galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val abrirBusca: () -> Unit = { if (vm.podeRegistrar()) { vm.iniciarManual(); busca = BUSCA_NOVO } }

    // Volta do Google Play (ex.: depois de atualizar o pagamento): confere a assinatura de novo.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        vm.cobranca.atualizar()
        onPauseOrDispose { }
    }

    val pesagens by vm.pesagens.collectAsStateWithLifecycle()
    var telaCorpo by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var etapaCorpo by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var freqPeso by remember { mutableStateOf(br.com.plateview.app.lembretes.LembretePeso.frequencia(ctx)) }

    // Segundo passo do começo (opcional): medidas do corpo.
    if (etapaCorpo) {
        EtapaCorpo(
            perfil = perfil,
            onSalvar = { c, q, f -> vm.registrarMedidasDeHoje(c, q, f); etapaCorpo = false },
            onPular = { etapaCorpo = false },
        )
        return
    }

    // A meta é a primeira coisa: na primeira abertura (ou ao tocar na meta) abre esta tela.
    if (!metaDefinida || editarMeta) {
        if (editarMeta) BackHandler { editarMeta = false }
        TelaMeta(
            metaAtual = meta,
            perfilSalvo = perfil,
            primeiraVez = !metaDefinida,
            onUsarPerfil = { val primeira = !metaDefinida; vm.definirPerfil(it); editarMeta = false; if (primeira) etapaCorpo = true },
            onUsarManual = { vm.definirMeta(it); editarMeta = false },
            onFechar = { editarMeta = false },
        )
        return
    }

    if (telaCorpo) {
        BackHandler { telaCorpo = false }
        TelaCorpo(
            pesagens = pesagens,
            perfil = perfil,
            metaDoPerfil = perfil?.let { it.metaKcal == meta } == true,
            onSalvar = vm::registrarPesagem,
            onApagar = vm::apagarPesagem,
            onVoltar = { telaCorpo = false },
        )
        return
    }

    // Parabéns por conquista nova ou nível novo: ocupa a tela até a pessoa tocar em Continuar.
    celebracao?.let { c ->
        TelaCelebracao(c, onContinuar = vm::dispensarCelebracao)
        return
    }

    // Quem ainda não conectou passos/exercício (ou perdeu a conexão) recebe um aviso na tela, uma vez por abertura do app.
    var avisoAtividadeFechado by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // O aviso de "ativar" aparece uma única vez na vida; depois só o cartão do Hoje (que volta após 7 dias).
    val precisaDeAviso = !atividade.carregando && !avisoAtividadeFechado &&
        ((atividade.fonte == null && !atividade.conviteDispensado && !atividade.avisoVisto) || atividade.precisaReconectar)
    if (precisaDeAviso) {
        val reconectar = atividade.precisaReconectar
        androidx.compose.ui.window.Dialog(onDismissRequest = { avisoAtividadeFechado = true; vm.marcarAvisoAtividadeVisto() }) {
            androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
                androidx.compose.foundation.layout.Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                ) {
                    Text("🚶  🏋️  🔥  🏃", style = MaterialTheme.typography.displaySmall)
                    androidx.compose.foundation.layout.Spacer(Modifier.height(14.dp))
                    Text(
                        if (reconectar) "Reconectar atividade" else "Veja o quanto você gasta",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                    Text(
                        if (reconectar) "A leitura dos seus passos foi desligada. Reconecte em poucos segundos."
                        else "Passos e calorias gastas caminhando e treinando, junto com o que você comeu. Leva só alguns segundos.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.height(20.dp))
                    androidx.compose.material3.Button(
                        onClick = { avisoAtividadeFechado = true; vm.marcarAvisoAtividadeVisto(); aba = Aba.ATIVIDADE },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Ativar agora") }
                    TextButton(onClick = {
                        avisoAtividadeFechado = true
                        vm.marcarAvisoAtividadeVisto()
                        if (!reconectar) vm.dispensarConviteAtividade()
                    }) { Text("Agora não") }
                }
            }
        }
    }

    if (infoAberta) {
        BackHandler { infoAberta = false }
        TelaInfoNutricional(
            dia = dia, hoje = LocalDate.now(), itens = itens, taco = taco, metaKcal = meta, perfil = perfil,
            onFechar = { infoAberta = false },
        )
        return
    }

    if (mostrarAssinatura) {
        BackHandler { vm.fecharAssinatura() }
        TelaAssinatura(
            modo = when {
                assinatura.tipo == TipoAssinatura.SUSPENSA -> ModoAssinatura.SUSPENSA
                assinatura.tipo == TipoAssinatura.PAUSADA -> ModoAssinatura.PAUSADA
                assinatura.tipo == TipoAssinatura.PENDENTE -> ModoAssinatura.PENDENTE
                assinatura.testeDisponivel -> ModoAssinatura.TESTE_GRATIS
                else -> ModoAssinatura.ASSINAR
            },
            precos = precos,
            plano = plano,
            processando = false,
            erro = erroCompra,
            onPlano = vm::escolherPlano,
            onAssinar = { (ctx as? android.app.Activity)?.let(vm::assinar) },
            onRestaurar = { vm.restaurarCompra { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_LONG).show() } },
            onGerenciar = gerenciar,
            onFechar = vm::fecharAssinatura,
            onCodigo = vm::usarCodigo,
        )
        return
    }

    val alvoBusca = busca
    val tabela = taco
    if (alvoBusca != null && tabela != null) {
        BackHandler { busca = null }
        TelaBusca(
            texto = textoBusca,
            onTexto = { textoBusca = it },
            // O que a pessoa já usa vem primeiro: antes o desta refeição (ex.: no café da manhã), depois o resto.
            resultados = remember(textoBusca, tabela, uso, usoNaRefeicao) { ordenarPorUso(tabela.buscar(textoBusca, 200), usoNaRefeicao, uso) },
            uso = uso,
            usoNaRefeicao = usoNaRefeicao,
            refeicao = refeicaoDaBusca,
            habitos = if (alvoBusca == BUSCA_NOVO) habitos else emptyList(),
            onAdicionarHabitos = {
                vm.adicionarHabitos()
                busca = null
                textoBusca = ""
            },
            onEscolher = { alimento ->
                if (alvoBusca == BUSCA_NOVO) vm.adicionar(alimento) else vm.trocar(alvoBusca, alimento)
                busca = null
                textoBusca = ""
            },
            onFechar = { busca = null },
            taco = tabela,
            // Ao trocar um alimento já escolhido, só a busca normal faz sentido.
            maisUsados = if (alvoBusca == BUSCA_NOVO) maisUsados else emptyList(),
            combos = if (alvoBusca == BUSCA_NOVO) combos else emptyList(),
            onEscolherUsado = { u ->
                tabela.porId(u.tacoId)?.let { vm.adicionar(it, u.gramas) }
                busca = null
                textoBusca = ""
            },
            onEscolherCombo = { c ->
                vm.adicionarCombo(c)
                busca = null
                textoBusca = ""
            },
            onApagarCombo = vm::apagarCombo,
            onEditarCombo = { c ->
                vm.editarCombo(c)
                busca = null
                textoBusca = ""
            },
            onCriarCombo = {
                vm.criarCombo()
                busca = null
                textoBusca = ""
            },
            onComboDosHabitos = {
                vm.criarComboDosHabitos()
                busca = null
                textoBusca = ""
            },
            mostrarCombos = alvoBusca == BUSCA_NOVO && revisao?.combo == null,
            externo = externo,
            onBuscarExterno = vm::buscarExternos,
            onEscolherProduto = { p -> vm.usarProduto(p, aoTerProduto) },
            onCriarAlimento = { p -> vm.usarProduto(p, aoTerProduto) },
            onLerCodigo = {
                val opcoes = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                    .setBarcodeFormats(
                        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_13,
                        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_8,
                        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_A,
                        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_E,
                    )
                    .build()
                com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(ctx, opcoes).startScan()
                    .addOnSuccessListener { b -> b.rawValue?.let { vm.lerCodigo(it, aoTerProduto) } }
                    .addOnFailureListener { /* leitura cancelada ou indisponível: a pessoa pode digitar o nome */ }
            },
            onFotoRotulo = { if (vm.podeRegistrar()) Fotos.novoArquivo(ctx).also { uriRotulo = it; cameraRotulo.launch(it) } },
            ocupado = ocupadoProduto,
            aviso = avisoBusca,
            onDispensarAviso = vm::dispensarAvisoBusca,
            onEnviarRelatorio = if (ultimoErro != null && avisoBusca != null) enviarRelatorio else null,
            trocando = if (alvoBusca != BUSCA_NOVO) revisao?.itens?.firstOrNull { it.chave == alvoBusca }?.nome else null,
        )
        return
    }

    val r = revisao
    if (r != null) {
        BackHandler { vm.cancelarRevisao() }
        val foto by produceState<ImageBitmap?>(null, r.foto) {
            value = r.foto?.let { uri ->
                withContext(Dispatchers.IO) { runCatching { Fotos.carregar(ctx, uri, 900).asImageBitmap() }.getOrNull() }
            }
        }
        TelaRevisao(
            r = r,
            foto = foto,
            onCancelar = vm::cancelarRevisao,
            onSalvar = {
                val aviso = when {
                    r.combo != null -> "Combo salvo ✓"
                    r.editandoIds != null -> "Alterações salvas ✓"
                    else -> "Salvo no ${r.refeicao.lowercase()} ✓"
                }
                vm.salvar()
                android.widget.Toast.makeText(ctx, aviso, android.widget.Toast.LENGTH_SHORT).show()
            },
            onRefeicao = vm::escolherRefeicao,
            onGramas = vm::mudarGramas,
            onRemover = vm::remover,
            onTrocar = { busca = it },
            onAdicionar = { busca = BUSCA_NOVO },
            jaRegistrado = if (r.editandoIds == null && r.combo == null) {
                val ja = itens.filter { it.refeicao == r.refeicao }
                if (ja.isEmpty()) null
                else "Neste ${r.refeicao.lowercase()} você já registrou ${ja.size} ${if (ja.size == 1) "alimento" else "alimentos"} (${ja.sumOf { it.kcal }.toInt()} kcal). Eles continuam salvos; o que você adicionar aqui entra junto. Para mexer neles, salve e toque na refeição no diário."
            } else null,
            onEnviarRelatorio = if (ultimoErro != null && r.erro != null) enviarRelatorio else null,
            onReanalisar = { vm.reanalisarFoto(ctx, it) },
            onSalvarCombo = vm::salvarComoCombo,
            onTirarFoto = abrirCamera,
            onGaleria = abrirGaleria,
            onNomeCombo = vm::mudarNomeCombo,
        )
        return
    }

    if (aba != Aba.HOJE) BackHandler { aba = Aba.HOJE }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(avisos) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                Aba.entries.forEach { a ->
                    NavigationBarItem(
                        selected = aba == a,
                        onClick = {
                            if (a == Aba.HOJE && aba == Aba.HOJE) vm.irParaDia(LocalDate.now())
                            aba = a
                        },
                        icon = {
                            Icon(
                                when (a) {
                                    Aba.HOJE -> Icons.Outlined.Restaurant
                                    Aba.HISTORICO -> Icons.Outlined.BarChart
                                    Aba.ATIVIDADE -> Icons.Outlined.LocalFireDepartment
                                    Aba.CONTA -> Icons.Outlined.Person
                                },
                                null,
                            )
                        },
                        label = { Text(a.rotulo) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { espaco ->
        val atualizando by vm.atualizando.collectAsStateWithLifecycle()
        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
            isRefreshing = atualizando,
            onRefresh = vm::atualizarTudo,
            modifier = Modifier.padding(espaco).consumeWindowInsets(espaco),
        ) {
            when (aba) {
                Aba.HOJE ->
                    TelaDiario(
                        dia = dia,
                        hoje = LocalDate.now(),
                        itens = itens,
                        meta = meta,
                        onDiaAnterior = { vm.mudarDia(-1) },
                        onProximoDia = { vm.mudarDia(1) },
                        onEditarMeta = { editarMeta = true },
                        onApagar = { item ->
                            vm.apagar(item)
                            // Apagou sem querer? Dá para desfazer por alguns segundos.
                            escopoAvisos.launch {
                                avisos.currentSnackbarData?.dismiss()
                                val resultado = avisos.showSnackbar("${item.nome} apagado", actionLabel = "Desfazer", duration = androidx.compose.material3.SnackbarDuration.Short)
                                if (resultado == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.desfazerApagar(item)
                            }
                        },
                        onCamera = { vm.escolherRefeicaoParaAdicionar(null); abrirCamera() },
                        onGaleria = { vm.escolherRefeicaoParaAdicionar(null); abrirGaleria() },
                        onBuscar = { vm.escolherRefeicaoParaAdicionar(null); abrirBusca() },
                        onAdicionarEm = { adicionarEm = it },
                        onEditarRefeicao = vm::editarRefeicao,
                        onInfoNutricional = { infoAberta = true },
                        progresso = progresso,
                        aguaMl = aguaMl,
                        metaAguaMl = metaAguaMl,
                        onAgua = vm::adicionarAgua,
                        onDesfazerAgua = vm::desfazerAgua,
                        assinatura = assinatura,
                        onAbrirAssinatura = vm::abrirAssinatura,
                        onGerenciar = gerenciar,
                        atividade = atividade,
                        onAbrirAtividade = { aba = Aba.ATIVIDADE },
                        onDispensarAtividade = vm::dispensarConviteAtividade,
                        diasSemPesar = if (perfil != null) pesagens.firstOrNull()?.let {
                            java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(it.data), LocalDate.now()).toInt().takeIf { d -> d >= 15 }
                        } else null,
                        onPesar = { telaCorpo = true },
                    )
                Aba.ATIVIDADE -> TelaAtividade(
                    estado = atividade,
                    hoje = LocalDate.now(),
                    onConectarHealth = conectarHealth,
                    onUsarSensor = usarSensor,
                    onInstalarHealth = {
                        runCatching {
                            ctx.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    Uri.parse("market://details?id=${br.com.plateview.app.atividade.Atividade.PACOTE_HEALTH_CONNECT}"),
                                ),
                            )
                        }
                        Unit
                    },
                    onAjustesHealth = {
                        runCatching { ctx.startActivity(android.content.Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS")) }
                        Unit
                    },
                    onAgoraNao = { vm.dispensarConviteAtividade(); aba = Aba.HOJE },
                    onAtualizar = vm::atualizarAtividade,
                    onDesconectar = vm::desconectarAtividade,
                )
                Aba.HISTORICO -> TelaHistorico(
                    dias = resumoDias,
                    meta = meta,
                    hoje = LocalDate.now(),
                    onAbrirDia = { vm.irParaDia(it); aba = Aba.HOJE },
                    progresso = progresso,
                )
                Aba.CONTA -> TelaConta(
                    assinatura = assinatura,
                    hoje = LocalDate.now(),
                    meta = meta,
                    versao = br.com.plateview.app.BuildConfig.VERSION_NAME,
                    onCodigo = vm::usarCodigo,
                    onAcaoAssinatura = { abreTela -> if (abreTela) vm.abrirAssinatura() else gerenciar() },
                    onRestaurar = { vm.restaurarCompra { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_LONG).show() } },
                    onEditarMeta = { editarMeta = true },
                    onAjudaPagamento = { abrirLink(Cobranca.LINK_AJUDA_PAGAMENTO) },
                    onSuporte = { abrirLink(Cobranca.LINK_PAGINA_LOJA) },
                    onSalvarBackup = { salvarBackup.launch("plateview-backup-${LocalDate.now()}.json") },
                    onRestaurarBackup = { escolherBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    onDadosExemplo = if (br.com.plateview.app.BuildConfig.DEBUG) vm::carregarExemplo else null,
                    onLimparDados = if (br.com.plateview.app.BuildConfig.DEBUG) vm::limparDados else null,
                    ajudarFotos = ajudarFotos,
                    onAjudarFotos = vm::mudarAjudarFotos,
                    tema = tema,
                    onTema = vm::mudarTema,
                    lembretes = lembretes,
                    onLembretes = mudarLembretes,
                    resumoCorpo = pesagens.firstOrNull()?.let { p ->
                        "%.1f kg".format(java.util.Locale("pt", "BR"), p.pesoKg) +
                            (p.rcq?.let { " · RCQ " + "%.2f".format(java.util.Locale("pt", "BR"), it) } ?: "")
                    } ?: "Peso, medidas e histórico",
                    onMeuCorpo = { telaCorpo = true },
                    freqPeso = freqPeso,
                    onFreqPeso = { f ->
                        br.com.plateview.app.lembretes.LembretePeso.definir(ctx, f)
                        freqPeso = f
                        if (f != br.com.plateview.app.lembretes.FrequenciaPeso.DESLIGADO && !Lembretes.podeNotificar(ctx) &&
                            android.os.Build.VERSION.SDK_INT >= 33
                        ) pedirNotificacao.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    },
                )
            }
        }
    }

    backupParaRestaurar?.let { uri ->
        AlertDialog(
            onDismissRequest = { backupParaRestaurar = null },
            title = { Text("Restaurar backup?") },
            text = { Text("O diário, os combos e a meta deste celular serão substituídos pelo conteúdo do backup.") },
            confirmButton = {
                TextButton(onClick = { vm.restaurarBackup(ctx, uri); backupParaRestaurar = null }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { backupParaRestaurar = null }) { Text("Cancelar") } },
        )
    }
    avisoBackup?.let { texto ->
        AlertDialog(
            onDismissRequest = vm::fecharAvisoBackup,
            title = { Text("Backup") },
            text = { Text(texto) },
            confirmButton = { TextButton(onClick = vm::fecharAvisoBackup) { Text("Ok") } },
        )
    }

    adicionarEm?.let { refeicao ->
        EscolherComoAdicionar(
            refeicao = refeicao,
            onFechar = { adicionarEm = null },
            onEscolher = { acao ->
                adicionarEm = null
                vm.escolherRefeicaoParaAdicionar(refeicao)
                acao()
            },
            abrirCamera = abrirCamera,
            abrirGaleria = abrirGaleria,
            abrirBusca = abrirBusca,
        )
    }
}

/** Folha que sobe ao tocar no + de uma refeição: foto, galeria ou busca. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun EscolherComoAdicionar(
    refeicao: String,
    onFechar: () -> Unit,
    onEscolher: (() -> Unit) -> Unit,
    abrirCamera: () -> Unit,
    abrirGaleria: () -> Unit,
    abrirBusca: () -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onFechar,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Text("${emojiDaRefeicao(refeicao)}  Adicionar em $refeicao", style = MaterialTheme.typography.titleLarge)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 16.dp))
            BotaoCamera(onClick = { onEscolher(abrirCamera) }, modifier = Modifier.fillMaxWidth())
            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 10.dp))
            androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { onEscolher(abrirGaleria) },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, null)
                    Text("  Galeria")
                }
                androidx.compose.material3.OutlinedButton(
                    onClick = { onEscolher(abrirBusca) },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(Icons.Outlined.Search, null)
                    Text("  Buscar")
                }
            }
        }
    }
}
