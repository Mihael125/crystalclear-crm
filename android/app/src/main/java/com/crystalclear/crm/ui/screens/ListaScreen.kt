package com.crystalclear.crm.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Etiqueta
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDate

@Composable
fun ListaScreen(repo: Repositorio, padding: PaddingValues) {
    val context = LocalContext.current
    val hoy = LocalDate.now()
    val c = LocalColoresEstado.current
    val grupos = repo.listaDeCompra()
    val enCamino = com.crystalclear.crm.data.ListaCompra.enCamino(repo.compras)

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Lista de compra", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
                Text("Lo aprobado, agrupado por proveedor", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (grupos.isEmpty()) {
            item { EstadoVacio(Icons.Outlined.Checklist, "No hay nada aprobado por comprar.") }
        }
        items(grupos, key = { it.proveedor.id }) { g ->
            Tarjeta(modifier = Modifier.animateContentSize()) {
                Column {
                    // Franja del proveedor.
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MosaicoIcono(
                            Icons.Outlined.Store,
                            fondo = MaterialTheme.colorScheme.surface,
                            tinte = c.acentoTexto,
                            tamano = 36.dp,
                        )
                        Text(
                            g.proveedor.nombre,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        FilledTonalButton(
                            { copiar(context, g.comoTexto()) },
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = c.acentoTexto,
                            ),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, Modifier.padding(end = 6.dp).size(18.dp))
                            Text("Copiar")
                        }
                    }
                    g.lineas.forEachIndexed { i, l ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp))
                        Row(
                            Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Cantidad.
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .background(c.aguaFondo, MaterialTheme.shapes.small),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${l.cantidad}×", style = MaterialTheme.typography.titleMedium, color = c.aguaTexto)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(l.sistema.nombre, style = MaterialTheme.typography.titleSmall)
                                val para = (l.clientes.map { it.nombre } + if (l.paraInventario) listOf("inventario") else emptyList())
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Outlined.Person, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp))
                                    Text("Para " + para.joinToString(", "), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val dias = l.diasRestantes(hoy)
                                val texto = "Vence ${Formato.diaCorto(l.fechaLimite)}" + if (l.esUrgente(hoy)) " · en $dias días" else ""
                                if (l.esUrgente(hoy)) Etiqueta(texto, c.alertaFondo, c.alertaTexto, icono = Icons.Outlined.Schedule)
                                else Etiqueta(texto, c.neutroFondo, c.neutroTexto, icono = Icons.Outlined.Event)
                            }
                            FilledTonalIconButton(
                                onClick = { repo.marcarComprado(l.compras.map { it.id }) },
                                modifier = Modifier.size(48.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = "Marcar como comprado")
                            }
                        }
                    }
                }
            }
        }
        if (enCamino.isNotEmpty()) {
            item {
                TituloSeccion("En camino", icono = Icons.Outlined.LocalShipping, fondoIcono = c.bienFondo, tinteIcono = c.bienTexto)
            }
            items(enCamino, key = { "e" + it.id }) { k ->
                val sistema = repo.sistema(k.sistemaId)
                Tarjeta {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MosaicoIcono(Icons.Outlined.LocalShipping, c.bienFondo, c.bienTexto, tamano = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text("${k.cantidad} × ${sistema?.nombre ?: "?"}", style = MaterialTheme.typography.titleSmall)
                            Text("${sistema?.let { repo.proveedor(it.proveedorId)?.nombre } ?: ""} · comprado el ${k.compradaEn?.let(Formato::diaCorto) ?: ""}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton({ repo.marcarRecibido(k.id) }, shape = MaterialTheme.shapes.small) { Text("Recibido") }
                    }
                }
            }
        }
    }
}

private fun copiar(context: Context, texto: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Pedido", texto))
    Toast.makeText(context, "Lista copiada", Toast.LENGTH_SHORT).show()
}
