package br.com.plateview.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.atividade.AtividadeDia
import br.com.plateview.app.atividade.EstadoAtividade
import br.com.plateview.app.atividade.Fonte
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val PT_BR = Locale.forLanguageTag("pt-BR")
private fun milhar(n: Int): String = NumberFormat.getIntegerInstance(PT_BR).format(n)
private fun rotuloDia(d: LocalDate): String =
    d.dayOfWeek.getDisplayName(TextStyle.FULL, PT_BR).replaceFirstChar { it.uppercase() } + ", " + d.dayOfMonth + " de " +
        d.month.getDisplayName(TextStyle.SHORT, PT_BR).removeSuffix(".")

private fun decimal(d: Double): String = String.format(PT_BR, "%.1f", d)

/** O cartão do Diário só ocupa espaço quando tem o que mostrar. */
fun cartaoAtividadeVisivel(e: EstadoAtividade): Boolean =
    !(e.carregando && e.dias.isEmpty()) && (e.conectada || e.precisaReconectar || (e.fonte == null && !e.conviteDispensado))

/**
 * Cartão do Diário: mostra o que a pessoa gastou no dia (passos e calorias do relógio ou do celular).
 * Ainda sem conexão, vira um convite curto, uma vez só. Nunca mexe na meta de calorias.
 */
@Composable
fun CartaoAtividadeDiario(
    estado: EstadoAtividade,
    dia: LocalDate,
    onAbrir: () -> Unit,
    onDispensar: () -> Unit,
) {
    if (estado.carregando && estado.dias.isEmpty()) return
    when {
        estado.conectada -> {
            val d = estado.dias[dia]
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onAbrir),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("🚶 Atividade", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text("Ver tudo ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (estado.faltaPermissao) {
                        Text(
                            "Falta liberar as calorias dos treinos. Toque aqui para completar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    if (d == null) {
                        Text("Sem dados deste dia.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        ResumoNumeros(d)
                        d.treinos.firstOrNull()?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Exercício: ${it.nome}, ${it.minutos} min" + (it.kcal?.let { k -> " · 🔥 $k kcal" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        estado.precisaReconectar -> CartaoConvite(
            "A leitura dos seus passos foi desligada. Toque para reconectar.", "Reconectar", onAbrir, null,
        )
        estado.fonte == null && !estado.conviteDispensado ->
            CartaoConvite(
                "Veja quanto você gastou andando e treinando, direto do seu relógio ou celular.", "Conectar", onAbrir, onDispensar,
            )
    }
}

@Composable
private fun CartaoConvite(texto: String, botao: String, onAcao: () -> Unit, onDispensar: (() -> Unit)?) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("🚶 Atividade", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(texto, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (onDispensar != null) TextButton(onClick = onDispensar) { Text("Agora não") }
                TextButton(onClick = onAcao) { Text(botao) }
            }
        }
    }
}

@Composable
private fun ResumoNumeros(d: AtividadeDia) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Numero(milhar(d.passos), "passos")
        Numero(d.kcal?.let { "🔥 ${milhar(it)}" } ?: "—", if (d.estimado) "kcal (estimado)" else "kcal gastas", destaque = true)
        d.km?.let { Numero(decimal(it), "km") }
    }
}

