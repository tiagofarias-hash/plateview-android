package br.com.plateview.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.assinatura.EstadoAssinatura
import br.com.plateview.app.assinatura.TipoAssinatura
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Como a assinatura aparece na tela de conta. */
data class ResumoConta(
    val titulo: String,
    val selo: String,
    val seloAlerta: Boolean,
    val linhaData: String?,
    val explicacao: String,
    val botao: String?,
    /** O botão abre a tela de assinar (true) ou o Google Play (false). */
    val botaoAbreAssinatura: Boolean,
)

fun resumoConta(e: EstadoAssinatura, hoje: LocalDate): ResumoConta {
    val data = e.expiraEm?.format(formatoData)
    val plano = when (e.plano) {
        "anual" -> "Plano anual"
        "mensal" -> "Plano mensal"
        else -> "PlateView Premium"
    }
    if (e.plano == "codigo" && e.tipo == TipoAssinatura.ATIVA) {
        return ResumoConta(
            "Acesso por código", "Ativo", false,
            data?.let { "Válido até $it" } ?: "Acesso vitalício",
            "Você está usando o PlateView com um código de acesso gratuito. Fotos ilimitadas e todos os recursos liberados.",
            null, false,
        )
    }
    return when (e.tipo) {
        TipoAssinatura.CARREGANDO -> ResumoConta("Conferindo assinatura…", "…", false, null, "Estamos consultando o Google Play.", null, false)
        TipoAssinatura.TESTE -> {
            val dias = e.expiraEm?.let { ChronoUnit.DAYS.between(hoje, it).coerceAtLeast(0) }
            ResumoConta(
                plano, "Período grátis", false,
                data?.let { "Grátis até $it" },
                (if (dias != null) "Faltam $dias ${if (dias == 1L) "dia" else "dias"}. " else "") +
                    "Depois disso, a cobrança começa automaticamente pelo Google Play. Cancele antes se não quiser continuar.",
                "Gerenciar no Google Play", false,
            )
        }
        TipoAssinatura.ATIVA -> ResumoConta(
            plano, "Ativa", false,
            data?.let { "Renova em $it" },
            "Fotos ilimitadas e todos os recursos liberados. A renovação é automática pelo Google Play.",
            "Gerenciar no Google Play", false,
        )
        TipoAssinatura.CANCELADA -> ResumoConta(
            plano, "Cancelada", true,
            data?.let { "Válida até $it" },
            "Você cancelou a renovação, mas continua com acesso até essa data. Pode reativar quando quiser.",
            "Reativar no Google Play", false,
        )
        TipoAssinatura.PROBLEMA_PAGAMENTO -> ResumoConta(
            plano, "Pagamento recusado", true,
            data?.let { "Atualize até $it" },
            "O Google Play não conseguiu cobrar. Seu acesso continua por alguns dias enquanto você atualiza a forma de pagamento.",
            "Atualizar pagamento", false,
        )
        TipoAssinatura.SUSPENSA -> ResumoConta(
            plano, "Suspensa", true, null,
            "A cobrança não foi feita e o prazo acabou. Atualize o pagamento no Google Play para voltar a usar. Seu histórico continua salvo.",
            "Resolver no Google Play", false,
        )
        TipoAssinatura.PAUSADA -> ResumoConta(
            plano, "Pausada", true,
            data?.let { "Volta em $it" },
            "Sua assinatura está pausada. Você pode retomar antes pelo Google Play.",
            "Retomar no Google Play", false,
        )
        TipoAssinatura.PENDENTE -> ResumoConta(
            plano, "Pagamento em processamento", false, null,
            "Assim que o Google Play confirmar o pagamento, liberamos tudo automaticamente.",
            "Ver no Google Play", false,
        )
        TipoAssinatura.EXPIRADA -> ResumoConta(
            "Sem assinatura", "Expirada", true,
            data?.let { "Terminou em $it" },
            "Seu histórico continua aqui. Assine de novo para voltar a registrar refeições.",
            "Assinar de novo", true,
        )
        TipoAssinatura.SEM_ASSINATURA -> ResumoConta(
            "Sem assinatura", "Inativa", true, null,
            if (e.testeDisponivel) "Experimente 7 dias grátis. Cancele quando quiser pelo Google Play." else "Assine para registrar refeições com foto.",
            if (e.testeDisponivel) "Começar 7 dias grátis" else "Assinar", true,
        )
    }
}

