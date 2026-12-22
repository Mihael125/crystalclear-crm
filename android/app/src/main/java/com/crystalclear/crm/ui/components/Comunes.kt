package com.crystalclear.crm.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhoneDisabled
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Voicemail
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crystalclear.crm.R
import com.crystalclear.crm.data.EstadoCliente
import com.crystalclear.crm.data.ResultadoLlamada
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val Espanol: Locale = Locale.forLanguageTag("es-MX")

object Formato {
    private val hora = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun hora(f: LocalDateTime): String = hora.format(f).lowercase().replace("am", "a. m.").replace("pm", "p. m.")

    fun diaCorto(f: LocalDate): String =
        "${f.dayOfMonth} ${f.month.getDisplayName(TextStyle.SHORT, Espanol).trimEnd('.')}"

    fun diaLargo(f: LocalDate): String {
        val dia = f.dayOfWeek.getDisplayName(TextStyle.FULL, Espanol).replaceFirstChar { it.uppercase() }
        return "$dia ${f.dayOfMonth} de ${f.month.getDisplayName(TextStyle.FULL, Espanol)}"
    }

    fun diaYHora(f: LocalDateTime): String {
        val hoy = LocalDate.now()
        val dia = when (f.toLocalDate()) {
            hoy -> "Hoy"
            hoy.plusDays(1) -> "Mañana"
            else -> {
                val nombre = f.dayOfWeek.getDisplayName(TextStyle.FULL, Espanol).replaceFirstChar { it.uppercase() }
                "$nombre ${diaCorto(f.toLocalDate())}"
            }
        }
        return "$dia, ${hora(f)}"
    }
}

// ---------------------------------------------------------------------------
// Ayudas visuales
// ---------------------------------------------------------------------------

/** Ícono que representa cada resultado de llamada. */
fun iconoResultado(r: ResultadoLlamada): ImageVector = when (r) {
    ResultadoLlamada.CONTESTO -> Icons.Outlined.Call
    ResultadoLlamada.NO_CONTESTO -> Icons.Outlined.PhoneDisabled
    ResultadoLlamada.BUZON -> Icons.Outlined.Voicemail
    ResultadoLlamada.LO_VA_A_CONSULTAR -> Icons.Outlined.Forum
    ResultadoLlamada.COTIZADO -> Icons.Outlined.Description
    ResultadoLlamada.VENDIDO -> Icons.Outlined.Celebration
    ResultadoLlamada.NO_LE_INTERESA -> Icons.Outlined.Block
}

/** Iniciales para el avatar: primera letra de las dos primeras palabras. */
fun iniciales(nombre: String): String {
    val partes = nombre.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return partes.take(2).mapNotNull { p -> p.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() }
        .joinToString("")
        .ifEmpty { "?" }
}

/** Par (fondo, texto) del avatar, siempre el mismo para el mismo nombre. */
@Composable
fun coloresAvatar(nombre: String): Pair<Color, Color> {
    val paleta = LocalColoresEstado.current.avatares
    val i = (nombre.trim().lowercase().hashCode() and 0x7fffffff) % paleta.size
    return paleta[i]
}

