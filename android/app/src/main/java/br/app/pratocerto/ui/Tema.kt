package br.app.pratocerto.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Verde = Color(0xFF2E7D4F)
private val VerdeClaro = Color(0xFF7FD3A1)
private val Laranja = Color(0xFFE07A2E)

@Composable
fun TemaPratoCerto(conteudo: @Composable () -> Unit) {
    val escuro = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val cores = when {
        Build.VERSION.SDK_INT >= 31 -> if (escuro) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        escuro -> darkColorScheme(primary = VerdeClaro, secondary = Laranja)
        else -> lightColorScheme(primary = Verde, secondary = Laranja)
    }
    MaterialTheme(colorScheme = cores, content = conteudo)
}
