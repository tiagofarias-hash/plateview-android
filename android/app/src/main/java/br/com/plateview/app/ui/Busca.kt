package br.com.plateview.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import br.com.plateview.app.EstadoExterno
import br.com.plateview.app.api.ProdutoExterno
import kotlinx.coroutines.delay
import br.com.plateview.app.dados.Alimento
import br.com.plateview.app.dados.AlimentoFrequente
import br.com.plateview.app.dados.Combo
import br.com.plateview.app.dados.Nutrientes
import br.com.plateview.app.dados.Taco
import br.com.plateview.app.dados.porcao

private val SUGESTOES = listOf("Arroz", "Feijão", "Frango", "Ovo", "Banana", "Pão", "Café", "Salada")
private val REDES = listOf("McDonald's", "Burger King", "KFC", "Bob's", "Habib's", "Giraffas")

@Composable
fun TelaBusca(
    texto: String,
    onTexto: (String) -> Unit,
    resultados: List<Alimento>,
    onEscolher: (Alimento) -> Unit,
    onFechar: () -> Unit,
    focarAoAbrir: Boolean = true,
    taco: Taco? = null,
    maisUsados: List<AlimentoFrequente> = emptyList(),
    combos: List<Combo> = emptyList(),
    onEscolherUsado: (AlimentoFrequente) -> Unit = {},
    onEscolherCombo: (Combo) -> Unit = {},
    onApagarCombo: (Combo) -> Unit = {},
    onEditarCombo: (Combo) -> Unit = {},
    onCriarCombo: () -> Unit = {},
    onComboDosHabitos: () -> Unit = {},
    mostrarCombos: Boolean = true,
    externo: EstadoExterno = EstadoExterno(),
    onBuscarExterno: (String) -> Unit = {},
    onEscolherProduto: (ProdutoExterno) -> Unit = {},
    onLerCodigo: () -> Unit = {},
    onFotoRotulo: () -> Unit = {},
    onCriarAlimento: (ProdutoExterno) -> Unit = {},
    uso: Map<Int, Int> = emptyMap(),
    usoNaRefeicao: Map<Int, Int> = emptyMap(),
    refeicao: String = "",
    habitos: List<AlimentoFrequente> = emptyList(),
    onAdicionarHabitos: () -> Unit = {},
    ocupado: Boolean = false,
    aviso: String? = null,
    onDispensarAviso: () -> Unit = {},
    /** Nome do item que será substituído (quando a busca veio de tocar no nome de um alimento). */
    trocando: String? = null,
    /** Presente quando o aviso é um erro que a pessoa pode reportar. */
    onEnviarRelatorio: (() -> Unit)? = null,
) {
    val foco = remember { FocusRequester() }
    var criando by rememberSaveable { mutableStateOf(false) }
    if (criando) {
        DialogNovoAlimento(
            nomeInicial = texto.trim(),
            onCriar = { criando = false; onCriarAlimento(it) },
            onCancelar = { criando = false },
        )
    }
    if (focarAoAbrir) LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .windowInsetsPadding(WindowInsets.ime),
    ) {
        if (trocando != null) {
            Text(
                "Trocando \"$trocando\": o que você escolher aqui substitui esse alimento. Para somar, volte e toque em \"Adicionar alimento\".",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
            )
        }
        Row(Modifier.padding(start = 8.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onFechar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") }
            TextField(
                value = texto,
                onValueChange = onTexto,
                placeholder = { Text("Buscar alimento") },
                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.primary) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f).focusRequester(foco),
            )
        }
        // Os três atalhos sempre visíveis, lado a lado (antes a lista rolava e "Criar alimento" ficava escondido).
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AcaoBusca(Icons.Outlined.QrCodeScanner, "Código\nde barras", Modifier.weight(1f), onLerCodigo)
            AcaoBusca(Icons.Outlined.CameraAlt, "Foto da\ntabela", Modifier.weight(1f), onFotoRotulo)
            AcaoBusca(Icons.Outlined.EditNote, "Criar\nalimento", Modifier.weight(1f)) { criando = true }
        }
        if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        if (aviso != null) {
            Text(
                aviso,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .clickable(onClick = onDispensarAviso)
                    .padding(12.dp),
            )
            if (onEnviarRelatorio != null) {
                TextButton(onClick = onEnviarRelatorio, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Enviar relatório do erro") }
            }
        }
        if (texto.isBlank()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (habitos.size >= 2) {
                    item("habitos") { CartaoHabitos(refeicao, habitos, taco, onAdicionarHabitos, onComboDosHabitos) }
                }
                if (mostrarCombos) item { Secao("Seus combos", if (combos.isEmpty()) "Junte alimentos que você come juntos e coloque tudo com um toque" else "Toque para colocar tudo de uma vez") }
                items(combos, key = { "c${it.id}" }) { c -> LinhaCombo(c, taco, onEscolherCombo, onApagarCombo, onEditarCombo) }
                if (mostrarCombos) item("criarCombo") {
                    TextButton(onClick = onCriarCombo, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Criar combo")
                    }
                }
                if (maisUsados.isNotEmpty()) {
                    item { Secao("Mais usados", "Já com a quantidade que você costuma colocar") }
                    items(maisUsados, key = { "u${it.tacoId}" }) { u -> LinhaUsado(u, taco, onEscolherUsado) }
                }
                if (combos.isEmpty() && maisUsados.isEmpty()) {
                    item {
                        Column {
                            Secao("Sugestões", null)
                            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SUGESTOES.take(4).forEach { Sugestao(it) { onTexto(it) } }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SUGESTOES.drop(4).forEach { Sugestao(it) { onTexto(it) } }
                            }
                            Spacer(Modifier.height(16.dp))
                            Secao("Redes e lanchonetes", null)
                            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                REDES.take(3).forEach { Sugestao(it) { onTexto(it) } }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                REDES.drop(3).forEach { Sugestao(it) { onTexto(it) } }
                            }
                        }
                    }
                }
            }
            return@Column
        }
        val consulta = texto.trim()
        val consultado = externo.consulta == consulta
        // Primeiro a TACO; se ela não achou nada, procura sozinho em produtos de marca.
        LaunchedEffect(consulta, resultados.isEmpty()) {
            if (resultados.isEmpty() && consulta.length >= 3) {
                delay(600)
                onBuscarExterno(consulta)
            }
        }
        LazyColumn(Modifier.fillMaxSize().padding(top = 4.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(resultados, key = { it.id }) { a ->
                Row(
                    Modifier.fillMaxWidth().clickable { onEscolher(a) }.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(a.nomeExibido, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            a.categoria + (
                                usoNaRefeicao[a.id]?.let { " · ⭐ você usa no ${refeicao.lowercase()} ($it×)" }
                                    ?: uso[a.id]?.let { " · ⭐ você usa muito ($it×)" }
                                    ?: ""
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uso.containsKey(a.id) || usoNaRefeicao.containsKey(a.id)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Selo(
                        "${a.kcal?.br() ?: "?"} kcal/100 ${a.unidade}",
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                        Modifier.padding(start = 12.dp),
                    )
                }
            }
            if (resultados.isNotEmpty() && !consultado && consulta.length >= 3) {
                item("mais") {
                    TextButton(
                        onClick = { onBuscarExterno(consulta) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) { Text("Não é o que procura? Buscar em produtos de marca") }
                }
            }
            if (resultados.isEmpty() && !consultado && !externo.carregando) {
                item("vazio") {
                    Column(Modifier.fillMaxWidth().padding(top = 40.dp, start = 20.dp, end = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🔍", fontSize = 40.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Nada na tabela TACO para \"$texto\"", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (consulta.length >= 3) "Procurando em produtos de marca..." else "Tente uma palavra mais simples, como \"feijão\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (consultado || externo.carregando) {
                item("tituloExterno") {
                    Secao("Produtos de marca", "Open Food Facts: dados enviados por usuários. Confira com a embalagem.")
                }
                when {
                    externo.carregando -> item("carregando") {
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Buscando...", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    externo.erro != null -> item("erroExterno") {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            Text(
                                externo.erro,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = { onBuscarExterno(consulta) }) { Text("Tentar de novo") }
                        }
                    }
                    externo.produtos.isEmpty() -> item("nadaExterno") {
                        Text(
                            "Nenhum produto encontrado. Tente ler o código de barras, fotografar a tabela nutricional ou criar o alimento.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    else -> items(externo.produtos.size + 1, key = { "p$it" }) { i ->
                        if (i == 0) {
                            if (externo.nota != null) {
                                Text(
                                    externo.nota,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                                )
                            }
                            return@items
                        }
                        val p = externo.produtos[i - 1]
                        Row(
                            Modifier.fillMaxWidth().clickable { onEscolherProduto(p) }.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.titulo, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "P ${p.proteinaG.br()}g · C ${p.carboidratoG.br()}g · G ${p.gorduraG.br()}g" +
                                        (p.porcaoG?.let { " · porção ${it.br()} ${if (p.liquido || br.com.plateview.app.dados.ehLiquido(p.titulo, "")) "ml" else "g"}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Selo(
                                "${p.kcal.br()} kcal/100 ${if (p.liquido || br.com.plateview.app.dados.ehLiquido(p.titulo, "")) "ml" else "g"}",
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }
            }
            if (!externo.carregando && (consultado || resultados.isNotEmpty())) {
                item("criar") {
                    Row(
                        Modifier.padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { criando = true }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Text(
                                "Não achou? Criar \"$consulta\"",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                "Coloque as calorias da embalagem ou da receita e ele fica salvo para as próximas vezes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AcaoBusca(
    icone: androidx.compose.ui.graphics.vector.ImageVector,
    texto: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icone, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        Text(
            texto,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
            maxLines = 2,
        )
    }
}

/** Cadastro do próprio alimento, com os valores do rótulo por 100 g. */
@Composable
private fun DialogNovoAlimento(nomeInicial: String, onCriar: (ProdutoExterno) -> Unit, onCancelar: () -> Unit) {
    var nome by rememberSaveable { mutableStateOf(nomeInicial) }
    var kcal by rememberSaveable { mutableStateOf("") }
    var prot by rememberSaveable { mutableStateOf("") }
    var carb by rememberSaveable { mutableStateOf("") }
    var gord by rememberSaveable { mutableStateOf("") }
    var fibra by rememberSaveable { mutableStateOf("") }
    var porcao by rememberSaveable { mutableStateOf("100") }
    var liquido by rememberSaveable { mutableStateOf(false) }
    fun n(s: String) = s.trim().replace(',', '.').toDoubleOrNull()
    val valido = nome.isNotBlank() && n(kcal) != null
    val teclado = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Criar alimento") },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Use os valores da tabela nutricional por 100 g (ou por 100 ml, se for bebida).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome (ex.: Croissant do mercado)") }, singleLine = true)
                Row(
                    Modifier.fillMaxWidth().clickable { liquido = !liquido },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Checkbox(checked = liquido, onCheckedChange = { liquido = it })
                    Text("É uma bebida (medir em ml)")
                }
                OutlinedTextField(kcal, { kcal = it }, label = { Text("Calorias (kcal)") }, singleLine = true, keyboardOptions = teclado)
                OutlinedTextField(prot, { prot = it }, label = { Text("Proteína (g)") }, singleLine = true, keyboardOptions = teclado)
                OutlinedTextField(carb, { carb = it }, label = { Text("Carboidrato (g)") }, singleLine = true, keyboardOptions = teclado)
                OutlinedTextField(gord, { gord = it }, label = { Text("Gordura (g)") }, singleLine = true, keyboardOptions = teclado)
                OutlinedTextField(fibra, { fibra = it }, label = { Text("Fibra (g)") }, singleLine = true, keyboardOptions = teclado)
                OutlinedTextField(porcao, { porcao = it }, label = { Text(if (liquido) "Porção que você costuma tomar (ml)" else "Porção que você costuma comer (g)") }, singleLine = true, keyboardOptions = teclado)
            }
        },
        confirmButton = {
            TextButton(
                enabled = valido,
                onClick = {
                    onCriar(
                        ProdutoExterno(
                            nome = nome.trim(), kcal = n(kcal) ?: 0.0, proteinaG = n(prot) ?: 0.0,
                            carboidratoG = n(carb) ?: 0.0, gorduraG = n(gord) ?: 0.0, fibraG = n(fibra) ?: 0.0,
                            porcaoG = n(porcao), origem = "Criado por você", liquido = liquido,
                        ),
                    )
                },
            ) { Text("Salvar e usar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

/** "Seu café da manhã de sempre": o que a pessoa mais repete nesta refeição, para colocar de uma vez. */
@Composable
private fun CartaoHabitos(refeicao: String, habitos: List<AlimentoFrequente>, taco: Taco?, onAdicionar: () -> Unit, onSalvarCombo: () -> Unit) {
    val total = habitos.fold(Nutrientes()) { acc, h -> acc + (taco?.porId(h.tacoId)?.porcao(h.gramas) ?: Nutrientes()) }
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(LocalCoresExtras.current.fundoSuave)
            .clickable(onClick = onAdicionar)
            .padding(14.dp),
    ) {
        Text("✨ Seu ${refeicao.lowercase()} de sempre", style = MaterialTheme.typography.titleSmall)
        Text(
            habitos.joinToString(" + ") { h -> "${(taco?.porId(h.tacoId)?.nomeExibido ?: h.nome)} ${h.gramas.br()}${taco?.porId(h.tacoId)?.unidade ?: "g"}" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            "${total.kcal.br()} kcal · P ${total.proteinaG.br()}g · C ${total.carboidratoG.br()}g · G ${total.gorduraG.br()}g",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Toque para adicionar tudo",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onSalvarCombo) { Text("Salvar como combo") }
        }
    }
}

@Composable
private fun Secao(titulo: String, detalhe: String?) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        if (detalhe != null) {
            Text(detalhe, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LinhaUsado(u: AlimentoFrequente, taco: Taco?, onEscolher: (AlimentoFrequente) -> Unit) {
    val kcal = taco?.porId(u.tacoId)?.porcao(u.gramas)?.kcal
    Row(
        Modifier.fillMaxWidth().clickable { onEscolher(u) }.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(u.nome, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${u.gramas.br()} ${taco?.porId(u.tacoId)?.unidade ?: "g"}" + (kcal?.let { " · ${it.br()} kcal" } ?: "") + " · usado ${u.vezes}x",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.Outlined.Add, "Adicionar", tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun LinhaCombo(c: Combo, taco: Taco?, onEscolher: (Combo) -> Unit, onApagar: (Combo) -> Unit, onEditar: (Combo) -> Unit) {
    val itens = c.itens
    val total = itens.fold(Nutrientes()) { acc, i -> acc + (taco?.porId(i.tacoId)?.porcao(i.gramas) ?: Nutrientes()) }
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(LocalCoresExtras.current.fundoSuave)
            .clickable { onEscolher(c) }
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🥤", fontSize = 24.sp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(c.nome, style = MaterialTheme.typography.titleSmall)
            Text(
                itens.joinToString(" + ") { "${it.nome.substringBefore(",")} ${it.gramas.br()}${taco?.porId(it.tacoId)?.unidade ?: "g"}" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${total.kcal.br()} kcal · P ${total.proteinaG.br()}g · C ${total.carboidratoG.br()}g · G ${total.gorduraG.br()}g",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        IconButton(onClick = { onEditar(c) }) {
            Icon(Icons.Outlined.Edit, "Editar combo ${c.nome}", tint = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = { onApagar(c) }) {
            Icon(Icons.Outlined.DeleteOutline, "Apagar combo ${c.nome}", tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun Sugestao(texto: String, onClick: () -> Unit) {
    Text(
        texto,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
