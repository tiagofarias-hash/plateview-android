package br.com.plateview.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val AzulAgua = Color(0xFF3FA7D6)

/** Cartão de água do dia: progresso e botões rápidos de copo, garrafa e garrafão. */
@Composable
fun CartaoAgua(
    ml: Int,
    metaMl: Int,
    onAdicionar: (Int) -> Unit,
    onDesfazer: () -> Unit,
) {
    val batida = ml >= metaMl
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("💧", fontSize = 26.sp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Água", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (batida) "Meta batida! 🎉" else "Faltam ${(metaMl - ml).br()} ml",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (batida) Paleta.Verde else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("${ml.br()} ", style = MaterialTheme.typography.titleLarge)
                Text("/ ${metaMl.br()} ml", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            BarraProgresso(ml.toFloat() / metaMl, if (batida) Paleta.Verde else AzulAgua, altura = 10.dp)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                BotaoAgua("🥛", "+200 ml", "Copo", Modifier.weight(1f)) { onAdicionar(200) }
                BotaoAgua("🥤", "+300 ml", "Copo grande", Modifier.weight(1f)) { onAdicionar(300) }
                BotaoAgua("🍶", "+500 ml", "Garrafa", Modifier.weight(1f)) { onAdicionar(500) }
                Column(
                    Modifier.clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = ml > 0, onClick = onDesfazer)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Undo, "Desfazer último",
                        tint = if (ml > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Text("Desfazer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun BotaoAgua(emoji: String, valor: String, rotulo: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(MaterialTheme.shapes.medium)
            .background(AzulAgua.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 20.sp)
        Text(valor, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        Text(rotulo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
