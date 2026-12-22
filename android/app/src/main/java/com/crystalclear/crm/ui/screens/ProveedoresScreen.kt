package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Proveedor
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Sistema
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.marcaChip

// ---------------------------------------------------------------------------
// Proveedores
// ---------------------------------------------------------------------------

@Composable
fun ProveedoresScreen(repo: Repositorio, padding: PaddingValues) {
    var editando by remember { mutableStateOf<Proveedor?>(null) }
    val puedeEditar = repo.esDueno

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (puedeEditar) {
            item {
                Button(
                    { editando = Proveedor(repo.nuevoId(), "") },
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Outlined.Add, null); Text("  Agregar proveedor")
                }
            }
        }
        if (repo.proveedores.isEmpty()) item { EstadoVacio(Icons.Outlined.Store, "Todavía no hay proveedores.") }
        items(repo.proveedores, key = { it.id }) { p ->
            val n = repo.sistemas.count { it.proveedorId == p.id }
            Tarjeta(onClick = if (puedeEditar) ({ editando = p }) else null) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MosaicoIcono(Icons.Outlined.Store)
                    Column(Modifier.weight(1f)) {
                        Text(p.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val detalle = listOf(p.contacto, p.telefono, "$n sistemas").filter { it.isNotBlank() }.joinToString(" · ")
                        Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    editando?.let { p ->
        DialogoProveedor(
            inicial = p,
            onCancelar = { editando = null },
            onGuardar = { repo.guardarProveedor(it); editando = null },
        )
    }
}

@Composable
private fun DialogoProveedor(inicial: Proveedor, onCancelar: () -> Unit, onGuardar: (Proveedor) -> Unit) {
    var nombre by remember { mutableStateOf(inicial.nombre) }
    var contacto by remember { mutableStateOf(inicial.contacto) }
    var telefono by remember { mutableStateOf(inicial.telefono) }
    var correo by remember { mutableStateOf(inicial.correo) }
    var dias by remember { mutableStateOf(inicial.diasEntrega?.toString() ?: "") }
    var notas by remember { mutableStateOf(inicial.notas) }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (inicial.nombre.isBlank()) "Nuevo proveedor" else "Editar proveedor") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") }, singleLine = true)
                OutlinedTextField(contacto, { contacto = it }, label = { Text("Persona de contacto") }, singleLine = true)
                OutlinedTextField(telefono, { telefono = it }, label = { Text("Teléfono") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(correo, { correo = it }, label = { Text("Correo") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                OutlinedTextField(dias, { dias = it.filter(Char::isDigit) }, label = { Text("Días de entrega") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(notas, { notas = it }, label = { Text("Notas") }, minLines = 2)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onGuardar(inicial.copy(nombre = nombre.trim(), contacto = contacto.trim(), telefono = telefono.trim(),
                        correo = correo.trim(), diasEntrega = dias.toIntOrNull(), notas = notas.trim()))
                },
                enabled = nombre.isNotBlank(),
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onCancelar) { Text("Cancelar") } },
    )
}

private val CATEGORIAS = listOf("Sistemas", "Filtros de repuesto", "Conexiones y accesorios", "Sal")

// ---------------------------------------------------------------------------
// Catálogo de sistemas
// ---------------------------------------------------------------------------

@Composable
fun SistemasScreen(repo: Repositorio, padding: PaddingValues) {
    var editando by remember { mutableStateOf<Sistema?>(null) }
    val puedeEditar = repo.esDueno

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Tarjeta(fondo = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "Sacado de las facturas de Waterworld y Safeway. El costo es lo que pagas por unidad, ya con descuento.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
        if (puedeEditar && repo.proveedores.isNotEmpty()) {
            item {
                Button(
                    { editando = Sistema(repo.nuevoId(), "", repo.proveedores.first().id) },
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) { Icon(Icons.Outlined.Add, null); Text("  Agregar sistema") }
            }
        }
        repo.proveedores.forEach { p ->
            val suyos = repo.sistemas.filter { it.proveedorId == p.id }.sortedBy { CATEGORIAS.indexOf(it.categoria).let { i -> if (i < 0) 99 else i } }
            if (suyos.isNotEmpty()) {
                item(key = "t" + p.id) { TituloSeccion(p.nombre, icono = Icons.Outlined.Store) }
                items(suyos, key = { it.id }) { s ->
                    Tarjeta(onClick = if (puedeEditar) ({ editando = s }) else null) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MosaicoIcono(Icons.Outlined.Inventory2)
                            Column(Modifier.weight(1f)) {
                                Text(s.nombre, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    listOf(
                                        if (s.codigo.isBlank()) "Sin código" else s.codigo,
                                        s.costo,
                                        s.categoria,
                                    ).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editando?.let { s ->
        DialogoSistema(repo, s, onCancelar = { editando = null }, onGuardar = { repo.guardarSistema(it); editando = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoSistema(repo: Repositorio, inicial: Sistema, onCancelar: () -> Unit, onGuardar: (Sistema) -> Unit) {
    var nombre by remember { mutableStateOf(inicial.nombre) }
    var codigo by remember { mutableStateOf(inicial.codigo) }
    var modelo by remember { mutableStateOf(inicial.modelo) }
    var costo by remember { mutableStateOf(inicial.costo) }
    var proveedorId by remember { mutableStateOf(inicial.proveedorId) }
    var categoria by remember { mutableStateOf(inicial.categoria) }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (inicial.nombre.isBlank()) "Nuevo sistema" else "Editar sistema") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") })
                OutlinedTextField(codigo, { codigo = it }, label = { Text("Código del proveedor") }, singleLine = true)
                OutlinedTextField(modelo, { modelo = it }, label = { Text("Modelo") }, singleLine = true)
                OutlinedTextField(costo, { costo = it }, label = { Text("Costo") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Text("Categoría", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CATEGORIAS.forEach { cat ->
                        FilterChip(
                            selected = categoria == cat,
                            onClick = { categoria = cat },
                            label = { Text(cat) },
                            leadingIcon = marcaChip(categoria == cat),
                            colors = coloresChip(),
                        )
                    }
                }
                Text("Proveedor", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repo.proveedores.forEach { p ->
                        FilterChip(
                            selected = proveedorId == p.id,
                            onClick = { proveedorId = p.id },
                            label = { Text(p.nombre) },
                            leadingIcon = marcaChip(proveedorId == p.id),
                            colors = coloresChip(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onGuardar(inicial.copy(nombre = nombre.trim(), codigo = codigo.trim(), modelo = modelo.trim(), costo = costo.trim(), proveedorId = proveedorId, categoria = categoria)) },
                enabled = nombre.isNotBlank(),
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onCancelar) { Text("Cancelar") } },
    )
}
