package com.crystalclear.crm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Colores de CrystalClear, tomados del azul de la gota.
private val Azul = Color(0xFF0B5FA5)
private val AzulOscuro = Color(0xFF1E5C9E)
private val AzulClaroTexto = Color(0xFF6CB4F0)

private val Claro = lightColorScheme(
    primary = Azul,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6F0FA),
    onPrimaryContainer = Color(0xFF0B4A80),
    inversePrimary = AzulClaroTexto,
    secondary = Color(0xFF0E7490),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F1F7),
    onSecondaryContainer = Color(0xFF0A4A5C),
    tertiary = Color(0xFF1C64B0),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDEAFB),
    onTertiaryContainer = Color(0xFF103E70),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F6),
    onSurfaceVariant = Color(0xFF475569),
    surfaceTint = Azul,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFEAF0F6),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = Color(0xFF8A99AD),
    outlineVariant = Color(0xFFE2E8F0),
)

private val Oscuro = darkColorScheme(
    primary = AzulOscuro,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0F2A44),
    onPrimaryContainer = Color(0xFF8EC5F5),
    inversePrimary = Azul,
    secondary = Color(0xFF6CC9DE),
    onSecondary = Color(0xFF00343F),
    secondaryContainer = Color(0xFF0F3A4A),
    onSecondaryContainer = Color(0xFFB5ECF8),
    tertiary = AzulClaroTexto,
    onTertiary = Color(0xFF00315A),
    tertiaryContainer = Color(0xFF123B5E),
    onTertiaryContainer = Color(0xFFCDE4FA),
    background = Color.Black,
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF12161C),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E2630),
    onSurfaceVariant = Color(0xFFA7B1BE),
    surfaceTint = AzulClaroTexto,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0E12),
    surfaceContainer = Color(0xFF12161C),
    surfaceContainerHigh = Color(0xFF1A2028),
    surfaceContainerHighest = Color(0xFF232A33),
    outline = Color(0xFF5B6878),
    outlineVariant = Color(0xFF232A33),
)

/** Colores extra para estados (atrasado, vendido, etc.) y detalles visuales de la marca. */
@Immutable
data class ColoresEstado(
    val alertaFondo: Color,
    val alertaBorde: Color,
    val alertaTexto: Color,
    val alertaBoton: Color,
    val bienFondo: Color,
    val bienTexto: Color,
    /** Verde firme para botones con texto blanco (vendido, recibido, instalado). */
    val verdeFirme: Color,
    /** Ámbar firme para botones con texto blanco (atrasado, borrar). */
    val alertaFirme: Color,
    val neutroFondo: Color,
    val neutroTexto: Color,
    val acentoTexto: Color,
    /** Verde-azulado para compras e inventario. */
    val aguaFondo: Color,
    val aguaTexto: Color,
    /** Facetas de la gota (FondoCristal). Sobre hondo, medio y agua se lee texto blanco. */
    val cristalHondo: Color,
    val cristalMedio: Color,
    /** Acento de agua para barras y trazos. Con texto blanco encima no alcanza el contraste. */
    val cristalClaro: Color,
    /** El tono de agua más claro que todavía deja leer texto blanco encima. */
    val cristalAgua: Color,
    val sombra: Color,
    /** Degradado de la franja de marca. */
    val marcaInicio: Color,
    val marcaFin: Color,
    /** Texto sobre la franja de marca. */
    val sobreMarca: Color,
    /** Fondo del cuadrito donde va la gota (blanco en claro, negro puro en oscuro). */
    val fondoLogo: Color,
    /** Pares (fondo, texto) para los avatares de iniciales. */
    val avatares: List<Pair<Color, Color>>,
    val oscuro: Boolean,
)

private val EstadoClaro = ColoresEstado(
    alertaFondo = Color(0xFFFFF4E5), alertaBorde = Color(0xFFF5D3A6), alertaTexto = Color(0xFF9A3412),
    alertaBoton = Color(0xFF9A3412), bienFondo = Color(0xFFE3F5EC), bienTexto = Color(0xFF166534),
    neutroFondo = Color(0xFFEEF2F6), neutroTexto = Color(0xFF334155), acentoTexto = Azul,
    verdeFirme = Color(0xFF166534), alertaFirme = Color(0xFF9A3412),
    aguaFondo = Color(0xFFE0F4F6), aguaTexto = Color(0xFF0E6E78),
    cristalHondo = Color(0xFF083B70), cristalMedio = Color(0xFF0B5FA5),
    cristalClaro = Color(0xFF2FA6CF), cristalAgua = Color(0xFF0C6C88),
    sombra = Color(0xFF0B2B4A),
    marcaInicio = Color(0xFF083B70), marcaFin = Color(0xFF0B5FA5),
    sobreMarca = Color.White,
    fondoLogo = Color.White,
    avatares = listOf(
        Color(0xFFDCEBFA) to Color(0xFF0B4A80),
        Color(0xFFDDF3F1) to Color(0xFF0E6E62),
        Color(0xFFFCE8D8) to Color(0xFF9A4A12),
        Color(0xFFEDE4FB) to Color(0xFF5B3A9A),
        Color(0xFFFBE3EA) to Color(0xFF9B2C4E),
        Color(0xFFE6EEDC) to Color(0xFF3F6212),
    ),
    oscuro = false,
)

private val EstadoOscuro = ColoresEstado(
    alertaFondo = Color(0xFF2A1A0E), alertaBorde = Color(0xFF5A3416), alertaTexto = Color(0xFFF8A867),
    alertaBoton = Color(0xFFB4551C), bienFondo = Color(0xFF0E2A1C), bienTexto = Color(0xFF7EE2A8),
    neutroFondo = Color(0xFF1E2630), neutroTexto = Color(0xFFCBD5E1), acentoTexto = AzulClaroTexto,
    verdeFirme = Color(0xFF1F7A45), alertaFirme = Color(0xFFB4551C),
    aguaFondo = Color(0xFF0B2A2E), aguaTexto = Color(0xFF7FD6DE),
    cristalHondo = Color(0xFF0A1E38), cristalMedio = Color(0xFF10406F),
    cristalClaro = Color(0xFF2A8FB0), cristalAgua = Color(0xFF134F63),
    sombra = Color.Black,
    marcaInicio = Color(0xFF0A1E38), marcaFin = Color(0xFF10406F),
    sobreMarca = Color.White,
    fondoLogo = Color.Black,
    avatares = listOf(
        Color(0xFF12324F) to Color(0xFF9CCBF5),
        Color(0xFF0E2E2B) to Color(0xFF86D9CC),
        Color(0xFF3A2412) to Color(0xFFF4B27F),
        Color(0xFF2A2140) to Color(0xFFC5B0F2),
        Color(0xFF3B1A24) to Color(0xFFF2A5BB),
        Color(0xFF24301A) to Color(0xFFB5D58B),
    ),
    oscuro = true,
)

val LocalColoresEstado = staticCompositionLocalOf { EstadoClaro }

/** Jerarquía de texto de la app (fuente del sistema). */
private val Tipografia = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.15.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
)

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CrystalClearTema(oscuro: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalColoresEstado provides if (oscuro) EstadoOscuro else EstadoClaro,
    ) {
        MaterialTheme(
            colorScheme = if (oscuro) Oscuro else Claro,
            typography = Tipografia,
            shapes = Formas,
            content = content,
        )
    }
}
