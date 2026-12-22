package com.crystalclear.crm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

// Botón principal, barra fija de abajo y campos de formulario.

/** La acción principal de la pantalla, a todo el ancho. Desactivado se ve neutro; [ocupado] conserva su color. */
@Composable
fun BotonPrincipal(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    ocupado: Boolean = false,
    color: Color? = null,
) {
    val c = LocalColoresEstado.current
    val fondo = color ?: MaterialTheme.colorScheme.primary
    val forma = MaterialTheme.shapes.medium
    val encendido = habilitado || ocupado
    Button(
        onClick = onClick,
        enabled = habilitado && !ocupado,
        modifier = modifier
            .fillMaxWidth()
            .sombraSuave(forma, if (encendido) 5.dp else 0.dp, fondo)
            .heightIn(min = 56.dp),
        shape = forma,
        colors = ButtonDefaults.buttonColors(
            containerColor = fondo,
            contentColor = Color.White,
            disabledContainerColor = if (ocupado) fondo else c.neutroFondo,
            disabledContentColor = if (ocupado) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (ocupado) {
            CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
            Spacer(Modifier.width(10.dp))
        } else if (icono != null) {
            Icon(icono, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(texto, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/**
 * Barra fija para los botones de abajo. Va como último hijo de una Column; lo que sube
 * por detrás se desvanece antes de llegar a ella.
 */
@Composable
fun BarraInferior(modifier: Modifier = Modifier, contenido: @Composable RowScope.() -> Unit) {
    val fondo = MaterialTheme.colorScheme.background
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val alto = 16.dp.toPx()
                drawRect(
                    Brush.verticalGradient(listOf(fondo.copy(alpha = 0f), fondo), startY = -alto, endY = 0f),
                    topLeft = Offset(0f, -alto),
                    size = Size(size.width, alto),
                )
                drawRect(fondo)
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = contenido,
    )
}

/** El recuadro de un campo: su nombre arriba, siempre visible, y el valor debajo. */
@Composable
private fun CajaCampo(etiqueta: String, enfocado: Boolean, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val c = LocalColoresEstado.current
    val forma = RoundedCornerShape(14.dp)
    val orilla = if (enfocado) c.acentoTexto else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .background(MaterialTheme.colorScheme.surface, forma)
            .border(if (enfocado) 2.dp else 1.dp, orilla, forma)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(
            etiqueta,
            style = MaterialTheme.typography.labelMedium,
            color = if (enfocado) c.acentoTexto else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        contenido()
    }
}

/** Campo de texto con su nombre siempre visible, aunque ya esté lleno. */
@Composable
fun CampoForma(
    etiqueta: String,
    valor: String,
    onCambio: (String) -> Unit,
    modifier: Modifier = Modifier,
    teclado: KeyboardType = KeyboardType.Text,
    lineas: Int = 1,
    ejemplo: String = "Agregar",
    mayusculas: KeyboardCapitalization = if (teclado == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
) {
    val c = LocalColoresEstado.current
    val interaccion = remember { MutableInteractionSource() }
    val enfocado by interaccion.collectIsFocusedAsState()
    val uno = lineas <= 1
    BasicTextField(
        value = valor,
        onValueChange = onCambio,
        modifier = modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(
            capitalization = mayusculas,
            keyboardType = teclado,
            imeAction = if (uno) ImeAction.Next else ImeAction.Default,
        ),
        singleLine = uno,
        minLines = if (uno) 1 else lineas,
        interactionSource = interaccion,
        cursorBrush = SolidColor(c.acentoTexto),
        decorationBox = { campo ->
            CajaCampo(etiqueta, enfocado) {
                Box(Modifier.fillMaxWidth()) {
                    if (valor.isEmpty()) {
                        Text(ejemplo, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    campo()
                }
            }
        },
    )
}

/** Un campo que no se escribe: al tocarlo abre un selector. */
@Composable
private fun CampoTocable(etiqueta: String, valor: String, icono: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        CajaCampo(etiqueta, enfocado = false) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    valor,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(icono, contentDescription = null, tint = LocalColoresEstado.current.acentoTexto, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Fecha con el calendario de Material. */
@Composable
fun CampoFecha(etiqueta: String, fecha: LocalDate, onCambio: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    CampoTocable(etiqueta, Formato.dia(fecha), Icons.Outlined.DateRange, modifier.fillMaxWidth()) { abierto = true }
    if (abierto) ElegirFecha(fecha, { abierto = false }) { onCambio(it); abierto = false }
}

/** Fecha y hora: dos campos, uno al lado del otro; con letra grande, uno sobre otro. */
@Composable
fun CampoFechaHora(etiqueta: String, fecha: LocalDateTime, onCambio: (LocalDateTime) -> Unit, modifier: Modifier = Modifier) {
    var abreFecha by rememberSaveable { mutableStateOf(false) }
    var abreHora by rememberSaveable { mutableStateOf(false) }
    val dia = Formato.dia(fecha.toLocalDate())
    val hora = Formato.fijo(Formato.hora(fecha))
    if (letraGrande()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CampoTocable(etiqueta, dia, Icons.Outlined.DateRange, Modifier.fillMaxWidth()) { abreFecha = true }
            CampoTocable("Hora", hora, Icons.Outlined.Schedule, Modifier.fillMaxWidth()) { abreHora = true }
        }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CampoTocable(etiqueta, dia, Icons.Outlined.DateRange, Modifier.weight(1.15f)) { abreFecha = true }
            CampoTocable("Hora", hora, Icons.Outlined.Schedule, Modifier.weight(1f)) { abreHora = true }
        }
    }
    if (abreFecha) {
        ElegirFecha(fecha.toLocalDate(), { abreFecha = false }) {
            onCambio(it.atTime(fecha.toLocalTime()))
            abreFecha = false
        }
    }
    if (abreHora) {
        ElegirHora(fecha.toLocalTime(), { abreHora = false }) {
            onCambio(fecha.toLocalDate().atTime(it))
            abreHora = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ElegirFecha(fecha: LocalDate, onCerrar: () -> Unit, onElegir: (LocalDate) -> Unit) {
    // El calendario de Material trabaja con la medianoche UTC del día.
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = fecha.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onCerrar,
        confirmButton = {
            TextButton(
                onClick = {
                    val ms = estado.selectedDateMillis
                    if (ms != null) onElegir(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()) else onCerrar()
                },
            ) { Text("Aceptar", color = LocalColoresEstado.current.acentoTexto) }
        },
        dismissButton = {
            TextButton(onClick = onCerrar) { Text("Cancelar", color = LocalColoresEstado.current.acentoTexto) }
        },
    ) {
        DatePicker(state = estado)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ElegirHora(hora: LocalTime, onCerrar: () -> Unit, onElegir: (LocalTime) -> Unit) {
    val estado = rememberTimePickerState(initialHour = hora.hour, initialMinute = hora.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Elige la hora", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TimePicker(state = estado)
            }
        },
        confirmButton = {
            TextButton(onClick = { onElegir(LocalTime.of(estado.hour, estado.minute)) }) {
                Text("Aceptar", color = LocalColoresEstado.current.acentoTexto)
            }
        },
        dismissButton = {
            TextButton(onClick = onCerrar) { Text("Cancelar", color = LocalColoresEstado.current.acentoTexto) }
        },
    )
}
