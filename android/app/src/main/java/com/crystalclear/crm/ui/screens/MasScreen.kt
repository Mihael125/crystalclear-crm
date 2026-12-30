package com.crystalclear.crm.ui.screens

import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Miembro
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Rol
import com.crystalclear.crm.ui.components.CampoForma
import com.crystalclear.crm.ui.components.Etiqueta
import com.crystalclear.crm.ui.components.FotoMiembro
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.theme.LocalColoresEstado

@Composable
fun MasScreen(
    repo: Repositorio,
    padding: PaddingValues,
    onPerfil: () -> Unit,
    onProveedores: () -> Unit,
    onSistemas: () -> Unit,
    onCompraRapida: () -> Unit,
    onFiltros: () -> Unit,
    onArmar: () -> Unit,
    onCerrarSesion: () -> Unit,
) {
    val c = LocalColoresEstado.current
    val yo = repo.usuarioActual
    val vibrar = LocalHapticFeedback.current
    var agregando by remember { mutableStateOf(false) }
    var quitando by remember { mutableStateOf<Miembro?>(null) }
    // Primero quien tiene acceso; adentro, por nombre.
    val equipo = repo.miembros.sortedWith(compareBy<Miembro>({ !it.activo }, { it.nombre.lowercase() }))

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "titulo") {
            Text(
                "Más",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        item(key = "perfil") {
            Tarjeta(onClick = onPerfil) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    FotoMiembro(yo, 72.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(yo.nombre, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                        EtiquetaRol(yo, larga = true)
                        Text(
                            "Ver mi perfil",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Flecha()
                }
            }
        }
        item(key = "t-organizar") { TituloSeccion("Organizar") }
        item(key = "organizar") {
            val proveedores = if (repo.proveedores.size == 1) "1 proveedor" else "${repo.proveedores.size} proveedores"
            val sistemas = if (repo.sistemas.size == 1) "1 sistema" else "${repo.sistemas.size} sistemas"
            Tarjeta {
                Column(Modifier.fillMaxWidth()) {
                    OpcionMas(
                        Icons.Outlined.Store,
                        "Proveedores",
                        proveedores + if (repo.esDueno) " · agregar o editar" else "",
                        onProveedores,
                    )
                    DivisorOpcion()
                    OpcionMas(Icons.Outlined.Inventory2, "Catálogo de sistemas", "$sistemas · nombres y códigos", onSistemas)
                    DivisorOpcion()
                    OpcionMas(Icons.Outlined.GridView, "Armar pedido", "Escoge piezas viendo la foto", onArmar)
                    DivisorOpcion()
                    val conFiltros = repo.conFiltros().size
                    OpcionMas(
                        Icons.Outlined.Autorenew, "Cambio de filtros",
                        if (conFiltros == 1) "1 cliente con recordatorio" else "$conFiltros clientes con recordatorio", onFiltros,
                    )
                    DivisorOpcion()
                    OpcionMas(
                        Icons.Outlined.AddShoppingCart,
                        "Compra rápida",
                        "Dicta lo que hay que comprar y se acomoda solo",
                        onCompraRapida,
                    )
                }
            }
        }
        item(key = "t-equipo") { TituloSeccion("Equipo", icono = Icons.Outlined.People) }
        item(key = "equipo") {
            Tarjeta {
                Column(Modifier.fillMaxWidth()) {
                    equipo.forEachIndexed { i, m ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        FilaMiembro(
                            m,
                            puedeCambiar = repo.esDueno && m.id != yo.id,
                            onQuitar = { quitando = m },
                            onDarAcceso = {
                                repo.guardarMiembro(m.copy(activo = true))
                                vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
                            },
                        )
                    }
                    if (repo.esDueno) {
                        if (equipo.isNotEmpty()) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { agregando = true }
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Outlined.PersonAdd, null, tint = c.acentoTexto)
                            Text("Agregar miembro del equipo", style = MaterialTheme.typography.titleSmall, color = c.acentoTexto)
                        }
                    }
                }
            }
        }
        item(key = "salir") {
            var saliendo by remember { mutableStateOf(false) }
            if (saliendo) DialogoConfirmar(
                titulo = "¿Cerrar sesión?", texto = "Necesitas internet para volver a entrar, y dejarás de recibir avisos.", accion = "Cerrar sesión",
                onConfirmar = { saliendo = false; onCerrarSesion() }, onCancelar = { saliendo = false },
            )
            Tarjeta(modifier = Modifier.padding(top = 12.dp), onClick = { saliendo = true }) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = c.alertaTexto)
                    Text("Cerrar sesión", style = MaterialTheme.typography.titleSmall, color = c.alertaTexto)
                }
            }
        }
    }

    if (agregando) {
        HojaMiembro(
            onCancelar = { agregando = false },
            onGuardar = { m ->
                agregando = false
                repo.guardarMiembro(m)
                vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
            },
        )
    }
    quitando?.let { m ->
        DialogoConfirmar(
            titulo = "¿Quitarle el acceso a ${m.nombre}?",
            texto = "Deja de ver los clientes y las compras. Lo que ya registró se queda.",
            accion = "Quitar acceso",
            onConfirmar = {
                quitando = null
                repo.guardarMiembro(m.copy(activo = false))
            },
            onCancelar = { quitando = null },
        )
    }
}

