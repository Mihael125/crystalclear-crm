package com.crystalclear.crm.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Download
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import com.crystalclear.crm.data.Tienda
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Proveedor
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Sistema
import com.crystalclear.crm.ui.components.CampoForma
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.theme.LocalColoresEstado

// ---------------------------------------------------------------------------
// Proveedores
// ---------------------------------------------------------------------------

@Composable
fun ProveedoresScreen(repo: Repositorio, padding: PaddingValues) {
    val vibrar = LocalHapticFeedback.current
    var editando by remember { mutableStateOf<Proveedor?>(null) }
    val puedeEditar = repo.esDueno

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (puedeEditar) {
            item(key = "agregar") {
                BotonCapsula("Agregar proveedor", Icons.Outlined.Add, { editando = Proveedor(id = repo.nuevoId(), nombre = "") })
            }
            Tienda.entries.filter { t -> repo.proveedores.none { it.tienda == t.name } }.forEach { t ->
                item(key = "t-${t.name}") {
                    BotonCapsula("Agregar ${t.nombre} con carrito", Icons.Outlined.AddShoppingCart, {
                        repo.guardarProveedor(Proveedor(id = repo.nuevoId(), nombre = t.nombre, tienda = t.name))
                        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
                    })
                }
            }
        }
        if (repo.proveedores.isEmpty()) {
            item(key = "vacio") { EstadoVacio(Icons.Outlined.Store, "Todavía no hay proveedores.") }
        }
        items(repo.proveedores, key = { "p" + it.id }) { p ->
            val cuantos = repo.sistemas.count { it.proveedorId == p.id }
            Tarjeta(onClick = if (puedeEditar) ({ editando = p }) else null) { FilaProveedor(p, cuantos) }
        }
    }

    editando?.let { p ->
        HojaProveedor(
            p,
            onCancelar = { editando = null },
            onGuardar = {
                editando = null
                repo.guardarProveedor(it)
                vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
            },
        )
    }
}

