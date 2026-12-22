package com.crystalclear.crm.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PhoneDisabled
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Voicemail
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

    private val semana = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

    /** Espacios fijos: así "10:00 a. m." no se parte en dos renglones. */
    fun fijo(t: String): String = t.replace(' ', '\u00A0')

    /** "Hoy", "Mañana", "Mié 23 dic" y, si es de otro año, "Mié 23 dic 2027". */
    fun dia(f: LocalDate, hoy: LocalDate = LocalDate.now()): String = when (f) {
        hoy -> "Hoy"
        hoy.plusDays(1) -> "Mañana"
        else -> {
            val corto = "${semana[f.dayOfWeek.value - 1]} ${diaCorto(f)}"
            fijo(if (f.year == hoy.year) corto else "$corto ${f.year}")
        }
    }

    /** "Hoy, 6:00 p. m.", "Mañana, 10:00 a. m." o "Mié 23 dic, 10:00 a. m." */
    fun cuando(f: LocalDateTime, hoy: LocalDate = LocalDate.now()): String =
        fijo("${dia(f.toLocalDate(), hoy)}, ${hora(f)}")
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

/** Par (fondo, texto) del avatar, siempre el mismo para el mismo nombre (y el mismo que en el iPhone). */
@Composable
fun coloresAvatar(nombre: String): Pair<Color, Color> {
    val paleta = LocalColoresEstado.current.avatares
    var suma = 0L
    var i = 0
    while (i < nombre.length) {
        val letra = nombre.codePointAt(i)
        suma = suma * 31 + letra
        i += Character.charCount(letra)
    }
    val positiva = (if (suma < 0) -suma else suma).toULong()
    return paleta[(positiva % paleta.size.toULong()).toInt()]
}

