package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.EstadoCliente
import com.crystalclear.crm.data.Organizador
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Seguimiento
import com.crystalclear.crm.ui.components.BarraInferior
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.CampoFecha
import com.crystalclear.crm.ui.components.CampoFechaHora
import com.crystalclear.crm.ui.components.CampoForma
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDate

// ---------------------------------------------------------------------------
// Piezas de formulario que comparten las pantallas de clientes, compras y Más
// ---------------------------------------------------------------------------

/** Contenido que se desliza y, abajo, una acción que el teclado no tapa. */
@Composable
internal fun PantallaForma(
    padding: PaddingValues,
    barra: @Composable RowScope.() -> Unit,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = contenido,
        )
        BarraInferior(contenido = barra)
    }
}

/** Grupo de campos con su título, dentro de una tarjeta. */
@Composable
internal fun GrupoForma(titulo: String?, contenido: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (titulo != null) {
            Text(
                titulo,
                Modifier.padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Tarjeta {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = contenido,
            )
        }
    }
}

/** Botón chico en cápsula, de 48 dp de alto. */
@Composable
internal fun BotonCapsula(
    texto: String,
    icono: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fondo: Color = MaterialTheme.colorScheme.primaryContainer,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(fondo)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icono, null, tint = color, modifier = Modifier.size(18.dp))
        Text(texto, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** Acción que borra: roja en palabras (ámbar de la app) y siempre con confirmación después. */
@Composable
internal fun BotonEliminar(texto: String, onClick: () -> Unit) {
    val c = LocalColoresEstado.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.alertaFondo)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(Icons.Outlined.Delete, null, tint = c.alertaTexto, modifier = Modifier.size(20.dp))
        Text(texto, style = MaterialTheme.typography.titleSmall, color = c.alertaTexto)
    }
}

@Composable
internal fun DialogoConfirmar(
    titulo: String,
    texto: String?,
    accion: String,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
) {
    val cuerpo: (@Composable () -> Unit)? = if (texto == null) null else { { Text(texto) } }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = cuerpo,
        confirmButton = {
            TextButton(onConfirmar) { Text(accion, color = LocalColoresEstado.current.alertaTexto) }
        },
        dismissButton = {
            TextButton(onCancelar) { Text("Cancelar", color = LocalColoresEstado.current.acentoTexto) }
        },
    )
}

/** Una opción de [CampoElegir]. `id` null sirve para "Inventario" o "Nadie". */
internal class OpcionElegir(val id: String?, val nombre: String, val detalle: String = "")

/**
 * Campo que abre una hoja con las opciones. Los nombres largos se leen completos y,
 * si hay muchas opciones, se pueden buscar.
 */
