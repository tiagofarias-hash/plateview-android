package br.app.pratocerto.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.app.pratocerto.AppViewModel
import br.app.pratocerto.Fotos
import br.app.pratocerto.REFEICOES
import br.app.pratocerto.Revisao
import br.app.pratocerto.dados.Alimento
import br.app.pratocerto.dados.ItemDiario
import br.app.pratocerto.dados.Nutrientes
import br.app.pratocerto.dados.Taco
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Para qual item a busca está aberta: null = fechada, -1 = adicionar novo, outro = trocar aquele item. */
private const val BUSCA_NOVO = -1L

@Composable
fun PratoCertoApp(vm: AppViewModel) {
    val revisao by vm.revisao.collectAsStateWithLifecycle()
    val taco by vm.taco.collectAsStateWithLifecycle()
    var busca by remember { mutableStateOf<Long?>(null) }

    val atual = revisao
    if (atual == null) {
        TelaDiario(vm, abrirBusca = { vm.iniciarManual(); busca = BUSCA_NOVO })
    } else {
        TelaRevisao(vm, atual, abrirBusca = { busca = it })
    }

    val alvo = busca
    if (alvo != null && taco != null) {
        DialogBusca(
            taco = taco!!,
            fechar = { busca = null },
            escolher = { alimento ->
                if (alvo == BUSCA_NOVO) vm.adicionar(alimento) else vm.trocar(alvo, alimento)
                busca = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TelaDiario(vm: AppViewModel, abrirBusca: () -> Unit) {
    val ctx = LocalContext.current
    val itens by vm.itensDoDia.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val dia by vm.dia.collectAsStateWithLifecycle()
    var editarMeta by remember { mutableStateOf(false) }
    var uriFoto by rememberSaveable { mutableStateOf<Uri?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = uriFoto
        if (ok && uri != null) vm.analisarFoto(ctx, uri)
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.analisarFoto(ctx, uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tituloDia(dia)) },
                navigationIcon = { IconButton(onClick = { vm.mudarDia(-1) }) { Icon(Icons.Default.ChevronLeft, "Dia anterior") } },
                actions = {
                    if (dia.isBefore(LocalDate.now())) {
                        IconButton(onClick = { vm.mudarDia(1) }) { Icon(Icons.Default.ChevronRight, "Próximo dia") }
                    }
                },
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { Fotos.novoArquivo(ctx).also { uriFoto = it; camera.launch(it) } },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.CameraAlt, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Foto do prato")
                }
                FilledTonalButton(onClick = {
                    galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Icon(Icons.Default.PhotoLibrary, "Escolher da galeria") }
                FilledTonalButton(onClick = abrirBusca) { Icon(Icons.Default.Search, "Buscar alimento") }
            }
        },
    ) { padding ->
        val total = itens.fold(Nutrientes()) { acc, i -> acc + i.nutrientes }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            item { CartaoResumo(total, meta, onClick = { editarMeta = true }) }
            if (itens.isEmpty()) {
                item {
                    Text(
                        "Nada registrado. Tire uma foto do prato ou busque um alimento.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }
            REFEICOES.forEach { refeicao ->
                val daRefeicao = itens.filter { it.refeicao == refeicao }
                if (daRefeicao.isNotEmpty()) {
                    item(key = refeicao) {
                        Text(
                            "$refeicao · ${daRefeicao.sumOf { it.kcal }.roundToInt()} kcal",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    items(daRefeicao, key = { it.id }) { LinhaDiario(it, apagar = { vm.apagar(it) }) }
                }
            }
        }
    }

    if (editarMeta) DialogMeta(meta, fechar = { editarMeta = false }, salvar = { vm.definirMeta(it); editarMeta = false })
}

@Composable
private fun CartaoResumo(total: Nutrientes, meta: Int, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            val restante = meta - total.kcal.roundToInt()
            Text("${total.kcal.roundToInt()} kcal", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                if (restante >= 0) "Faltam $restante de $meta kcal" else "${-restante} kcal acima da meta de $meta",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (total.kcal / meta).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Macros(total)
        }
    }
}

@Composable
private fun Macros(n: Nutrientes) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Macro("Proteína", n.proteinaG)
        Macro("Carboidrato", n.carboidratoG)
        Macro("Gordura", n.gorduraG)
        Macro("Fibra", n.fibraG)
    }
}

@Composable
private fun Macro(nome: String, gramas: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${gramas.roundToInt()} g", fontWeight = FontWeight.SemiBold)
        Text(nome, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LinhaDiario(item: ItemDiario, apagar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.nome, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${item.gramas.roundToInt()} g · ${item.kcal.roundToInt()} kcal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = apagar) { Icon(Icons.Default.Delete, "Apagar") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TelaRevisao(vm: AppViewModel, r: Revisao, abrirBusca: (Long) -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Confira o prato") }) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = vm::cancelarRevisao, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                Button(
                    onClick = vm::salvar,
                    enabled = !r.carregando && r.itens.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) { Text("Salvar") }
            }
        },
    ) { padding ->
        if (r.carregando) {
            Column(
                Modifier.padding(padding).fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("Analisando a foto…")
            }
            return@Scaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            r.erro?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            if (r.observacao.isNotBlank()) item { Text(r.observacao, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${r.total.kcal.roundToInt()} kcal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Macros(r.total)
                    }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    REFEICOES.forEach {
                        FilterChip(selected = r.refeicao == it, onClick = { vm.escolherRefeicao(it) }, label = { Text(it) })
                    }
                }
            }
            items(r.itens, key = { it.chave }) { item ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { abrirBusca(item.chave) }) {
                            Text(item.nome, fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    item.alimento == null -> "Toque para escolher o alimento na tabela"
                                    item.confianca == "baixa" -> "Confira: estimativa incerta · ${item.nutrientes.kcal.roundToInt()} kcal"
                                    else -> "${item.nutrientes.kcal.roundToInt()} kcal · toque para trocar"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.alimento == null || item.confianca == "baixa") MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        CampoGramas(item.gramas) { vm.mudarGramas(item.chave, it) }
                        IconButton(onClick = { vm.remover(item.chave) }) { Icon(Icons.Default.Delete, "Remover") }
                    }
                    HorizontalDivider(Modifier.padding(top = 8.dp))
                }
            }
            item {
                TextButton(onClick = { abrirBusca(BUSCA_NOVO) }) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Adicionar alimento")
                }
            }
            r.fotosRestantes?.let {
                item { Text("Fotos restantes hoje: $it", style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
}

@Composable
private fun CampoGramas(gramas: Double, mudar: (Double) -> Unit) {
    var texto by remember(gramas) { mutableStateOf(gramas.roundToInt().toString()) }
    OutlinedTextField(
        value = texto,
        onValueChange = { novo ->
            texto = novo.filter { it.isDigit() }.take(4)
            texto.toDoubleOrNull()?.let(mudar)
        },
        suffix = { Text("g") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.width(96.dp),
    )
}

@Composable
private fun DialogBusca(taco: Taco, fechar: () -> Unit, escolher: (Alimento) -> Unit) {
    var texto by remember { mutableStateOf("") }
    val resultados = remember(texto) { taco.buscar(texto) }
    Dialog(onDismissRequest = fechar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(Modifier.fillMaxWidth(0.95f).padding(vertical = 32.dp)) {
            Column(Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it },
                    placeholder = { Text("Ex.: feijão, frango, banana") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                    items(resultados, key = { it.id }) { a ->
                        Column(
                            Modifier.fillMaxWidth().clickable { escolher(a) }.padding(vertical = 10.dp),
                        ) {
                            Text(a.nome)
                            Text(
                                "${a.kcal?.roundToInt() ?: "?"} kcal em 100 g · ${a.categoria}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                TextButton(onClick = fechar, modifier = Modifier.align(Alignment.End)) { Text("Fechar") }
            }
        }
    }
}

@Composable
private fun DialogMeta(atual: Int, fechar: () -> Unit, salvar: (Int) -> Unit) {
    var texto by remember { mutableStateOf(atual.toString()) }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Meta diária de calorias") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it.filter(Char::isDigit).take(4) },
                suffix = { Text("kcal") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = { TextButton(onClick = { texto.toIntOrNull()?.let(salvar) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}

private val formatoDia = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", Locale.forLanguageTag("pt-BR"))

private fun tituloDia(d: LocalDate): String = when (d) {
    LocalDate.now() -> "Hoje"
    LocalDate.now().minusDays(1) -> "Ontem"
    else -> d.format(formatoDia)
}
