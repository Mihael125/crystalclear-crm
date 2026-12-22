package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.crystalclear.crm.ui.components.unirDictado
import com.crystalclear.crm.ui.components.BotonDictar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.EstadoCliente
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.Avatar
import com.crystalclear.crm.ui.components.MosaicoIcono
import java.util.UUID

/**
 * Agregar cliente rápido: se escribe o dicta todo junto y la app lo acomoda.
 * Por ahora el acomodo es básico (teléfono y nombre); con Firebase AI Logic
 * se cambia [organizar] por la versión con IA que entiende todo el texto.
 */
@Composable
fun AgregarRapidoScreen(repo: Repositorio, padding: PaddingValues, onGuardado: (String) -> Unit) {
    var texto by remember { mutableStateOf("") }
    var borrador by remember { mutableStateOf<Cliente?>(null) }

    Column(Modifier.fillMaxSize().padding(padding)) {
        val actual = borrador
        if (actual == null) {
            Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MosaicoIcono(Icons.Outlined.PersonAdd, tamano = 48.dp, circular = true)
                    Text("Escribe o dicta todo lo que sepas", style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f))
                }
                Text("Como te salga, en el orden que sea. La app lo acomoda en la ficha.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = texto, onValueChange = { texto = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    placeholder = { Text("Ej.: Roberto Salinas 832 555 0187, vive en Cypress, lo refirió Ana…") },
                    shape = MaterialTheme.shapes.large,
                    colors = coloresCampo(),
                )
                BotonDictar({ texto = unirDictado(texto, it) })
            }
            Button(
                onClick = { borrador = organizar(texto) },
                enabled = texto.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Outlined.AutoAwesome, null, Modifier.padding(end = 8.dp).size(20.dp))
                Text("Organizar", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (actual.nombre.isNotBlank()) Avatar(actual.nombre, 48.dp)
                    else MosaicoIcono(Icons.Outlined.Person, tamano = 48.dp, circular = true)
                    Text("Revisa y guarda", style = MaterialTheme.typography.headlineSmall)
                }
                Campo("Nombre", actual.nombre, Icons.Outlined.Person) { borrador = actual.copy(nombre = it) }
                Campo("Teléfono", actual.telefono, Icons.Outlined.Phone) { borrador = actual.copy(telefono = it) }
                Campo("Correo", actual.correo, Icons.Outlined.Email) { borrador = actual.copy(correo = it) }
                Campo("Dirección", actual.direccion, Icons.Outlined.Home) { borrador = actual.copy(direccion = it) }
                Campo("Ciudad", actual.ciudad, Icons.Outlined.LocationCity) { borrador = actual.copy(ciudad = it) }
                Campo("Origen", actual.origen, Icons.Outlined.Flag) { borrador = actual.copy(origen = it) }
                Campo("Referido por", actual.referidoPor, Icons.Outlined.PersonAdd) { borrador = actual.copy(referidoPor = it) }
                Campo("Sistema de interés", actual.sistemaInteres, Icons.Outlined.Opacity) { borrador = actual.copy(sistemaInteres = it) }
                Campo("Notas", actual.notas, Icons.Outlined.Edit, lineas = 4) { borrador = actual.copy(notas = it) }
            }
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ borrador = null }, Modifier.height(56.dp), shape = MaterialTheme.shapes.medium) { Text("Volver") }
                Button(
                    onClick = { repo.agregarCliente(actual); onGuardado(actual.id) },
                    enabled = actual.nombre.isNotBlank(),
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Outlined.Check, null, Modifier.padding(end = 8.dp).size(20.dp))
                    Text("Guardar cliente", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun coloresCampo() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
)

@Composable
private fun Campo(etiqueta: String, valor: String, icono: ImageVector, lineas: Int = 1, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor, onValueChange = onCambio, label = { Text(etiqueta) },
        modifier = Modifier.fillMaxWidth(), singleLine = lineas == 1, minLines = lineas,
        leadingIcon = { Icon(icono, null) },
        shape = MaterialTheme.shapes.small,
        colors = coloresCampo(),
    )
}

private val regexTelefono = Regex("""(\+?1[\s.-]?)?\(?(\d{3})\)?[\s.-]?(\d{3})[\s.-]?(\d{4})""")