@Composable
private fun FilaProveedor(p: Proveedor, cuantos: Int) {
    val c = LocalColoresEstado.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val contacto = listOf(p.contacto, p.telefono).filter { it.isNotBlank() }.joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().padding(14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MosaicoIcono(Icons.Outlined.Store, c.aguaFondo, c.aguaTexto, tamano = 42.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(p.nombre, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(if (cuantos == 1) "1 sistema" else "$cuantos sistemas", style = MaterialTheme.typography.bodySmall, color = gris)
            if (contacto.isNotEmpty()) Text(contacto, style = MaterialTheme.typography.bodySmall, color = gris)
            if (p.notas.isNotBlank()) {
                Text(p.notas, style = MaterialTheme.typography.bodySmall, color = gris, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HojaProveedor(inicial: Proveedor, onCancelar: () -> Unit, onGuardar: (Proveedor) -> Unit) {
    var p by remember(inicial.id) { mutableStateOf(inicial) }
    HojaForma(
        titulo = if (inicial.nombre.isBlank()) "Nuevo proveedor" else "Editar proveedor",
        accion = "Guardar",
        habilitado = p.nombre.isNotBlank(),
        onCancelar = onCancelar,
        onGuardar = {
            onGuardar(
                p.copy(
                    nombre = p.nombre.trim(),
                    contacto = p.contacto.trim(),
                    telefono = p.telefono.trim(),
                    correo = p.correo.trim(),
                    notas = p.notas.trim(),
                ),
            )
        },
    ) {
        GrupoForma("Datos") {
            CampoForma("Nombre", p.nombre, { p = p.copy(nombre = it) })
            CampoForma("Persona de contacto", p.contacto, { p = p.copy(contacto = it) })
            CampoForma("Teléfono", p.telefono, { p = p.copy(telefono = it) }, teclado = KeyboardType.Phone)
            CampoForma("Correo", p.correo, { p = p.copy(correo = it) }, teclado = KeyboardType.Email)
            CampoForma(
                "Días de entrega",
                p.diasEntrega?.toString() ?: "",
                { t -> p = p.copy(diasEntrega = t.filter { it in '0'..'9' }.take(3).toIntOrNull()) },
                teclado = KeyboardType.Number,
            )
        }
        GrupoForma(null) {
            val opciones = listOf(OpcionElegir("NINGUNA", "No, le escribo yo")) + Tienda.entries.map { OpcionElegir(it.name, it.nombre) }
            CampoElegir(
                "Carrito en línea", Tienda.de(p)?.nombre ?: "No, le escribo yo", opciones, p.tienda.ifEmpty { "NINGUNA" },
                { id -> if (id != null) p = p.copy(tienda = if (id == "NINGUNA") "" else id) },
            )
        }
        GrupoForma(null) {
            CampoForma("Notas", p.notas, { p = p.copy(notas = it) }, lineas = 3)
        }
    }
}

// ---------------------------------------------------------------------------
// Catálogo de sistemas
// ---------------------------------------------------------------------------

private val CATEGORIAS = listOf("Sistemas", "Filtros de repuesto", "Conexiones y accesorios", "Sal")

private fun ordenCategoria(categoria: String): Int = CATEGORIAS.indexOf(categoria).let { if (it < 0) 99 else it }

@Composable
fun SistemasScreen(repo: Repositorio, padding: PaddingValues) {
    val vibrar = LocalHapticFeedback.current
    var editando by remember { mutableStateOf<Sistema?>(null) }
    val puedeEditar = repo.esDueno
    val context = LocalContext.current
    var cargadas by remember { mutableStateOf<Int?>(null) }
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val texto = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            cargadas = repo.importar(texto.orEmpty())
        }
    }
    cargadas?.let { n ->
        AlertDialog(
            onDismissRequest = { cargadas = null }, title = { Text("Catálogo cargado") }, text = { Text("$n productos con foto y precio.") },
            confirmButton = { TextButton({ cargadas = null }) { Text("Listo") } },
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "nota") {
            Tarjeta(fondo = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "Sacado de tus facturas. El costo es lo que pagas por unidad, ya con descuento o por caja.",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
        if (puedeEditar) items(repo.catalogosPorCargar, key = { "cargar" + it.name }) { c ->
            BotonCapsula("Cargar las ${c.cuantas} piezas de ${c.tienda}", Icons.Outlined.Download, { cargadas = cargarCatalogo(context, repo, c) })
        }
        if (puedeEditar) item(key = "archivo") {
            BotonCapsula("Cargar catálogo desde un archivo", Icons.Outlined.FileOpen, { elegir.launch(arrayOf("application/json", "text/*", "application/octet-stream")) })
        }
        val primero = repo.proveedores.firstOrNull()
        if (puedeEditar && primero != null) {
            item(key = "agregar") {
                BotonCapsula(
                    "Agregar sistema",
                    Icons.Outlined.Add,
                    { editando = Sistema(id = repo.nuevoId(), nombre = "", proveedorId = primero.id) },
                )
            }
        }
        repo.proveedores.forEach { p ->
            val suyos = repo.sistemas.filter { it.proveedorId == p.id }
                .sortedWith(compareBy<Sistema>({ ordenCategoria(it.categoria) }, { it.nombre }))
            if (suyos.isNotEmpty()) {
                item(key = "t" + p.id) { TituloSeccion(p.nombre, icono = Icons.Outlined.Store) }
                item(key = "s" + p.id) {
                    Tarjeta {
                        Column(Modifier.fillMaxWidth()) {
                            suyos.forEachIndexed { i, s ->
                                if (i > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                FilaSistema(s, onClick = if (puedeEditar) ({ editando = s }) else null)
                            }
                        }
                    }
                }
            }
        }
    }

    editando?.let { s ->
        HojaSistema(
            repo,
            s,
            onCancelar = { editando = null },
            onGuardar = {
                editando = null
                repo.guardarSistema(it)
                vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
            },
        )
    }
}

@Composable
private fun FilaSistema(s: Sistema, onClick: (() -> Unit)?) {
    val toque = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Row(
        Modifier.fillMaxWidth().then(toque).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FotoPieza(s, 60.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(s.nombre, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                listOf(s.codigo.ifBlank { "Sin código" }, s.categoria).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (s.costo.isNotBlank()) {
            Text(s.costo, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun HojaSistema(repo: Repositorio, inicial: Sistema, onCancelar: () -> Unit, onGuardar: (Sistema) -> Unit) {
    var s by remember(inicial.id) { mutableStateOf(inicial) }
    var buscando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val alcance = rememberCoroutineScope()
    val esAmazon = repo.proveedor(s.proveedorId)?.let { Tienda.de(it) } == Tienda.AMAZON
    fun limpio() = s.copy(nombre = s.nombre.trim(), codigo = s.codigo.trim(), modelo = s.modelo.trim(), costo = s.costo.trim(), enlace = s.enlace.trim())
    HojaForma(
        titulo = if (inicial.nombre.isBlank()) "Nuevo sistema" else "Editar sistema",
        accion = if (buscando) "Buscando…" else "Guardar",
        habilitado = s.nombre.isNotBlank() && !buscando,
        onCancelar = onCancelar,
        onGuardar = {
            // El enlace corto de "Compartir" se cambia por el del producto; si no se puede, se avisa una vez y se guarda igual.
            if (!esAmazon || s.enlace.isBlank() || aviso != null) onGuardar(limpio())
            else {
                buscando = true
                alcance.launch {
                    val enlace = withContext(Dispatchers.IO) { Tienda.resolver(s.enlace) }
                    buscando = false
                    s = s.copy(enlace = enlace)
                    if (Tienda.asin(s) != null) onGuardar(limpio())
                    else aviso = "No encontré el código del producto en ese enlace, así que no irá al carrito. Prueba con el enlace de la página del producto, o toca Guardar otra vez para dejarlo así."
                }
            }
        },
    ) {
        GrupoForma("Producto") {
            CampoForma("Nombre", s.nombre, { s = s.copy(nombre = it) }, lineas = 2)
            CampoForma(
                "Código del proveedor",
                s.codigo,
                { s = s.copy(codigo = it) },
                mayusculas = KeyboardCapitalization.Characters,
            )
            if (esAmazon || s.enlace.isNotBlank()) {
                CampoForma("Enlace del producto", s.enlace, { s = s.copy(enlace = it); aviso = null }, teclado = KeyboardType.Uri, ejemplo = "Pega el enlace de Amazon")
                aviso?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = LocalColoresEstado.current.alertaTexto) }
            }
            CampoForma("Modelo", s.modelo, { s = s.copy(modelo = it) })
            CampoForma("Para qué sirve", s.descripcion, { s = s.copy(descripcion = it) }, lineas = 3)
            CampoForma("Piezas por caja", if (s.caja > 0) "${s.caja}" else "", { t -> s = s.copy(caja = t.filter { it in '0'..'9' }.take(4).toIntOrNull() ?: 0) }, teclado = KeyboardType.Number)
            CampoForma("Costo", s.costo, { s = s.copy(costo = it) }, teclado = KeyboardType.Decimal)
        }
        GrupoForma("Dónde va") {
            CampoElegir(
                "Categoría",
                s.categoria,
                CATEGORIAS.map { OpcionElegir(it, it) },
                s.categoria,
                { id -> if (id != null) s = s.copy(categoria = id) },
            )
            CampoElegir(
                "Proveedor",
                repo.proveedor(s.proveedorId)?.nombre ?: "Elegir…",
                repo.proveedores.map { OpcionElegir(it.id, it.nombre) },
                s.proveedorId,
                { id -> if (id != null) s = s.copy(proveedorId = id) },
            )
        }
    }
}
