package com.crystalclear.crm.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.CatalogoIncluido
import com.crystalclear.crm.data.Organizador
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Sistema
import com.crystalclear.crm.data.dinero
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.marcaChip
import com.crystalclear.crm.ui.theme.LocalColoresEstado

// ---------- Foto de una pieza del catálogo ----------

private val fotos = LruCache<String, ImageBitmap>(80)

private fun fotoDe(s: Sistema): ImageBitmap? {
    if (s.foto.isEmpty()) return null
    val clave = "${s.id}-${s.foto.length}-${s.foto.takeLast(24)}"
    fotos.get(clave)?.let { return it }
    return runCatching {
        val b = Base64.decode(s.foto, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(b, 0, b.size).asImageBitmap()
    }.getOrNull()?.also { fotos.put(clave, it) }
}

/** No ocupa lugar si la pieza no tiene foto. */
@Composable
internal fun FotoPieza(s: Sistema, lado: Dp) {
    val foto = remember(s.id, s.foto) { fotoDe(s) } ?: return
    val forma = RoundedCornerShape(14.dp)
    Image(
        foto, contentDescription = null,
        modifier = Modifier.size(lado).clip(forma).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outlineVariant, forma).padding(3.dp),
    )
}

internal fun abrirProducto(context: Context, enlace: String) =
    abrirOtraApp(context, "No hay un navegador para abrir la tienda.", Intent(Intent.ACTION_VIEW, Uri.parse(enlace)))

internal fun cargarCatalogo(context: Context, repo: Repositorio, c: CatalogoIncluido): Int? =
    repo.importar(context.assets.open(c.archivo).bufferedReader().use { it.readText() })

// ---------- Armar pedido: el catálogo con fotos y cantidades ----------

@Composable
fun ArmarPedidoScreen(repo: Repositorio, padding: PaddingValues, onFoto: () -> Unit = {}, onLista: () -> Unit) {
    val context = LocalContext.current
    val vibrar = LocalHapticFeedback.current
    var busqueda by rememberSaveable { mutableStateOf("") }
    var proveedor by rememberSaveable { mutableStateOf<String?>(null) }
    var viendo by remember { mutableStateOf<Sistema?>(null) }
    var listo by remember { mutableStateOf(false) }
    val palabras = Organizador.palabras(busqueda)
    val visibles = repo.sistemas.filter { s ->
        s.activo && (proveedor == null || s.proveedorId == proveedor) && run {
            val todo = Organizador.normalizar(listOf(s.nombre, s.modelo, s.codigo, s.descripcion, s.categoria).joinToString(" "))
            palabras.all { it in todo }
        }
    }.sortedWith(compareBy({ it.foto.isEmpty() }, { it.nombre }))
    val piezas = repo.pedido.values.sum()

    Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
        Buscador(busqueda, "Codo, 3/4, rosca, código…") { busqueda = it }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (repo.sistemas.any { it.activo }) item(key = "foto") {
                BotonCapsula("Buscar con una foto de la pieza", Icons.Outlined.PhotoCamera, onFoto, Modifier.fillMaxWidth())
            }
            items(repo.catalogosPorCargar, key = { "cargar" + it.name }) { c ->
                Tarjeta {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Tus piezas de ${c.tienda}", style = MaterialTheme.typography.titleMedium)
                        Text("Las ${c.cuantas} de tus compras, con foto, código y precio.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        BotonPrincipal("Cargar las ${c.cuantas} piezas", {
                            if (cargarCatalogo(context, repo, c) != null) vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
                        }, Modifier.fillMaxWidth(), icono = Icons.Outlined.Download)
                    }
                }
            }
            item(key = "chips") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable fun chip(texto: String, si: Boolean, onClick: () -> Unit) =
                        FilterChip(si, onClick, { Text(texto) }, leadingIcon = marcaChip(si), colors = coloresChip())
                    chip("Todos", proveedor == null) { proveedor = null }
                    repo.proveedores.filter { p -> repo.sistemas.any { it.proveedorId == p.id && it.activo } }.forEach { p ->
                        chip(p.nombre, proveedor == p.id) { proveedor = if (proveedor == p.id) null else p.id }
                    }
                }
            }
            if (visibles.isEmpty()) item(key = "vacio") { EstadoVacio(Icons.Outlined.Search, "Ninguna pieza coincide.") }
            items(visibles, key = { "s" + it.id }) { s ->
                TarjetaPieza(s, repo.pedido[s.id] ?: 0, onVer = { viendo = s }) { repo.pedir(s.id, it) }
            }
        }
        if (piezas > 0) Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(dinero(repo.totalPedido), style = MaterialTheme.typography.titleLarge)
                Text(if (piezas == 1) "1 pieza" else "$piezas piezas", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton({ repo.pedido.clear() }) { Text("Vaciar") }
            }
            BotonPrincipal("Agregar a la lista", {
                if (!listo) { repo.pasarPedidoALista(); vibrar.performHapticFeedback(HapticFeedbackType.Confirm); listo = true }
            }, Modifier.fillMaxWidth(), icono = Icons.Outlined.Checklist)
        }
    }

    viendo?.let { FichaPieza(it) { viendo = null } }
    if (listo) AlertDialog(
        onDismissRequest = { listo = false },
        title = { Text("Agregado a la lista") },
        text = {
            Text(if (repo.esDueno) "Está en la pestaña Lista. Ahí tocas el botón de la tienda para llenar el carrito." else "Queda por aprobar. Cuando el Dueño lo apruebe, sale en la Lista.")
        },
        confirmButton = { TextButton({ listo = false; onLista() }) { Text("Ver la lista") } },
        dismissButton = { TextButton({ listo = false }) { Text("Seguir aquí") } },
    )
}

