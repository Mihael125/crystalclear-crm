package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Inventory
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Compra
import com.crystalclear.crm.data.EstadoCompra
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Etiqueta
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.marcaChip
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// ---------------------------------------------------------------------------
// Piezas de compras
// ---------------------------------------------------------------------------

/** La cantidad, grande y en el color de las compras. */
@Composable
internal fun CantidadCompra(numero: Int) {
    val c = LocalColoresEstado.current
    Box(
        Modifier
            .widthIn(min = 54.dp)
            .heightIn(min = 54.dp)
            .background(c.aguaFondo, RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clearAndSetSemantics { contentDescription = if (numero == 1) "1 unidad" else "$numero unidades" },
        contentAlignment = Alignment.Center,
    ) {
        Text("$numero×", style = MaterialTheme.typography.headlineSmall, color = c.aguaTexto, maxLines = 1, softWrap = false)
    }
}

/** Fecha límite: gris si hay tiempo, ámbar si faltan 3 días o menos. Lo ya comprado no corre prisa. */
@Composable
internal fun FechaLimiteCompra(fecha: LocalDate, puedeUrgir: Boolean = true) {
    val c = LocalColoresEstado.current
    val dias = ChronoUnit.DAYS.between(LocalDate.now(), fecha)
    val vence = "Vence ${Formato.diaCorto(fecha)}"
    if (puedeUrgir && dias <= 3) {
        val falta = when {
            dias < 0 -> "ya venció"
            dias == 0L -> "hoy"
            dias == 1L -> "mañana"
            else -> "en $dias días"
        }
        Etiqueta("$vence · $falta", c.alertaFondo, c.alertaTexto, icono = Icons.Outlined.Schedule)
    } else {
        Etiqueta(vence, c.neutroFondo, c.neutroTexto, icono = Icons.Outlined.Event)
    }
}

private fun iconoCompra(e: EstadoCompra): ImageVector = when (e) {
    EstadoCompra.POR_APROBAR -> Icons.Outlined.HourglassEmpty
    EstadoCompra.APROBADA -> Icons.Outlined.CheckCircle
    EstadoCompra.COMPRADA -> Icons.Outlined.LocalShipping
    EstadoCompra.RECIBIDA -> Icons.Outlined.Inventory
    EstadoCompra.INCOMPLETA -> Icons.Outlined.ErrorOutline
}

private fun tituloCompra(e: EstadoCompra): String = when (e) {
    EstadoCompra.POR_APROBAR -> "Por aprobar"
    EstadoCompra.APROBADA -> "Aprobadas"
    EstadoCompra.COMPRADA -> "En camino"
    EstadoCompra.RECIBIDA -> "Recibidas"
    EstadoCompra.INCOMPLETA -> "Incompletas"
}

// ---------------------------------------------------------------------------
// Compras
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComprasScreen(repo: Repositorio, padding: PaddingValues, onEditar: (String) -> Unit) {
    val vibrar = LocalHapticFeedback.current
    var filtro by remember { mutableStateOf<EstadoCompra?>(null) }
    val elegido = filtro
    val visibles = repo.compras
        .filter { it.estado != EstadoCompra.RECIBIDA && (elegido == null || it.estado == elegido) }
        .sortedBy { it.fechaLimite }
    val estados = EstadoCompra.entries.filter { e -> visibles.any { it.estado == e } }

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        // Abajo queda lugar para el botón flotante.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "titulo") {
            Text(
                "Compras",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        item(key = "filtros") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = elegido == null,
                    onClick = { filtro = null },
                    label = { Text("Todas") },
                    leadingIcon = marcaChip(elegido == null),
                    colors = coloresChip(),
                )
                listOf(EstadoCompra.POR_APROBAR, EstadoCompra.APROBADA, EstadoCompra.COMPRADA).forEach { e ->
                    val cuantas = repo.compras.count { it.estado == e }
                    FilterChip(
                        selected = elegido == e,
                        onClick = { filtro = if (elegido == e) null else e },
                        label = { Text("${e.etiqueta} · $cuantas") },
                        leadingIcon = marcaChip(elegido == e),
                        colors = coloresChip(),
                    )
                }
            }
        }
        if (visibles.isEmpty()) {
            item(key = "vacio") { EstadoVacio(Icons.Outlined.Inventory2, "No hay compras aquí.") }
        }
        estados.forEach { e ->
            item(key = "t" + e.name) { TituloSeccion(tituloCompra(e), icono = iconoCompra(e)) }
            items(visibles.filter { it.estado == e }, key = { "k" + it.id }) { k ->
                Box(Modifier.animateItem()) {
                    TarjetaCompra(
                        repo,
                        k,
                        onAbrir = { onEditar(k.id) },
                        onAprobar = {
                            repo.aprobarCompra(k.id)
                            vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaCompra(repo: Repositorio, k: Compra, onAbrir: () -> Unit, onAprobar: () -> Unit) {
    val sistema = repo.sistema(k.sistemaId)
    val proveedor = sistema?.let { repo.proveedor(it.proveedorId)?.nombre } ?: ""
    val para = k.clienteId?.let { repo.cliente(it)?.nombre } ?: "Inventario"
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    Tarjeta {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Abrir la compra", onClick = onAbrir)
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CantidadCompra(k.cantidad)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(sistema?.nombre ?: "?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Para $para", style = MaterialTheme.typography.bodyMedium, color = gris)
                    if (proveedor.isNotBlank()) Text(proveedor, style = MaterialTheme.typography.bodySmall, color = gris)
                    Box(Modifier.padding(top = 4.dp)) {
                        FechaLimiteCompra(
                            k.fechaLimite,
                            puedeUrgir = k.estado == EstadoCompra.POR_APROBAR || k.estado == EstadoCompra.APROBADA,
                        )
                    }
                }
            }
            if (k.estado == EstadoCompra.POR_APROBAR) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (k.agregadaPor.isBlank()) "Espera la aprobación del Dueño" else "Agregada por ${k.agregadaPor}",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = gris,
                    )
                    if (repo.esDueno) {
                        BotonCapsula(
                            "Aprobar",
                            Icons.Outlined.Check,
                            onAprobar,
                            fondo = MaterialTheme.colorScheme.primary,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}
