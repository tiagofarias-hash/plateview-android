package br.app.pratocerto.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.app.pratocerto.AppViewModel
import br.app.pratocerto.Fotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Para qual item a busca está aberta: null = fechada, -1 = adicionar novo, outro = trocar aquele item. */
private const val BUSCA_NOVO = -1L

@Composable
fun PratoCertoApp(vm: AppViewModel) {
    val ctx = LocalContext.current
    val revisao by vm.revisao.collectAsStateWithLifecycle()
    val taco by vm.taco.collectAsStateWithLifecycle()
    val itens by vm.itensDoDia.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val dia by vm.dia.collectAsStateWithLifecycle()

    var busca by remember { mutableStateOf<Long?>(null) }
    var textoBusca by remember { mutableStateOf("") }
    var editarMeta by remember { mutableStateOf(false) }
    var uriFoto by rememberSaveable { mutableStateOf<Uri?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = uriFoto
        if (ok && uri != null) vm.analisarFoto(ctx, uri)
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.analisarFoto(ctx, uri)
    }

    val alvoBusca = busca
    val tabela = taco
    if (alvoBusca != null && tabela != null) {
        BackHandler { busca = null }
        TelaBusca(
            texto = textoBusca,
            onTexto = { textoBusca = it },
            resultados = remember(textoBusca, tabela) { tabela.buscar(textoBusca) },
            onEscolher = { alimento ->
                if (alvoBusca == BUSCA_NOVO) vm.adicionar(alimento) else vm.trocar(alvoBusca, alimento)
                busca = null
                textoBusca = ""
            },
            onFechar = { busca = null },
        )
        return
    }

    val r = revisao
    if (r != null) {
        BackHandler { vm.cancelarRevisao() }
        val foto by produceState<ImageBitmap?>(null, r.foto) {
            value = r.foto?.let { uri ->
                withContext(Dispatchers.IO) { runCatching { Fotos.carregar(ctx, uri, 900).asImageBitmap() }.getOrNull() }
            }
        }
        TelaRevisao(
            r = r,
            foto = foto,
            onCancelar = vm::cancelarRevisao,
            onSalvar = vm::salvar,
            onRefeicao = vm::escolherRefeicao,
            onGramas = vm::mudarGramas,
            onRemover = vm::remover,
            onTrocar = { busca = it },
            onAdicionar = { busca = BUSCA_NOVO },
        )
        return
    }

    TelaDiario(
        dia = dia,
        hoje = LocalDate.now(),
        itens = itens,
        meta = meta,
        onDiaAnterior = { vm.mudarDia(-1) },
        onProximoDia = { vm.mudarDia(1) },
        onEditarMeta = { editarMeta = true },
        onApagar = vm::apagar,
        onCamera = { Fotos.novoArquivo(ctx).also { uriFoto = it; camera.launch(it) } },
        onGaleria = { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onBuscar = { vm.iniciarManual(); busca = BUSCA_NOVO },
    )

    if (editarMeta) {
        var texto by remember { mutableStateOf(meta.toString()) }
        AlertDialog(
            onDismissRequest = { editarMeta = false },
            title = { Text("Meta diária de calorias") },
            text = {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it.filter(Char::isDigit).take(4) },
                    suffix = { Text("kcal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(onClick = { texto.toIntOrNull()?.let(vm::definirMeta); editarMeta = false }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editarMeta = false }) { Text("Cancelar") } },
        )
    }
}