@Composable
fun TelaConta(
    assinatura: EstadoAssinatura,
    hoje: LocalDate,
    meta: Int,
    versao: String,
    onAcaoAssinatura: (abreTelaAssinatura: Boolean) -> Unit,
    onRestaurar: () -> Unit,
    onEditarMeta: () -> Unit,
    onAjudaPagamento: () -> Unit,
    onSuporte: () -> Unit,
    onDadosExemplo: (() -> Unit)? = null,
    onLimparDados: (() -> Unit)? = null,
    onSalvarBackup: () -> Unit = {},
    onRestaurarBackup: () -> Unit = {},
    ajudarFotos: Boolean = true,
    onAjudarFotos: (Boolean) -> Unit = {},
    tema: String = "auto",
    onTema: (String) -> Unit = {},
    lembretes: Boolean = false,
    onLembretes: (Boolean) -> Unit = {},
    /** Resumo do peso atual para a linha "Meu corpo". */
    resumoCorpo: String = "Peso, medidas e histórico",
    onMeuCorpo: () -> Unit = {},
    freqPeso: br.com.plateview.app.lembretes.FrequenciaPeso = br.com.plateview.app.lembretes.FrequenciaPeso.SEMANAL,
    onFreqPeso: (br.com.plateview.app.lembretes.FrequenciaPeso) -> Unit = {},
    /** Resgata um código de acesso gratuito; devolve null se funcionou ou a mensagem de erro. */
    onCodigo: ((String, (String?) -> Unit) -> Unit)? = null,
) {
    var pedindoCodigo by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (pedindoCodigo && onCodigo != null) DialogCodigo(onCodigo = onCodigo, onFechar = { pedindoCodigo = false })
    var escolhendoTema by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (escolhendoTema) {
        DialogTema(tema, onEscolher = { onTema(it); escolhendoTema = false }, onFechar = { escolhendoTema = false })
    }
    var escolhendoFreq by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (escolhendoFreq) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { escolhendoFreq = false },
            title = { Text("Lembrete de pesagem") },
            text = {
                Column {
                    br.com.plateview.app.lembretes.FrequenciaPeso.entries.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onFreqPeso(f); escolhendoFreq = false }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.RadioButton(selected = f == freqPeso, onClick = { onFreqPeso(f); escolhendoFreq = false })
                            Text(f.rotulo, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Text(
                        "O aviso chega no domingo de manhã e só se você ainda não se pesou no prazo.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { escolhendoFreq = false }) { Text("Fechar") } },
        )
    }
    val r = resumoConta(assinatura, hoje)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.padding(top = 16.dp)) {
            Text("Assinatura e ajuda", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Sua conta", style = MaterialTheme.typography.headlineMedium)
        }

        CartaoAssinaturaConta(r, onAcaoAssinatura)
        if (onCodigo != null) {
            androidx.compose.material3.TextButton(onClick = { pedindoCodigo = true }) { Text("Tenho um código de acesso") }
        }

        Grupo("Preferências") {
            Linha(Icons.Outlined.Flag, "Meta diária", "${meta.br()} kcal", onEditarMeta)
            Divisor()
            Linha(Icons.Outlined.MonitorWeight, "Meu corpo", resumoCorpo, onMeuCorpo)
            Divisor()
            Linha(Icons.Outlined.DarkMode, "Aparência", NOMES_TEMA[tema] ?: NOMES_TEMA.getValue("auto")) { escolhendoTema = true }
            Divisor()
            Row(
                Modifier.fillMaxWidth().clickable { onLembretes(!lembretes) }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Notifications, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text("Lembretes das refeições", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Café 9h, almoço 13h, lanche 16h30 e jantar 20h30. Só avisa se você ainda não registrou.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                androidx.compose.material3.Switch(checked = lembretes, onCheckedChange = onLembretes)
            }
            Divisor()
            Linha(Icons.Outlined.Notifications, "Lembrete de pesagem", freqPeso.rotulo) { escolhendoFreq = true }
        }

        Grupo("Ajuda") {
            Linha(Icons.Outlined.CreditCard, "Cobrança, reembolso e cancelamento", "Central de ajuda do Google Play", onAjudaPagamento)
            Divisor()
            Linha(Icons.Outlined.SupportAgent, "Falar com o suporte", "Pela página do app no Google Play", onSuporte)
            Divisor()
            Linha(Icons.Outlined.Refresh, "Restaurar compra", "Já assinou em outro celular? Toque aqui", onRestaurar)
        }

        Grupo("Backup") {
            Linha(Icons.Outlined.CloudUpload, "Salvar backup", "Diário, combos, meta e histórico de peso num arquivo", onSalvarBackup)
            Divisor()
            Linha(Icons.Outlined.CloudDownload, "Restaurar backup", "Troque de celular sem perder o histórico", onRestaurarBackup)
        }

        Grupo("Privacidade") {
            Linha(
                Icons.Outlined.Lock, "Seus dados ficam no seu celular",
                "O diário fica no aparelho (e no seu backup). As fotos são enviadas só para calcular os nutrientes e não ficam guardadas.",
                null,
            )
            Row(
                Modifier.fillMaxWidth().clickable { onAjudarFotos(!ajudarFotos) }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Groups, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text("Ajudar a melhorar as fotos", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Quando você corrige um peso, enviamos só o alimento e os dois pesos, sem foto e sem nada que identifique você. " +
                            "Isso deixa a estimativa melhor para todos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                androidx.compose.material3.Switch(checked = ajudarFotos, onCheckedChange = onAjudarFotos)
            }
        }

        if (onDadosExemplo != null) {
            Grupo("Só no APK de teste") {
                Linha(Icons.Outlined.Science, "Recarregar semana de exemplo", "Apaga o diário e coloca 7 dias de refeições fictícias", onDadosExemplo)
                if (onLimparDados != null) {
                    Linha(Icons.Outlined.Refresh, "Apagar dados de exemplo", "Esvazia o diário, a água e os combos para começar do zero", onLimparDados)
                }
            }
        }

        Text(
            "PlateView $versao · Dados nutricionais: Tabela TACO (NEPA/Unicamp)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
        )
    }
}

@Composable
private fun CartaoAssinaturaConta(r: ResumoConta, onAcao: (Boolean) -> Unit) {
    val extras = LocalCoresExtras.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            // Faixa com o degradê da marca (ou laranja se precisa de atenção).
            Row(
                Modifier.fillMaxWidth().background(if (r.seloAlerta) extras.degradeAlerta else extras.degradeMarca).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    Text(if (r.seloAlerta) "⚠️" else "🥗", fontSize = 24.sp)
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(r.titulo, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    if (r.linhaData != null) {
                        Text(r.linhaData, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f))
                    }
                }
                Selo(r.selo, Color.White, if (r.seloAlerta) Paleta.Manga else Paleta.Verde)
            }
            Column(Modifier.padding(20.dp)) {
                Text(r.explicacao, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (r.botao != null) {
                    Spacer(Modifier.height(16.dp))
                    BotaoCamera(
                        onClick = { onAcao(r.botaoAbreAssinatura) },
                        modifier = Modifier.fillMaxWidth(),
                        texto = r.botao,
                        icone = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun Grupo(titulo: String, conteudo: @Composable () -> Unit) {
    Column {
        Text(
            titulo,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { conteudo() }
    }
}

@Composable
private fun Divisor() = HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun Linha(icone: ImageVector, titulo: String, detalhe: String, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icone, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            Text(detalhe, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

private val NOMES_TEMA = linkedMapOf(
    "auto" to "Automático (igual ao celular)",
    "claro" to "Claro",
    "escuro" to "Escuro",
)

@Composable
private fun DialogTema(atual: String, onEscolher: (String) -> Unit, onFechar: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Aparência") },
        text = {
            Column {
                NOMES_TEMA.forEach { (chave, nome) ->
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onEscolher(chave) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(selected = chave == atual, onClick = { onEscolher(chave) })
                        Text(nome, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onFechar) { Text("Fechar") } },
    )
}