@Composable
internal fun CampoElegir(
    etiqueta: String,
    valor: String,
    opciones: List<OpcionElegir>,
    elegido: String?,
    onElegir: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var abierto by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(14.dp)
    // El mismo recuadro de CampoForma, para que todo el formulario se lea igual.
    Row(
        modifier
            .fillMaxWidth()
            .clip(forma)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), forma)
            .clickable(role = Role.DropdownList, onClickLabel = "Elegir") { abierto = true }
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valor, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
        Icon(Icons.Outlined.ExpandMore, null, tint = LocalColoresEstado.current.acentoTexto)
    }
    if (abierto) {
        HojaElegir(etiqueta, opciones, elegido, onCerrar = { abierto = false }, onElegir = { abierto = false; onElegir(it) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaElegir(
    titulo: String,
    opciones: List<OpcionElegir>,
    elegido: String?,
    onCerrar: () -> Unit,
    onElegir: (String?) -> Unit,
) {
    var busqueda by remember { mutableStateOf("") }
    val visibles = remember(busqueda, opciones) {
        val q = Organizador.normalizar(busqueda.trim())
        if (q.isEmpty()) opciones else opciones.filter { Organizador.normalizar(it.nombre + " " + it.detalle).contains(q) }
    }
    val acento = LocalColoresEstado.current.acentoTexto
    ModalBottomSheet(
        onDismissRequest = onCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().imePadding()) {
            Text(
                titulo,
                Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (opciones.size > 8) {
                OutlinedTextField(
                    value = busqueda,
                    onValueChange = { busqueda = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
                    placeholder = { Text("Buscar") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            }
            LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(bottom = 16.dp)) {
                if (visibles.isEmpty()) {
                    item {
                        Text(
                            "No encontré nada con ese nombre.",
                            Modifier.padding(20.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(visibles) { o ->
                    val activa = o.id == elegido
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = activa, role = Role.RadioButton, onClick = { onElegir(o.id) })
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                o.nombre,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (activa) acento else MaterialTheme.colorScheme.onSurface,
                            )
                            if (o.detalle.isNotBlank()) {
                                Text(o.detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (activa) Icon(Icons.Outlined.Check, null, tint = acento)
                    }
                }
            }
        }
    }
}

/** Formulario corto en una hoja que sube desde abajo, con su acción siempre a la vista. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HojaForma(
    titulo: String,
    accion: String,
    habilitado: Boolean,
    onCancelar: () -> Unit,
    onGuardar: () -> Unit,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onCancelar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    titulo,
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(onCancelar) { Text("Cancelar", color = LocalColoresEstado.current.acentoTexto) }
            }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                content = contenido,
            )
            BarraInferior {
                BotonPrincipal(accion, onGuardar, Modifier.fillMaxWidth(), icono = Icons.Outlined.Check, habilitado = habilitado)
            }
        }
    }
}

/** Cantidad con botones de menos y más, de 1 a 999. */
@Composable
internal fun PasoCantidad(cantidad: Int, onCambio: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "Cantidad",
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FilledTonalIconButton({ onCambio(cantidad - 1) }, Modifier.size(48.dp), enabled = cantidad > 1) {
            Icon(Icons.Outlined.Remove, contentDescription = "Menos")
        }
        Text(
            "$cantidad",
            Modifier.padding(horizontal = 6.dp),
            style = MaterialTheme.typography.headlineSmall,
            color = LocalColoresEstado.current.aguaTexto,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        FilledTonalIconButton({ onCambio(cantidad + 1) }, Modifier.size(48.dp), enabled = cantidad < 999) {
            Icon(Icons.Outlined.Add, contentDescription = "Más")
        }
    }
}

/** Renglón completo que se prende y se apaga. */
@Composable
internal fun RenglonInterruptor(texto: String, activo: Boolean, onCambio: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = activo, role = Role.Switch, onValueChange = onCambio)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = activo, onCheckedChange = null)
    }
}

// ---------------------------------------------------------------------------
// Editar cliente
// ---------------------------------------------------------------------------

@Composable
fun EditarClienteScreen(
    repo: Repositorio,
    clienteId: String,
    padding: PaddingValues,
    onListo: () -> Unit,
    onEliminado: () -> Unit,
) {
    val antes = remember(clienteId) { repo.cliente(clienteId) }
    if (antes == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            EstadoVacio(Icons.Outlined.Person, "Este cliente ya no existe.")
        }
        return
    }
    val vibrar = LocalHapticFeedback.current
    var cl by remember(clienteId) { mutableStateOf<Cliente>(antes) }
    var confirmar by remember { mutableStateOf(false) }
    var guardado by remember { mutableStateOf(false) }
    val cerrado = cl.estado == EstadoCliente.PERDIDO || cl.estado == EstadoCliente.INSTALADO

    fun guardar() {
        if (guardado) return
        guardado = true
        var x = cl.copy(nombre = cl.nombre.trim())
        if (x.estado == EstadoCliente.PERDIDO || x.estado == EstadoCliente.INSTALADO) x = x.copy(proximaLlamada = null)
        if (x.estado == EstadoCliente.INSTALADO && x.fechaInstalacion == null) x = x.copy(fechaInstalacion = LocalDate.now())
        // `x` recuerda cómo venía de la nube: el repositorio manda solo lo que cambió aquí.
        repo.guardarCliente(x)
        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
        onListo()
    }

    PantallaForma(
        padding,
        barra = {
            BotonPrincipal(
                "Guardar",
                { guardar() },
                Modifier.fillMaxWidth(),
                icono = Icons.Outlined.Check,
                habilitado = cl.nombre.isNotBlank() && !guardado,
            )
        },
    ) {
        GrupoForma("Contacto") {
            CampoForma("Nombre", cl.nombre, { cl = cl.copy(nombre = it) })
            CampoForma("Teléfono", cl.telefono, { cl = cl.copy(telefono = it) }, teclado = KeyboardType.Phone)
            CampoForma("Otro teléfono", cl.otroTelefono, { cl = cl.copy(otroTelefono = it) }, teclado = KeyboardType.Phone)
            CampoForma("Correo", cl.correo, { cl = cl.copy(correo = it) }, teclado = KeyboardType.Email)
            CampoForma("Dirección", cl.direccion, { cl = cl.copy(direccion = it) })
            CampoForma("Ciudad", cl.ciudad, { cl = cl.copy(ciudad = it) })
        }
        GrupoForma("Venta") {
            CampoElegir(
                "Estado",
                cl.estado.etiqueta,
                EstadoCliente.entries.map { OpcionElegir(it.name, it.etiqueta) },
                cl.estado.name,
                { id -> if (id != null) cl = cl.copy(estado = EstadoCliente.valueOf(id)) },
            )
            val nombres = (repo.miembros.filter { it.activo }.map { it.nombre } + cl.asignadoA).filter { it.isNotBlank() }.distinct().sorted()
            CampoElegir(
                "Asignado a",
                cl.asignadoA.ifBlank { "Nadie" },
                listOf(OpcionElegir("", "Nadie")) + nombres.map { OpcionElegir(it, it) },
                cl.asignadoA,
                { cl = cl.copy(asignadoA = it ?: "") },
            )
            CampoForma("Sistema de interés", cl.sistemaInteres, { cl = cl.copy(sistemaInteres = it) })
            CampoForma("Cotización", cl.cotizacion, { cl = cl.copy(cotizacion = it) })
            CampoForma("Origen", cl.origen, { cl = cl.copy(origen = it) })
            CampoForma("Referido por", cl.referidoPor, { cl = cl.copy(referidoPor = it) })
        }
        if (!cerrado) {
            GrupoForma("Próxima llamada") {
                val proxima = cl.proximaLlamada
                RenglonInterruptor("Agendada", proxima != null) { si ->
                    cl = cl.copy(
                        proximaLlamada = if (si) Seguimiento.sumarDiasHabiles(LocalDate.now(), 1).atTime(Seguimiento.MANANA) else null,
                    )
                }
                if (proxima != null) CampoFechaHora("Cuándo", proxima, { cl = cl.copy(proximaLlamada = it) })
            }
        }
        if (cl.estado == EstadoCliente.INSTALADO) {
            GrupoForma("Instalación") {
                CampoForma("Sistema instalado", cl.sistemaInstalado, { cl = cl.copy(sistemaInstalado = it) })
                CampoFecha("Fecha", cl.fechaInstalacion ?: LocalDate.now(), { cl = cl.copy(fechaInstalacion = it) })
                AjusteFiltros(cl.filtrosCadaMeses) { cl = cl.copy(filtrosCadaMeses = it) }
                if (cl.filtrosCadaMeses > 0) {
                    CampoFecha("Último cambio de filtros", cl.ultimoCambioFiltros ?: cl.fechaInstalacion ?: LocalDate.now(), { cl = cl.copy(ultimoCambioFiltros = it) })
                }
            }
        }
        GrupoForma(null) {
            CampoForma("Notas", cl.notas, { cl = cl.copy(notas = it) }, lineas = 4)
        }
        if (repo.esDueno) BotonEliminar("Eliminar cliente") { confirmar = true }
    }

    if (confirmar) {
        DialogoConfirmar(
            titulo = "¿Eliminar a ${antes.nombre}?",
            texto = "Se borra su ficha y su historial de llamadas. No se puede deshacer. Si solo dejó de interesarle, mejor ponlo en Perdido.",
            accion = "Eliminar para todo el equipo",
            onConfirmar = {
                confirmar = false
                if (!guardado) {
                    guardado = true
                    repo.eliminarCliente(clienteId)
                    onEliminado()
                }
            },
            onCancelar = { confirmar = false },
        )
    }
}

// ---------------------------------------------------------------------------
// Marcar instalado
// ---------------------------------------------------------------------------

@Composable
fun InstaladoScreen(repo: Repositorio, clienteId: String, padding: PaddingValues, onListo: () -> Unit) {
    val cl = remember(clienteId) { repo.cliente(clienteId) }
    if (cl == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            EstadoVacio(Icons.Outlined.Person, "Este cliente ya no existe.")
        }
        return
    }
    val vibrar = LocalHapticFeedback.current
    var sistema by remember(clienteId) {
        // Lo que se le compró; si no hay compras, lo que le interesaba.
        val comprados = repo.compras.filter { it.clienteId == clienteId }
            .mapNotNull { repo.sistema(it.sistemaId) }
            .filter { it.categoria == "Sistemas" }
            .map { it.nombre }
        mutableStateOf(if (comprados.isEmpty()) cl.sistemaInteres else comprados.joinToString(" + "))
    }
    var fecha by remember(clienteId) { mutableStateOf(LocalDate.now()) }
    var filtros by remember(clienteId) { mutableStateOf(cl.filtrosCadaMeses) }
    var guardado by remember { mutableStateOf(false) }

    PantallaForma(
        padding,
        barra = {
            BotonPrincipal(
                "Guardar",
                {
                    if (!guardado) {
                        guardado = true
                        repo.marcarInstalado(clienteId, sistema.trim(), fecha, filtros)
                        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
                        onListo()
                    }
                },
                Modifier.fillMaxWidth(),
                icono = Icons.Outlined.Check,
                habilitado = !guardado,
                color = LocalColoresEstado.current.verdeFirme,
            )
        },
    ) {
        GrupoForma(cl.nombre) {
            CampoForma("Sistema", sistema, { sistema = it }, lineas = 2)
            CampoFecha("Fecha", fecha, { fecha = it })
            AjusteFiltros(filtros) { filtros = it }
        }
    }
}