/** Círculo con las iniciales del cliente. */
@Composable
fun Avatar(nombre: String, tamano: Dp = 44.dp, modifier: Modifier = Modifier) {
    val (fondo, texto) = coloresAvatar(nombre)
    Box(
        modifier
            .size(tamano)
            .background(fondo, CircleShape)
            .border(1.dp, texto.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // El tamaño sale del círculo, no de la letra del sistema: así nunca se sale.
        Text(
            iniciales(nombre),
            modifier = Modifier.clearAndSetSemantics { },
            color = texto,
            fontSize = with(LocalDensity.current) { (tamano * 0.38f).toSp() },
            lineHeight = with(LocalDensity.current) { (tamano * 0.5f).toSp() },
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
            .background(fondo, if (circular) CircleShape else RoundedCornerShape(tamano * 0.32f)),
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

/** Sin nada que mostrar: el ícono descansa sobre ondas de agua. [titulo] es opcional. */
@Composable
fun EstadoVacio(icono: ImageVector, texto: String, modifier: Modifier = Modifier, titulo: String? = null) {
    val onda = LocalColoresEstado.current.acentoTexto
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(width = 180.dp, height = 92.dp)
                .drawBehind {
                    val centro = Offset(size.width / 2, size.height / 2 + 24.dp.toPx())
                    fun ovalo(ancho: Dp, alto: Dp, fuerza: Float) = drawOval(
                        color = onda.copy(alpha = fuerza),
                        topLeft = Offset(centro.x - ancho.toPx() / 2, centro.y - alto.toPx() / 2),
                        size = Size(ancho.toPx(), alto.toPx()),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    ovalo(76.dp, 16.dp, 0.32f)
                    ovalo(122.dp, 26.dp, 0.20f)
                    ovalo(170.dp, 36.dp, 0.10f)
                },
            contentAlignment = Alignment.Center,
        ) {
            MosaicoIcono(icono, tamano = 60.dp, circular = true, modifier = Modifier.offset(y = (-12).dp))
        }
        if (titulo != null) {
            Text(
                titulo,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
        }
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
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurface,
    iconColor = LocalColoresEstado.current.acentoTexto,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
)

/** Palomita al inicio de un chip cuando está seleccionado (null si no lo está). */
fun marcaChip(seleccionado: Boolean): (@Composable () -> Unit)? {
    if (!seleccionado) return null
    return { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
}

// ---------------------------------------------------------------------------
// Piezas comunes
// ---------------------------------------------------------------------------

/** Dato corto con color de significado. Si no cabe, baja a otro renglón en vez de cortarse. */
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
            .background(fondo, RoundedCornerShape(13.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icono != null) {
            Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        } else if (punto) {
            Box(Modifier.size(6.dp).background(color, CircleShape))
        }
        Text(texto, color = color, style = MaterialTheme.typography.labelMedium)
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
 * Tarjeta base. En claro flota con una sombra suave; en oscuro la separa un borde fino.
 * Un [borde] propio (por ejemplo, el de alerta) se ve siempre.
 */
@Composable
fun Tarjeta(
    modifier: Modifier = Modifier,
    borde: Color = Color.Unspecified,
    fondo: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val forma = MaterialTheme.shapes.large
    val colores = CardDefaults.cardColors(containerColor = fondo, contentColor = MaterialTheme.colorScheme.onSurface)
    val plana = CardDefaults.cardElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
    val contorno = if (borde != Color.Unspecified) BorderStroke(1.dp, borde)
    else if (LocalColoresEstado.current.oscuro) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    else null
    val ancho = modifier.fillMaxWidth()
    val base = if (fondo == MaterialTheme.colorScheme.surface) ancho.sombraSuave(forma) else ancho
    if (onClick != null) {
        Card(onClick = onClick, modifier = base, shape = forma, colors = colores, elevation = plana, border = contorno) { content() }
    } else {
        Card(modifier = base, shape = forma, colors = colores, elevation = plana, border = contorno) { content() }
    }
}

/** Advertencia en ámbar: lo que hay que mirar antes de seguir. */
@Composable
fun AvisoAlerta(texto: String, modifier: Modifier = Modifier) {
    val c = LocalColoresEstado.current
    Tarjeta(modifier.semantics { liveRegion = LiveRegionMode.Polite }, borde = c.alertaBorde, fondo = c.alertaFondo) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = c.alertaTexto, modifier = Modifier.size(22.dp))
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = c.alertaTexto, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Llamada en Hoy: nombre, detalle y botón redondo para registrar, siempre a un toque.
 * [avisar] pinta el detalle como alerta aunque la llamada sea de hoy.
 */
@Composable
fun TarjetaLlamada(
    nombre: String,
    detalle: String?,
    hora: String?,
    estado: EstadoCliente?,
    atrasada: Boolean,
    onAbrir: () -> Unit,
    onRegistrar: () -> Unit,
    modifier: Modifier = Modifier,
    conAvatar: Boolean = true,
    avisar: Boolean = false,
) {
    val c = LocalColoresEstado.current
    Tarjeta(modifier, borde = if (atrasada) c.alertaBorde else Color.Unspecified, onClick = onAbrir) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (conAvatar) Avatar(nombre, 46.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(nombre, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (hora != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(hora, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (!detalle.isNullOrBlank()) {
                    Text(
                        detalle,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (atrasada || avisar) c.alertaTexto else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (estado != null) EtiquetaEstado(estado)
            }
            BotonRegistrar(
                Icons.Outlined.Checklist,
                "Registrar llamada: $nombre",
                onRegistrar,
                fondo = if (atrasada) c.alertaBoton else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Botón redondo para registrar. [suave] es la versión de las listas tranquilas. */
@Composable
fun BotonRegistrar(
    icono: ImageVector,
    descripcion: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fondo: Color = MaterialTheme.colorScheme.primary,
    suave: Boolean = false,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(if (suave) 48.dp else 52.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (suave) MaterialTheme.colorScheme.primaryContainer else fondo,
            contentColor = if (suave) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
        ),
    ) {
        Icon(icono, contentDescription = descripcion, modifier = Modifier.size(if (suave) 20.dp else 24.dp))
    }
}

/** Título de sección. Con [fondoIcono] el ícono va en su cuadrito; sin él, suelto y del color del texto. */
@Composable
fun TituloSeccion(
    texto: String,
    color: Color = MaterialTheme.colorScheme.onBackground,
    icono: ImageVector? = null,
    fondoIcono: Color = Color.Unspecified,
    tinteIcono: Color = Color.Unspecified,
    cuenta: Int? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        val tinte = if (tinteIcono != Color.Unspecified) tinteIcono else color
        if (icono != null && fondoIcono != Color.Unspecified) {
            MosaicoIcono(icono, fondo = fondoIcono, tinte = tinte, tamano = 28.dp)
        } else if (icono != null) {
            Icon(icono, contentDescription = null, tint = tinte, modifier = Modifier.size(20.dp))
        }
        Text(texto, style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.weight(1f, fill = false))
        if (cuenta != null) {
            Text("$cuenta", style = MaterialTheme.typography.titleSmall, color = color.copy(alpha = 0.85f))
        }
    }
}

/** Dato con su nombre. Con letra grande el valor baja a su propio renglón. */
@Composable
fun FilaDato(
    etiqueta: String,
    valor: String,
    colorValor: Color = MaterialTheme.colorScheme.onSurface,
    icono: ImageVector? = null,
) {
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val texto = valor.ifBlank { "—" }
    val colorTexto = if (valor.isBlank()) gris else colorValor
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icono != null) {
            Icon(icono, contentDescription = null, tint = gris, modifier = Modifier.size(20.dp))
        }
        if (letraGrande()) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(etiqueta, style = MaterialTheme.typography.bodyMedium, color = gris)
                Text(texto, style = MaterialTheme.typography.titleSmall, color = colorTexto)
            }
        } else {
            Text(etiqueta, style = MaterialTheme.typography.bodyMedium, color = gris)
            Text(
                texto,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = colorTexto,
                textAlign = TextAlign.End,
            )
        }
    }
}
