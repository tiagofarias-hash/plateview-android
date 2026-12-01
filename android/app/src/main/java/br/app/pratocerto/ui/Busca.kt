package br.app.pratocerto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import br.app.pratocerto.dados.Alimento
import br.app.pratocerto.dados.AlimentoFrequente
import br.app.pratocerto.dados.Combo
import br.app.pratocerto.dados.Nutrientes
import br.app.pratocerto.dados.Taco
import br.app.pratocerto.dados.porcao

private val SUGESTOES = listOf("Arroz", "Feijão", "Frango", "Ovo", "Banana", "Pão", "Café", "Salada")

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
) {
    val foco = remember { FocusRequester() }
    if (focarAoAbrir) LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .windowInsetsPadding(WindowInsets.ime),
    ) {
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
        if (texto.isBlank()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (combos.isNotEmpty()) {
                    item { Secao("Seus combos", "Toque para colocar tudo de uma vez") }
                    items(combos, key = { "c${it.id}" }) { c -> LinhaCombo(c, taco, onEscolherCombo, onApagarCombo) }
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
                        }
                    }
                } else if (combos.isEmpty()) {
                    item {
                        Text(
                            "💡 Dica: monte uma refeição e toque em \"Salvar como combo\" para guardar combinações como whey + banana + creatina.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        )
                    }
                }
            }
            return@Column
        }
        if (resultados.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🔍", fontSize = 40.sp)
                Spacer(Modifier.height(8.dp))
                Text("Nada encontrado para \"$texto\"", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tente uma palavra mais simples, como \"feijão\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize().padding(top = 12.dp)) {
            items(resultados, key = { it.id }) { a ->
                Row(
                    Modifier.fillMaxWidth().clickable { onEscolher(a) }.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(a.nome, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            a.categoria,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Selo(
                        "${a.kcal?.br() ?: "?"} kcal/100g",
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                        Modifier.padding(start = 12.dp),
                    )
                }
            }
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
                "${u.gramas.br()} g" + (kcal?.let { " · ${it.br()} kcal" } ?: "") + " · usado ${u.vezes}x",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.Outlined.Add, "Adicionar", tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun LinhaCombo(c: Combo, taco: Taco?, onEscolher: (Combo) -> Unit, onApagar: (Combo) -> Unit) {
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
                itens.joinToString(" + ") { "${it.nome.substringBefore(",")} ${it.gramas.br()}g" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${total.kcal.br()} kcal · P ${total.proteinaG.br()}g · C ${total.carboidratoG.br()}g · G ${total.gorduraG.br()}g",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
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