@Composable
private fun EtiquetaRol(m: Miembro, larga: Boolean = false) {
    val c = LocalColoresEstado.current
    if (!m.activo) {
        Etiqueta("Sin acceso", c.neutroFondo, c.neutroTexto, punto = true)
    } else if (m.rol == Rol.DUENO) {
        Etiqueta(
            if (larga) "Dueño · administrador" else "Dueño",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            punto = true,
        )
    } else {
        Etiqueta("Equipo", c.neutroFondo, c.neutroTexto, punto = true)
    }
}

@Composable
private fun Flecha() {
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DivisorOpcion() {
    HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun OpcionMas(icono: ImageVector, titulo: String, detalle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MosaicoIcono(icono, tamano = 42.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Flecha()
    }
}

@Composable
private fun FilaMiembro(m: Miembro, puedeCambiar: Boolean, onQuitar: () -> Unit, onDarAcceso: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val c = LocalColoresEstado.current
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = if (puedeCambiar) 4.dp else 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FotoMiembro(m, 44.dp, Modifier.alpha(if (m.activo) 1f else 0.5f))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(m.nombre, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (m.correo.isNotBlank()) {
                Text(m.correo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.padding(top = 3.dp)) { EtiquetaRol(m) }
        }
        if (puedeCambiar) {
            Box {
                IconButton({ menu = true }, Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Opciones de ${m.nombre}", tint = c.acentoTexto)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (m.activo) {
                        DropdownMenuItem(
                            text = { Text("Quitar acceso", color = c.alertaTexto) },
                            onClick = { menu = false; onQuitar() },
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Dar acceso otra vez") },
                            onClick = { menu = false; onDarAcceso() },
                        )
                    }
                }
            }
        }
    }
}

/** El Dueño agrega a alguien del equipo con su correo de Google; esa persona ya puede entrar. */
@Composable
private fun HojaMiembro(onCancelar: () -> Unit, onGuardar: (Miembro) -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var dueno by remember { mutableStateOf(false) }
    val limpio = correo.trim().lowercase()
    HojaForma(
        titulo = "Nuevo miembro",
        accion = "Agregar",
        habilitado = Miembro.correoValido(limpio),
        onCancelar = onCancelar,
        onGuardar = {
            onGuardar(
                Miembro(
                    id = limpio,
                    nombre = nombre.trim().ifBlank { limpio.substringBefore("@") },
                    correo = limpio,
                    rol = if (dueno) Rol.DUENO else Rol.EQUIPO,
                ),
            )
        },
    ) {
        GrupoForma(null) {
            CampoForma("Nombre", nombre, { nombre = it })
            CampoForma("Correo de Google", correo, { correo = it }, teclado = KeyboardType.Email, ejemplo = "nombre@gmail.com")
            RenglonInterruptor("También es administrador (Dueño)", dueno) { dueno = it }
        }
        Text(
            "Con ese correo de Google la persona ya puede entrar a la app.",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
