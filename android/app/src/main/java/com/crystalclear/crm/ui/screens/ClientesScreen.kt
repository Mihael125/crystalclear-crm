package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.EstadoCliente
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.Avatar
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.EtiquetaEstado
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.marcaChip

@Composable
fun ClientesScreen(repo: Repositorio, padding: PaddingValues, onAbrirCliente: (String) -> Unit) {
    var busqueda by remember { mutableStateOf("") }
    var filtro by remember { mutableStateOf<EstadoCliente?>(null) }

    val lista = repo.clientes
        .filter { filtro == null || it.estado == filtro }
        .filter {
            busqueda.isBlank() || it.nombre.contains(busqueda, ignoreCase = true) ||
                it.telefono.filter(Char::isDigit).contains(busqueda.filter(Char::isDigit).ifEmpty { "\u0000" })
        }
        .sortedBy { it.nombre }

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("Clientes", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
        }
        item {
            OutlinedTextField(
                value = busqueda,
                onValueChange = { busqueda = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text("Buscar por nombre o teléfono") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filtro == null,
                    onClick = { filtro = null },
                    label = { Text("Todos") },
                    leadingIcon = marcaChip(filtro == null),
                    colors = coloresChip(),
                )
                EstadoCliente.entries.forEach { e ->
                    FilterChip(
                        selected = filtro == e,
                        onClick = { filtro = if (filtro == e) null else e },
                        label = { Text(e.etiqueta) },
                        leadingIcon = marcaChip(filtro == e),
                        colors = coloresChip(),
                    )
                }
            }
        }
        if (lista.isEmpty()) {
            item { EstadoVacio(Icons.Outlined.People, "No hay clientes que coincidan.") }
        }
        items(lista, key = { it.id }) { cl ->
            Tarjeta(onClick = { onAbrirCliente(cl.id) }) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Avatar(cl.nombre, 48.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(cl.nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (cl.ciudad.isNotBlank()) DatoChico(Icons.Outlined.Place, cl.ciudad)
                        cl.proximaLlamada?.let { DatoChico(Icons.Outlined.Schedule, "Próxima: " + Formato.diaYHora(it)) }
                        EtiquetaEstado(cl.estado)
                    }
                }
            }
        }
    }
}

@Composable
private fun DatoChico(icono: ImageVector, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icono, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(
            texto,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
