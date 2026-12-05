package br.com.plateview.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.dados.ItemDiario
import br.com.plateview.app.dados.Perfil
import br.com.plateview.app.dados.Taco
import br.com.plateview.app.dados.Treino
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private val umDecimal = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR")).apply {
    maximumFractionDigits = 1
    minimumFractionDigits = 0
}

private fun Double.n1(): String = if (this >= 100) br() else umDecimal.format(this)

/** Em que faixa o nutriente está. */
enum class Faixa { ABAIXO, IDEAL, ACIMA }

/** Um nutriente do dia, com a faixa recomendada e quem mais contribuiu. */
data class NutrienteDoDia(
    val nome: String,
    val unidade: String,
    val total: Double,
    /** Início da faixa recomendada (0 = sem mínimo). */
    val de: Double,
    /** Fim da faixa recomendada. */
    val ate: Double,
    val cor: Color,
    /** Como a faixa foi definida, em linguagem simples. */
    val base: String,
    /** Os alimentos que mais contribuíram, em ordem. */
    val principais: List<Pair<String, Double>>,
) {
    val faixa: Faixa get() = when {
        total < de -> Faixa.ABAIXO
        total > ate -> Faixa.ACIMA
        else -> Faixa.IDEAL
    }
}

/**
 * Monta os nutrientes do dia. Cada alimento tem seus valores por 100 g na tabela;
 * multiplicamos pela porção, somamos o dia e listamos os 3 que mais contribuíram.
 * O sódio vem da tabela TACO pelo código do alimento (suplementos entram sem sódio).
 */
fun nutrientesDoDia(itens: List<ItemDiario>, taco: Taco?, metaKcal: Int, perfil: Perfil?): List<NutrienteDoDia> {
    fun soma(valor: (ItemDiario) -> Double): Pair<Double, List<Pair<String, Double>>> {
        val total = itens.sumOf(valor)
        val principais = itens.groupBy { it.nome }
            .mapValues { (_, lista) -> lista.sumOf(valor) }
            .filter { it.value > 0.0 }
            .toList().sortedByDescending { it.second }.take(3)
        return total to principais
    }

    val metas = MetasMacros.de(metaKcal)
    val (prot, protTop) = soma { it.proteinaG }
    val (carbo, carboTop) = soma { it.carboidratoG }
    val (gord, gordTop) = soma { it.gorduraG }
    val (fibra, fibraTop) = soma { it.fibraG }
    val (sodio, sodioTop) = soma { i -> (i.tacoId?.let { taco?.porId(it)?.sodio_mg } ?: 0.0) * i.gramas / 100.0 }

    // Proteína: por peso corporal quando a pessoa informou o perfil; senão, 10% a 35% das calorias.
    val protDe: Double
    val protAte: Double
    val protBase: String
    if (perfil != null) {
        val treina = perfil.treino != Treino.NAO
        protDe = perfil.pesoKg * if (treina) 1.4 else 0.8
        protAte = perfil.pesoKg * if (treina) 2.2 else 1.6
        protBase = "Para o seu peso (${umDecimal.format(perfil.pesoKg)} kg), ${if (treina) "treinando" else "sem treinar"}: " +
            "${if (treina) "1,4 a 2,2" else "0,8 a 1,6"} g por kg."
    } else {
        protDe = metaKcal * 0.10 / 4
        protAte = metaKcal * 0.35 / 4
        protBase = "De 10% a 35% das calorias da sua meta."
    }

    return listOf(
        NutrienteDoDia("Proteína", "g", prot, protDe, protAte, Paleta.Proteina, protBase, protTop),
        NutrienteDoDia(
            "Carboidrato", "g", carbo, metaKcal * 0.45 / 4, metaKcal * 0.65 / 4, Paleta.Carboidrato,
            "De 45% a 65% das calorias da sua meta.", carboTop,
        ),
        NutrienteDoDia(
            "Gordura", "g", gord, metaKcal * 0.20 / 9, metaKcal * 0.35 / 9, Paleta.Gordura,
            "De 20% a 35% das calorias da sua meta.", gordTop,
        ),
        NutrienteDoDia(
            "Fibras", "g", fibra, metas.fibraG, 50.0, Paleta.Fibra,
            "Pelo menos 25 g por dia (recomendação da OMS).", fibraTop,
        ),
        NutrienteDoDia(
            "Sódio", "mg", sodio, 0.0, 2000.0, Color(0xFF3FA7D6),
            "Até 2.000 mg por dia (recomendação da OMS), o equivalente a 5 g de sal.", sodioTop,
        ),
    )
}

