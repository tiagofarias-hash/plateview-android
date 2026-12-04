@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package br.com.plateview.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.dados.Objetivo
import br.com.plateview.app.dados.Perfil
import br.com.plateview.app.dados.Sexo
import br.com.plateview.app.dados.Treino

/**
 * Meta diária de calorias: calculada pelo perfil (Mifflin-St Jeor) ou digitada.
 * [perfilSalvo] preenche o formulário se a pessoa já calculou antes.
 */
@Composable
fun TelaMeta(
    metaAtual: Int,
    perfilSalvo: Perfil?,
    onUsarPerfil: (Perfil) -> Unit,
    onUsarManual: (Int) -> Unit,
    onFechar: () -> Unit,
    /** Primeira abertura do app: é a primeira tela, sem botão de voltar. */
    primeiraVez: Boolean = false,
) {
    var calcular by rememberSaveable { mutableStateOf(true) }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .windowInsetsPadding(WindowInsets.ime),
    ) {
        if (primeiraVez) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
                Text("Bem-vindo 👋", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Vamos começar pela sua meta", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Preencha seus dados e o app calcula quantas calorias você deve comer por dia. Se já tem uma meta (de nutricionista, por exemplo), é só digitar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        } else {
            Row(Modifier.padding(start = 8.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onFechar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") }
                Text("Meta diária", style = MaterialTheme.typography.headlineSmall)
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Opcoes(
                listOf("Calcular para mim", "Já tenho minha meta"),
                selecionado = if (calcular) 0 else 1,
                onEscolher = { calcular = it == 0 },
            )
            if (calcular) FormularioPerfil(perfilSalvo ?: Perfil(), onUsarPerfil)
            else FormularioManual(metaAtual, onUsarManual)
        }
    }
}

@Composable
private fun FormularioPerfil(inicial: Perfil, onUsar: (Perfil) -> Unit) {
    var sexo by rememberSaveable { mutableStateOf(inicial.sexo) }
    var idade by rememberSaveable { mutableStateOf(inicial.idade.toString()) }
    var peso by rememberSaveable { mutableStateOf(formatarPeso(inicial.pesoKg)) }
    var altura by rememberSaveable { mutableStateOf(inicial.alturaCm.toString()) }
    var treino by rememberSaveable { mutableStateOf(inicial.treino) }
    var objetivo by rememberSaveable { mutableStateOf(inicial.objetivo) }

    val perfil = Perfil(
        sexo = sexo,
        idade = idade.toIntOrNull() ?: 0,
        pesoKg = peso.replace(',', '.').toDoubleOrNull() ?: 0.0,
        alturaCm = altura.toIntOrNull() ?: 0,
        treino = treino,
        objetivo = objetivo,
    )

    Rotulo("Gênero")
    Opcoes(Sexo.entries.map { it.rotulo }, Sexo.entries.indexOf(sexo)) { sexo = Sexo.entries[it] }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Campo("Idade", idade, "anos", Modifier.weight(1f)) { idade = it.filter(Char::isDigit).take(3) }
        Campo("Peso", peso, "kg", Modifier.weight(1f), decimal = true) { peso = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5) }
        Campo("Altura", altura, "cm", Modifier.weight(1f)) { altura = it.filter(Char::isDigit).take(3) }
    }

    Rotulo("Você treina?")
    Opcoes(Treino.entries.map { it.rotulo + if (it == Treino.NAO) "" else "/sem" }, Treino.entries.indexOf(treino)) { treino = Treino.entries[it] }

    Rotulo("Objetivo")
    Opcoes(Objetivo.entries.map { it.rotulo }, Objetivo.entries.indexOf(objetivo)) { objetivo = Objetivo.entries[it] }

    if (perfil.valido) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Sua meta sugerida", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${perfil.metaKcal.br()} kcal", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ResultadoPequeno("${perfil.tmb.br()} kcal", "Gasto parado (em repouso)", Modifier.weight(1f))
                    ResultadoPequeno("${perfil.gastoTotal.br()} kcal", "Gasto total com treino", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Calculado pela equação de Mifflin-St Jeor. É uma estimativa: ajuste conforme seu resultado " +
                        "e, se tiver acompanhamento, siga a orientação do seu nutricionista.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        Text(
            "Confira os dados: idade de 14 a 100 anos, peso de 30 a 300 kg e altura de 120 a 230 cm.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
    BotaoCamera(
        onClick = { if (perfil.valido) onUsar(perfil) },
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        texto = "Usar esta meta",
        icone = false,
    )
}

@Composable
private fun FormularioManual(metaAtual: Int, onUsar: (Int) -> Unit) {
    var texto by rememberSaveable { mutableStateOf(metaAtual.toString()) }
    val valor = texto.toIntOrNull()
    Text(
        "Se você já tem uma meta (do nutricionista, por exemplo), digite aqui.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        value = texto,
        onValueChange = { texto = it.filter(Char::isDigit).take(4) },
        label = { Text("Calorias por dia") },
        suffix = { Text("kcal") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    BotaoCamera(
        onClick = { if (valor != null && valor in 800..6000) onUsar(valor) },
        modifier = Modifier.fillMaxWidth(),
        texto = "Salvar meta",
        icone = false,
    )
}

@Composable
private fun Rotulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Campo(
    rotulo: String,
    valor: String,
    unidade: String,
    modifier: Modifier,
    decimal: Boolean = false,
    onValor: (String) -> Unit,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onValor,
        label = { Text(rotulo) },
        suffix = { Text(unidade) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}

/** Fileira de opções (uma escolhida), com o degradê da marca na selecionada. */
@Composable
private fun Opcoes(rotulos: List<String>, selecionado: Int, onEscolher: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rotulos.forEachIndexed { i, rotulo ->
            val sel = i == selecionado
            Text(
                rotulo,
                style = MaterialTheme.typography.labelLarge,
                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .then(
                        if (sel) Modifier.background(LocalCoresExtras.current.degradeMarca)
                        else Modifier.background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)),
                    )
                    .clickable { onEscolher(i) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ResultadoPequeno(valor: String, rotulo: String, modifier: Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.medium).background(LocalCoresExtras.current.fundoSuave).padding(12.dp)) {
        Text(valor, style = MaterialTheme.typography.titleMedium)
        Text(rotulo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 14.sp)
    }
}

private fun formatarPeso(kg: Double) = if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString().replace('.', ',')
