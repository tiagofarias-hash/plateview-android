package br.com.plateview.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.dados.Celebracao
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Confete(val x: Float, val y0: Float, val raio: Float, val cor: Color, val balanco: Float)

/**
 * Tela de parabéns: aparece quando a pessoa ganha uma conquista ou sobe de nível.
 * Tem confete, o que foi conquistado, uma mensagem de motivação e o botão para voltar ao app.
 */
@Composable
fun TelaCelebracao(c: Celebracao, onContinuar: () -> Unit) {
    BackHandler(onBack = onContinuar)

    var apareceu by remember(c) { mutableStateOf(false) }
    LaunchedEffect(c) { apareceu = true }
    val escala by animateFloatAsState(
        if (apareceu) 1f else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "escala",
    )

    val cores = listOf(Paleta.Limao, Paleta.Manga, Paleta.Proteina, Paleta.Carboidrato, Paleta.Gordura, Color.White)
    val confetes = remember(c) {
        val r = Random(c.destaque.hashCode())
        List(46) { Confete(r.nextFloat(), r.nextFloat(), 4f + r.nextFloat() * 6f, cores[r.nextInt(cores.size)], 10f + r.nextFloat() * 24f) }
    }
    val tempo by rememberInfiniteTransition(label = "confete").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5000, easing = LinearEasing)),
        label = "tempo",
    )

    Box(Modifier.fillMaxSize().background(LocalCoresExtras.current.degradeMarca)) {
        Canvas(Modifier.fillMaxSize()) {
            confetes.forEach { p ->
                val progresso = (p.y0 + tempo) % 1f
                val x = p.x * size.width + sin(progresso * 2f * PI.toFloat() * 2f) * p.balanco
                drawCircle(p.cor.copy(alpha = 0.85f), p.raio, Offset(x, progresso * size.height))
            }
        }
        IconButton(
            onClick = onContinuar,
            modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBars).padding(8.dp),
        ) {
            Icon(Icons.Outlined.Close, "Fechar", tint = Color.White)
        }
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Parabéns! 🎉", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.size(150.dp).scale(escala).clip(CircleShape).background(Color.White.copy(alpha = 0.95f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(c.emoji, fontSize = 76.sp)
            }
            Spacer(Modifier.height(24.dp))
            Text(c.titulo, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
            Text(
                c.destaque,
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (c.detalhe.isNotBlank()) {
                Text(
                    c.detalhe,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                c.mensagem,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.18f)).padding(18.dp),
            )
            Spacer(Modifier.height(32.dp))
            Text(
                "Continuar",
                style = MaterialTheme.typography.titleMedium,
                color = Paleta.Verde,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White)
                    .clickable(onClick = onContinuar).padding(vertical = 16.dp),
            )
        }
    }
}
