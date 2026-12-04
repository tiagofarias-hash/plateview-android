@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package br.com.plateview.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.ItemRevisao
import br.com.plateview.app.REFEICOES
import br.com.plateview.app.Revisao

@Composable
fun TelaRevisao(
    r: Revisao,
    foto: ImageBitmap?,
    onCancelar: () -> Unit,
    onSalvar: () -> Unit,
    onRefeicao: (String) -> Unit,
    onGramas: (Long, Double) -> Unit,
    onRemover: (Long) -> Unit,
    onTrocar: (Long) -> Unit,
    onAdicionar: () -> Unit,
    onSalvarCombo: (String) -> Unit = {},
    onTirarFoto: () -> Unit = {},
    onGaleria: () -> Unit = {},
    onNomeCombo: (String) -> Unit = {},
    /** Aviso do que já está registrado nesta refeição hoje (só ao montar uma refeição nova). */
    jaRegistrado: String? = null,
    /** Presente quando o erro mostrado pode ser reportado pela pessoa. */
    onEnviarRelatorio: (() -> Unit)? = null,
    /** Quando a pessoa diz o que é o prato, refaz a análise da foto com esse texto. */
    onReanalisar: ((String) -> Unit)? = null,
) {
    val edicaoCombo = r.combo
    // Voltar com alimentos na tela pergunta antes, para não perder o que a pessoa montou.
    var confirmarSaida by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // Ao editar uma refeição já salva, só pergunta se algo mudou desde que a tela abriu.
    val assinatura = r.refeicao + "|" + r.itens.joinToString(";") { "${it.chave},${it.nome},${it.gramas}" }
    val assinaturaInicial by androidx.compose.runtime.saveable.rememberSaveable(r.editandoIds) { androidx.compose.runtime.mutableStateOf(assinatura) }
    val mudou = r.editandoIds == null || assinatura != assinaturaInicial
    val sair: () -> Unit = { if (r.itens.isNotEmpty() && !r.carregando && mudou) confirmarSaida = true else onCancelar() }
    androidx.activity.compose.BackHandler(onBack = sair)
    if (confirmarSaida) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair sem salvar?") },
            text = { Text(if (r.editandoIds != null) "As alterações desta refeição não serão salvas." else "Os alimentos desta tela não vão para o diário.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmarSaida = false; onCancelar() }) { Text("Sair") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmarSaida = false }) { Text("Continuar") } },
        )
    }
    var nomeCombo by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 150.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        ) {
            item {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = sair) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") }
                    Text(
                        when {
                            edicaoCombo == null && r.editandoIds != null -> "Editar ${r.refeicao.lowercase()}"
                            edicaoCombo == null -> "Confira o prato"
                            edicaoCombo.id == null -> "Novo combo"
                            else -> "Editar combo"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
            if (edicaoCombo != null) {
                item {
                    androidx.compose.material3.OutlinedTextField(
                        value = edicaoCombo.nome,
                        onValueChange = onNomeCombo,
                        label = { Text("Nome do combo") },
                        placeholder = { Text("Ex.: Whey + banana + creatina") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item { Topo(r, foto) }
            if (r.carregando) {
                item { Carregando() }
                return@LazyColumn
            }
            r.erro?.let {
                item {
                    Column {
                        Aviso(it, erro = true)
                        if (onEnviarRelatorio != null) {
                            androidx.compose.material3.TextButton(onClick = onEnviarRelatorio) { Text("Enviar relatório do erro") }
                        }
                    }
                }
            }
            if (r.observacao.isNotBlank()) item { Aviso(r.observacao, erro = false) }
            if (r.foto != null && onReanalisar != null && edicaoCombo == null && !r.carregando && r.erro == null) {
                item { CampoOQueE(onReanalisar) }
            }
            if (edicaoCombo == null) item { SeletorRefeicao(r.refeicao, onRefeicao) }
            if (jaRegistrado != null) item { Aviso(jaRegistrado, erro = false) }
            if (r.itens.isNotEmpty()) {
                item {
                    Text(
                        "${r.itens.size} ${if (r.itens.size == 1) "alimento" else "alimentos"} · toque no nome para trocar",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(r.itens, key = { it.chave }) { item ->
                CartaoItem(item, onGramas = { onGramas(item.chave, it) }, onRemover = { onRemover(item.chave) }, onTrocar = { onTrocar(item.chave) })
            }
            item { BotaoAdicionar(onAdicionar) }
            if (edicaoCombo == null) item {
                // Também dá para somar uma foto ao que já foi colocado (ex.: buscou o suco e fotografa o prato).
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotaoFotoMenor(Icons.Outlined.PhotoCamera, "Tirar foto", Modifier.weight(1f), onTirarFoto)
                    BotaoFotoMenor(Icons.Outlined.PhotoLibrary, "Da galeria", Modifier.weight(1f), onGaleria)
                }
            }
            if (edicaoCombo == null && r.itens.count { it.alimento != null } >= 2) {
                item {
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(LocalCoresExtras.current.fundoSuave)
                            .clickable { nomeCombo = "" }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🥤", fontSize = 18.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("Salvar como combo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        nomeCombo?.let { nome ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { nomeCombo = null },
                title = { Text("Salvar como combo") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Guarda estes alimentos, com as porções, para colocar numa refeição com um toque.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = nome,
                            onValueChange = { nomeCombo = it.take(40) },
                            label = { Text("Nome do combo") },
                            placeholder = { Text("Ex.: Whey + banana + creatina") },
                            singleLine = true,
                        )
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = { onSalvarCombo(nome); nomeCombo = null },
                        enabled = nome.isNotBlank(),
                    ) { Text("Salvar") }
                },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { nomeCombo = null }) { Text("Cancelar") } },
            )
        }
        if (!r.carregando) {
            BarraSalvar(
                r, onSalvar, Modifier.align(Alignment.BottomCenter),
                texto = when {
                    edicaoCombo != null -> "Salvar combo"
                    r.editandoIds != null -> "Salvar alterações"
                    else -> "Salvar no diário"
                },
                pode = r.editandoIds != null || (r.itens.isNotEmpty() && (edicaoCombo == null || edicaoCombo.nome.isNotBlank())),
            )
        }
    }
}

@Composable
private fun Topo(r: Revisao, foto: ImageBitmap?) {
    val forma = MaterialTheme.shapes.large
    Box(Modifier.fillMaxWidth().height(if (foto != null) 220.dp else 120.dp).clip(forma).cantosDeFoco()) {
        if (foto != null) {
            Image(foto, "Foto da refeição", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)), startY = 200f),
                ),
            )
        } else {
            Box(Modifier.fillMaxSize().background(LocalCoresExtras.current.degradeMarca))
        }
        if (!r.carregando) {
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                Text("${r.total.kcal.br()} kcal", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                Text(
                    "Proteína ${r.total.proteinaG.br()}g · Carbo ${r.total.carboidratoG.br()}g · Gordura ${r.total.gorduraG.br()}g",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
private fun Carregando() {
    val pulso = rememberInfiniteTransition(label = "pulso")
    val alfa by pulso.animateFloat(0.4f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "alfa")
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            androidx.compose.ui.res.painterResource(br.com.plateview.app.R.drawable.logo_plateview),
            contentDescription = null,
            modifier = Modifier.size(88.dp).clip(RoundedCornerShape(22.dp)).alpha(alfa),
        )
        Spacer(Modifier.height(12.dp))
        Text("Identificando os alimentos…", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Leva só alguns segundos",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth(0.6f).clip(CircleShape))
    }
}

/** A pessoa escreve o que é o prato (ex.: "pastel de maçã e canela") e a foto é analisada de novo com essa informação. */
@Composable
private fun CampoOQueE(onReanalisar: (String) -> Unit) {
    var texto by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    Column(Modifier.fillMaxWidth()) {
        androidx.compose.material3.OutlinedTextField(
            value = texto,
            onValueChange = { texto = it.take(120) },
            label = { Text("O que é isso? (opcional)") },
            placeholder = { Text("Ex.: pastel de maçã e canela") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        if (texto.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.Button(
                onClick = { onReanalisar(texto.trim()) },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Analisar de novo") }
        }
    }
}

@Composable
private fun Aviso(texto: String, erro: Boolean) {
    val fundo = if (erro) MaterialTheme.colorScheme.tertiaryContainer else LocalCoresExtras.current.fundoSuave
    val cor = if (erro) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(fundo).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (erro) "⚠️" else "💡", fontSize = 18.sp)
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = cor, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun SeletorRefeicao(atual: String, onEscolher: (String) -> Unit) {
    // Todas as refeições visíveis, quebrando linha (antes "Lanche" ficava cortado e escondia as outras).
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        REFEICOES.forEach { refeicao ->
            val sel = refeicao == atual
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .then(
                        if (sel) Modifier.background(LocalCoresExtras.current.degradeMarca)
                        else Modifier.background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)),
                    )
                    .clickable { onEscolher(refeicao) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(emojiDaRefeicao(refeicao), fontSize = 15.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    refeicao,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun CartaoItem(item: ItemRevisao, onGramas: (Double) -> Unit, onRemover: () -> Unit, onTrocar: () -> Unit) {
    val semAlimento = item.alimento == null
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(onClick = onTrocar)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.nome, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                        Icon(
                            Icons.Outlined.SwapHoriz, "Trocar alimento",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 6.dp).size(18.dp),
                        )
                    }
                    if (item.base.isNotBlank()) {
                        Text(
                            "📏 " + item.base,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    when {
                        semAlimento -> Selo("Escolha o alimento", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        item.confianca == "baixa" -> Selo("Confira a porção", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        else -> MacrosCompactos(item.nutrientes)
                    }
                }
                IconButton(onClick = onRemover, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, "Remover", tint = MaterialTheme.colorScheme.outline)
                }
            }
            Spacer(Modifier.height(12.dp))
            val unidade = item.alimento?.unidade ?: "g"
            // Medidas caseiras (ovo, fatia, colher...): quem não tem balança diz a quantidade e o app calcula o peso.
            val medidas = remember(item.alimento?.id) { item.alimento?.let { br.com.plateview.app.dados.medidasCaseiras(it) }.orEmpty() }
            var modo by androidx.compose.runtime.saveable.rememberSaveable(item.chave, item.alimento?.id) {
                mutableStateOf(medidaInicial(medidas, item.gramas))
            }
            val medida = medidas.getOrNull(modo)
            if (medidas.isNotEmpty()) {
                SeletorMedida(medidas, modo, unidade) { novo ->
                    modo = novo
                    medidas.getOrNull(novo)?.let { m ->
                        val q = maxOf(1.0, Math.round(item.gramas / m.gramas * 2) / 2.0)
                        onGramas(q * m.gramas)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (medida != null) {
                    SeletorUnidades(item.gramas / medida.gramas) { q -> onGramas(q * medida.gramas) }
                } else {
                    SeletorGramas(item.gramas, unidade, onGramas)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    if (semAlimento) "— kcal" else "${item.nutrientes.kcal.br()} kcal",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (medida != null) {
                val q = item.gramas / medida.gramas
                Text(
                    "${qtdTexto(q)} ${medida.rotulo(Math.round(q * 100) / 100.0)} ≈ ${item.gramas.br()} $unidade  (1 ${medida.singular} = ${medida.gramas.br()} $unidade)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** Abre já em medida caseira quando o peso é um número redondo dela (ex.: 100 g de ovo = 2 ovos). */
private fun medidaInicial(medidas: List<br.com.plateview.app.dados.Medida>, gramas: Double): Int =
    medidas.indexOfFirst { m ->
        val q = gramas / m.gramas
        q >= 0.5 && Math.abs(q * 2 - Math.round(q * 2)) < 0.05
    }

private fun qtdTexto(q: Double): String =
    if (Math.abs(q - Math.round(q)) < 0.01) Math.round(q).toString()
    else String.format(java.util.Locale("pt", "BR"), "%.1f", q)

/** Botões "Gramas | Ovo | ..." para escolher como informar a quantidade. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun SeletorMedida(
    medidas: List<br.com.plateview.app.dados.Medida>,
    modo: Int,
    unidade: String,
    onModo: (Int) -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChipMedida(if (unidade == "ml") "ml" else "Gramas", modo !in medidas.indices) { onModo(-1) }
        medidas.forEachIndexed { i, m ->
            ChipMedida(m.singular.replaceFirstChar { it.uppercase() }, modo == i) { onModo(i) }
        }
    }
}

@Composable
private fun ChipMedida(texto: String, selecionado: Boolean, onClick: () -> Unit) {
    Text(
        texto,
        style = MaterialTheme.typography.labelLarge,
        color = if (selecionado) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selecionado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

/** − [ 2 ] + em unidades da medida caseira; aceita meio (1,5) e dá para digitar. */
@Composable
private fun SeletorUnidades(quantidade: Double, mudar: (Double) -> Unit) {
    var texto by remember(quantidade) { mutableStateOf(qtdTexto(quantidade)) }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PassoGramas(Icons.Outlined.Remove, "Menos um") {
            mudar(if (quantidade > 1.0) Math.ceil(quantidade - 1.0) else maxOf(0.0, quantidade - 0.5))
        }
        BasicTextField(
            value = texto,
            onValueChange = { novo ->
                texto = novo.filter { it.isDigit() || it == ',' || it == '.' }.take(5)
                texto.replace(',', '.').toDoubleOrNull()?.let(mudar)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.width(56.dp),
        )
        PassoGramas(Icons.Outlined.Add, "Mais um") { mudar(Math.floor(quantidade) + 1.0) }
    }
}

/** − [ 150 g ] + ; passos de 10 g (50 ml nas bebidas), e dá para digitar. */
@Composable
private fun SeletorGramas(gramas: Double, unidade: String, mudar: (Double) -> Unit) {
    val passo = if (unidade == "ml") 50.0 else 10.0
    var texto by remember(gramas) { mutableStateOf(gramas.br().replace(".", "")) }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PassoGramas(Icons.Outlined.Remove, "Menos ${passo.toInt()} $unidade") { mudar((gramas - passo).coerceAtLeast(0.0)) }
        BasicTextField(
            value = texto,
            onValueChange = { novo ->
                texto = novo.filter(Char::isDigit).take(4)
                texto.toDoubleOrNull()?.let(mudar)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.width(48.dp),
        )
        Text(" $unidade", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PassoGramas(Icons.Outlined.Add, "Mais ${passo.toInt()} $unidade") { mudar(gramas + passo) }
    }
}

@Composable
private fun PassoGramas(icone: androidx.compose.ui.graphics.vector.ImageVector, descricao: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(4.dp).size(36.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icone, descricao, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun BotaoFotoMenor(icone: androidx.compose.ui.graphics.vector.ImageVector, texto: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icone, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        Spacer(Modifier.width(6.dp))
        Text(texto, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun BotaoAdicionar(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .border(1.5.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text("Adicionar alimento", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun BarraSalvar(
    r: Revisao,
    onSalvar: () -> Unit,
    modifier: Modifier = Modifier,
    texto: String = "Salvar no diário",
    pode: Boolean = r.itens.isNotEmpty(),
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${r.total.kcal.br()} kcal", style = MaterialTheme.typography.headlineSmall)
            }
            Box(
                Modifier.height(56.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (pode) LocalCoresExtras.current.degradeMarca else SolidColor(MaterialTheme.colorScheme.surfaceVariant))
                    .clickable(enabled = pode, onClick = onSalvar)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    texto,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (pode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