/** Círculo con las iniciales del cliente. */
@Composable
fun Avatar(nombre: String, tamano: Dp = 44.dp, modifier: Modifier = Modifier) {
    val (fondo, texto) = coloresAvatar(nombre)
    Box(
        modifier
            .size(tamano)
            .background(fondo, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            iniciales(nombre),
            color = texto,
            fontSize = (tamano.value * 0.38f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/** Cuadrito redondeado con un ícono adentro. */
@Composable
fun MosaicoIcono(
    icono: ImageVector,
    fondo: Color = MaterialTheme.colorScheme.primaryContainer,
    tinte: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    tamano: Dp = 40.dp,
    circular: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(tamano)
            .background(fondo, if (circular) CircleShape else RoundedCornerShape(tamano * 0.3f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icono, contentDescription = null, tint = tinte, modifier = Modifier.size(tamano * 0.55f))
    }
}

/** La gota de CrystalClear dentro de un cuadrito del color de su fondo (blanco o negro puro). */
@Composable
fun LogoGota(tamano: Dp = 48.dp, modifier: Modifier = Modifier) {
    val c = LocalColoresEstado.current
    Box(
        modifier
            .size(tamano)
            .clip(RoundedCornerShape(tamano * 0.28f))
            .background(c.fondoLogo),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(if (c.oscuro) R.drawable.gota_oscura else R.drawable.gota_clara),
            contentDescription = "CrystalClear",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(tamano * 0.12f),
        )
    }
}

/** Estado vacío: ícono en un círculo suave y una línea amable. */
@Composable
fun EstadoVacio(icono: ImageVector, texto: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MosaicoIcono(
            icono,
            fondo = MaterialTheme.colorScheme.primaryContainer,
            tinte = MaterialTheme.colorScheme.onPrimaryContainer,
            tamano = 64.dp,
            circular = true,
        )
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Colores de chips seleccionables con el azul de la marca. */
@Composable
fun coloresChip(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

/** Palomita al inicio de un chip cuando está seleccionado (null si no lo está). */
fun marcaChip(seleccionado: Boolean): (@Composable () -> Unit)? {
    if (!seleccionado) return null
    return { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
}

// ---------------------------------------------------------------------------
// Piezas comunes
// ---------------------------------------------------------------------------

@Composable
fun Etiqueta(
    texto: String,
    fondo: Color,
    color: Color,
    icono: ImageVector? = null,
    punto: Boolean = false,
) {
    Row(
        Modifier
            .background(fondo, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icono != null) {
            Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        } else if (punto) {
            Box(Modifier.size(6.dp).background(color, CircleShape))
        }
        Text(texto, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
fun EtiquetaEstado(estado: EstadoCliente) {
    val c = LocalColoresEstado.current
    val (fondo, color) = when (estado) {
        EstadoCliente.COTIZADO, EstadoCliente.CONSULTANDO ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        EstadoCliente.VENDIDO, EstadoCliente.INSTALADO -> c.bienFondo to c.bienTexto
        EstadoCliente.PERDIDO -> c.alertaFondo to c.alertaTexto
        else -> c.neutroFondo to c.neutroTexto
    }
    Etiqueta(estado.etiqueta, fondo, color, punto = true)
}

/**
 * Tarjeta base: superficie tonal con una sombra muy suave. Si se pasa [borde]
 * (por ejemplo, el de alerta) se dibuja un contorno de ese color.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tarjeta(
    modifier: Modifier = Modifier,
    borde: Color = Color.Unspecified,
    fondo: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val forma = MaterialTheme.shapes.medium
    val colores = CardDefaults.cardColors(containerColor = fondo)
    val sombra = if (LocalColoresEstado.current.oscuro) 0.dp else 1.dp
    val elevacion = CardDefaults.cardElevation(defaultElevation = sombra, pressedElevation = sombra)
    val contorno = if (borde != Color.Unspecified) BorderStroke(1.dp, borde)
    else if (LocalColoresEstado.current.oscuro) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    else null
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = forma,
            colors = colores,
            elevation = elevacion,
            border = contorno,
        ) { content() }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = forma,
            colors = colores,
            elevation = elevacion,
            border = contorno,
        ) { content() }
    }
}

/** Tarjeta de cliente en Hoy: avatar, nombre, detalle y botón redondo de Registrar. */
@Composable
fun TarjetaLlamada(
    nombre: String,
    detalle: String?,
    hora: String?,
    estado: EstadoCliente?,
    atrasada: Boolean,
    onAbrir: () -> Unit,
    onRegistrar: () -> Unit,
) {
    val c = LocalColoresEstado.current
    Tarjeta(borde = if (atrasada) c.alertaBorde else Color.Unspecified, onClick = onAbrir) {
        Row(
            Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(nombre, 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    nombre,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hora != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Schedule, null, tint = c.acentoTexto, modifier = Modifier.size(16.dp))
                        Text(hora, style = MaterialTheme.typography.labelLarge, color = c.acentoTexto)
                    }
                }
                if (detalle != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (atrasada) {
                            Icon(Icons.Outlined.History, null, tint = c.alertaTexto, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            detalle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (atrasada) c.alertaTexto else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (estado != null) {
                    Box(Modifier.padding(top = 2.dp)) { EtiquetaEstado(estado) }
                }
            }
            FilledIconButton(
                onClick = onRegistrar,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (atrasada) c.alertaBoton else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                ),
            ) {
                Icon(Icons.Outlined.AssignmentTurnedIn, contentDescription = "Registrar llamada de $nombre")
            }
        }
    }
}

@Composable
fun TituloSeccion(
    texto: String,
    color: Color = MaterialTheme.colorScheme.onBackground,
    icono: ImageVector? = null,
    fondoIcono: Color = MaterialTheme.colorScheme.primaryContainer,
    tinteIcono: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        if (icono != null) {
            MosaicoIcono(icono, fondo = fondoIcono, tinte = tinteIcono, tamano = 28.dp)
        }
        Text(texto, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@Composable
fun FilaDato(
    etiqueta: String,
    valor: String,
    colorValor: Color = MaterialTheme.colorScheme.onSurface,
    icono: ImageVector? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icono != null) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        Text(etiqueta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            valor.ifBlank { "—" },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = if (valor.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else colorValor,
            textAlign = TextAlign.End,
        )
    }
}
