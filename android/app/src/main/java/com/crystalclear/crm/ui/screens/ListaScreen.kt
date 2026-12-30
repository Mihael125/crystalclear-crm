package com.crystalclear.crm.ui.screens

import androidx.compose.material.icons.outlined.GridView
import androidx.compose.foundation.clickable
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.data.Tienda
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.outlined.ShoppingCart
import android.net.Uri
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Compra
import com.crystalclear.crm.data.EstadoCompra
import com.crystalclear.crm.data.GrupoProveedor
import com.crystalclear.crm.data.LineaLista
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.dinero
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lista de compra exacta: una hoja de pedido por proveedor y lo que ya viene en camino. */
@Composable
fun ListaScreen(repo: Repositorio, padding: PaddingValues, onArmar: () -> Unit) {
    val context = LocalContext.current
    val vibrar = LocalHapticFeedback.current
    val alcance = rememberCoroutineScope()
    val grupos = repo.listaDeCompra()
    val enCamino = repo.compras.filter { it.estado == EstadoCompra.COMPRADA }
    // Líneas recién marcadas: se ven tachadas un momento antes de pasar a En camino.
    val marcadas = remember { mutableStateListOf<String>() }

    val marcar: (LineaLista) -> Unit = { l ->
        val linea = l.sistema.id
        if (linea !in marcadas) {
            val ids = l.compras.map { it.id }
            marcadas.add(linea)
            vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
            alcance.launch {
                try {
                    delay(500)
                } finally {
                    // También si se sale de la pantalla antes del medio segundo.
                    repo.marcarComprado(ids)
                    marcadas.remove(linea)
                }
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "titulo") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Lista de compra",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "Lo aprobado, agrupado por proveedor",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "armar") { BotonCapsula("Armar pedido con fotos", Icons.Outlined.GridView, onArmar) }
        if (grupos.isEmpty()) {
            item(key = "vacio") { EstadoVacio(Icons.Outlined.Checklist, "No hay nada aprobado por comprar.") }
        }
        val totalGeneral = grupos.sumOf { it.total }
        if (grupos.size > 1 && totalGeneral > 0) {
            item(key = "total") {
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        dinero(totalGeneral),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        "Total estimado con ${grupos.size} proveedores",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(grupos, key = { "g" + it.proveedor.id }) { g ->
            Box(Modifier.animateItem()) {
                HojaPedido(g, marcadas, onCopiar = { copiarPedido(context, g.comoTexto()) }, onMarcar = marcar)
            }
        }
        if (enCamino.isNotEmpty()) {
            item(key = "camino") { TituloSeccion("En camino", icono = Icons.Outlined.LocalShipping) }
            items(enCamino, key = { "e" + it.id }) { k ->
                Box(Modifier.animateItem()) {
                    TarjetaEnCamino(repo, k) {
                        repo.marcarRecibido(k.id)
                        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
                    }
                }
            }
        }
    }
}

/** Una hoja de pedido por proveedor: productos, casillas y total al pie. */
@Composable
private fun HojaPedido(g: GrupoProveedor, marcadas: List<String>, onCopiar: () -> Unit, onMarcar: (LineaLista) -> Unit) {
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    Tarjeta {
        Column(Modifier.fillMaxWidth().animateContentSize()) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        g.proveedor.nombre,
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        if (g.lineas.size == 1) "1 producto" else "${g.lineas.size} productos",
                        style = MaterialTheme.typography.bodySmall,
                        color = gris,
                    )
                }
                BotonCapsula("Copiar", Icons.Outlined.ContentCopy, onCopiar)
            }
            g.lineas.forEach { l ->
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                LineaPedido(l, marcada = l.sistema.id in marcadas) { onMarcar(l) }
            }
            Tienda.de(g.proveedor)?.let { BotonCarrito(g, it) }
            if (g.total > 0) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(LocalColoresEstado.current.neutroFondo.copy(alpha = 0.6f))
                        .padding(14.dp)
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Total estimado", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "Sin impuestos ni envío" + if (g.sinCosto > 0) " · ${g.sinCosto} sin costo en el catálogo" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = gris,
                        )
                    }
                    Text(
                        dinero(g.total),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}

