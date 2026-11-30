package br.app.pratocerto.ui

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Plano { ANUAL, MENSAL }

/** Preços vêm do Google Play (já formatados na moeda do usuário). Valores padrão só para prévia. */
data class Precos(
    val anual: String = "R$ 69,90",
    val anualPorMes: String = "R$ 5,83",
    val mensal: String = "R$ 7,90",
    val descontoAnual: Int = 26,
)

/**
 * Tela de assinatura. Aparece:
 * - na primeira vez, oferecendo os 7 dias grátis ([testeDisponivel] = true);
 * - quando o teste ou a assinatura acaba e a pessoa tenta registrar uma refeição.
 * O histórico continua visível sem assinatura; só registrar novas refeições fica bloqueado.
 */
@Composable
fun TelaAssinatura(
    testeDisponivel: Boolean,
    precos: Precos,
    plano: Plano,
    processando: Boolean,
    erro: String?,
    onPlano: (Plano) -> Unit,
    onAssinar: () -> Unit,
    onRestaurar: () -> Unit,
    onFechar: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier.fillMaxWidth().height(300.dp)
                .clip(RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp))
                .background(LocalCoresExtras.current.degradeMarca),
        )
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onFechar) { Icon(Icons.Outlined.Close, "Agora não", tint = Color.White) }
            }
            Box(
                Modifier.size(96.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) { Text("🥗", fontSize = 52.sp) }
            Spacer(Modifier.height(16.dp))
            Text(
                if (testeDisponivel) "Coma bem sem contar no chute" else "Seu período grátis acabou",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (testeDisponivel) "Experimente tudo por 7 dias, de graça."
                else "Assine para continuar registrando suas refeições. Seu histórico está guardado.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))

            Column(
                Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Beneficio("📸", "Fotos ilimitadas", "Fotografe quantas refeições quiser")
                Beneficio("🇧🇷", "Comida brasileira de verdade", "Nutrientes da tabela TACO, do arroz com feijão à tapioca")
                Beneficio("📊", "Diário e metas", "Calorias, proteína, carboidrato, gordura e fibra")
                Beneficio("🚫", "Zero anúncios", "Nem agora, nem depois")
            }
            Spacer(Modifier.height(20.dp))

            CartaoPlano(
                titulo = "Anual",
                preco = "${precos.anual}/ano",
                detalhe = "Só ${precos.anualPorMes} por mês",
                selo = "Economize ${precos.descontoAnual}%",
                selecionado = plano == Plano.ANUAL,
                onClick = { onPlano(Plano.ANUAL) },
            )
            Spacer(Modifier.height(10.dp))
            CartaoPlano(
                titulo = "Mensal",
                preco = "${precos.mensal}/mês",
                detalhe = "Flexível, cancele quando quiser",
                selo = null,
                selecionado = plano == Plano.MENSAL,
                onClick = { onPlano(Plano.MENSAL) },
            )

            erro?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(20.dp))
            BotaoCamera(
                onClick = { if (!processando) onAssinar() },
                modifier = Modifier.fillMaxWidth(),
                texto = when {
                    processando -> "Abrindo o Google Play…"
                    testeDisponivel -> "Começar 7 dias grátis"
                    else -> "Assinar agora"
                },
                icone = false,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (testeDisponivel) "Nada é cobrado hoje. Depois do teste, ${if (plano == Plano.ANUAL) precos.anual + " por ano" else precos.mensal + " por mês"}. Cancele quando quiser na Play Store."
                else "Cobrança pelo Google Play. Cancele quando quiser na Play Store.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(Modifier.padding(vertical = 8.dp)) {
                TextButton(onClick = onRestaurar) { Text("Já assinei") }
                TextButton(onClick = onFechar) { Text("Agora não") }
            }
        }
    }
}

@Composable
private fun Beneficio(emoji: String, titulo: String, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconeEmoji(emoji, LocalCoresExtras.current.fundoSuave, 44.dp)
        Column(Modifier.padding(start = 14.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CartaoPlano(
    titulo: String,
    preco: String,
    detalhe: String,
    selo: String?,
    selecionado: Boolean,
    onClick: () -> Unit,
) {
    val cor = if (selecionado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box {
        Row(
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(if (selecionado) LocalCoresExtras.current.fundoSuave else MaterialTheme.colorScheme.surface)
                .border(if (selecionado) 2.dp else 1.dp, cor, MaterialTheme.shapes.medium)
                .clickable(onClick = onClick)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(24.dp).clip(CircleShape)
                    .then(
                        if (selecionado) Modifier.background(MaterialTheme.colorScheme.primary)
                        else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selecionado) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(detalhe, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(preco, style = MaterialTheme.typography.titleSmall)
        }
        if (selo != null) {
            Selo(
                selo, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary,
                Modifier.align(Alignment.TopEnd).offset(x = (-16).dp, y = (-10).dp),
            )
        }
    }
}
