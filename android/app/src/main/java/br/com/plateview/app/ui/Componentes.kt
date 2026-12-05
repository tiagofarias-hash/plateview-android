package br.com.plateview.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.dados.Nutrientes
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private val numeroBr = NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR"))

/** 1240.4 → "1.240" */
fun Double.br(): String = numeroBr.format(roundToInt())
fun Int.br(): String = numeroBr.format(this)

/** Metas de macros derivadas da meta de calorias: 20% proteína, 50% carboidrato, 30% gordura, 25 g de fibra. */
data class MetasMacros(val proteinaG: Double, val carboidratoG: Double, val gorduraG: Double, val fibraG: Double = 25.0) {
    companion object {
        fun de(kcal: Int) = MetasMacros(kcal * 0.20 / 4, kcal * 0.50 / 4, kcal * 0.30 / 9)
    }
}

/** Anel com o progresso de calorias do dia. Fica laranja quando passa da meta. */
@Composable
fun AnelCalorias(consumido: Double, meta: Int, modifier: Modifier = Modifier, tamanho: Dp = 196.dp) {
    val extras = LocalCoresExtras.current
    val acima = consumido > meta
    val alvo = (consumido / meta).toFloat().coerceIn(0f, 1f)
    val progresso by animateFloatAsState(alvo, tween(900), label = "anel")
    val trilho = MaterialTheme.colorScheme.surfaceVariant
    val pincel = if (acima) extras.degradeAlerta else Brush.sweepGradient(
        listOf(Paleta.Limao, Paleta.Verde, Paleta.VerdeClaro, Paleta.Limao),
    )
    Box(modifier.size(tamanho), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(tamanho)) {
            val espessura = 18.dp.toPx()
            val area = Size(size.width - espessura, size.height - espessura)
            val canto = Offset(espessura / 2, espessura / 2)
            drawArc(trilho, -90f, 360f, false, canto, area, style = Stroke(espessura, cap = StrokeCap.Round))
            if (progresso > 0f) {
                drawArc(pincel, -90f, 360f * progresso, false, canto, area, style = Stroke(espessura, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val restante = meta - consumido
            Text(
                if (acima) "+${(-restante).br()}" else restante.br(),
                style = MaterialTheme.typography.displaySmall,
                color = if (acima) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (acima) "kcal acima da meta" else "kcal restantes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Barra fina e arredondada. */
@Composable
fun BarraProgresso(fracao: Float, cor: Color, modifier: Modifier = Modifier, altura: Dp = 8.dp) {
    val valor by animateFloatAsState(fracao.coerceIn(0f, 1f), tween(700), label = "barra")
    Box(
        modifier.fillMaxWidth().height(altura).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxWidth(valor).height(altura).clip(CircleShape).background(cor))
    }
}

@Composable
fun MacroComBarra(nome: String, valor: Double, meta: Double, cor: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(cor))
            Text(
                nome,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(valor.br(), style = MaterialTheme.typography.titleMedium)
            Text(
                " / ${meta.br()} g",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
        BarraProgresso((valor / meta).toFloat(), cor)
    }
}

/** Macros em 2 linhas de 2 (proteína e carbo em cima; gordura e fibra embaixo), sem apertar nada. */
@Composable
fun MacrosCompactos(n: Nutrientes, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MacroPonto("Prot", n.proteinaG, Paleta.Proteina)
            MacroPonto("Carb", n.carboidratoG, Paleta.Carboidrato)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MacroPonto("Gord", n.gorduraG, Paleta.Gordura)
            MacroPonto("Fibra", n.fibraG, Paleta.Fibra)
        }
    }
}

@Composable
private fun MacroPonto(letra: String, gramas: Double, cor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(cor))
        Text(
            " $letra ${gramas.br()}g",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Selo arredondado (ex.: "Confira", "320 kcal"). */
@Composable
fun Selo(texto: String, fundo: Color, cor: Color, modifier: Modifier = Modifier) {
    Text(
        texto,
        color = cor,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        modifier = modifier.clip(RoundedCornerShape(50)).background(fundo).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Círculo com emoji, usado como ícone das refeições. */
@Composable
fun IconeEmoji(emoji: String, fundo: Color, tamanho: Dp = 40.dp) {
    Box(Modifier.size(tamanho).clip(CircleShape).background(fundo), contentAlignment = Alignment.Center) {
        Text(emoji, fontSize = (tamanho.value * 0.48f).sp)
    }
}

fun emojiDaRefeicao(refeicao: String) = when (refeicao) {
    "Café da manhã" -> "☕"
    "Almoço" -> "🍛"
    "Lanche" -> "🍎"
    "Lanche da noite" -> "🥛"
    else -> "🌙"
}

/** Os quatro "cantos de foco" do logo (como o visor de uma câmera), desenhados por cima de um conteúdo. */
fun Modifier.cantosDeFoco(
    cor: Color = Paleta.Limao,
    lado: Dp = 22.dp,
    espessura: Dp = 4.dp,
    margem: Dp = 12.dp,
): Modifier = this.drawWithContent {
    drawContent()
    val l = lado.toPx()
    val e = espessura.toPx()
    val m = margem.toPx()
    val w = size.width
    val h = size.height
    fun canto(x: Float, y: Float, dx: Float, dy: Float) {
        drawLine(cor, Offset(x, y), Offset(x + dx * l, y), e, StrokeCap.Round)
        drawLine(cor, Offset(x, y), Offset(x, y + dy * l), e, StrokeCap.Round)
    }
    canto(m, m, 1f, 1f)
    canto(w - m, m, -1f, 1f)
    canto(m, h - m, 1f, -1f)
    canto(w - m, h - m, -1f, -1f)
}
