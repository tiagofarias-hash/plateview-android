@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package br.com.plateview.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.plateview.app.dados.Corpo
import br.com.plateview.app.dados.Perfil
import br.com.plateview.app.dados.Pesagem
import br.com.plateview.app.dados.Sexo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dataCurta = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private fun Double.um() = String.format(Locale("pt", "BR"), "%.1f", this)
private fun Double.dois() = String.format(Locale("pt", "BR"), "%.2f", this)
private fun txtParaDouble(t: String) = t.replace(',', '.').toDoubleOrNull()

/** Meu corpo: histórico de peso e medidas, com gráfico e o botão de pesar hoje. */
@Composable
fun TelaCorpo(
    pesagens: List<Pesagem>,
    perfil: Perfil?,
    metaDoPerfil: Boolean,
    onSalvar: (peso: Double, cintura: Double?, quadril: Double?, figuras: String?) -> Unit,
    onApagar: (Pesagem) -> Unit,
    onVoltar: () -> Unit,
) {
    var pesando by rememberSaveable { mutableStateOf(false) }
    if (pesando) {
        NovaPesagem(
            pesoInicial = pesagens.firstOrNull()?.pesoKg ?: perfil?.pesoKg,
            perfil = perfil,
            metaDoPerfil = metaDoPerfil,
            onSalvar = { p, c, q, f -> onSalvar(p, c, q, f); pesando = false },
            onFechar = { pesando = false },
        )
        return
    }
    var apagando by remember { mutableStateOf<Pesagem?>(null) }
    apagando?.let { p ->
        AlertDialog(
            onDismissRequest = { apagando = null },
            title = { Text("Apagar esta pesagem?") },
            text = { Text("${p.pesoKg.um()} kg em ${LocalDate.parse(p.data).format(dataCurta)}") },
            confirmButton = { TextButton(onClick = { onApagar(p); apagando = null }) { Text("Apagar") } },
            dismissButton = { TextButton(onClick = { apagando = null }) { Text("Cancelar") } },
        )
    }
    var aba by rememberSaveable { mutableStateOf(0) }
    val sexo = perfil?.sexo ?: Sexo.MASCULINO
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.padding(start = 8.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") }
            Text("Meu corpo", style = MaterialTheme.typography.headlineSmall)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val atual = pesagens.firstOrNull()
            val primeira = pesagens.lastOrNull()
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("Peso atual", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        atual?.let { "${it.pesoKg.um()} kg" } ?: "—",
                        style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary,
                    )
                    if (atual != null && primeira != null && atual.id != primeira.id) {
                        val d = atual.pesoKg - primeira.pesoKg
                        Text(
                            "${if (d > 0) "+" else ""}${d.um()} kg desde ${LocalDate.parse(primeira.data).format(dataCurta)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Peso", "Cintura", "RCQ").forEachIndexed { i, r ->
                            val sel = i == aba
                            Text(
                                r, style = MaterialTheme.typography.labelLarge,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.clip(RoundedCornerShape(50))
                                    .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { aba = i }.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val ordem = pesagens.reversed()
                    val pontos: List<Pair<String, Double>> = when (aba) {
                        0 -> ordem.map { it.data to it.pesoKg }
                        1 -> ordem.mapNotNull { p -> p.cinturaCm?.let { p.data to it } }
                        else -> ordem.mapNotNull { p -> p.rcq?.let { p.data to it } }
                    }
                    if (pontos.size >= 2) {
                        Grafico(pontos.map { it.second }, if (aba == 2) Corpo.limite(sexo) else null)
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(LocalDate.parse(pontos.first().first).format(DateTimeFormatter.ofPattern("dd/MM")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(LocalDate.parse(pontos.last().first).format(DateTimeFormatter.ofPattern("dd/MM")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Text(
                            if (aba == 0) "O gráfico aparece a partir da segunda pesagem."
                            else "Registre suas medidas em duas pesagens para ver a evolução. As medidas são opcionais.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (aba == 2) {
                        Text(
                            "Referência da OMS: abaixo de ${Corpo.limite(sexo).dois()} (${if (sexo == Sexo.MASCULINO) "homens" else "mulheres"}). Serve para acompanhar, não é diagnóstico.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            BotaoCamera(onClick = { pesando = true }, modifier = Modifier.fillMaxWidth(), texto = "Pesar hoje", icone = false)

            if (pesagens.isNotEmpty()) {
                Text("Histórico", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                pesagens.forEachIndexed { i, p ->
                    val anterior = pesagens.getOrNull(i + 1)
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface)
                            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${p.pesoKg.um()} kg", style = MaterialTheme.typography.titleSmall)
                            val extra = buildList {
                                p.cinturaCm?.let { add("cintura ${it.toInt()} cm${if (p.estimada) " (estimada)" else ""}") }
                                p.quadrilCm?.let { add("quadril ${it.toInt()} cm") }
                                p.rcq?.let { add("RCQ ${it.dois()}") }
                            }
                            Text(
                                LocalDate.parse(p.data).format(dataCurta) + if (extra.isEmpty()) "" else " · " + extra.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (anterior != null) {
                            val d = p.pesoKg - anterior.pesoKg
                            Text(
                                (if (d > 0) "+" else "") + d.um(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { apagando = p }) { Icon(Icons.Outlined.Delete, "Apagar", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            Text(
                "Peso e medidas ficam só no seu celular (e no backup). As medidas não mudam a sua meta de calorias.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Grafico(valores: List<Double>, referencia: Double?) {
    val cor = MaterialTheme.colorScheme.primary
    val trilho = MaterialTheme.colorScheme.outlineVariant
    val alerta = MaterialTheme.colorScheme.tertiary
    val todos = valores + listOfNotNull(referencia)
    var min = todos.min()
    var max = todos.max()
    if (max - min < 0.5) { min -= 0.5; max += 0.5 }
    val folga = (max - min) * 0.15
    min -= folga; max += folga
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val w = size.width
        val h = size.height
        fun y(v: Double) = (h - ((v - min) / (max - min) * h)).toFloat()
        fun x(i: Int) = if (valores.size == 1) w / 2 else w * i / (valores.size - 1)
        for (k in 0..3) drawLine(trilho, Offset(0f, h * k / 3), Offset(w, h * k / 3), 1.dp.toPx())
        referencia?.let {
            drawLine(alerta, Offset(0f, y(it)), Offset(w, y(it)), 2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        for (i in 0 until valores.size - 1) {
            drawLine(cor, Offset(x(i), y(valores[i])), Offset(x(i + 1), y(valores[i + 1])), 3.dp.toPx(), StrokeCap.Round)
        }
        valores.forEachIndexed { i, v -> drawCircle(cor, 4.5.dp.toPx(), Offset(x(i), y(v))) }
    }
}

/** Nova pesagem: peso e, se quiser, medidas. Mostra o aviso de que a meta vai mudar. */
@Composable
private fun NovaPesagem(
    pesoInicial: Double?,
    perfil: Perfil?,
    metaDoPerfil: Boolean,
    onSalvar: (Double, Double?, Double?, String?) -> Unit,
    onFechar: () -> Unit,
) {
    var peso by rememberSaveable { mutableStateOf(pesoInicial?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString().replace('.', ',') } ?: "") }
    val medidas = rememberMedidas()
    val valor = txtParaDouble(peso)
    val valido = valor != null && valor in 30.0..300.0
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).windowInsetsPadding(WindowInsets.ime),
    ) {
        Row(Modifier.padding(start = 8.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onFechar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") }
            Text("Nova pesagem", style = MaterialTheme.typography.headlineSmall)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = peso, onValueChange = { peso = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5) },
                label = { Text("Peso de hoje") }, suffix = { Text("kg") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
            )
            if (perfil != null && valido && metaDoPerfil) {
                val nova = perfil.copy(pesoKg = valor!!).metaKcal
                if (nova != perfil.metaKcal) {
                    Text(
                        "Sua meta vai mudar: de ${perfil.metaKcal.br()} para ${nova.br()} kcal por dia, e a meta de água também é recalculada.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            EditorMedidas(medidas, perfil?.sexo ?: Sexo.MASCULINO, perfil?.alturaCm ?: 170)
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            BotaoCamera(
                onClick = { if (valido) onSalvar(valor!!, medidas.cintura(), medidas.quadril(), medidas.figurasOuNull()) },
                modifier = Modifier.fillMaxWidth(), texto = "Salvar pesagem", icone = false,
            )
        }
    }
}

/** Etapa opcional do começo: "Seu corpo". Pode pular. */
@Composable
fun EtapaCorpo(perfil: Perfil?, onSalvar: (Double?, Double?, String?) -> Unit, onPular: () -> Unit) {
    val medidas = rememberMedidas()
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).windowInsetsPadding(WindowInsets.ime),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
            Text("Passo 2 de 2 · opcional", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Seu corpo", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Medir cintura e quadril ajuda a acompanhar sua evolução além do peso. Não muda sua meta. Se não tiver uma fita métrica, escolha pelas figuras.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            EditorMedidas(medidas, perfil?.sexo ?: Sexo.MASCULINO, perfil?.alturaCm ?: 170)
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val tem = medidas.cintura() != null && medidas.quadril() != null
            BotaoCamera(
                onClick = { if (tem) onSalvar(medidas.cintura(), medidas.quadril(), medidas.figurasOuNull()) else onPular() },
                modifier = Modifier.fillMaxWidth(), texto = if (tem) "Salvar e continuar" else "Continuar", icone = false,
            )
            TextButton(onClick = onPular) { Text("Pular por agora") }
        }
    }
}

/** Estado dos campos de medidas (sobrevive a girar a tela). */
class MedidasEstado(cintura: String, quadril: String, figuras: String, escolhendo: Boolean) {
    var cinturaTxt by mutableStateOf(cintura)
    var quadrilTxt by mutableStateOf(quadril)
    var figuras by mutableStateOf(figuras) // "peito,quadril,barriga" ou ""
    var escolhendo by mutableStateOf(escolhendo)
    fun cintura() = txtParaDouble(cinturaTxt)?.takeIf { it in 40.0..250.0 }
    fun quadril() = txtParaDouble(quadrilTxt)?.takeIf { it in 50.0..250.0 }
    fun figurasOuNull() = figuras.ifBlank { null }
}

@Composable
fun rememberMedidas(): MedidasEstado = rememberSaveable(
    saver = androidx.compose.runtime.saveable.listSaver(
        save = { listOf(it.cinturaTxt, it.quadrilTxt, it.figuras, it.escolhendo.toString()) },
        restore = { MedidasEstado(it[0], it[1], it[2], it[3].toBoolean()) },
    ),
) { MedidasEstado("", "", "", false) }

@Composable
private fun EditorMedidas(m: MedidasEstado, sexo: Sexo, alturaCm: Int) {
    Text("Medidas (opcional)", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = m.cinturaTxt, onValueChange = { m.cinturaTxt = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5); m.figuras = "" },
            label = { Text("Cintura") }, suffix = { Text("cm") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = m.quadrilTxt, onValueChange = { m.quadrilTxt = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5); m.figuras = "" },
            label = { Text("Quadril") }, suffix = { Text("cm") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
        )
    }
    Text(
        "Cintura: na altura do umbigo. Quadril: na parte mais larga do bumbum.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val c = m.cintura()
    val q = m.quadril()
    val rcq = Corpo.rcq(c, q)
    if (rcq != null) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = LocalCoresExtras.current.fundoSuave),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("RCQ ${rcq.dois()}${if (m.figuras.isNotBlank()) " (estimado)" else ""}", style = MaterialTheme.typography.titleMedium)
                Text(
                    Corpo.formato(rcq, sexo) + ". Referência da OMS: abaixo de ${Corpo.limite(sexo).dois()}. É um acompanhamento, não um diagnóstico.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    TextButton(onClick = { m.escolhendo = !m.escolhendo }) {
        Text(if (m.escolhendo) "Esconder as figuras" else "Não tenho fita métrica: escolher pelas figuras")
    }
    if (m.escolhendo) {
        val partes = m.figuras.split(",").mapNotNull { it.toIntOrNull() }
        var peito by rememberSaveable { mutableStateOf(partes.getOrNull(0) ?: 0) }
        var quad by rememberSaveable { mutableStateOf(partes.getOrNull(1) ?: 0) }
        var barriga by rememberSaveable { mutableStateOf(partes.getOrNull(2) ?: 0) }
        fun aplicar() {
            if (peito > 0 && quad > 0 && barriga > 0) {
                val (cint, quadr) = Corpo.estimar(quad, barriga, alturaCm)
                m.cinturaTxt = cint.toInt().toString(); m.quadrilTxt = quadr.toInt().toString()
                m.figuras = Corpo.codificarFiguras(peito, quad, barriga)
            }
        }
        SeletorFigura("Peito e ombros (de frente)", 0, Corpo.ROTULOS_PEITO, peito) { peito = it; aplicar() }
        SeletorFigura("Quadril (de frente)", 1, Corpo.ROTULOS_QUADRIL, quad) { quad = it; aplicar() }
        SeletorFigura("Barriga (de lado)", 2, Corpo.ROTULOS_BARRIGA, barriga) { barriga = it; aplicar() }
        Text(
            if (peito > 0 && quad > 0 && barriga > 0) "Medidas estimadas pelas figuras. Se puder medir com fita, fica mais preciso."
            else "Escolha uma figura em cada linha.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SeletorFigura(titulo: String, tipo: Int, rotulos: List<String>, escolhido: Int, onEscolher: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(titulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 1..4) {
                val sel = escolhido == n
                Column(
                    Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                        .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                        .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                        .clickable { onEscolher(n) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Silhueta(tipo, n, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(rotulos[n - 1], style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Desenho simples do corpo: 0 = ombros/peito (frente), 1 = quadril (frente), 2 = barriga (de lado). Nível de 1 a 4. */
@Composable
private fun Silhueta(tipo: Int, nivel: Int, cor: Color) {
    Canvas(Modifier.size(width = 64.dp, height = 84.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2
        drawCircle(cor, w * 0.11f, Offset(cx, h * 0.12f))
        when (tipo) {
            0 -> {
                val largura = w * (0.36f + 0.1f * nivel)
                drawRoundRect(cor, Offset(cx - largura / 2, h * 0.27f), Size(largura, h * 0.30f), CornerRadius(w * 0.12f))
                drawRoundRect(cor, Offset(cx - w * 0.17f, h * 0.55f), Size(w * 0.34f, h * 0.40f), CornerRadius(w * 0.06f))
            }
            1 -> {
                drawRoundRect(cor, Offset(cx - w * 0.22f, h * 0.27f), Size(w * 0.44f, h * 0.26f), CornerRadius(w * 0.1f))
                val largura = w * (0.34f + 0.1f * nivel)
                drawRoundRect(cor, Offset(cx - largura / 2, h * 0.50f), Size(largura, h * 0.18f), CornerRadius(w * 0.12f))
                drawRoundRect(cor, Offset(cx - largura * 0.38f, h * 0.66f), Size(largura * 0.76f, h * 0.30f), CornerRadius(w * 0.06f))
            }
            else -> {
                drawRoundRect(cor, Offset(cx - w * 0.14f, h * 0.27f), Size(w * 0.28f, h * 0.68f), CornerRadius(w * 0.1f))
                val raio = w * (0.02f + 0.045f * nivel)
                drawCircle(cor, raio, Offset(cx + w * 0.14f - raio * 0.2f, h * 0.50f))
            }
        }
    }
}
