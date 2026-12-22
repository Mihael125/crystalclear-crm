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
    primaryContainer = Color(0xFFDCEBFA),
    onPrimaryContainer = Color(0xFF0B3F6E),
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
    val neutroFondo: Color,
    val neutroTexto: Color,
    val acentoTexto: Color,
    /** Verde-azulado para compras e inventario. */
    val aguaFondo: Color,
    val aguaTexto: Color,
    /** Degradado de la franja de marca (encabezado de Hoy). */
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
    aguaFondo = Color(0xFFD5F1F7), aguaTexto = Color(0xFF0A5568),
    marcaInicio = Color(0xFF0A4F8C), marcaFin = Color(0xFF1A78BD),
    sobreMarca = Color.White,
    fondoLogo = Color.White,
    avatares = listOf(
        Color(0xFFDBEAFE) to Color(0xFF1E3A8A),
        Color(0xFFCFF4FC) to Color(0xFF155E75),
        Color(0xFFD1FAE5) to Color(0xFF065F46),
        Color(0xFFE0E7FF) to Color(0xFF3730A3),
        Color(0xFFE2E8F0) to Color(0xFF1E293B),
        Color(0xFFFEF3C7) to Color(0xFF92400E),
    ),
    oscuro = false,
)

private val EstadoOscuro = ColoresEstado(
    alertaFondo = Color(0xFF2A1A0E), alertaBorde = Color(0xFF5A3416), alertaTexto = Color(0xFFF8A867),
    alertaBoton = Color(0xFFB4551C), bienFondo = Color(0xFF0E2A1C), bienTexto = Color(0xFF7EE2A8),
    neutroFondo = Color(0xFF1E2630), neutroTexto = Color(0xFFCBD5E1), acentoTexto = AzulClaroTexto,
    aguaFondo = Color(0xFF0F3A4A), aguaTexto = Color(0xFF8FDDEE),
    marcaInicio = Color(0xFF0F2A44), marcaFin = Color(0xFF16466F),
    sobreMarca = Color.White,
    fondoLogo = Color.Black,
    avatares = listOf(
        Color(0xFF1E3A5F) to Color(0xFFBFDBFE),
        Color(0xFF0E3B47) to Color(0xFFA5F3FC),
        Color(0xFF0B3B30) to Color(0xFFA7F3D0),
        Color(0xFF2A2F5E) to Color(0xFFC7D2FE),
        Color(0xFF2A3340) to Color(0xFFE2E8F0),
        Color(0xFF3D2E0A) to Color(0xFFFDE68A),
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
    medium = RoundedCornerShape(16.dp),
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
