package com.crystalclear.crm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.EstadoCliente
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import kotlin.math.sqrt

// Lenguaje visual "Cristal": las facetas de la gota del logo.

/** Con letra muy grande, lo que iba lado a lado se acomoda uno sobre otro. */
@Composable
fun letraGrande(): Boolean = LocalDensity.current.fontScale > 1.3f

/** Sombra suave con el azul de la marca. En oscuro no se dibuja: ahí separa un borde fino. */
@Composable
fun Modifier.sombraSuave(forma: Shape, altura: Dp = 3.dp, color: Color = LocalColoresEstado.current.sombra): Modifier =
    if (LocalColoresEstado.current.oscuro) this
    else this.shadow(altura, forma, clip = false, ambientColor = color, spotColor = color)

private class Faceta(val camino: Path, val sombra: Color, val luz: Float)

/**
 * Fondo de facetas: siempre sale el mismo dibujo para la misma semilla (el mismo del iPhone).
 * El texto blanco se lee en todo el fondo. [brillo] (0 a 1) enciende las facetas de la esquina
 * de arriba a la derecha, como luz que entra: ahí no va texto.
 */
@Composable
fun FondoCristal(
    modifier: Modifier = Modifier,
    semilla: Long = 7,
    columnas: Int = 6,
    filas: Int = 3,
    brillo: Float = 0f,
) {
    val c = LocalColoresEstado.current
    val agua = if (c.oscuro) Color(0xFF9FD9EA) else Color(0xFFC4F1FA)
    Spacer(
        modifier
            .clipToBounds()
            .drawWithCache {
                val facetas = facetas(size, semilla, columnas, filas, brillo)
                val fondo = Brush.linearGradient(listOf(c.cristalHondo, c.cristalMedio, c.cristalAgua))
                val canto = Stroke(width = 0.5.dp.toPx())
                val orilla = Color.White.copy(alpha = 0.05f)
                onDrawBehind {
                    drawRect(fondo)
                    facetas.forEach { f ->
                        drawPath(f.camino, f.sombra)
                        if (f.luz > 0f) drawPath(f.camino, agua.copy(alpha = f.luz.coerceAtMost(1f)))
                        drawPath(f.camino, orilla, style = canto)
                    }
                }
            },
    )
}

private fun facetas(tam: Size, semilla: Long, columnas: Int, filas: Int, brillo: Float): List<Faceta> {
    if (tam.width <= 0f || tam.height <= 0f || columnas < 1 || filas < 1) return emptyList()
    var azar: ULong = (semilla.toULong() * 0x9E3779B97F4A7C15uL) or 1uL
    fun siguiente(): Float {
        azar = azar xor (azar shl 13)
        azar = azar xor (azar shr 7)
        azar = azar xor (azar shl 17)
        return (azar % 1000uL).toInt() / 1000f
    }
    val dx = tam.width / columnas
    val dy = tam.height / filas
    val puntos = List(filas + 1) { f ->
        List(columnas + 1) { col ->
            // Los puntos de la orilla se mueven solo a lo largo de ella, para no dejar huecos.
            val jx = if (col == 0 || col == columnas) 0f else (siguiente() - 0.5f) * dx * 0.8f
            val jy = if (f == 0 || f == filas) 0f else (siguiente() - 0.5f) * dy * 0.8f
            Offset(col * dx + jx, f * dy + jy)
        }
    }
    val salida = mutableListOf<Faceta>()
    for (f in 0 until filas) {
        for (col in 0 until columnas) {
            val a = puntos[f][col]
            val b = puntos[f][col + 1]
            val d = puntos[f + 1][col]
            val e = puntos[f + 1][col + 1]
            // La diagonal cambia de lado: así no se ve como una cuadrícula.
            val triangulos = if (siguiente() > 0.5f) listOf(listOf(a, b, d), listOf(b, e, d))
            else listOf(listOf(a, b, e), listOf(a, e, d))
            triangulos.forEach { t ->
                val camino = Path().apply {
                    moveTo(t[0].x, t[0].y)
                    lineTo(t[1].x, t[1].y)
                    lineTo(t[2].x, t[2].y)
                    close()
                }
                val tono = siguiente()
                val sombra = if (tono > 0.5f) Color.White.copy(alpha = (tono - 0.5f) * 0.18f)
                else Color.Black.copy(alpha = (0.5f - tono) * 0.44f)
                salida.add(Faceta(camino, sombra, brilloEn(t, tam, brillo, siguiente())))
            }
        }
    }
    return salida
}

private fun brilloEn(t: List<Offset>, tam: Size, brillo: Float, tono: Float): Float {
    if (brillo <= 0f) return 0f
    val mx = (t[0].x + t[1].x + t[2].x) / 3f / tam.width
    val my = (t[0].y + t[1].y + t[2].y) / 3f / tam.height
    val ex = (mx - 0.92f) / 0.28f
    val ey = (my - 0.12f) / 0.75f
    val cerca = (1f - sqrt(ex * ex + ey * ey)).coerceAtLeast(0f)
    return brillo * cerca * (0.10f + 0.32f * tono)
}

private val ETAPAS = listOf("Contacto", "Decisión", "Vendido", "Instalado")

/** En qué paso va la venta: Contacto → Decisión → Vendido → Instalado. */
@Composable
fun EtapasVenta(estado: EstadoCliente, modifier: Modifier = Modifier) {
    val c = LocalColoresEstado.current
    val paso = when (estado) {
        EstadoCliente.NUEVO, EstadoCliente.POR_LLAMAR -> 0
        EstadoCliente.CONSULTANDO, EstadoCliente.COTIZADO -> 1
        EstadoCliente.VENDIDO -> 2
        EstadoCliente.INSTALADO -> 3
        EstadoCliente.PERDIDO -> -1
    }
    val grande = letraGrande()
    Column(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Etapa de la venta: ${estado.etiqueta}" },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ETAPAS.forEachIndexed { i, nombre ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .background(if (i <= paso) c.cristalClaro else c.neutroFondo, CircleShape),
                    )
                    if (!grande) {
                        Text(
                            nombre,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (i == paso) FontWeight.Bold else FontWeight.Normal,
                            color = if (i == paso) c.acentoTexto else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        if (grande) {
            // Cuatro nombres con letra grande no caben: se lee solo el paso actual.
            Text(
                ETAPAS.getOrNull(paso) ?: estado.etiqueta,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = c.acentoTexto,
            )
        }
    }
}
