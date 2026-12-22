package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Inventory
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.EstadoCompra
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Rol
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Etiqueta
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.marcaChip
import com.crystalclear.crm.ui.theme.LocalColoresEstado

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComprasScreen(repo: Repositorio, padding: PaddingValues) {
    var filtro by remember { mutableStateOf<EstadoCompra?>(null) }
    val c = LocalColoresEstado.current
    val esDueno = repo.usuarioActual.rol == Rol.DUENO
    val filtros = listOf(EstadoCompra.POR_APROBAR, EstadoCompra.APROBADA, EstadoCompra.COMPRADA)
    val lista = repo.compras
        .filter { it.estado != EstadoCompra.RECIBIDA }
        .filter { filtro == null || it.estado == filtro }
        .sortedWith(compareBy<com.crystalclear.crm.data.Compra>({ it.estado.ordinal }, { it.fechaLimite }))

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Compras", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground) }
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            ) {
                FilterChip(filtro == null, { filtro = null }, { Text("Todas") }, leadingIcon = marcaChip(filtro == null), colors = coloresChip())
                filtros.forEach { e ->
                    val n = repo.compras.count { it.estado == e }
                    FilterChip(
                        filtro == e,
                        { filtro = if (filtro == e) null else e },
                        { Text("${e.etiqueta} · $n") },
                        leadingIcon = marcaChip(filtro == e),
                        colors = coloresChip(),
                    )
                }
            }
        }
        if (lista.isEmpty()) {
            item { EstadoVacio(Icons.Outlined.Inventory2, "No hay compras aquí.") }
        }
        items(lista, key = { it.id }) { k ->
            val sistema = repo.sistema(k.sistemaId)
            val proveedor = sistema?.let { repo.proveedor(it.proveedorId) }
            val para = k.clienteId?.let { repo.cliente(it)?.nombre } ?: "Inventario"
            val porAprobar = k.estado == EstadoCompra.POR_APROBAR
            val (fondo, tinte) = coloresCompra(k.estado)
            Tarjeta(borde = if (porAprobar) c.alertaBorde else Color.Unspecified) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MosaicoIcono(iconoCompra(k.estado), fondo, tinte, tamano = 44.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${k.cantidad} × ${sistema?.nombre ?: "?"}", style = MaterialTheme.typography.titleMedium)
                            Etiqueta(k.estado.etiqueta, fondo, tinte, punto = true)
                        }
                    }
                    Column(Modifier.padding(start = 56.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DatoCompra(Icons.Outlined.Person, "Para $para")
                        if (!proveedor?.nombre.isNullOrBlank()) DatoCompra(Icons.Outlined.Store, proveedor?.nombre ?: "")
                        DatoCompra(Icons.Outlined.Event, "Vence ${Formato.diaCorto(k.fechaLimite)}")
                        if (porAprobar) {
                            Text("Agregada por ${k.agregadaPor}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (porAprobar && esDueno) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Button(
                                { repo.aprobarCompra(k.id) },
                                modifier = Modifier.height(48.dp),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Icon(Icons.Outlined.Check, null, Modifier.padding(end = 8.dp).size(18.dp))
                                Text("Aprobar")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun iconoCompra(e: EstadoCompra): ImageVector = when (e) {
    EstadoCompra.POR_APROBAR -> Icons.Outlined.HourglassEmpty
    EstadoCompra.APROBADA -> Icons.Outlined.CheckCircle
    EstadoCompra.COMPRADA -> Icons.Outlined.LocalShipping
    EstadoCompra.RECIBIDA -> Icons.Outlined.Inventory
    EstadoCompra.INCOMPLETA -> Icons.Outlined.ErrorOutline
}

@Composable
private fun coloresCompra(e: EstadoCompra): Pair<Color, Color> {
    val c = LocalColoresEstado.current
    return when (e) {
        EstadoCompra.POR_APROBAR, EstadoCompra.INCOMPLETA -> c.alertaFondo to c.alertaTexto
        EstadoCompra.COMPRADA, EstadoCompra.RECIBIDA -> c.bienFondo to c.bienTexto
        EstadoCompra.APROBADA -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
}

@Composable
private fun DatoCompra(icono: ImageVector, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icono, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
