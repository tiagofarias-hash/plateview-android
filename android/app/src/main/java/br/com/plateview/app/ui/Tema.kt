package br.com.plateview.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.plateview.app.R

/*
 * Identidade visual do PlateView
 * - Verde folha vibrante (#12A150 / #34D17A no escuro): saúde, frescor.
 * - Degradê verde → verde-limão nos elementos de destaque (anel de calorias, botão da câmera).
 * - Laranja manga (#FF7A2F) como acento quente: chama atenção para "confira" e excesso de calorias.
 * - Cores fixas por macro, usadas em todas as telas.
 */

object Paleta {
    val Verde = Color(0xFF12A150)
    val Floresta = Color(0xFF0D5933)
    val FlorestaEscura = Color(0xFF05301A)
    val FlorestaMedia = Color(0xFF0F7A44)
    val VerdeClaro = Color(0xFF34D17A)
    val VerdeEscuro = Color(0xFF00391C)
    val Limao = Color(0xFF9BE15D)
    val Manga = Color(0xFFFF7A2F)
    val MangaClaro = Color(0xFFFF9F5A)

    val Proteina = Color(0xFFFF5C7A)
    val Carboidrato = Color(0xFFFFB020)
    val Gordura = Color(0xFF8B7CF6)
    val Fibra = Color(0xFF22B573)
}

@Immutable
data class CoresExtras(
    val degradeMarca: Brush,
    val degradeAlerta: Brush,
    val fundoSuave: Color,
)

val LocalCoresExtras = staticCompositionLocalOf {
    CoresExtras(
        degradeMarca = Brush.linearGradient(listOf(Paleta.Verde, Paleta.Limao)),
        degradeAlerta = Brush.linearGradient(listOf(Paleta.Manga, Paleta.MangaClaro)),
        fundoSuave = Color(0xFFE6F6EC),
    )
}

private val Claro = lightColorScheme(
    primary = Paleta.Floresta,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F1BE),
    onPrimaryContainer = Paleta.FlorestaEscura,
    secondary = Color(0xFF3F6B53),
    secondaryContainer = Color(0xFFDDEFE3),
    onSecondaryContainer = Color(0xFF0F2A1B),
    tertiary = Paleta.Manga,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3D1),
    onTertiaryContainer = Color(0xFF5A2300),
    background = Color(0xFFF4FAF6),
    onBackground = Color(0xFF14201A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14201A),
    surfaceVariant = Color(0xFFE6F2EB),
    onSurfaceVariant = Color(0xFF5B6B62),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEFF7F2),
    outline = Color(0xFFC4D6CB),
    outlineVariant = Color(0xFFDCE9E1),
    error = Color(0xFFE5484D),
)

private val Escuro = darkColorScheme(
    primary = Paleta.Limao,
    onPrimary = Paleta.FlorestaEscura,
    primaryContainer = Color(0xFF0D5933),
    onPrimaryContainer = Color(0xFFD6F1BE),
    secondary = Color(0xFFA8CFB6),
    secondaryContainer = Color(0xFF26382E),
    onSecondaryContainer = Color(0xFFDDEFE3),
    tertiary = Paleta.MangaClaro,
    onTertiary = Color(0xFF4A1C00),
    tertiaryContainer = Color(0xFF6B2E08),
    onTertiaryContainer = Color(0xFFFFE3D1),
    background = Color(0xFF0E1512),
    onBackground = Color(0xFFE4EEE8),
    surface = Color(0xFF16201B),
    onSurface = Color(0xFFE4EEE8),
    surfaceVariant = Color(0xFF1F2B25),
    onSurfaceVariant = Color(0xFF9DB0A5),
    surfaceContainer = Color(0xFF16201B),
    surfaceContainerHigh = Color(0xFF1F2B25),
    outline = Color(0xFF3A4A41),
    outlineVariant = Color(0xFF2A3730),
    error = Color(0xFFFF6B6F),
)

val Jakarta = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

private fun TextStyle.j(peso: FontWeight? = null) = copy(fontFamily = Jakarta, fontWeight = peso ?: fontWeight)

private val Tipos = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.j(FontWeight.ExtraBold),
        displayMedium = t.displayMedium.j(FontWeight.ExtraBold),
        displaySmall = t.displaySmall.j(FontWeight.ExtraBold),
        headlineLarge = t.headlineLarge.j(FontWeight.ExtraBold),
        headlineMedium = t.headlineMedium.j(FontWeight.Bold),
        headlineSmall = t.headlineSmall.j(FontWeight.Bold),
        titleLarge = t.titleLarge.j(FontWeight.Bold),
        titleMedium = t.titleMedium.j(FontWeight.Bold),
        titleSmall = t.titleSmall.j(FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.j(),
        bodyMedium = t.bodyMedium.j(),
        bodySmall = t.bodySmall.j(),
        labelLarge = t.labelLarge.j(FontWeight.Bold).copy(fontSize = 15.sp),
        labelMedium = t.labelMedium.j(FontWeight.SemiBold),
        labelSmall = t.labelSmall.j(FontWeight.SemiBold),
    )
}

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun TemaPlateView(escuro: Boolean = isSystemInDarkTheme(), conteudo: @Composable () -> Unit) {
    val extras = CoresExtras(
        degradeMarca = Brush.linearGradient(listOf(Paleta.FlorestaEscura.takeIf { escuro } ?: Paleta.Floresta, if (escuro) Paleta.Floresta else Paleta.FlorestaMedia)),
        degradeAlerta = Brush.linearGradient(listOf(Paleta.Manga, Paleta.MangaClaro)),
        fundoSuave = if (escuro) Color(0xFF15261D) else Color(0xFFE6F6EC),
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalCoresExtras provides extras) {
        val cores = if (escuro) Escuro else Claro
        MaterialTheme(colorScheme = cores, typography = Tipos, shapes = Formas) {
            // Texto sem cor explícita usa a cor de texto do tema (senão fica preto no modo escuro).
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides cores.onBackground,
                content = conteudo,
            )
        }
    }
}
