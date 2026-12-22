package com.crystalclear.crm.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.ConQuienConsulta
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.ResultadoLlamada
import com.crystalclear.crm.data.Seguimiento
import com.crystalclear.crm.ui.components.Avatar
import com.crystalclear.crm.ui.components.BotonDictar
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.CampoFechaHora
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.iconoResultado
import com.crystalclear.crm.ui.components.letraGrande
import com.crystalclear.crm.ui.components.marcaChip
import com.crystalclear.crm.ui.components.unirDictado
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDateTime
import kotlinx.coroutines.delay

/** Registrar llamada: cómo fue, cuándo toca la siguiente y una nota. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun RegistrarScreen(
    repo: Repositorio,
    clienteId: String,
    padding: PaddingValues,
    onAgregarCompra: () -> Unit,
    onGuardado: (LocalDateTime?, String) -> Unit,
) {
    val cl = remember(clienteId) { repo.cliente(clienteId) }
    if (cl == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            EstadoVacio(Icons.Outlined.Person, "Este cliente ya no existe.")
        }
        return
    }
    val vibrar = LocalHapticFeedback.current
    val ahora = remember { LocalDateTime.now() }
    var resultado by remember { mutableStateOf<ResultadoLlamada?>(null) }
    var conQuien by remember { mutableStateOf(ConQuienConsulta.PAREJA) }
    var manual by remember { mutableStateOf<LocalDateTime?>(null) }
    var nota by remember { mutableStateOf("") }
    var guardada by remember { mutableStateOf(false) }
    var vendido by remember { mutableStateOf(false) }

    val elegido = resultado
    val sugerencia = elegido?.let { Seguimiento.sugerir(it, ahora, conQuien) }
    val proxima = manual ?: sugerencia?.fecha

    // Al elegir, lo que sigue se asoma completo aunque el botón haya quedado abajo.
    val asomar = remember { BringIntoViewRequester() }
    LaunchedEffect(elegido) {
        if (elegido != null) {
            delay(320)
            asomar.bringIntoView()
        }
    }

    fun guardar() {
        val r = resultado ?: return
        if (guardada) return
        guardada = true
        repo.registrarLlamada(clienteId, r, proxima, nota.trim())
        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
        if (r == ResultadoLlamada.VENDIDO) vendido = true else onGuardado(proxima, cl.nombre)
    }

    PantallaForma(
        padding,
        barra = {
            BotonPrincipal(
                "Guardar",
                { guardar() },
                Modifier.fillMaxWidth(),
                icono = Icons.Outlined.Check,
                habilitado = elegido != null && !guardada,
            )
        },
    ) {
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(cl.nombre, 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(cl.nombre, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                if (cl.telefono.isNotBlank()) {
                    Text(cl.telefono, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "¿Cómo te fue?",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            RejillaResultados(elegido) { r -> resultado = r; manual = null }
        }

        if (elegido != null) {
            Column(
                Modifier.fillMaxWidth().bringIntoViewRequester(asomar).animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AnimatedVisibility(
                    visible = elegido == ResultadoLlamada.LO_VA_A_CONSULTAR,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "¿Con quién lo va a consultar?",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConQuienConsulta.entries.forEach { q ->
                                FilterChip(
                                    selected = conQuien == q,
                                    onClick = { conQuien = q },
                                    label = { Text(q.etiqueta) },
                                    leadingIcon = {
                                        Icon(
                                            if (conQuien == q) Icons.Outlined.Check else iconoConQuien(q),
                                            null,
                                            Modifier.size(FilterChipDefaults.IconSize),
                                        )
                                    },
                                    colors = coloresChip(),
                                )
                            }
                        }
                    }
                }
                if (proxima != null) {
                    TarjetaProxima(proxima, sugerencia?.motivo, ahora, manual) { manual = it }
                } else {
                    CierreLlamada(vendido = elegido == ResultadoLlamada.VENDIDO)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Nota (opcional)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            OutlinedTextField(
                value = nota,
                onValueChange = { nota = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Escribe o dicta lo que hablaron") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
            BotonDictar({ nota = unirDictado(nota, it) })
        }
    }

    if (vendido) {
        val despues = { vendido = false; onGuardado(null, cl.nombre) }
        AlertDialog(
            onDismissRequest = despues,
            title = { Text("¡Vendido!") },
            text = { Text("¿Agregas ahora lo que hay que comprar para este cliente?") },
            confirmButton = {
                TextButton({ vendido = false; onAgregarCompra() }) {
                    Text("Agregar compra", color = LocalColoresEstado.current.acentoTexto)
                }
            },
            dismissButton = {
                TextButton(despues) { Text("Después", color = LocalColoresEstado.current.acentoTexto) }
            },
        )
    }
}

private fun iconoConQuien(q: ConQuienConsulta): ImageVector = when (q) {
    ConQuienConsulta.PAREJA -> Icons.Outlined.FavoriteBorder
    ConQuienConsulta.FAMILIA -> Icons.Outlined.Home
    ConQuienConsulta.OTRA_PERSONA -> Icons.Outlined.Person
}

/** Los resultados en botones grandes, dos por fila, para elegir con el pulgar. */
@Composable
private fun RejillaResultados(elegido: ResultadoLlamada?, onElegir: (ResultadoLlamada) -> Unit) {
    val porFila = if (letraGrande()) 1 else 2
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ResultadoLlamada.entries.chunked(porFila).forEach { fila ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                fila.forEach { r ->
                    BotonResultado(r, elegido == r, Modifier.weight(1f).fillMaxHeight()) { onElegir(r) }
                }
                // El último, si queda solo, conserva su ancho.
                repeat(porFila - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BotonResultado(r: ResultadoLlamada, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tono = tonoResultado(r)
    val forma = RoundedCornerShape(18.dp)
    Row(
        modifier
            .clip(forma)
            .background(if (elegido) tono.firme else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (elegido) tono.firme else MaterialTheme.colorScheme.outlineVariant, forma)
            .selectable(selected = elegido, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(36.dp).background(if (elegido) Color.White.copy(alpha = 0.18f) else tono.fondo, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (elegido) Icons.Outlined.Check else iconoResultado(r),
                contentDescription = null,
                tint = if (elegido) Color.White else tono.texto,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            r.etiqueta,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = if (elegido) Color.White else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaProxima(
    proxima: LocalDateTime,
    motivo: String?,
    ahora: LocalDateTime,
    manual: LocalDateTime?,
    onCambio: (LocalDateTime) -> Unit,
) {
    val context = LocalContext.current
    val manana = Seguimiento.sumarDiasHabiles(ahora.toLocalDate(), 1).atTime(Seguimiento.MANANA)
    val semana = ahora.toLocalDate().plusWeeks(1).atTime(Seguimiento.MANANA)
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Outlined.NotificationsActive,
                    null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    if (manual == null) "Próxima llamada sugerida" else "Próxima llamada",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                fechaYHora(proxima),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (manual == null && motivo != null) {
                Text(
                    "$motivo Te aviso 15 minutos antes. Si no la registras, al día siguiente pasa a Atrasadas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipFecha("Mañana", manual == manana) { onCambio(manana) }
            ChipFecha("En 1 semana", manual == semana) { onCambio(semana) }
        }
        CampoFechaHora("Otra fecha", proxima, { nueva ->
            if (nueva.isBefore(LocalDateTime.now())) {
                Toast.makeText(context, "Esa hora ya pasó. Elige una más adelante.", Toast.LENGTH_LONG).show()
            } else {
                onCambio(nueva)
            }
        })
    }
}

@Composable
private fun ChipFecha(texto: String, elegido: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = elegido,
        onClick = onClick,
        label = { Text(texto) },
        leadingIcon = marcaChip(elegido),
        colors = coloresChip(),
    )
}

/** Cuando ya no toca otra llamada: vendido o perdido. */
@Composable
private fun CierreLlamada(vendido: Boolean) {
    val c = LocalColoresEstado.current
    val color = if (vendido) c.bienTexto else c.alertaTexto
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (vendido) c.bienFondo else c.alertaFondo, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(if (vendido) Icons.Outlined.Celebration else Icons.Outlined.Block, null, tint = color)
        Text(
            if (vendido) "¡Felicidades! Al guardar puedes agregar de una vez el sistema a Compras."
            else "Sin próxima llamada. El cliente pasa a Perdido y deja de salir en Hoy.",
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = color,
        )
    }
}
