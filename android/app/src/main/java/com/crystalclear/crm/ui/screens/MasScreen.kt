package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.crystalclear.crm.data.Miembro
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Rol
import com.crystalclear.crm.ui.components.Etiqueta
import com.crystalclear.crm.ui.components.FotoMiembro
import com.crystalclear.crm.ui.components.LogoGota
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
    onCerrarSesion: () -> Unit,
) {
    val c = LocalColoresEstado.current
    val yo = repo.usuarioActual
    var agregando by remember { mutableStateOf(false) }
    if (agregando) {
        DialogoMiembro(
            onCancelar = { agregando = false },
            onGuardar = { m -> repo.guardarMiembro(m); agregando = false },
        )
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LogoGota(44.dp)
                Text("Más", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
            }
        }

        // Perfil
        item {
            Tarjeta(modifier = Modifier.padding(top = 8.dp), onClick = onPerfil) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    FotoMiembro(yo, 64.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(yo.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (yo.rol == Rol.DUENO) {
                            Etiqueta("Dueño · administrador", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, punto = true)
                        } else {
                            Etiqueta("Equipo", c.neutroFondo, c.neutroTexto, punto = true)
                        }
                    }
                    Icon(Icons.Outlined.Edit, contentDescription = "Editar perfil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { Row(Modifier.padding(top = 12.dp)) { TituloSeccion("Organizar", icono = Icons.Outlined.Inventory2) } }
        item {
            val extra = if (repo.esDueno) " · agregar o editar" else ""
            Opcion(Icons.Outlined.Store, "Proveedores", "${repo.proveedores.size} proveedores$extra", onProveedores)
        }
        item {
            Opcion(Icons.Outlined.Inventory2, "Catálogo de sistemas", "${repo.sistemas.size} sistemas · nombres y códigos", onSistemas)
        }
        item {
            Opcion(Icons.Outlined.AddShoppingCart, "Compra rápida", "Dicta lo que hay que comprar y se acomoda solo", onCompraRapida)
        }

        item { Row(Modifier.padding(top = 12.dp)) { TituloSeccion("Equipo", icono = Icons.Outlined.People) } }
        repo.miembros.forEach { m ->
            item(key = "m" + m.id) {
                Tarjeta {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FotoMiembro(m, 40.dp)
                        Text(m.nombre, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        if (m.rol == Rol.DUENO) {
                            Etiqueta("Dueño", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, punto = true)
                        } else {
                            Etiqueta("Equipo", c.neutroFondo, c.neutroTexto, punto = true)
                        }
                    }
                }
            }
        }
        if (repo.esDueno) {
            item {
                OutlinedButton(
                    { agregando = true },
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) { Icon(Icons.Outlined.PersonAdd, null); Text("  Agregar miembro del equipo") }
            }
        }

        item {
            Tarjeta(modifier = Modifier.padding(top = 16.dp), onClick = onCerrarSesion) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MosaicoIcono(Icons.AutoMirrored.Outlined.Logout, c.alertaFondo, c.alertaTexto)
                    Text("Cerrar sesión", style = MaterialTheme.typography.titleSmall, color = c.alertaTexto)
                }
            }
        }
    }
}

@Composable
private fun Opcion(icono: ImageVector, titulo: String, detalle: String, onClick: () -> Unit) {
    Tarjeta(onClick = onClick) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MosaicoIcono(icono)
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** El Dueño agrega a alguien del equipo con su correo de Google; esa persona ya puede entrar. */
@Composable
private fun DialogoMiembro(onCancelar: () -> Unit, onGuardar: (Miembro) -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var dueno by remember { mutableStateOf(false) }
    val correoOk = correo.trim().contains("@") && correo.trim().contains(".")
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Nuevo miembro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") }, singleLine = true)
                OutlinedTextField(
                    correo, { correo = it }, label = { Text("Correo de Google") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(dueno, { dueno = it })
                    Text("También es administrador (Dueño)")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val c = correo.trim().lowercase()
                    onGuardar(Miembro(c, nombre.trim().ifBlank { c.substringBefore("@") }, c, if (dueno) Rol.DUENO else Rol.EQUIPO))
                },
                enabled = correoOk,
            ) { Text("Agregar") }
        },
        dismissButton = { TextButton(onCancelar) { Text("Cancelar") } },
    )
}
