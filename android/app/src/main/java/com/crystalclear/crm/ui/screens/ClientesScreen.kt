package com.crystalclear.crm.ui.screens

import com.crystalclear.crm.data.llevaFiltros
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.EstadoCliente
import com.crystalclear.crm.data.Organizador
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.Avatar
import com.crystalclear.crm.ui.components.Espanol
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.EtiquetaEstado
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.letraGrande
import com.crystalclear.crm.ui.components.marcaChip
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.text.Collator
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientesScreen(repo: Repositorio, padding: PaddingValues, onAbrirCliente: (String) -> Unit) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf<EstadoCliente?>(null) }
    var soloFiltros by rememberSaveable { mutableStateOf(false) }
    val lista by remember(repo) { derivedStateOf { encontrar(repo.clientes.filter { !soloFiltros || it.llevaFiltros }, busqueda, filtro) } }
    val hoy = LocalDate.now()

    LazyColumn(
        Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
        // Al final queda lugar para el botón flotante.
        contentPadding = PaddingValues(top = 20.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "titulo") {
            Text(
                "Clientes",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
            )
        }
        item(key = "busqueda") { Buscador(busqueda) { busqueda = it } }
        item(key = "filtros") {
            // Los filtros corren de orilla a orilla.
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChipFiltro("Todos", filtro == null && !soloFiltros) { filtro = null; soloFiltros = false }
                ChipFiltro("Con filtros · ${repo.clientes.count { it.llevaFiltros }}", soloFiltros) { soloFiltros = !soloFiltros; filtro = null }
                EstadoCliente.entries.forEach { e ->
                    ChipFiltro("${e.etiqueta} · ${repo.clientes.count { it.estado == e }}", filtro == e) {
                        filtro = if (filtro == e) null else e
                        soloFiltros = false
                    }
                }
            }
        }
        if (lista.isEmpty()) {
            item(key = "vacio") {
                if (repo.clientes.isEmpty()) {
                    EstadoVacio(Icons.Outlined.PersonAdd, "Agrega el primero con el botón azul.", titulo = "Todavía no hay clientes")
                } else {
                    EstadoVacio(Icons.Outlined.People, "No hay clientes que coincidan.")
                }
            }
        } else {
            item(key = "cuantos") {
                Text(
                    if (lista.size == 1) "1 cliente" else "${lista.size} clientes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        items(lista, key = { "c" + it.id }) { cl ->
            FilaCliente(cl, hoy, Modifier.padding(horizontal = 16.dp)) { onAbrirCliente(cl.id) }
        }
    }
}

/** Cada palabra debe aparecer en algún dato, sin importar acentos; con 3 números o más también busca en los teléfonos. */
private fun encontrar(clientes: List<Cliente>, busqueda: String, filtro: EstadoCliente?): List<Cliente> {
    val digitos = busqueda.filter { it.isDigit() }
    val sinBusqueda = busqueda.isBlank()
    val palabras = Organizador.palabras(busqueda)
    val orden = Collator.getInstance(Espanol)
    return clientes.filter { c ->
        when {
            filtro != null && c.estado != filtro -> false
            sinBusqueda -> true
            digitos.length >= 3 && "${c.telefono} ${c.otroTelefono}".filter { it.isDigit() }.contains(digitos) -> true
            else -> {
                val datos = listOf(c.nombre, c.ciudad, c.direccion, c.correo, c.sistemaInteres, c.referidoPor, c.notas)
                val todo = Organizador.normalizar(datos.joinToString(" "))
                palabras.all { todo.contains(it) }
            }
        }
    }.sortedWith { a, b -> orden.compare(a.nombre, b.nombre) }
}

@Composable
internal fun Buscador(texto: String, ejemplo: String = "Nombre, teléfono, ciudad o notas", onCambio: (String) -> Unit) {
    val foco = LocalFocusManager.current
    OutlinedTextField(
        value = texto,
        onValueChange = onCambio,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        placeholder = { Text(ejemplo) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (texto.isEmpty()) null else {
            { IconButton(onClick = { onCambio("") }) { Icon(Icons.Outlined.Close, contentDescription = "Borrar la búsqueda") } }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { foco.clearFocus() }),
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = LocalColoresEstado.current.acentoTexto,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            cursorColor = LocalColoresEstado.current.acentoTexto,
        ),
    )
}

@Composable
private fun ChipFiltro(texto: String, elegido: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = elegido,
        onClick = onClick,
        label = { Text(texto, modifier = Modifier.padding(vertical = 8.dp)) },
        leadingIcon = marcaChip(elegido),
        colors = coloresChip(),
        shape = RoundedCornerShape(20.dp),
    )
}

/** Nombre y estado arriba; ciudad y próxima llamada abajo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilaCliente(cl: Cliente, hoy: LocalDate, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val fecha = cl.proximaLlamada
    val atrasada = fecha != null && cl.estado != EstadoCliente.PERDIDO && cl.estado != EstadoCliente.INSTALADO &&
        fecha.toLocalDate().isBefore(hoy)
    val llamada = when {
        fecha == null -> if (cl.enSeguimiento) "Sin agendar" else null
        atrasada -> Formato.fijo("Atrasada, ${Formato.diaCorto(fecha.toLocalDate())}")
        else -> Formato.cuando(fecha, hoy)
    }
    val ciudad = cl.ciudad.substringBefore(",").trim()

    Tarjeta(modifier, onClick = onClick) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(cl.nombre)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (letraGrande()) {
                    Text(cl.nombre, style = MaterialTheme.typography.titleMedium)
                    EtiquetaEstado(cl.estado)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(cl.nombre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        EtiquetaEstado(cl.estado)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (ciudad.isNotEmpty()) DatoCliente(ciudad, Icons.Outlined.Place, gris)
                    if (llamada != null) {
                        DatoCliente(
                            llamada,
                            if (atrasada) Icons.Filled.Error else Icons.Outlined.DateRange,
                            if (atrasada) LocalColoresEstado.current.alertaTexto else gris,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DatoCliente(texto: String, icono: ImageVector, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icono, null, tint = color, modifier = Modifier.size(15.dp))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = color)
    }
}