@Composable
fun TelaInfoNutricional(
    dia: LocalDate,
    hoje: LocalDate,
    itens: List<ItemDiario>,
    taco: Taco?,
    metaKcal: Int,
    perfil: Perfil?,
    onFechar: () -> Unit,
) {
    val nutrientes = nutrientesDoDia(itens, taco, metaKcal, perfil)
    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        item {
            Row(Modifier.padding(top = 8.dp, start = 0.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onFechar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") }
                Column {
                    Text("Informações nutricionais", style = MaterialTheme.typography.titleLarge)
                    Text(tituloDia(dia, hoje), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Explicacao() }
        if (itens.isEmpty()) {
            item {
                Text(
                    "Nada registrado neste dia ainda. Assim que você adicionar refeições, os nutrientes aparecem aqui.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@LazyColumn
        }
        items(nutrientes.size) { i -> CartaoNutriente(nutrientes[i]) }
        item {
            Text(
                "Valores estimados com base na Tabela TACO e nas porções que você registrou. " +
                    "Servem de orientação e não substituem a avaliação de um nutricionista.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Explicacao() {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .background(LocalCoresExtras.current.fundoSuave).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Como ler esta tela", style = MaterialTheme.typography.titleSmall)
        Text(
            "Cada alimento tem seus nutrientes por 100 g na tabela. Multiplicamos pela porção que você comeu e somamos o dia. " +
                "A barra mostra onde você está em relação à faixa recomendada:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legenda("Abaixo", Paleta.Carboidrato)
            Legenda("Ideal", Paleta.Verde)
            Legenda("Acima", Paleta.Manga)
        }
    }
}

@Composable
private fun Legenda(texto: String, cor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(cor))
        Text("  $texto", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun CartaoNutriente(n: NutrienteDoDia) {
    val faixa = n.faixa
    val (selo, fundoSelo, corSelo) = when (faixa) {
        Faixa.ABAIXO -> Triple("Abaixo", Paleta.Carboidrato.copy(alpha = 0.2f), MaterialTheme.colorScheme.onSurface)
        Faixa.IDEAL -> Triple("Na faixa ideal", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        Faixa.ACIMA -> Triple("Acima", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(n.cor))
                Text("  ${n.nome}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${n.total.n1()} ${n.unidade}", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(12.dp))
            BarraFaixa(n)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Selo(selo, fundoSelo, corSelo)
                Text(
                    "  Ideal: " + if (n.de <= 0.0) "até ${n.ate.n1()} ${n.unidade}" else "${n.de.n1()} a ${n.ate.n1()} ${n.unidade}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(n.base, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (n.principais.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Quem mais contribuiu", style = MaterialTheme.typography.labelLarge)
                n.principais.forEach { (nome, valor) ->
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            nome, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Text("${valor.n1()} ${n.unidade}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Três faixas (abaixo, ideal, acima) com um marcador onde o valor do dia cai. */
@Composable
private fun BarraFaixa(n: NutrienteDoDia) {
    val fim = maxOf(n.ate * 1.5, n.total * 1.1)
    val abaixo = Paleta.Carboidrato.copy(alpha = 0.45f)
    val ideal = Paleta.Verde
    val acima = Paleta.Manga.copy(alpha = 0.55f)
    val marcador = MaterialTheme.colorScheme.onSurface
    val borda = MaterialTheme.colorScheme.surface
    Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val altura = 10.dp.toPx()
        val topo = (size.height - altura) / 2
        val raio = CornerRadius(altura / 2)
        fun x(v: Double) = (v / fim).toFloat().coerceIn(0f, 1f) * size.width
        val xDe = x(n.de)
        val xAte = x(n.ate)
        // fundo inteiro arredondado, depois as faixas por cima
        drawRoundRect(abaixo, Offset(0f, topo), Size(size.width, altura), raio)
        if (xDe > 0f) drawRoundRect(abaixo, Offset(0f, topo), Size(xDe + altura, altura), raio)
        drawRoundRect(acima, Offset(xAte - altura, topo), Size(size.width - xAte + altura, altura), raio)
        if (xDe <= 0f) drawRoundRect(ideal, Offset(0f, topo), Size(xAte, altura), raio)
        else drawRect(ideal, Offset(xDe, topo), Size(xAte - xDe, altura))
        // marcador do valor
        val cx = x(n.total)
        drawCircle(borda, radius = 9.dp.toPx(), center = Offset(cx, size.height / 2))
        drawCircle(marcador, radius = 6.dp.toPx(), center = Offset(cx, size.height / 2))
    }
}
