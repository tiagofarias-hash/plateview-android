package br.com.plateview.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.dados.Nutrientes
import br.com.plateview.app.dados.ResumoDia
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ptBR = Locale.forLanguageTag("pt-BR")

/** Dentro da meta = até 10% acima ou abaixo. */
private fun naMeta(kcal: Double, meta: Int) = kcal in meta * 0.9..meta * 1.1

@Composable
fun TelaHistorico(
    dias: List<ResumoDia>,
    meta: Int,
    hoje: LocalDate,
    onAbrirDia: (LocalDate) -> Unit,
    progresso: br.com.plateview.app.dados.Progresso? = null,
) {
    val porData = dias.associateBy { it.dia }
    val semana = (6 downTo 0).map { hoje.minusDays(it.toLong()) }
    val daSemana = semana.mapNotNull { porData[it] }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        item {
            Column(Modifier.padding(top = 16.dp)) {
                Text("Seu progresso", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Histórico", style = MaterialTheme.typography.headlineMedium)
            }
        }
        if (progresso != null) {
            item { CartaoNivel(progresso) }
            item { GradeConquistas(progresso) }
        }
        if (dias.isEmpty()) {
            item { HistoricoVazio() }
            return@LazyColumn
        }
        item { CartaoSemana(semana, porData, daSemana, meta, hoje, onAbrirDia) }
        item { CartaoMediaMacros(daSemana, meta) }
        item {
            Text(
                "Todos os dias",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        items(dias, key = { it.data }) { d -> LinhaDia(d, meta, hoje) { onAbrirDia(d.dia) } }
    }
}

@Composable
private fun CartaoSemana(
    semana: List<LocalDate>,
    porData: Map<LocalDate, ResumoDia>,
    daSemana: List<ResumoDia>,
    meta: Int,
    hoje: LocalDate,
    onAbrirDia: (LocalDate) -> Unit,
) {
    val media = if (daSemana.isEmpty()) 0.0 else daSemana.sumOf { it.kcal } / daSemana.size
    val diasNaMeta = daSemana.count { naMeta(it.kcal, meta) }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Últimos 7 dias", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Numero(media.br(), "kcal por dia\nem média", Modifier.weight(1f))
                Numero("$diasNaMeta de ${daSemana.size}", "dias dentro\nda meta", Modifier.weight(1f))
                Numero("${daSemana.size}", "dias com\nregistro", Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
            GraficoSemana(semana, porData, meta, hoje, onAbrirDia)
        }
    }
}

@Composable
private fun Numero(valor: String, rotulo: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(MaterialTheme.shapes.medium).background(LocalCoresExtras.current.fundoSuave).padding(12.dp),
    ) {
        Text(valor, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(rotulo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 14.sp)
    }
}

/** Barras de calorias por dia com a linha da meta. Verde dentro/abaixo, laranja acima. */
@Composable
private fun GraficoSemana(
    semana: List<LocalDate>,
    porData: Map<LocalDate, ResumoDia>,
    meta: Int,
    hoje: LocalDate,
    onAbrirDia: (LocalDate) -> Unit,
) {
    val maximo = maxOf(meta * 1.25, semana.maxOf { porData[it]?.kcal ?: 0.0 })
    val trilho = MaterialTheme.colorScheme.surfaceVariant
    val linhaMeta = MaterialTheme.colorScheme.onSurfaceVariant
    val extras = LocalCoresExtras.current
    val verde = Brush.verticalGradient(listOf(Paleta.Limao, Paleta.Verde))
    Column {
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween) {
                semana.forEach { dia ->
                    val kcal = porData[dia]?.kcal ?: 0.0
                    Canvas(
                        Modifier.width(32.dp).fillMaxSize().clip(MaterialTheme.shapes.small).clickable { onAbrirDia(dia) },
                    ) {
                        val raio = CornerRadius(10.dp.toPx())
                        drawRoundRect(trilho, cornerRadius = raio)
                        val h = (kcal / maximo).toFloat().coerceIn(0f, 1f) * size.height
                        if (h > 0f) {
                            drawRoundRect(
                                if (kcal > meta * 1.1) extras.degradeAlerta else verde,
                                topLeft = Offset(0f, size.height - h),
                                size = Size(size.width, h),
                                cornerRadius = raio,
                            )
                        }
                    }
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height * (1f - (meta / maximo).toFloat())
                drawLine(
                    linhaMeta, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            semana.forEach { dia ->
                Text(
                    if (dia == hoje) "Hoje" else dia.dayOfWeek.getDisplayName(TextStyle.SHORT, ptBR).take(3).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dia == hoje) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(32.dp), maxLines = 1, softWrap = false,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(16.dp).height(2.dp).background(linhaMeta))
            Text(
                "  Meta de ${meta.br()} kcal  ·  Toque numa barra para ver o dia",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CartaoMediaMacros(daSemana: List<ResumoDia>, meta: Int) {
    if (daSemana.isEmpty()) return
    val n = daSemana.size
    val soma = daSemana.fold(Nutrientes()) { acc, d -> acc + d.nutrientes }
    val metas = MetasMacros.de(meta)
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Média de nutrientes por dia", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MacroComBarra("Proteína", soma.proteinaG / n, metas.proteinaG, Paleta.Proteina, Modifier.weight(1f))
                MacroComBarra("Carbo", soma.carboidratoG / n, metas.carboidratoG, Paleta.Carboidrato, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MacroComBarra("Gordura", soma.gorduraG / n, metas.gorduraG, Paleta.Gordura, Modifier.weight(1f))
                MacroComBarra("Fibra", soma.fibraG / n, metas.fibraG, Paleta.Fibra, Modifier.weight(1f))
            }
        }
    }
}

private val formatoData = DateTimeFormatter.ofPattern("d 'de' MMM", ptBR)

@Composable
private fun LinhaDia(d: ResumoDia, meta: Int, hoje: LocalDate, onClick: () -> Unit) {
    val acima = d.kcal > meta * 1.1
    val (selo, fundoSelo, corSelo) = when {
        acima -> Triple("Acima", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        naMeta(d.kcal, meta) -> Triple("Na meta", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        else -> Triple("Abaixo", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.size(48.dp).clip(CircleShape).background(LocalCoresExtras.current.fundoSuave),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("${d.dia.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, lineHeight = 18.sp)
                Text(
                    d.dia.month.getDisplayName(TextStyle.SHORT, ptBR).take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 12.sp,
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                val titulo = when (d.dia) {
                    hoje -> "Hoje"
                    hoje.minusDays(1) -> "Ontem"
                    else -> d.dia.dayOfWeek.getDisplayName(TextStyle.FULL, ptBR).replaceFirstChar { it.uppercase() }
                }
                Text(titulo, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${d.refeicoes} ${if (d.refeicoes == 1) "refeição" else "refeições"} · ${d.dia.format(formatoData)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                MacrosCompactos(d.nutrientes)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${d.kcal.br()} kcal", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Selo(selo, fundoSelo, corSelo)
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
private fun HistoricoVazio() {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(LocalCoresExtras.current.fundoSuave).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("📈", fontSize = 44.sp)
        Spacer(Modifier.height(8.dp))
        Text("Seu histórico aparece aqui", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Registre suas refeições e acompanhe a semana: média de calorias, dias na meta e nutrientes.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