/** Deja el carrito listo en la tienda. No marca nada como comprado: eso se hace después de pagar. */
@Composable
private fun BotonCarrito(g: GrupoProveedor, tienda: Tienda) {
    val context = LocalContext.current
    var copiado by remember { mutableStateOf(false) }
    val faltan = tienda.faltantes(g)
    fun abrir(url: String) = abrirOtraApp(context, "No hay un navegador para abrir ${tienda.nombre}.", Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BotonPrincipal(
            if (tienda == Tienda.AMAZON) "Llenar carrito en Amazon" else "Copiar y abrir SupplyHouse",
            {
                if (tienda == Tienda.AMAZON) Tienda.carritoAmazon(g)?.let { abrir(it) }
                else {
                    val portapapeles = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    portapapeles.setPrimaryClip(ClipData.newPlainText("Pedido", Tienda.listaSupplyHouse(g)))
                    copiado = true
                }
            },
            Modifier.fillMaxWidth(), icono = Icons.Outlined.ShoppingCart, habilitado = faltan.size < g.lineas.size,
        )
        if (faltan.isNotEmpty()) Text(
            "No irá al carrito: ${faltan.joinToString(", ") { it.sistema.nombre }}. Agrégale ${if (tienda == Tienda.AMAZON) "el enlace" else "el código"} en Más → Catálogo.",
            style = MaterialTheme.typography.bodySmall, color = LocalColoresEstado.current.alertaTexto,
        )
        Text(
            "Revisas y pagas en la tienda. Después marca aquí lo que compraste.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (copiado) AlertDialog(
        onDismissRequest = { copiado = false },
        title = { Text("Lista copiada") },
        text = { Text("En la página, pégala en el cuadro Paste Your List y toca Add to Cart.") },
        confirmButton = { TextButton({ copiado = false; abrir(Tienda.PAGINA_SUPPLYHOUSE) }) { Text("Abrir SupplyHouse") } },
        dismissButton = { TextButton({ copiado = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun LineaPedido(l: LineaLista, marcada: Boolean, onMarcar: () -> Unit) {
    val context = LocalContext.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val para = l.clientes.map { it.nombre } + if (l.paraInventario) listOf("inventario") else emptyList()
    val precio = l.sistema.precio?.let { dinero(it * l.cantidad) } ?: ""
    val referencia = listOf(l.sistema.codigo, precio).filter { it.isNotBlank() }.joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CantidadCompra(l.cantidad)
            FotoPieza(l.sistema, 54.dp)
        }
        Column(Modifier.weight(1f).alpha(if (marcada) 0.5f else 1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                l.sistema.nombre,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textDecoration = if (marcada) TextDecoration.LineThrough else TextDecoration.None,
            )
            Text("Para " + para.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = gris)
            if (referencia.isNotEmpty()) Text(referencia, style = MaterialTheme.typography.bodySmall, color = gris)
            Box(Modifier.padding(top = 4.dp)) { FechaLimiteCompra(l.fechaLimite) }
            if (l.sistema.enlace.startsWith("https://")) {
                Text(
                    "Ver en la tienda",
                    Modifier.clickable(role = Role.Button) { abrirProducto(context, l.sistema.enlace) }.padding(vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge, color = LocalColoresEstado.current.acentoTexto,
                )
            }
        }
        CasillaComprado(marcada, "Marcar como comprado: ${l.sistema.nombre}", onMarcar)
    }
}

@Composable
private fun CasillaComprado(marcada: Boolean, descripcion: String, onMarcar: () -> Unit) {
    val c = LocalColoresEstado.current
    val avance by animateFloatAsState(if (marcada) 1f else 0f, label = "palomita")
    Box(
        Modifier
            .size(54.dp)
            .clip(CircleShape)
            .toggleable(value = marcada, enabled = !marcada, role = Role.Checkbox, onValueChange = { onMarcar() })
            .semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(34.dp).alpha(1f - avance).border(2.dp, c.acentoTexto, CircleShape))
        Box(
            Modifier.size(34.dp).scale(0.3f + 0.7f * avance).alpha(avance).background(c.verdeFirme, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun TarjetaEnCamino(repo: Repositorio, k: Compra, onRecibir: () -> Unit) {
    val c = LocalColoresEstado.current
    val sistema = repo.sistema(k.sistemaId)
    val proveedor = sistema?.let { repo.proveedor(it.proveedorId)?.nombre } ?: ""
    val cuando = k.compradaEn?.let { "comprado el ${Formato.diaCorto(it)}" } ?: ""
    val detalle = listOf(proveedor, cuando).filter { it.isNotBlank() }.joinToString(" · ")
    Tarjeta {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CantidadCompra(k.cantidad)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(sistema?.nombre ?: "?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (detalle.isNotEmpty()) {
                    Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BotonCapsula(
                    "Recibido",
                    Icons.Outlined.Check,
                    onRecibir,
                    Modifier.padding(top = 6.dp),
                    fondo = c.bienFondo,
                    color = c.bienTexto,
                )
            }
        }
    }
}

private fun copiarPedido(context: Context, texto: String) {
    val portapapeles = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    portapapeles.setPrimaryClip(ClipData.newPlainText("Pedido", texto))
    Toast.makeText(context, "Lista copiada. Pégala en un mensaje o correo para el proveedor.", Toast.LENGTH_LONG).show()
}