val CIUDADES_ZONA = listOf("The Woodlands", "Sugar Land", "League City", "Missouri City", "Jersey Village", "Deer Park", "La Porte",
    "New Caney", "Houston", "Tomball", "Cypress", "Spring", "Katy", "Humble", "Kingwood", "Conroe", "Magnolia", "Pearland",
    "Pasadena", "Baytown", "Friendswood", "Richmond", "Rosenberg", "Atascocita", "Klein", "Montgomery", "Waller", "Hockley",
    "Porter", "Fulshear", "Bellaire", "Stafford", "Channelview", "Crosby", "Huffman", "Willis", "Galveston", "Webster",
    "Seabrook", "Hempstead", "Brookshire", "Manvel", "Alvin", "Splendora", "Pinehurst", "Prairie View", "Aldine", "Copperfield",
    "Bridgeland", "Cinco Ranch", "Shenandoah", "Oak Ridge North", "Dickinson", "Texas City", "Santa Fe", "Kemah", "Sealy",
    "Navasota", "Cleveland", "Dayton", "Mont Belvieu", "South Houston", "Galena Park", "Meadows Place", "West University Place",
    "Hedwig Village", "Spring Valley", "Bunker Hill Village", "Piney Point Village", "Hunters Creek Village", "Nassau Bay",
    "Clear Lake", "Rosharon", "Needville", "Sienna")
private const val SUFIJOS_CALLE = "(?:Street|St|Road|Rd|Drive|Dr|Lane|Ln|Avenue|Ave|Av|Boulevard|Blvd|Court|Ct|Way|Parkway|Pkwy|Circle|Cir|Trail|Trl|Highway|Hwy|Freeway|Fwy|Loop|Place|Pl|Terrace|Ter|Crossing|Xing|Bend|Cove|Cv|Run|Path|Pass|Point|Pt|Ridge|Square|Sq|Hollow|Holw|Landing|Ldg|Manor|Walk|Row|Alley|Aly|Expressway|Expy|Trace|Trce|Plaza|Plz)"
private val patronCiudades = CIUDADES_ZONA.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
private val regexDireccion = Regex(
    """\b\d{1,6}\s+(?:[NSEW]\.?\s+|North\s+|South\s+|East\s+|West\s+)?(?:[A-Za-zÀ-ÿ0-9'.-]+\s+){0,4}""" + SUFIJOS_CALLE +
        """\b\.?(?:,?\s*(?:Apt|Apartment|Unit|Suite|Ste|#)\.?\s*#?\s*[A-Za-z0-9-]+)?""", RegexOption.IGNORE_CASE)
private val regexCola = Regex(
    """^\s*,?\s*(?:(""" + patronCiudades + """)\b)?\s*,?\s*(?:(?:TX|Texas)\b\.?)?\s*,?\s*(\d{5})?(?:-\d{4})?""", RegexOption.IGNORE_CASE)
private val regexCiudad = Regex("""\b(""" + patronCiudades + """)\b""", RegexOption.IGNORE_CASE)
private val regexCorreo = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")

/** Acomodo sin IA: saca teléfono, dirección, ciudad, código postal, correo, nombre y "lo refirió X". */
fun organizar(texto: String): Cliente {
    val tel = regexTelefono.find(texto)
    val telefono = tel?.let { "(${it.groupValues[2]}) ${it.groupValues[3]}-${it.groupValues[4]}" } ?: ""
    val resto = if (tel == null) texto else texto.replaceRange(tel.range, " ".repeat(tel.value.length))
    val dir = regexDireccion.find(resto)
    val direccion = dir?.value?.trim(' ', ',', '.') ?: ""
    var ciudad = ""
    var zip = ""
    if (dir != null) {
        regexCola.find(resto.substring(dir.range.last + 1))?.let {
            ciudad = it.groupValues[1]
            zip = it.groupValues[2]
        }
    }
    if (ciudad.isBlank()) ciudad = regexCiudad.find(resto)?.groupValues?.get(1) ?: ""
    ciudad = CIUDADES_ZONA.firstOrNull { it.equals(ciudad, ignoreCase = true) } ?: ciudad
    if (zip.isNotBlank()) ciudad = if (ciudad.isBlank()) "TX $zip" else "$ciudad, TX $zip"
    val correo = regexCorreo.find(texto)?.value ?: ""

    // El nombre son las primeras palabras, antes de cualquier número, teléfono o dirección.
    val corte = listOfNotNull(tel?.range?.first, dir?.range?.first, texto.indexOfFirst { it.isDigit() }.takeIf { it >= 0 })
        .minOrNull() ?: texto.length
    val nombre = texto.substring(0, corte).split(',', '.', '\n').first().trim().split(Regex("\\s+")).take(3).joinToString(" ")
    val referido = Regex("""refiri[oó]\s+([A-ZÁÉÍÓÚÑ][\wáéíóúñ]+(?:\s+[A-ZÁÉÍÓÚÑ][\wáéíóúñ]+)?)""").find(texto)?.groupValues?.get(1) ?: ""
    return Cliente(
        id = UUID.randomUUID().toString(),
        nombre = nombre,
        telefono = telefono,
        correo = correo,
        direccion = direccion,
        ciudad = ciudad,
        origen = if (referido.isNotBlank()) "Referido" else "",
        referidoPor = referido,
        estado = EstadoCliente.NUEVO,
        notas = texto.trim(),
    )
}
