@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package br.com.plateview.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.dados.Conquista
import br.com.plateview.app.dados.Progresso
import java.time.format.TextStyle
import java.util.Locale

private val ptBR = Locale.forLanguageTag("pt-BR")

/** Faixa pequena no Diário: sequência de dias e nível. */
@Composable
fun FaixaSequencia(p: Progresso, modifier: Modifier = Modifier) {
    val texto = when {
        p.sequenciaAtual >= 2 -> "🔥 ${p.sequenciaAtual} dias seguidos"
        p.sequenciaAtual == 1 -> "🔥 1 dia registrado. Volte amanhã!"
        else -> "🔥 Registre uma refeição e comece sua sequência"
    }
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .background(LocalCoresExtras.current.fundoSuave)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Text(
            "${p.nivel.emoji} ${p.nivel.rotulo}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Cartão do nível: pontos, barra até o próximo nível, sequência e a semana. */
@Composable
fun CartaoNivel(p: Progresso) {
    val extras = LocalCoresExtras.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().background(extras.degradeMarca).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                    Text(p.nivel.emoji, fontSize = 30.sp)
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text("Nível ${p.nivel.ordinal + 1}", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
                    Text(p.nivel.rotulo, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${p.pontos.br()}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text("pontos", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
                }
            }
            Column(Modifier.padding(20.dp)) {
                BarraProgresso(p.fracaoProximoNivel, Paleta.Verde, altura = 10.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                    p.proximoNivel?.let { "Faltam ${p.pontosParaProximo.br()} pontos para ${it.emoji} ${it.rotulo}" } ?: "Você chegou ao nível máximo! 🎉",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Destaque("🔥 ${p.sequenciaAtual}", "dias seguidos", Modifier.weight(1f))
                    Destaque("🏅 ${p.melhorSequencia}", "melhor sequência", Modifier.weight(1f))
                    Destaque("📅 ${p.diasRegistrados}", "dias registrados", Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    p.semana.forEach { d ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(36.dp)) {
                            Box(
                                Modifier.size(30.dp).clip(CircleShape).background(
                                    when {
                                        d.naMeta -> Paleta.Verde
                                        d.registrou -> Paleta.VerdeClaro.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (d.naMeta) Text("✓", color = Color.White, fontSize = 14.sp)
                                else if (d.registrou) Text("•", color = MaterialTheme.colorScheme.primary, fontSize = 16.sp)
                            }
                            Text(
                                d.data.dayOfWeek.getDisplayName(TextStyle.SHORT, ptBR).take(3).replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1, softWrap = false,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "✓ dia dentro da meta  ·  • dia registrado",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Como ganhar pontos: 10 por refeição registrada, +20 no dia completo (café, almoço e jantar) e +30 por ficar dentro da meta.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Destaque(valor: String, rotulo: String, modifier: Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.medium).background(LocalCoresExtras.current.fundoSuave).padding(12.dp)) {
        Text(valor, style = MaterialTheme.typography.titleMedium)
        Text(rotulo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Grade de conquistas: coloridas as ganhas, apagadas as que faltam (com o progresso). */
@Composable
fun GradeConquistas(p: Progresso) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Conquistas", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "${p.conquistasDesbloqueadas} de ${p.conquistas.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 3) {
            p.conquistas.forEach { c -> SeloConquista(c, Modifier.weight(1f)) }
            // completa a última linha para as colunas ficarem do mesmo tamanho
            repeat((3 - p.conquistas.size % 3) % 3) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun SeloConquista(c: Conquista, modifier: Modifier) {
    Column(
        modifier.clip(MaterialTheme.shapes.medium)
            .background(if (c.desbloqueada) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(c.emoji, fontSize = 30.sp, modifier = Modifier.alpha(if (c.desbloqueada) 1f else 0.3f))
        Spacer(Modifier.height(6.dp))
        Text(
            c.titulo, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
            color = if (c.desbloqueada) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            c.progresso?.let { "$it" } ?: "Conquistada!",
            style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
            color = if (c.desbloqueada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            c.descricao, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 13.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
