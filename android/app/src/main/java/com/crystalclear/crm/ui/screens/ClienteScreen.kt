package com.crystalclear.crm.ui.screens

import com.crystalclear.crm.data.llevaFiltros
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AssignmentInd
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.EstadoCliente
import com.crystalclear.crm.data.Llamada
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.ResultadoLlamada
import com.crystalclear.crm.ui.components.Avatar
import com.crystalclear.crm.ui.components.BarraInferior
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.EtapasVenta
import com.crystalclear.crm.ui.components.EtiquetaEstado
import com.crystalclear.crm.ui.components.FondoCristal
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.ImagenArchivo
import com.crystalclear.crm.ui.components.Imagenes
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.components.iconoResultado
import com.crystalclear.crm.ui.components.letraGrande
import com.crystalclear.crm.ui.components.sombraSuave
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// Ayudas
// ---------------------------------------------------------------------------

/** Abre otra app (teléfono, WhatsApp, mapa). Si ninguna puede, lo dice en vez de cerrarse. */
internal fun abrirOtraApp(context: Context, siNoHay: String, vararg intentos: Intent) {
    for (intento in intentos) {
        try {
            context.startActivity(intento)
            return
        } catch (e: ActivityNotFoundException) {
            // Se prueba el siguiente.
        } catch (e: SecurityException) {
            // Una app que no deja abrirse desde fuera.
        }
    }
    Toast.makeText(context, siNoHay, Toast.LENGTH_LONG).show()
}

/** Los últimos diez dígitos, o null si el teléfono está incompleto. */
internal fun diezDigitos(telefono: String): String? =
    telefono.filter { it in '0'..'9' }.takeLast(10).takeIf { it.length == 10 }

private fun marcarNumero(context: Context, telefono: String) {
    val d = diezDigitos(telefono) ?: return
    abrirOtraApp(context, "Este dispositivo no puede hacer llamadas.", Intent(Intent.ACTION_DIAL, Uri.parse("tel:+1$d")))
}

/** Color con significado de cada resultado: azul avanza, verde vendido, ámbar perdido, gris sin respuesta. */
internal class TonoResultado(val fondo: Color, val texto: Color, val firme: Color)

@Composable
internal fun tonoResultado(r: ResultadoLlamada): TonoResultado {
    val c = LocalColoresEstado.current
    return when (r) {
        ResultadoLlamada.VENDIDO -> TonoResultado(c.bienFondo, c.bienTexto, c.verdeFirme)
        ResultadoLlamada.NO_LE_INTERESA -> TonoResultado(c.alertaFondo, c.alertaTexto, c.alertaFirme)
        ResultadoLlamada.NO_CONTESTO, ResultadoLlamada.BUZON ->
            TonoResultado(c.neutroFondo, c.neutroTexto, if (c.oscuro) Color(0xFF475569) else Color(0xFF334155))
        ResultadoLlamada.CONTESTO, ResultadoLlamada.LO_VA_A_CONSULTAR, ResultadoLlamada.COTIZADO -> TonoResultado(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary,
        )
    }
}

/** "Miércoles 23 dic, 10:00 a. m.", sin que "a. m." se parta en dos renglones. */
internal fun fechaYHora(f: LocalDateTime): String =
    Formato.diaYHora(f).replace(" a. m.", "\u00A0a.\u00A0m.").replace(" p. m.", "\u00A0p.\u00A0m.")

/** Las fotos viven en la carpeta de la app: así siguen ahí al volver a abrirla. */
private fun fotosDeProyecto(context: Context, clienteId: String): List<File> =
    File(context.filesDir, "fotos/$clienteId").listFiles()
        ?.filter { it.isFile && it.extension == "jpg" && it.length() > 0 }
        ?.sortedWith(compareBy<File>({ it.lastModified() }, { it.name }))
        ?: emptyList()

// ---------------------------------------------------------------------------
// Ficha del cliente (resumen) y ficha completa
// ---------------------------------------------------------------------------

