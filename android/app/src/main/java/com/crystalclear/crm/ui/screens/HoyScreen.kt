package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.LogoGota
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TarjetaLlamada
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Composable
fun HoyScreen(
    repo: Repositorio,
    padding: PaddingValues,
    onAbrirCliente: (String) -> Unit,
    onRegistrar: (String) -> Unit,
    onVerLista: () -> Unit,
) {
    val ahora = LocalDateTime.now()
    val atrasadas = repo.atrasadas(ahora)
    val deHoy = repo.llamadasDeHoy(ahora)
    val porVencer = repo.comprasPorVencer().size
    val c = LocalColoresEstado.current

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Encabezado(repo.usuarioActual.nombre) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)) {
                Resumen(
                    "${deHoy.size}", "llamadas hoy", Icons.Outlined.Call, Modifier.weight(1f),
                    MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (atrasadas.isNotEmpty()) {
                    Resumen(
                        "${atrasadas.size}", "atrasadas", Icons.Outlined.WarningAmber, Modifier.weight(1f),
                        c.alertaFondo, c.alertaTexto, borde = c.alertaBorde,
                    )
                } else {
                    Resumen(
                        "0", "atrasadas", Icons.Outlined.WarningAmber, Modifier.weight(1f),
                        c.neutroFondo, c.neutroTexto,
                    )
                }
                Resumen(
                    "$porVencer", "compras por vencer", Icons.Outlined.ShoppingCart, Modifier.weight(1f),
                    c.aguaFondo, c.aguaTexto,
                )
            }
        }
        if (atrasadas.isNotEmpty()) {
            item {
                TituloSeccion("Atrasadas", c.alertaTexto, Icons.Outlined.WarningAmber, c.alertaFondo, c.alertaTexto)
            }
            items(atrasadas, key = { "a" + it.id }) { cl ->
                val dias = ChronoUnit.DAYS.between(cl.proximaLlamada!!.toLocalDate(), ahora.toLocalDate())
                val cuando = if (dias == 1L) "Ayer" else "Hace $dias días"
                TarjetaLlamada(cl.nombre, "$cuando · ${cl.ciudad.substringBefore(",")}", null, null, true,
                    { onAbrirCliente(cl.id) }, { onRegistrar(cl.id) })
            }
        }
        item {
            Row(Modifier.padding(top = 8.dp)) { TituloSeccion("Llamadas de hoy", icono = Icons.Outlined.Schedule) }
        }
        if (deHoy.isEmpty()) {
            item { EstadoVacio(Icons.Outlined.EventAvailable, "No hay llamadas para hoy.") }
        }
        items(deHoy, key = { "h" + it.id }) { cl ->
            TarjetaLlamada(cl.nombre, null, Formato.hora(cl.proximaLlamada!!), cl.estado, false,
                { onAbrirCliente(cl.id) }, { onRegistrar(cl.id) })
        }
        if (porVencer > 0) {
            item {
                Tarjeta(
                    modifier = Modifier.padding(top = 8.dp),
                    fondo = c.aguaFondo,
                    borde = c.aguaFondo,
                    onClick = onVerLista,
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MosaicoIcono(
                            Icons.Outlined.ShoppingCart,
                            fondo = MaterialTheme.colorScheme.surface,
                            tinte = c.aguaTexto,
                            tamano = 44.dp,
                        )
                        Column(Modifier.weight(1f)) {
                            Text("$porVencer compras vencen esta semana", style = MaterialTheme.typography.titleSmall,
                                color = c.aguaTexto)
                            Text("Ver la lista de compra", style = MaterialTheme.typography.bodySmall, color = c.aguaTexto)
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.aguaTexto)
                    }
                }
            }
        }
    }
}

/** Franja de marca: gota, saludo y fecha, sobre un degradado azul discreto con un eco de las ondas del logo. */
@Composable
private fun Encabezado(nombre: String) {
    val c = LocalColoresEstado.current
    val onda = c.sobreMarca.copy(alpha = 0.08f)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(c.marcaInicio, c.marcaFin)))
            .drawBehind {
                val centro = Offset(size.width * 0.92f, size.height * 0.15f)
                val grosor = 2.dp.toPx()
                drawCircle(onda, radius = size.height * 0.55f, center = centro, style = Stroke(width = grosor))
                drawCircle(onda, radius = size.height * 0.85f, center = centro, style = Stroke(width = grosor))
                drawCircle(onda, radius = size.height * 1.15f, center = centro, style = Stroke(width = grosor))
            }
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LogoGota(56.dp)
        Column(Modifier.weight(1f)) {
            Text(
                "Hola, $nombre",
                style = MaterialTheme.typography.headlineMedium,
                color = c.sobreMarca,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                Formato.diaLargo(LocalDate.now()),
                style = MaterialTheme.typography.bodyMedium,
                color = c.sobreMarca.copy(alpha = 0.92f),
            )
        }
    }
}

@Composable
private fun Resumen(
    numero: String,
    texto: String,
    icono: ImageVector,
    modifier: Modifier,
    fondo: Color,
    color: Color,
    borde: Color = Color.Unspecified,
) {
    Tarjeta(modifier = modifier, fondo = fondo, borde = if (borde == Color.Unspecified) fondo else borde) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MosaicoIcono(icono, fondo = MaterialTheme.colorScheme.surface, tinte = color, tamano = 32.dp)
            Text(numero, style = MaterialTheme.typography.headlineSmall, color = color, modifier = Modifier.padding(top = 4.dp))
            Text(texto, style = MaterialTheme.typography.labelMedium, color = color, minLines = 2, maxLines = 2)
        }
    }
}
