package com.crystalclear.crm.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.crystalclear.crm.ui.components.unirDictado
import com.crystalclear.crm.ui.components.IconoDictar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.ConQuienConsulta
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.ResultadoLlamada
import com.crystalclear.crm.data.Seguimiento
import com.crystalclear.crm.ui.components.Avatar
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.iconoResultado
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDateTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegistrarScreen(
    repo: Repositorio,
    clienteId: String,
    padding: PaddingValues,
    onGuardado: (proxima: LocalDateTime?, nombre: String) -> Unit,
) {
    val cl = repo.cliente(clienteId) ?: return
    val ahora = remember { LocalDateTime.now() }
    var resultado by remember { mutableStateOf<ResultadoLlamada?>(null) }
    var conQuien by remember { mutableStateOf(ConQuienConsulta.PAREJA) }
    var cambioManual by remember { mutableStateOf<LocalDateTime?>(null) }
    var nota by remember { mutableStateOf("") }

    val sugerencia = resultado?.let { Seguimiento.sugerir(it, ahora, conQuien) }
    val proxima = cambioManual ?: sugerencia?.fecha
    val c = LocalColoresEstado.current

    Column(Modifier.fillMaxSize().padding(padding)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Con quién es la llamada.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(cl.nombre, 44.dp)
                Column(Modifier.weight(1f)) {
                    Text(cl.nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (cl.telefono.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.Phone, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Text(cl.telefono, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            EtiquetaPaso("¿Cómo te fue?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ResultadoLlamada.entries.forEach { r ->
                    FilterChip(
                        selected = resultado == r,
                        onClick = { resultado = r; cambioManual = null },
                        label = { Text(r.etiqueta, Modifier.padding(vertical = 10.dp)) },
                        leadingIcon = { Icon(iconoResultado(r), null, Modifier.size(FilterChipDefaults.IconSize)) },
                        colors = coloresChip(),
                    )
                }
            }

            AnimatedVisibility(
                visible = resultado == ResultadoLlamada.LO_VA_A_CONSULTAR,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EtiquetaPaso("¿Con quién lo va a consultar?")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConQuienConsulta.entries.forEach { q ->
                            FilterChip(
                                selected = conQuien == q,
                                onClick = { conQuien = q },
                                label = { Text(q.etiqueta) },
                                leadingIcon = { Icon(iconoConQuien(q), null, Modifier.size(FilterChipDefaults.IconSize)) },
                                colors = coloresChip(),
                            )
                        }
                    }
                }
            }

            when {
                resultado == null -> {}
                proxima != null -> Card(
                    modifier = Modifier.fillMaxWidth().animateContentSize(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MosaicoIcono(
                                Icons.Outlined.NotificationsActive,
                                fondo = MaterialTheme.colorScheme.primary,
                                tinte = MaterialTheme.colorScheme.onPrimary,
                                tamano = 40.dp,
                                circular = true,
                            )
                            Text(
                                if (cambioManual == null) "Próxima llamada sugerida" else "Próxima llamada",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            Formato.diaYHora(proxima),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (cambioManual == null && sugerencia != null) {
                            Text(
                                sugerencia.motivo + " Te aviso 15 minutos antes. Si no la registras, al día siguiente pasa a Atrasadas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val coloresBoton = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = c.acentoTexto,
                            )
                            Button(
                                { cambioManual = Seguimiento.sumarDiasHabiles(ahora.toLocalDate(), 1).atTime(Seguimiento.MANANA) },
                                colors = coloresBoton,
                                shape = MaterialTheme.shapes.small,
                            ) { Text("Mañana") }
                            Button(
                                { cambioManual = ahora.toLocalDate().plusWeeks(1).atTime(Seguimiento.MANANA) },
                                colors = coloresBoton,
                                shape = MaterialTheme.shapes.small,
                            ) { Text("En 1 semana") }
                            // TODO: selector de fecha y hora (DatePicker + TimePicker de Material 3).
                        }
                    }
                }
                else -> {
                    val vendido = resultado == ResultadoLlamada.VENDIDO
                    val fondo: Color = if (vendido) c.bienFondo else c.neutroFondo
                    val color: Color = if (vendido) c.bienTexto else c.neutroTexto
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = fondo),
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MosaicoIcono(
                                if (vendido) Icons.Outlined.Celebration else Icons.Outlined.Block,
                                fondo = MaterialTheme.colorScheme.surface,
                                tinte = color,
                                tamano = 40.dp,
                                circular = true,
                            )
                            Text(
                                if (vendido) "Sin próxima llamada. Recuerda agregar el sistema en Compras."
                                else "Sin próxima llamada. El cliente pasa a Perdido y deja de salir en Hoy.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = color,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = nota, onValueChange = { nota = it },
                modifier = Modifier.fillMaxWidth().height(120.dp),
                label = { Text("Nota (opcional)") },
                placeholder = { Text("Escribe o dicta lo que hablaron") },
                trailingIcon = { IconoDictar { nota = unirDictado(nota, it) } },
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        }
        Button(
            onClick = {
                val r = resultado ?: return@Button
                repo.registrarLlamada(cl.id, r, proxima, nota)
                onGuardado(proxima, cl.nombre)
            },
            enabled = resultado != null,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(Icons.Outlined.Check, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Guardar", style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun iconoConQuien(q: ConQuienConsulta): ImageVector = when (q) {
    ConQuienConsulta.PAREJA -> Icons.Outlined.FavoriteBorder
    ConQuienConsulta.FAMILIA -> Icons.Outlined.Home
    ConQuienConsulta.OTRA_PERSONA -> Icons.Outlined.Person
}

@Composable
private fun EtiquetaPaso(texto: String) {
    Text(
        texto.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