/** Ficha del cliente (resumen) o ficha completa, según [completa]. */
@Composable
fun ClienteScreen(
    repo: Repositorio,
    clienteId: String,
    completa: Boolean,
    padding: PaddingValues,
    onFichaCompleta: () -> Unit,
    onRegistrar: () -> Unit,
    onEditar: () -> Unit,
    onInstalado: () -> Unit,
) {
    val cl = repo.cliente(clienteId)
    if (cl == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            EstadoVacio(Icons.Outlined.Person, if (repo.nube?.llego("clientes") == false) "Cargando…" else "Este cliente ya no existe.")
        }
        return
    }
    val context = LocalContext.current
    val alcance = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var guardando by remember { mutableStateOf(false) }
    var viendo by remember { mutableStateOf<String?>(null) }
    val fotos by produceState(emptyList<File>(), clienteId, version) {
        value = withContext(Dispatchers.IO) { fotosDeProyecto(context, clienteId) }
    }
    val elegirFotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            alcance.launch {
                guardando = true
                val base = System.currentTimeMillis() / 1000
                // Si se sale de la ficha a la mitad, se terminan de guardar todas.
                val fallaron = withContext(Dispatchers.IO + NonCancellable) {
                    uris.withIndex().count { (i, uri) ->
                        val nombre = "$base-" + String.format(Locale.US, "%02d", i)
                        Imagenes.guardar(context, uri, "fotos/$clienteId", nombre) == null
                    }
                }
                guardando = false
                version++
                if (fallaron > 0) {
                    val aviso = if (fallaron == 1) "No se pudo guardar una foto." else "No se pudieron guardar $fallaron fotos."
                    Toast.makeText(context, aviso, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val pedirFotos: () -> Unit = {
        try {
            elegirFotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Este dispositivo no tiene una app de fotos.", Toast.LENGTH_LONG).show()
        }
    }
    val llamadas = repo.llamadasDe(clienteId)

    Column(Modifier.fillMaxSize().padding(padding)) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
            item(key = "cabecera") {
                Box(Modifier.padding(bottom = 18.dp)) { CabeceraCliente(cl, onEditar) }
            }
            if (completa) {
                item(key = "datos") {
                    Box(Modifier.padding(bottom = 18.dp)) { DatosCompletos(cl, onEditar) }
                }
                item(key = "fotos") {
                    Box(Modifier.padding(bottom = 18.dp)) {
                        GaleriaProyecto(fotos, guardando, onVer = { viendo = it }, onAgregar = pedirFotos)
                    }
                }
            } else {
                item(key = "resumen") {
                    Box(Modifier.padding(bottom = 18.dp)) { ResumenCliente(repo, cl, fotos.size, onFichaCompleta, onInstalado) }
                }
            }
            item(key = "historial") {
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TituloSeccion("Historial", icono = Icons.Outlined.History)
                    if (llamadas.isEmpty()) {
                        Text(
                            "Todavía no hay llamadas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            itemsIndexed(llamadas, key = { _, ll -> "ll" + ll.id }) { i, ll ->
                PasoHistorial(ll, ultimo = i == llamadas.lastIndex)
            }
        }
        if (!completa) {
            BarraInferior {
                BotonPrincipal(
                    "Registrar llamada",
                    onRegistrar,
                    Modifier.fillMaxWidth(),
                    icono = Icons.Outlined.AssignmentTurnedIn,
                )
            }
        }
    }

    viendo?.let { ruta ->
        FotoEnGrande(
            ruta,
            onCerrar = { viendo = null },
            onBorrar = {
                viendo = null
                alcance.launch {
                    val borrada = withContext(Dispatchers.IO + NonCancellable) { File(ruta).delete() }
                    if (!borrada) Toast.makeText(context, "No se pudo borrar la foto.", Toast.LENGTH_LONG).show()
                    version++
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Cabecera de cristal
// ---------------------------------------------------------------------------

/** Velo azul hondo debajo del texto: deja el blanco legible hasta en la faceta con más brillo. */
private const val VELO = 0.35f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CabeceraCliente(cl: Cliente, onEditar: () -> Unit) {
    val c = LocalColoresEstado.current
    val forma = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .sombraSuave(forma, 6.dp)
            .clip(forma)
            .background(MaterialTheme.colorScheme.surface)
            .then(if (c.oscuro) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, forma) else Modifier),
    ) {
        Box(Modifier.fillMaxWidth()) {
            FondoCristal(Modifier.matchParentSize(), semilla = 11L, columnas = 6, filas = 4, brillo = 1f)
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(c.cristalHondo.copy(alpha = 0f), c.cristalHondo.copy(alpha = VELO))))
                        .padding(start = 18.dp, end = 14.dp, top = 20.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(Modifier.background(Color.White, CircleShape).padding(3.dp)) { Avatar(cl.nombre, 76.dp) }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(c.cristalHondo.copy(alpha = 0.62f))
                            .clickable(role = Role.Button, onClickLabel = "Editar cliente", onClick = onEditar)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Edit, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Editar", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(c.cristalHondo.copy(alpha = VELO))
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        cl.nombre,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        modifier = Modifier.semantics { heading() },
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EtiquetaEstado(cl.estado)
                        if (cl.ciudad.isNotBlank()) {
                            Row(
                                Modifier.align(Alignment.CenterVertically),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.Place, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(
                                    cl.ciudad,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
        EtapasVenta(cl.estado, Modifier.fillMaxWidth().padding(16.dp))
    }
}

// ---------------------------------------------------------------------------
// Resumen
// ---------------------------------------------------------------------------

@Composable
private fun ResumenCliente(repo: Repositorio, cl: Cliente, cuantasFotos: Int, onFichaCompleta: () -> Unit, onInstalado: () -> Unit) {
    val c = LocalColoresEstado.current
    val datos = listOf(
        DatoFicha("Teléfono", cl.telefono, Icons.Outlined.Phone, telefono = true),
        DatoFicha("Sistema de interés", cl.sistemaInteres, Icons.Outlined.Opacity),
        DatoFicha("Origen", cl.origen, Icons.Outlined.Flag),
        DatoFicha("Asignado a", cl.asignadoA, Icons.Outlined.AssignmentInd),
    )
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ProximaLlamadaFicha(cl)
        AccionesCliente(cl)
        if (cl.enSeguimiento) {
            PrepararLlamada(repo, cl)
            EscribirMensaje(repo, cl)
        }
        if (cl.llevaFiltros) TarjetaFiltros(repo, cl)
        if (cl.estado == EstadoCliente.VENDIDO) {
            BotonPrincipal(
                "Marcar como instalado",
                onInstalado,
                Modifier.fillMaxWidth(),
                icono = Icons.Outlined.Build,
                color = c.verdeFirme,
            )
        }
        Tarjeta {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                ListaDatos(datos)
                if (datos.any { it.valor.isNotBlank() }) DivisorDato()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onFichaCompleta)
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Outlined.Badge, null, tint = c.acentoTexto, modifier = Modifier.size(22.dp))
                    Text("Ficha completa", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.acentoTexto)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.acentoTexto)
                }
            }
        }
        Tarjeta(onClick = onFichaCompleta) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MosaicoIcono(Icons.Outlined.PhotoCamera, tamano = 46.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Fotos del proyecto", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (cuantasFotos) {
                            0 -> "Sin fotos todavía · agregar"
                            1 -> "1 foto"
                            else -> "$cuantasFotos fotos"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Lo que sigue con este cliente, en grande. En ámbar si ya se pasó. */
@Composable
private fun ProximaLlamadaFicha(cl: Cliente) {
    val c = LocalColoresEstado.current
    val proxima = cl.proximaLlamada
    if (proxima != null) {
        val cerrado = cl.estado == EstadoCliente.PERDIDO || cl.estado == EstadoCliente.INSTALADO
        val dias = if (cerrado) 0L else ChronoUnit.DAYS.between(proxima.toLocalDate(), LocalDate.now())
        val tarde = dias > 0
        FranjaProxima(
            icono = if (tarde) Icons.Outlined.EventBusy else Icons.Outlined.Event,
            grande = fechaYHora(proxima),
            detalle = if (!tarde) null else if (dias == 1L) "Atrasada desde ayer" else "Atrasada hace $dias días",
            fondo = if (tarde) c.alertaFondo else MaterialTheme.colorScheme.primaryContainer,
            color = if (tarde) c.alertaTexto else MaterialTheme.colorScheme.onPrimaryContainer,
        )
    } else if (cl.enSeguimiento) {
        FranjaProxima(
            icono = Icons.Outlined.EventBusy,
            grande = "Sin agendar",
            detalle = "Registra una llamada para agendar la siguiente.",
            fondo = c.neutroFondo,
            color = c.neutroTexto,
        )
    }
}

@Composable
private fun FranjaProxima(icono: ImageVector, grande: String, detalle: String?, fondo: Color, color: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(fondo, RoundedCornerShape(20.dp))
            .padding(16.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icono, null, tint = color, modifier = Modifier.padding(top = 2.dp).size(28.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Próxima llamada", style = MaterialTheme.typography.labelLarge, color = color)
            Text(grande, style = MaterialTheme.typography.headlineSmall, color = color)
            if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

@Composable
private fun AccionesCliente(cl: Cliente) {
    val context = LocalContext.current
    val digitos = diezDigitos(cl.telefono)
    val lugar = listOf(cl.direccion, cl.ciudad).filter { it.isNotBlank() }.joinToString(", ")
    val llamar = { marcarNumero(context, cl.telefono) }
    val whatsApp = {
        abrirOtraApp(context, "No hay una app para abrir WhatsApp.", Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/1$digitos")))
    }
    val mapa = {
        val q = Uri.encode(lugar)
        abrirOtraApp(
            context,
            "No hay una app de mapas.",
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$q")),
        )
    }
    // Con letra muy grande, una acción por renglón para que ningún nombre se corte.
    if (letraGrande()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AccionRapida("Llamar", Icons.Outlined.Phone, digitos != null, true, Modifier.fillMaxWidth(), llamar)
            AccionRapida("WhatsApp", Icons.AutoMirrored.Outlined.Chat, digitos != null, true, Modifier.fillMaxWidth(), whatsApp)
            AccionRapida("Mapa", Icons.Outlined.Map, lugar.isNotEmpty(), true, Modifier.fillMaxWidth(), mapa)
        }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val lado = Modifier.weight(1f).fillMaxHeight()
            AccionRapida("Llamar", Icons.Outlined.Phone, digitos != null, false, lado, llamar)
            AccionRapida("WhatsApp", Icons.AutoMirrored.Outlined.Chat, digitos != null, false, lado, whatsApp)
            AccionRapida("Mapa", Icons.Outlined.Map, lugar.isNotEmpty(), false, lado, mapa)
        }
    }
}

@Composable
private fun AccionRapida(
    texto: String,
    icono: ImageVector,
    habilitado: Boolean,
    enRenglon: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val color = LocalColoresEstado.current.acentoTexto
    val forma = RoundedCornerShape(18.dp)
    val base = modifier
        .alpha(if (habilitado) 1f else 0.45f)
        .clip(forma)
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, forma)
        .clickable(enabled = habilitado, role = Role.Button, onClick = onClick)
    if (enRenglon) {
        Row(
            base.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icono, null, tint = color)
            Text(texto, style = MaterialTheme.typography.labelLarge, color = color)
        }
    } else {
        Column(
            base.heightIn(min = 72.dp).padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
        ) {
            Icon(icono, null, tint = color)
            Text(texto, style = MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
        }
    }
}

// ---------------------------------------------------------------------------
// Datos
// ---------------------------------------------------------------------------

private class DatoFicha(val etiqueta: String, val valor: String, val icono: ImageVector, val telefono: Boolean = false)

@Composable
private fun DivisorDato() {
    HorizontalDivider(Modifier.padding(start = 50.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

/** Solo muestra lo que tiene algo escrito. */
@Composable
private fun ListaDatos(datos: List<DatoFicha>) {
    datos.filter { it.valor.isNotBlank() }.forEachIndexed { i, d ->
        if (i > 0) DivisorDato()
        RenglonDato(d)
    }
}

/** Nombre del dato arriba y el valor abajo, con todo el ancho para nombres largos. */
@Composable
private fun RenglonDato(d: DatoFicha) {
    val context = LocalContext.current
    val marcable = d.telefono && diezDigitos(d.valor) != null
    val toque = if (marcable) {
        Modifier.clickable(role = Role.Button, onClickLabel = "Llamar a este número") { marcarNumero(context, d.valor) }
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Row(
        Modifier.fillMaxWidth().then(toque).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(d.icono, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(d.etiqueta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                d.valor,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (marcable) LocalColoresEstado.current.acentoTexto else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SeccionFicha(titulo: String, icono: ImageVector, contenido: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TituloSeccion(titulo, icono = icono)
        Tarjeta { Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { contenido() } }
    }
}

// ---------------------------------------------------------------------------
// Ficha completa
// ---------------------------------------------------------------------------

@Composable
private fun DatosCompletos(cl: Cliente, onEditar: () -> Unit) {
    val contacto = listOf(
        DatoFicha("Teléfono", cl.telefono, Icons.Outlined.Phone, telefono = true),
        DatoFicha("Otro teléfono", cl.otroTelefono, Icons.Outlined.PhoneAndroid, telefono = true),
        DatoFicha("Correo", cl.correo, Icons.Outlined.Email),
        DatoFicha("Dirección", cl.direccion, Icons.Outlined.Home),
        DatoFicha("Ciudad", cl.ciudad, Icons.Outlined.LocationCity),
    )
    val venta = listOf(
        DatoFicha("Próxima llamada", cl.proximaLlamada?.let { fechaYHora(it) } ?: "", Icons.Outlined.Event),
        DatoFicha("Sistema de interés", cl.sistemaInteres, Icons.Outlined.Opacity),
        DatoFicha("Cotización", cl.cotizacion, Icons.Outlined.AttachMoney),
        DatoFicha("Origen", cl.origen, Icons.Outlined.Flag),
        DatoFicha("Referido por", cl.referidoPor, Icons.Outlined.People),
        DatoFicha("Asignado a", cl.asignadoA, Icons.Outlined.AssignmentInd),
    )
    val instalacion = listOf(
        DatoFicha("Sistema instalado", cl.sistemaInstalado, Icons.Outlined.CheckCircle),
        DatoFicha("Fecha de instalación", cl.fechaInstalacion?.let { Formato.dia(it) } ?: "", Icons.Outlined.DateRange),
    )
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (contacto.any { it.valor.isNotBlank() }) {
            SeccionFicha("Contacto", Icons.Outlined.ContactPhone) { ListaDatos(contacto) }
        }
        if (venta.any { it.valor.isNotBlank() }) {
            SeccionFicha("Venta", Icons.Outlined.MonetizationOn) { ListaDatos(venta) }
        }
        if (instalacion.any { it.valor.isNotBlank() }) {
            SeccionFicha("Instalación", Icons.Outlined.Build) { ListaDatos(instalacion) }
        }
        if (cl.notas.isNotBlank()) {
            SeccionFicha("Notas", Icons.Outlined.Description) {
                Text(
                    cl.notas,
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        // Los datos vacíos que sí se pueden llenar ahora desde Editar.
        val sinProxima = cl.estado == EstadoCliente.PERDIDO || cl.estado == EstadoCliente.INSTALADO || cl.estado == EstadoCliente.VENDIDO
        val campos = contacto + venta.filterNot { sinProxima && it.etiqueta == "Próxima llamada" } +
            (if (cl.estado == EstadoCliente.INSTALADO) instalacion else emptyList())
        val faltan = campos.filter { it.valor.isBlank() }.map { it.etiqueta } +
            (if (cl.notas.isBlank()) listOf("Notas") else emptyList())
        if (faltan.isNotEmpty()) SinLlenar(faltan, onEditar)
    }
}

/** Los campos vacíos, juntos y en voz baja. Tocar abre Editar. */
@Composable
private fun SinLlenar(nombres: List<String>, onEditar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "Abrir Editar cliente", onClick = onEditar)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Sin llenar", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                nombres.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("Completar", style = MaterialTheme.typography.labelLarge, color = LocalColoresEstado.current.acentoTexto)
    }
}

// ---------------------------------------------------------------------------
// Fotos del proyecto
// ---------------------------------------------------------------------------

/** Como un portafolio: la primera foto en grande y las demás en cuadrícula. */
@Composable
private fun GaleriaProyecto(fotos: List<File>, guardando: Boolean, onVer: (String) -> Unit, onAgregar: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TituloSeccion("Fotos del proyecto terminado", icono = Icons.Outlined.PhotoCamera)
        val primera = fotos.firstOrNull()
        if (primera == null) {
            AgregarFotosGrande(guardando, onAgregar)
        } else {
            MarcoFoto(primera, 1, fotos.size, Modifier.fillMaxWidth().aspectRatio(1.45f), 20, onVer) {
                FotoNitida(primera.absolutePath, null, Modifier.fillMaxSize(), ContentScale.Crop)
            }
            // La última celda es siempre la de agregar (null).
            val celdas: List<File?> = fotos.drop(1) + listOf<File?>(null)
            celdas.chunked(3).forEachIndexed { renglon, fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fila.forEachIndexed { i, foto ->
                        val celda = Modifier.weight(1f).aspectRatio(1f)
                        if (foto != null) {
                            MarcoFoto(foto, renglon * 3 + i + 2, fotos.size, celda, 14, onVer) {
                                ImagenArchivo(foto.absolutePath, null, Modifier.fillMaxSize())
                            }
                        } else {
                            AgregarFotosChico(guardando, celda, onAgregar)
                        }
                    }
                    repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun MarcoFoto(
    foto: File,
    numero: Int,
    total: Int,
    modifier: Modifier,
    esquina: Int,
    onVer: (String) -> Unit,
    imagen: @Composable () -> Unit,
) {
    val descripcion = remember(foto, numero, total) {
        val dia = LocalDateTime.ofInstant(Instant.ofEpochMilli(foto.lastModified()), ZoneId.systemDefault()).toLocalDate()
        "Ver foto $numero de $total, del ${Formato.diaCorto(dia)}"
    }
    Box(
        modifier
            .clip(RoundedCornerShape(esquina.dp))
            .background(LocalColoresEstado.current.neutroFondo)
            .clickable(role = Role.Button) { onVer(foto.absolutePath) }
            .semantics { contentDescription = descripcion },
    ) { imagen() }
}

@Composable
private fun AgregarFotosChico(guardando: Boolean, modifier: Modifier, onAgregar: () -> Unit) {
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    // Con letra muy grande solo cabe el ícono; el nombre lo sigue diciendo TalkBack.
    val conTexto = LocalDensity.current.fontScale < 1.6f
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(enabled = !guardando, role = Role.Button, onClick = onAgregar)
            .semantics { contentDescription = "Agregar fotos" }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        if (guardando) CircularProgressIndicator(Modifier.size(26.dp), color = color, strokeWidth = 3.dp)
        else Icon(Icons.Outlined.PhotoCamera, null, tint = color)
        if (conTexto) Text(if (guardando) "Guardando" else "Agregar", style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun AgregarFotosGrande(guardando: Boolean, onAgregar: () -> Unit) {
    val color = LocalColoresEstado.current.acentoTexto
    val linea = MaterialTheme.colorScheme.outline
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                val grosor = 1.5.dp.toPx()
                drawRoundRect(
                    color = linea,
                    topLeft = Offset(grosor / 2, grosor / 2),
                    size = Size(size.width - grosor, size.height - grosor),
                    cornerRadius = CornerRadius(20.dp.toPx() - grosor / 2),
                    style = Stroke(grosor, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f)),
                )
            }
            .clickable(enabled = !guardando, role = Role.Button, onClick = onAgregar)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (guardando) CircularProgressIndicator(Modifier.size(32.dp), color = color, strokeWidth = 3.dp)
        else Icon(Icons.Outlined.PhotoCamera, null, tint = color, modifier = Modifier.size(32.dp))
        Text(if (guardando) "Guardando" else "Agregar", style = MaterialTheme.typography.titleMedium, color = color)
        Text(
            "Aquí queda el portafolio de esta instalación.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** La foto con toda la resolución guardada (1600 px); [ImagenArchivo] la reduce para las miniaturas. */
@Composable
private fun FotoNitida(ruta: String, descripcion: String?, modifier: Modifier, escala: ContentScale) {
    val imagen by produceState<ImageBitmap?>(null, ruta) {
        value = withContext(Dispatchers.IO) {
            try {
                BitmapFactory.decodeFile(ruta)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    imagen?.let { Image(bitmap = it, contentDescription = descripcion, modifier = modifier, contentScale = escala) }
}

@Composable
private fun FotoEnGrande(ruta: String, onCerrar: () -> Unit, onBorrar: () -> Unit) {
    var confirmar by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // Sobre negro, la hora y la batería van en blanco.
        val vista = LocalView.current
        SideEffect {
            (vista.parent as? DialogWindowProvider)?.window?.let { ventana ->
                val barras = WindowCompat.getInsetsController(ventana, vista)
                barras.isAppearanceLightStatusBars = false
                barras.isAppearanceLightNavigationBars = false
            }
        }
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onCerrar) { Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = Color.White) }
                IconButton({ confirmar = true }) { Icon(Icons.Outlined.Delete, contentDescription = "Borrar foto", tint = Color.White) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                FotoNitida(ruta, "Foto del proyecto", Modifier.fillMaxSize(), ContentScale.Fit)
            }
        }
        if (confirmar) {
            DialogoConfirmar(
                titulo = "¿Borrar esta foto?",
                texto = "Se borra de este teléfono. No se puede deshacer.",
                accion = "Borrar",
                onConfirmar = { confirmar = false; onBorrar() },
                onCancelar = { confirmar = false },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Historial
// ---------------------------------------------------------------------------

@Composable
private fun PasoHistorial(ll: Llamada, ultimo: Boolean) {
    val tono = tonoResultado(ll.resultado)
    val linea = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val fecha = "${Formato.diaCorto(ll.fecha.toLocalDate())}, ${Formato.hora(ll.fecha)}"
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (!ultimo) {
                    drawRect(linea, topLeft = Offset(18.dp.toPx(), 42.dp.toPx()), size = Size(2.dp.toPx(), (size.height - 46.dp.toPx()).coerceAtLeast(0f)))
                }
            }
            .padding(bottom = if (ultimo) 0.dp else 22.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(38.dp).background(tono.fondo, CircleShape), contentAlignment = Alignment.Center) {
            Icon(iconoResultado(ll.resultado), null, tint = tono.texto, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(ll.resultado.etiqueta, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(
                if (ll.hechaPor.isBlank()) fecha else "$fecha · ${ll.hechaPor}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (ll.nota.isNotBlank()) {
                val forma = RoundedCornerShape(14.dp)
                Text(
                    ll.nota,
                    Modifier
                        .padding(top = 5.dp)
                        .background(MaterialTheme.colorScheme.surface, forma)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, forma)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