@Composable
internal fun TarjetaPieza(s: Sistema, cantidad: Int, onVer: () -> Unit, onCambio: (Int) -> Unit) {
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    Tarjeta {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onVer), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FotoPieza(s, 96.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(s.nombre, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(listOf(s.codigo, s.costo).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = gris)
                    if (s.descripcion.isNotBlank()) Text(s.descripcion, style = MaterialTheme.typography.bodySmall, color = gris, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton({ onCambio(cantidad - 1) }, Modifier.size(48.dp), enabled = cantidad > 0) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Quitar una de ${s.nombre}")
                }
                BasicTextField(
                    if (cantidad == 0) "" else "$cantidad",
                    { t -> onCambio(t.filter { it in '0'..'9' }.take(4).toIntOrNull() ?: 0) },
                    Modifier.width(58.dp).semantics { contentDescription = "Cantidad de ${s.nombre}" },
                    textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface),
                    singleLine = true, cursorBrush = SolidColor(LocalColoresEstado.current.acentoTexto),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    decorationBox = { campo -> Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) { if (cantidad == 0) Text("0", style = MaterialTheme.typography.titleLarge, color = gris); campo() } },
                )
                FilledTonalIconButton({ onCambio(cantidad + 1) }, Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = "Agregar una de ${s.nombre}")
                }
                Spacer(Modifier.weight(1f))
                val paso = if (s.caja > 1) s.caja else 10
                BotonCapsula(if (s.caja > 1) "Caja de $paso" else "$paso más", Icons.Outlined.Add, { onCambio(cantidad + paso) })
            }
        }
    }
}

/** La pieza en grande: para saber qué es. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FichaPieza(s: Sistema, onCerrar: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onCerrar) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fotoDe(s)?.let {
                Image(it, "Foto de ${s.nombre}", Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(10.dp))
            }
            Text(s.nombre, style = MaterialTheme.typography.headlineSmall)
            if (s.descripcion.isNotBlank()) Text(s.descripcion, style = MaterialTheme.typography.bodyLarge)
            if (s.costo.isNotBlank()) Text("${s.costo} c/u" + if (s.caja > 1) ", comprando la caja de ${s.caja}" else "", style = MaterialTheme.typography.titleMedium)
            Text(listOf(s.codigo, s.modelo).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (s.enlace.startsWith("https://")) BotonCapsula("Ver en la tienda", Icons.Outlined.OpenInNew, { abrirProducto(context, s.enlace) })
        }
    }
}