@Composable
private fun Numero(valor: String, rotulo: String, destaque: Boolean = false) {
    Column {
        Text(
            valor,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = if (destaque) Paleta.Manga else MaterialTheme.colorScheme.onSurface,
        )
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Aba Atividade: conectar (se ainda não) ou ver passos, treinos e a semana. */
@Composable
fun TelaAtividade(
    estado: EstadoAtividade,
    hoje: LocalDate,
    onConectarHealth: () -> Unit,
    onUsarSensor: () -> Unit,
    onInstalarHealth: () -> Unit,
    onAjustesHealth: () -> Unit,
    onAgoraNao: () -> Unit,
    onAtualizar: () -> Unit,
    onDesconectar: () -> Unit,
) {
    // Sempre abre no dia de hoje; tocar numa barra mostra só aquele dia.
    var diaEscolhido by remember(hoje) { mutableStateOf(hoje) }
    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Atividade", style = MaterialTheme.typography.headlineMedium)
        if (estado.conectada) {
            if (estado.faltaPermissao) {
                CartaoConvite(
                    "Falta liberar a leitura das calorias dos treinos. Toque para completar.", "Liberar", onConectarHealth, null,
                )
            }
            Conectada(estado, hoje, diaEscolhido, { diaEscolhido = it }, onAtualizar, onDesconectar)
        } else {
            Conectar(estado, onConectarHealth, onUsarSensor, onInstalarHealth, onAjustesHealth, onAgoraNao)
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun Opcao(titulo: String, texto: String, destaque: Boolean, onClick: () -> Unit) {
    val borda = if (destaque) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(2.dp, borda, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Text(titulo, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(2.dp))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Conectar(
    estado: EstadoAtividade,
    onConectarHealth: () -> Unit,
    onUsarSensor: () -> Unit,
    onInstalarHealth: () -> Unit,
    onAjustesHealth: () -> Unit,
    onAgoraNao: () -> Unit,
) {
    Text("De onde vêm seus passos?", style = MaterialTheme.typography.titleMedium)
    if (estado.healthDisponivel) {
        Opcao(
            "Health Connect (recomendado)",
            "Junta Samsung Health, Strava, Garmin, Fitbit e Google Fit. Se o seu relógio ou app grava lá, o PlateView lê sozinho e usa o gasto que ele já calculou.",
            true, onConectarHealth,
        )
    } else if (estado.precisaInstalarHealth) {
        Opcao(
            "Health Connect (recomendado)",
            "Seu Android precisa do app Health Connect, grátis na Play Store. Toque para instalar e volte aqui.",
            true, onInstalarHealth,
        )
    }
    Opcao(
        "Só o celular",
        "Conta os passos pelo sensor do próprio aparelho, sem GPS. As calorias são uma estimativa, e o histórico começa no dia em que você liga.",
        !estado.healthDisponivel && !estado.precisaInstalarHealth, onUsarSensor,
    )
    if (estado.healthDisponivel) {
        Text(
            "Não apareceu o pedido de permissão? Abra os ajustes do Health Connect e libere o PlateView.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onAjustesHealth) { Text("Abrir ajustes do Health Connect") }
    }
    Text(
        "🔒 Esses dados ficam só no seu celular. Não vão para o servidor e não são vendidos. O app apenas mostra o gasto: ele não muda a sua meta de calorias.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (!estado.conviteDispensado) TextButton(onClick = onAgoraNao) { Text("Agora não") }
}

@Composable
private fun Conectada(
    estado: EstadoAtividade,
    hoje: LocalDate,
    dia: LocalDate,
    onDia: (LocalDate) -> Unit,
    onAtualizar: () -> Unit,
    onDesconectar: () -> Unit,
) {
    val d = estado.dias[dia]
    val ehHoje = dia == hoje
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (ehHoje) "Hoje" else rotuloDia(dia),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (!ehHoje) TextButton(onClick = { onDia(hoje) }) { Text("Voltar para hoje") }
            }
            Spacer(Modifier.height(6.dp))
            if (d == null) Text(if (ehHoje) "Sem dados de hoje ainda." else "Sem dados deste dia.", style = MaterialTheme.typography.bodyMedium) else ResumoNumeros(d)
            Spacer(Modifier.height(14.dp))
            Barras(estado, hoje, dia, onDia)
        }
    }

    val treinos = d?.treinos.orEmpty()
    Text(if (ehHoje) "Exercícios de hoje" else "Exercícios deste dia", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (treinos.isEmpty()) {
                Text(
                    if (ehHoje) "Nenhum exercício registrado hoje." else "Nenhum exercício registrado neste dia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            treinos.forEach { t ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${t.nome} · ${t.minutos} min", style = MaterialTheme.typography.bodyMedium)
                        t.origem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Text(t.kcal?.let { "🔥 $it kcal" } ?: "—", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }

    val ultimos = (0..6).mapNotNull { estado.dias[hoje.minusDays(it.toLong())] }
    if (ultimos.isNotEmpty()) {
        Text("Últimos 7 dias", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinhaResumo("Média de passos por dia", milhar(ultimos.sumOf { it.passos } / ultimos.size))
                val comKcal = ultimos.mapNotNull { it.kcal }
                if (comKcal.isNotEmpty()) LinhaResumo("🔥 Calorias gastas na semana", "${milhar(comKcal.sum())} kcal")
            }
        }
    }

    val fonteTexto = if (estado.fonte == Fonte.HEALTH) "Health Connect" else "Sensor do celular"
    Text(
        "Fonte: $fonteTexto" + (estado.atualizadoEm?.let { " · atualizado às $it" } ?: ""),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        "O gasto mostrado é o que o seu relógio ou celular calcula" +
            (if (estado.fonte == Fonte.SENSOR) " (aqui, uma estimativa pelos passos e pelo seu peso)" else "") +
            ". O PlateView não refaz a conta e não mexe na sua meta de calorias.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onAtualizar) { Text("Atualizar agora") }
        TextButton(onClick = onDesconectar) { Text("Desconectar", color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun LinhaResumo(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(rotulo, style = MaterialTheme.typography.bodyMedium)
        Text(valor, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun Barras(estado: EstadoAtividade, hoje: LocalDate, escolhido: LocalDate, onDia: (LocalDate) -> Unit) {
    val dias = (6 downTo 0).map { hoje.minusDays(it.toLong()) }
    val maximo = (dias.maxOfOrNull { estado.dias[it]?.passos ?: 0 } ?: 0).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(90.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        dias.forEach { d ->
            val p = estado.dias[d]?.passos ?: 0
            val fracao = (p.toFloat() / maximo).coerceIn(0.03f, 1f)
            // A coluna inteira é o alvo do toque (mais fácil de acertar que a barra fina).
            Box(Modifier.weight(1f).height(90.dp).clickable { onDia(d) }, contentAlignment = Alignment.BottomCenter) {
                Box(
                    Modifier.fillMaxWidth().height((90 * fracao).dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(if (d == escolhido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                )
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        dias.forEach { d ->
            Text(
                if (d == hoje) "hoje" else d.dayOfWeek.getDisplayName(TextStyle.SHORT, PT_BR).removeSuffix(".").lowercase(PT_BR),
                style = MaterialTheme.typography.labelSmall,
                color = if (d == escolhido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (d == escolhido) FontWeight.Bold else null,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
