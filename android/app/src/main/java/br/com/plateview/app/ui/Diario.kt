@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package br.com.plateview.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.REFEICOES
import br.com.plateview.app.assinatura.EstadoAssinatura
import br.com.plateview.app.assinatura.TipoAssinatura
import br.com.plateview.app.dados.ItemDiario
import br.com.plateview.app.dados.Nutrientes
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TelaDiario(
    dia: LocalDate,
    hoje: LocalDate,
    itens: List<ItemDiario>,
    meta: Int,
    onDiaAnterior: () -> Unit,
    onProximoDia: () -> Unit,
    onEditarMeta: () -> Unit,
    onApagar: (ItemDiario) -> Unit,
    onCamera: () -> Unit,
    onGaleria: () -> Unit,
    onBuscar: () -> Unit,
    assinatura: EstadoAssinatura = EstadoAssinatura(TipoAssinatura.ATIVA),
    onAbrirAssinatura: () -> Unit = {},
    onGerenciar: () -> Unit = {},
    onAdicionarEm: (String) -> Unit = {},
    onEditarRefeicao: (String, List<ItemDiario>) -> Unit = { _, _ -> },
    conviteLembretes: Boolean = false,
    onAtivarLembretes: () -> Unit = {},
    onDispensarLembretes: () -> Unit = {},
    onInfoNutricional: () -> Unit = {},
    progresso: br.com.plateview.app.dados.Progresso? = null,
    aguaMl: Int = 0,
    metaAguaMl: Int = 2000,
    onAgua: (Int) -> Unit = {},
    onDesfazerAgua: () -> Unit = {},
    atividade: br.com.plateview.app.atividade.EstadoAtividade = br.com.plateview.app.atividade.EstadoAtividade(),
    onAbrirAtividade: () -> Unit = {},
    onDispensarAtividade: () -> Unit = {},
    /** Dias desde a última pesagem, quando já passou de 15 (senão null). */
    diasSemPesar: Int? = null,
    onPesar: () -> Unit = {},
) {
    val total = itens.fold(Nutrientes()) { acc, i -> acc + i.nutrientes }
    val metas = MetasMacros.de(meta)

    // Arrastar para os lados troca o dia (os botões continuam): dedo para a direita = dia anterior, para a esquerda = próximo.
    val limite = with(androidx.compose.ui.platform.LocalDensity.current) { 90.dp.toPx() }
    val podeAvancar = dia.isBefore(hoje)
    val arrastarDia = Modifier.pointerInput(dia, podeAvancar) {
        var soma = 0f
        detectHorizontalDragGestures(
            onDragStart = { soma = 0f },
            onDragEnd = {
                when {
                    soma > limite -> onDiaAnterior()
                    soma < -limite && podeAvancar -> onProximoDia()
                }
            },
            onHorizontalDrag = { _, dx -> soma += dx },
        )
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).then(arrastarDia)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        ) {
            item { Cabecalho(dia, hoje, onDiaAnterior, onProximoDia) }
            if (progresso != null && dia == hoje) item { FaixaSequencia(progresso) }
            if (diasSemPesar != null && dia == hoje) item(key = "pesar") { CartaoPesar(diasSemPesar, onPesar) }
            avisoAssinatura(assinatura, hoje)?.let { aviso ->
                item(key = "aviso") {
                    CartaoAviso(aviso, onClick = if (aviso.abreTelaAssinatura) onAbrirAssinatura else onGerenciar)
                }
            }
            item { CartaoResumo(total, meta, metas, onEditarMeta, onInfoNutricional) }
            if (cartaoAtividadeVisivel(atividade)) {
                item(key = "atividade") { CartaoAtividadeDiario(atividade, dia, onAbrirAtividade, onDispensarAtividade) }
            }
            if (itens.isEmpty()) {
                item { EstadoVazio(dia == hoje) }
            }
            if (conviteLembretes && dia == hoje && itens.isNotEmpty()) {
                item(key = "conviteLembretes") { ConviteLembretes(onAtivarLembretes, onDispensarLembretes) }
            }
            item {
                Column(Modifier.padding(top = 4.dp)) {
                    Text("Refeições", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Toque no + para registrar. Toque na refeição para corrigir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            REFEICOES.forEach { refeicao ->
                val daRefeicao = itens.filter { it.refeicao == refeicao }
                item(key = refeicao) { CartaoRefeicao(refeicao, daRefeicao, onApagar, onEditar = { onEditarRefeicao(refeicao, daRefeicao) }) { onAdicionarEm(refeicao) } }
            }
            // A água vem depois das refeições: o principal do app aparece primeiro.
            item { CartaoAgua(aguaMl, metaAguaMl, onAgua, onDesfazerAgua) }
        }
        BarraAcoes(onCamera, onGaleria, onBuscar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Cabecalho(dia: LocalDate, hoje: LocalDate, onAnterior: () -> Unit, onProximo: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(br.com.plateview.app.R.drawable.logo_plateview),
            contentDescription = "PlateView",
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (dia == hoje) saudacao() else "Seu diário",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(tituloDia(dia, hoje), style = MaterialTheme.typography.headlineMedium)
        }
        BotaoRedondo(Icons.Outlined.ChevronLeft, "Dia anterior", onAnterior)
        Spacer(Modifier.width(8.dp))
        BotaoRedondo(Icons.Outlined.ChevronRight, "Próximo dia", onProximo, habilitado = dia.isBefore(hoje))
    }
}

@Composable
private fun BotaoRedondo(
    icone: androidx.compose.ui.graphics.vector.ImageVector,
    descricao: String,
    onClick: () -> Unit,
    habilitado: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icone, descricao,
                tint = if (habilitado) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
private fun CartaoResumo(total: Nutrientes, meta: Int, metas: MetasMacros, onEditarMeta: () -> Unit, onInfo: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AnelCalorias(total.kcal, meta)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onEditarMeta).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${total.kcal.br()} de ${meta.br()} kcal",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    Icons.Outlined.Edit, "Mudar meta",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 6.dp).size(16.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MacroComBarra("Proteína", total.proteinaG, metas.proteinaG, Paleta.Proteina, Modifier.weight(1f))
                MacroComBarra("Carbo", total.carboidratoG, metas.carboidratoG, Paleta.Carboidrato, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MacroComBarra("Gordura", total.gorduraG, metas.gorduraG, Paleta.Gordura, Modifier.weight(1f))
                MacroComBarra("Fibra", total.fibraG, metas.fibraG, Paleta.Fibra, Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(LocalCoresExtras.current.fundoSuave)
                    .clickable(onClick = onInfo)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    "  Informações nutricionais",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun EstadoVazio(ehHoje: Boolean) {
    Column(
        Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(LocalCoresExtras.current.fundoSuave)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🥗", fontSize = 44.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            if (ehHoje) "Seu prato de hoje começa aqui" else "Nada registrado neste dia",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Tire uma foto da refeição e a gente calcula as calorias e os nutrientes para você.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (ehHoje) {
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PassoComoUsar("1", "Toque em \"Fotografar prato\" lá embaixo (ou em Buscar, para digitar o alimento).")
                PassoComoUsar("2", "Confira o que o app achou: ajuste as quantidades no + e −, ou toque no nome para trocar.")
                PassoComoUsar("3", "Toque em \"Salvar no diário\". Pronto! Errou? Toque na refeição para corrigir.")
            }
        }
    }
}

@Composable
private fun ConviteLembretes(onAtivar: () -> Unit, onDispensar: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(LocalCoresExtras.current.fundoSuave).padding(16.dp),
    ) {
        Text("🔔 Quer que eu te lembre?", style = MaterialTheme.typography.titleSmall)
        Text(
            "Um aviso na hora do café, almoço, lanche e jantar, só quando você ainda não registrou. Ajuda a não esquecer.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.Button(onClick = onAtivar) { Text("Ativar lembretes") }
            androidx.compose.material3.TextButton(onClick = onDispensar) { Text("Agora não") }
        }
    }
}

@Composable
private fun PassoComoUsar(numero: String, texto: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) { Text(numero, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary) }
        Text(texto, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun CartaoRefeicao(
    refeicao: String,
    itens: List<ItemDiario>,
    onApagar: (ItemDiario) -> Unit,
    onEditar: () -> Unit,
    onAdicionar: () -> Unit,
) {
    val total = itens.fold(Nutrientes()) { acc, i -> acc + i.nutrientes }
    var aberto by rememberSaveable(refeicao) { mutableStateOf(false) }
    val vazio = itens.isEmpty()
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (vazio) MaterialTheme.colorScheme.surface.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (vazio) 0.dp else 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                // Tocar na refeição abre a edição (quantidades, trocar, tirar ou colocar alimentos).
                .then(if (vazio) Modifier else Modifier.clickable(onClick = onEditar))
                .padding(16.dp),
        ) {
            Row(verticalAlignment = if (vazio) Alignment.CenterVertically else Alignment.Top) {
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (vazio) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Text(emojiDaRefeicao(refeicao), fontSize = 24.sp) }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(refeicao, style = MaterialTheme.typography.titleMedium)
                    if (vazio) {
                        Text(
                            "Toque no + para registrar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            itens.joinToString(", ") { it.nome },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "🍽️ ${total.kcal.br()} kcal",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Surface(
                    onClick = onAdicionar,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Add, "Adicionar em $refeicao", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            if (!vazio) {
                Spacer(Modifier.height(12.dp))
                ProporcaoMacros(total)
                if (aberto) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    itens.forEach { item ->
                        Row(Modifier.fillMaxWidth().clickable(onClick = onEditar).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.nome, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${item.gramas.br()} ${item.unidade} · ${item.kcal.br()} kcal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onApagar(item) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Outlined.Close, "Apagar ${item.nome}", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (aberto) "Ocultar itens ▴" else "Ver ${itens.size} ${if (itens.size == 1) "item" else "itens"} ▾",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { aberto = !aberto }.padding(vertical = 4.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "✏️ Editar",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onEditar).padding(vertical = 4.dp, horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

/**
 * Barra dividida em 4 cores, proporcional aos gramas de proteína, carboidrato, gordura e fibra
 * da refeição (cada trecho tem o tamanho da sua quantidade). Fibra muito pequena ganha um
 * trecho mínimo para a cor continuar visível.
 */
@Composable
fun ProporcaoMacros(n: Nutrientes, modifier: Modifier = Modifier) {
    val partes = listOf(
        Triple("Proteína", n.proteinaG, Paleta.Proteina),
        Triple("Carbo", n.carboidratoG, Paleta.Carboidrato),
        Triple("Gordura", n.gorduraG, Paleta.Gordura),
        Triple("Fibra", n.fibraG, Paleta.Fibra),
    )
    val soma = partes.sumOf { it.second }
    if (soma <= 0.0) return
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            partes.forEach { (_, gramas, cor) ->
                if (gramas > 0) {
                    Box(Modifier.weight(maxOf(gramas, soma * 0.03).toFloat()).fillMaxHeight().clip(CircleShape).background(cor))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            partes.forEach { (nome, gramas, cor) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(cor))
                    Text(
                        " $nome ${gramas.br()} g",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BarraAcoes(onCamera: () -> Unit, onGaleria: () -> Unit, onBuscar: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color.Transparent, MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background),
                ),
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotaoCamera(onCamera, Modifier.weight(1f))
            BotaoComNome(Icons.Outlined.PhotoLibrary, "Galeria", onGaleria)
            BotaoComNome(Icons.Outlined.Search, "Buscar", onBuscar)
        }
    }
}


/** Botão redondo com o nome embaixo: ícone sozinho confunde quem está começando. */
@Composable
private fun BotaoComNome(icone: androidx.compose.ui.graphics.vector.ImageVector, nome: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BotaoRedondo(icone, nome, onClick)
        Text(nome, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun BotaoCamera(onClick: () -> Unit, modifier: Modifier = Modifier, texto: String = "Fotografar prato", icone: Boolean = true) {
    Row(
        modifier
            .height(56.dp)
            .shadow(10.dp, RoundedCornerShape(50), ambientColor = Paleta.Verde, spotColor = Paleta.Verde)
            .clip(RoundedCornerShape(50))
            .background(LocalCoresExtras.current.degradeMarca)
            .border(2.dp, Paleta.Limao, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icone) {
            Icon(Icons.Outlined.PhotoCamera, null, tint = Color.White)
            Spacer(Modifier.width(10.dp))
        }
        Text(texto, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

private val formatoDia = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-BR"))

fun tituloDia(d: LocalDate, hoje: LocalDate): String = when (d) {
    hoje -> "Hoje"
    hoje.minusDays(1) -> "Ontem"
    else -> d.format(formatoDia).replaceFirstChar { it.uppercase() }
}

private fun saudacao(hora: Int = LocalTime.now().hour) = when (hora) {
    in 5..11 -> "Bom dia 👋"
    in 12..17 -> "Boa tarde 👋"
    else -> "Boa noite 👋"
}

data class AvisoAssinatura(
    val emoji: String,
    val texto: String,
    val acao: String,
    val alerta: Boolean,
    val abreTelaAssinatura: Boolean,
)

private val formatoCurto = DateTimeFormatter.ofPattern("dd/MM")

fun avisoAssinatura(e: EstadoAssinatura, hoje: LocalDate): AvisoAssinatura? {
    val data = e.expiraEm?.format(formatoCurto)
    return when (e.tipo) {
        TipoAssinatura.TESTE -> {
            val dias = e.expiraEm?.let { java.time.temporal.ChronoUnit.DAYS.between(hoje, it).coerceAtLeast(0) }
            AvisoAssinatura(
                "🎁",
                when (dias) {
                    null -> "Você está no período grátis"
                    0L -> "Seu período grátis termina hoje"
                    1L -> "Falta 1 dia do período grátis"
                    else -> "Faltam $dias dias do período grátis"
                },
                "Detalhes", alerta = false, abreTelaAssinatura = false,
            )
        }
        TipoAssinatura.CANCELADA -> AvisoAssinatura(
            "📅", if (data != null) "Sua assinatura termina em $data" else "Sua assinatura não será renovada",
            "Reativar", alerta = true, abreTelaAssinatura = false,
        )
        TipoAssinatura.PROBLEMA_PAGAMENTO -> AvisoAssinatura(
            "💳",
            "Não conseguimos cobrar sua assinatura." + (if (data != null) " Atualize até $data para não perder o acesso." else " Atualize o pagamento para não perder o acesso."),
            "Atualizar pagamento", alerta = true, abreTelaAssinatura = false,
        )
        TipoAssinatura.PENDENTE -> AvisoAssinatura(
            "⏳", "Pagamento em processamento. Liberamos assim que o Google Play confirmar.",
            "Ver", alerta = false, abreTelaAssinatura = false,
        )
        TipoAssinatura.SUSPENSA, TipoAssinatura.PAUSADA, TipoAssinatura.EXPIRADA, TipoAssinatura.SEM_ASSINATURA -> AvisoAssinatura(
            "🔒", "Assinatura inativa. Seu histórico continua aqui.",
            if (e.tipo == TipoAssinatura.SUSPENSA) "Resolver" else "Assinar", alerta = true, abreTelaAssinatura = true,
        )
        TipoAssinatura.ATIVA, TipoAssinatura.CARREGANDO -> null
    }
}

@Composable
private fun CartaoAviso(aviso: AvisoAssinatura, onClick: () -> Unit) {
    val fundo = if (aviso.alerta) MaterialTheme.colorScheme.tertiaryContainer else LocalCoresExtras.current.fundoSuave
    val cor = if (aviso.alerta) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(fundo).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(aviso.emoji, fontSize = 20.sp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(aviso.texto, style = MaterialTheme.typography.bodyMedium, color = cor)
            Spacer(Modifier.height(6.dp))
            Text(
                aviso.acao + " →",
                style = MaterialTheme.typography.labelLarge,
                color = if (aviso.alerta) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            )
        }
    }
}


/** Convite para se pesar de novo, depois de 15 dias sem atualizar. */
@Composable
private fun CartaoPesar(dias: Int, onPesar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(LocalCoresExtras.current.fundoSuave)
            .clickable(onClick = onPesar).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Que tal se pesar de novo?", style = MaterialTheme.typography.titleSmall)
            Text(
                "Faz $dias dias desde a última pesagem. Atualizar o peso mantém sua meta certa. As medidas são opcionais.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text("Pesar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}
