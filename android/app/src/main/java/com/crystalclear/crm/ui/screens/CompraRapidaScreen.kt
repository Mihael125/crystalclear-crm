package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.crystalclear.crm.ui.components.unirDictado
import com.crystalclear.crm.ui.components.BotonDictar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Compra
import com.crystalclear.crm.data.EstadoCompra
import com.crystalclear.crm.data.LineaCompraBorrador
import com.crystalclear.crm.data.OrganizadorCompras
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.Etiqueta
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.marcaChip
import com.crystalclear.crm.ui.theme.LocalColoresEstado

/**
 * Compra rápida: se escribe o dicta lo que hay que comprar, todo junto, y la app lo
 * acomoda en compras separadas (cantidad, sistema del catálogo, cliente y fecha).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompraRapidaScreen(repo: Repositorio, padding: PaddingValues, onGuardado: (Int) -> Unit) {
    var texto by remember { mutableStateOf("") }
    val lineas = remember { mutableStateListOf<LineaCompraBorrador>() }
    var revisando by remember { mutableStateOf(false) }
    val c = LocalColoresEstado.current

    Column(Modifier.fillMaxSize().padding(padding)) {
        if (!revisando) {
            Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("¿Qué hay que comprar?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Escríbelo o díctalo todo junto. Ej.: \"3 ósmosis sin tanque para María, 6 filtros para inventario, para el viernes\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    texto, { texto = it }, Modifier.fillMaxWidth().weight(1f),
                    placeholder = { Text("Lo que hay que pedir…") },
                    shape = MaterialTheme.shapes.medium,
                )
                BotonDictar({ texto = unirDictado(texto, it) })
            }
            Button(
                onClick = {
                    lineas.clear()
                    lineas.addAll(OrganizadorCompras.organizar(texto, repo.sistemas, repo.clientes))
                    revisando = true
                },
                enabled = texto.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Outlined.AutoAwesome, null)
                Spacer(Modifier.size(8.dp))
                Text("Organizar", fontWeight = FontWeight.SemiBold)
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Column {
                        Text("Revisa y guarda", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (repo.esDueno) "Al guardar quedan aprobadas y pasan a la Lista de compra."
                            else "Al guardar quedan por aprobar hasta que el Dueño las revise.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (lineas.isEmpty()) {
                    item { Text("No encontré nada que comprar en el texto. Regresa y escríbelo de otra forma.") }
                }
                itemsIndexed(lineas) { i, l ->
                    Tarjeta(borde = if (l.sistema == null) c.alertaBorde else androidx.compose.ui.graphics.Color.Unspecified) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("\u201C${l.textoOriginal}\u201D", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton({ if (l.cantidad > 1) lineas[i] = l.copy(cantidad = l.cantidad - 1) }) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Menos")
                                }
                                Text("${l.cantidad}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                IconButton({ lineas[i] = l.copy(cantidad = l.cantidad + 1) }) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Más")
                                }
                                Text(
                                    l.sistema?.nombre ?: "¿Cuál sistema?",
                                    Modifier.weight(1f).padding(start = 4.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                IconButton({ lineas.removeAt(i) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Quitar esta línea")
                                }
                            }
                            if (l.sistema == null) {
                                Etiqueta("No lo encontré en el catálogo: elige cuál es", c.alertaFondo, c.alertaTexto, icono = Icons.Outlined.WarningAmber)
                            }
                            if (l.sistema != null) {
                                Text(
                                    listOfNotNull(l.sistema.codigo.ifBlank { null }, repo.proveedor(l.sistema.proveedorId)?.nombre, l.sistema.costo.ifBlank { null })
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton({ lineas[i] = l.copy(sistema = null) }) { Text("Cambiar sistema") }
                            } else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repo.sistemas.filter { it.activo }.forEach { s ->
                                    FilterChip(
                                        selected = l.sistema?.id == s.id,
                                        onClick = { lineas[i] = l.copy(sistema = s) },
                                        label = { Text(s.nombre) },
                                        leadingIcon = marcaChip(l.sistema?.id == s.id),
                                        colors = coloresChip(),
                                    )
                                }
                            }
                            Text(
                                "Para ${l.cliente?.nombre ?: if (l.paraInventario) "inventario" else "inventario (sin cliente)"} · " +
                                    "vence ${Formato.diaCorto(l.fechaLimite)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ revisando = false }, Modifier.height(56.dp), shape = MaterialTheme.shapes.medium) { Text("Volver") }
                Button(
                    onClick = {
                        val compras = lineas.filter { it.sistema != null }.map { l ->
                            Compra(
                                id = repo.nuevoId(),
                                sistemaId = l.sistema!!.id,
                                cantidad = l.cantidad,
                                clienteId = l.cliente?.id,
                                fechaLimite = l.fechaLimite,
                                estado = EstadoCompra.POR_APROBAR,
                            )
                        }
                        repo.agregarCompras(compras)
                        onGuardado(compras.size)
                    },
                    enabled = lineas.isNotEmpty() && lineas.all { it.sistema != null },
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = MaterialTheme.shapes.medium,
                ) { Text("Guardar ${lineas.size} compras", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
