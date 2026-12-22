package com.crystalclear.crm.ui.screens

import com.crystalclear.crm.data.tocanFiltros
import androidx.compose.material.icons.filled.Autorenew
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.crystalclear.crm.R
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.Avatar
import com.crystalclear.crm.ui.components.BarraInferior
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.BotonRegistrar
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.FondoCristal
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TarjetaLlamada
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.components.letraGrande
import com.crystalclear.crm.ui.components.sombraSuave
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** Lo que muestra Hoy en un momento dado, ya filtrado. */
private class AgendaHoy(
    val ahora: LocalDateTime,
    val atrasadas: List<Cliente>,
    val deHoy: List<Cliente>,
    val sinAgendar: List<Cliente>,
    val porInstalar: List<Cliente>,
    val proximas: List<Cliente>,
    val porVencer: Int,
    val filtros: Int,
) {
    /** Lo que más importa ahora: la llamada que ya toca, si no la más atrasada, si no la siguiente de hoy. */
    val foco: Cliente? = deHoy.firstOrNull()?.takeIf { c ->
        val hora = c.proximaLlamada
        hora != null && !hora.isAfter(ahora.plusMinutes(30))
    } ?: atrasadas.firstOrNull() ?: deHoy.firstOrNull()
}

@Composable
fun HoyScreen(
    repo: Repositorio,
    padding: PaddingValues,
    onAbrirCliente: (String) -> Unit,
    onRegistrar: (String) -> Unit,
    onVerLista: () -> Unit,
    onAgregar: () -> Unit,
    onInstalado: (String) -> Unit,
    onFiltros: () -> Unit = {},
) {
    val ahora = rememberAhora()
    val context = LocalContext.current
    val preferencias = remember(context) { context.getSharedPreferences("hoy", Context.MODE_PRIVATE) }
    var soloMias by remember { mutableStateOf(preferencias.getBoolean("soloMias", false)) }
    val hayEquipo = repo.miembros.count { it.activo } > 1

    val yo = repo.usuarioActual.nombre
    val todos = !hayEquipo || !soloMias
    val mios: (Cliente) -> Boolean = { todos || it.asignadoA == yo || it.asignadoA.isEmpty() }
    val a = AgendaHoy(
        ahora = ahora,
        atrasadas = repo.atrasadas(ahora).filter(mios),
        deHoy = repo.llamadasDeHoy(ahora).filter(mios),
        sinAgendar = repo.sinAgendar().filter(mios),
        porInstalar = repo.porInstalar().filter(mios),
        proximas = repo.proximas(ahora).filter(mios),
        porVencer = repo.comprasPorVencer(ahora.toLocalDate()).size,
        filtros = repo.conFiltros().count { mios(it) && it.tocanFiltros(ahora.toLocalDate()) },
    )
    val c = LocalColoresEstado.current

    Column(Modifier.fillMaxSize().padding(padding)) {
        // Sin separación automática: así la línea del tiempo de hoy no se corta entre llamadas.
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        ) {
            item(key = "encabezado") {
                Encabezado(yo, a, onAbrir = onAbrirCliente, onMarcar = { marcar(context, it) })
            }
            if (hayEquipo) {
                item(key = "equipo") {
                    FiltroEquipo(soloMias, Modifier.padding(top = 16.dp)) {
                        soloMias = it
                        preferencias.edit().putBoolean("soloMias", it).apply()
                    }
                }
            }
            item(key = "contadores") {
                Contadores(a.deHoy.size, a.atrasadas.size, a.porVencer, Modifier.padding(top = 16.dp))
            }

            // Lo urgente: tarjetas grandes.
            if (a.atrasadas.isNotEmpty()) {
                item(key = "t-atrasadas") {
                    Box(Modifier.padding(top = 16.dp)) {
                        TituloSeccion("Atrasadas", c.alertaTexto, Icons.Filled.Error, cuenta = a.atrasadas.size)
                    }
                }
                items(a.atrasadas, key = { "a" + it.id }) { cl ->
                    TarjetaLlamada(
                        nombre = cl.nombre, detalle = atraso(cl, ahora), hora = null, estado = null, atrasada = true,
                        onAbrir = { onAbrirCliente(cl.id) }, onRegistrar = { onRegistrar(cl.id) },
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
            item(key = "t-hoy") {
                Box(Modifier.padding(top = 16.dp, bottom = 10.dp)) {
                    TituloSeccion("Llamadas de hoy", icono = Icons.Filled.Call, cuenta = a.deHoy.size.takeIf { it > 0 })
                }
            }
            if (a.deHoy.isEmpty()) {
                item(key = "vacio") {
                    if (repo.clientes.isEmpty()) {
                        EstadoVacio(
                            Icons.Outlined.PersonAdd,
                            "Toca Cliente nuevo: puedes escribirlo, dictarlo o leerlo de una captura.",
                            titulo = "Agrega tu primer cliente",
                        )
                    } else {
                        EstadoVacio(Icons.Outlined.EventAvailable, "No hay llamadas para hoy.")
                    }
                }
            }
            itemsIndexed(a.deHoy, key = { _, cl -> "h" + cl.id }) { i, cl ->
                FilaDeHoy(
                    cl, ahora, primera = i == 0, ultima = i == a.deHoy.lastIndex,
                    onAbrir = { onAbrirCliente(cl.id) }, onRegistrar = { onRegistrar(cl.id) },
                )
            }

            // Lo demás: listas compactas que no compiten con las llamadas.
            if (a.porVencer > 0) {
                item(key = "compras") { 
                    AvisoAgua(
                        Icons.Filled.ShoppingCart, if (a.porVencer == 1) "1 compra vence esta semana" else "${a.porVencer} compras vencen esta semana",
                        "Ver la lista de compra", onVerLista, Modifier.padding(top = 16.dp),
                    )
                }
            }
            if (a.filtros > 0) {
                item(key = "filtros") {
                    AvisoAgua(
                        Icons.Filled.Autorenew,
                        if (a.filtros == 1) "A 1 cliente le toca cambio de filtros" else "A ${a.filtros} clientes les toca cambio de filtros",
                        "Ver cambio de filtros", onFiltros, Modifier.padding(top = 16.dp),
                    )
                }
            }
            if (a.sinAgendar.isNotEmpty()) {
                item(key = "sin-agendar") {
                    GrupoClientes("Sin llamada agendada", Icons.Outlined.EventBusy, a.sinAgendar, ahora, onAbrir = onAbrirCliente, onAccion = onRegistrar)
                }
            }
            if (a.porInstalar.isNotEmpty()) {
                item(key = "por-instalar") {
                    GrupoClientes(
                        "Vendidos por instalar", Icons.Filled.Build, a.porInstalar, ahora,
                        iconoAccion = Icons.Filled.Build, accion = "Marcar instalado",
                        onAbrir = onAbrirCliente, onAccion = onInstalado,
                    )
                }
            }
            if (a.proximas.isNotEmpty()) {
                item(key = "proximas") {
                    GrupoClientes("Próximos 7 días", Icons.Outlined.DateRange, a.proximas, ahora, conFecha = true, onAbrir = onAbrirCliente, onAccion = onRegistrar)
                }
            }
        }
        // Fijo abajo y no flotando: así nunca tapa los botones de registrar llamada.
        BarraInferior { BotonPrincipal("Cliente nuevo", onAgregar, icono = Icons.Outlined.PersonAdd) }
    }
}

// ---------------------------------------------------------------------------
// La hora
// ---------------------------------------------------------------------------

/** La hora de ahora. Se pone al día cada minuto y al volver a la app. */
@Composable
private fun rememberAhora(): LocalDateTime {
    var ahora by remember { mutableStateOf(LocalDateTime.now()) }
    val context = LocalContext.current
    val ciclo = remember(context) { context.duenoDelCiclo()?.lifecycle }
    DisposableEffect(ciclo) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) ahora = LocalDateTime.now()
        }
        ciclo?.addObserver(observador)
        onDispose { ciclo?.removeObserver(observador) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val t = LocalDateTime.now()
            delay(60_050L - t.second * 1000L - t.nano / 1_000_000L)
            ahora = LocalDateTime.now()
        }
    }
    return ahora
}

private fun Context.duenoDelCiclo(): LifecycleOwner? {
    var actual: Context? = this
    while (actual != null) {
        if (actual is LifecycleOwner) return actual
        actual = (actual as? ContextWrapper)?.baseContext
    }
    return null
}

private fun haceCuanto(d: LocalDateTime, ahora: LocalDateTime): String {
    val dias = ChronoUnit.DAYS.between(d.toLocalDate(), ahora.toLocalDate())
    return if (dias == 1L) "Ayer" else "Hace $dias días"
}

/** Solo la ciudad: "Tomball, TX 77375" → "Tomball". */
private fun soloCiudad(c: Cliente): String = c.ciudad.substringBefore(",").trim()

private fun atraso(c: Cliente, ahora: LocalDateTime): String =
    listOf(c.proximaLlamada?.let { haceCuanto(it, ahora) }.orEmpty(), soloCiudad(c)).filter { it.isNotEmpty() }.joinToString(" · ")

private fun digitosTelefono(c: Cliente): String? = c.telefono.filter { it.isDigit() }.takeIf { it.length >= 10 }

/** Abre el marcador con el número puesto; la llamada la confirma la persona. */
private fun marcar(context: Context, digitos: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digitos")))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Este equipo no puede hacer llamadas.", Toast.LENGTH_LONG).show()
    }
}

// ---------------------------------------------------------------------------
// Encabezado
// ---------------------------------------------------------------------------

@Composable
private fun Encabezado(nombre: String, a: AgendaHoy, onAbrir: (String) -> Unit, onMarcar: (String) -> Unit) {
    val forma = RoundedCornerShape(26.dp)
    val saludo = when (a.ahora.hour) {
        in 5..11 -> "Buenos días"
        in 12..18 -> "Buenas tardes"
        else -> "Buenas noches"
    }
    Box(Modifier.fillMaxWidth().sombraSuave(forma, 8.dp).clip(forma)) {
        FondoCristal(Modifier.matchParentSize(), semilla = 23, columnas = 6, filas = 4, brillo = 1f)
        // La imagen trae mucho aire alrededor: la gota ocupa cerca de un tercio del ancho.
        Box(Modifier.matchParentSize()) {
            Image(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 34.dp, y = (-20).dp)
                    .requiredSize(156.dp)
                    .drawBehind {
                        drawCircle(
                            Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0f)),
                                center = center,
                                radius = 62.dp.toPx(),
                            ),
                            radius = 62.dp.toPx(),
                        )
                    },
            )
        }
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(
                    Modifier
                        .padding(end = 78.dp) // lugar para la gota
                        .semantics(mergeDescendants = true) { heading() },
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        Formato.diaLargo(a.ahora.toLocalDate()),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Text("$saludo,\n$nombre", style = MaterialTheme.typography.headlineSmall)
                }
                LoQueSigue(a, onAbrir, onMarcar)
            }
        }
    }
}

private val Ambar = Color(0xFFFFD79A)

/** Una sola cosa: a quién llamar ahora, o que ya no queda nada pendiente. */
@Composable
private fun LoQueSigue(a: AgendaHoy, onAbrir: (String) -> Unit, onMarcar: (String) -> Unit) {
    val cl = a.foco
    val base = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(Color.Black.copy(alpha = 0.26f))
    if (cl == null) {
        Row(
            base.padding(horizontal = 16.dp, vertical = 14.dp).semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.CheckCircle, null, Modifier.size(26.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("No quedan llamadas pendientes", style = MaterialTheme.typography.titleMedium)
                despues(a)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.92f))
                }
            }
        }
        return
    }
    val atrasada = a.atrasadas.any { it.id == cl.id }
    val tinte = if (atrasada) Ambar else Color.White
    Row(
        base
            .clickable(onClickLabel = "Abrir la ficha", role = Role.Button) { onAbrir(cl.id) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(if (atrasada) Icons.Filled.Error else Icons.Filled.Schedule, null, Modifier.size(16.dp), tint = tinte)
                Text(tituloFoco(cl, atrasada, a.ahora), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = tinte)
            }
            Text(cl.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(detalleFoco(cl, atrasada, a.ahora), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.92f))
        }
        val digitos = digitosTelefono(cl)
        if (digitos != null) {
            FilledIconButton(
                onClick = { onMarcar(digitos) },
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color(0xFF083B70)),
            ) {
                Icon(Icons.Filled.Call, contentDescription = "Llamar a ${cl.nombre}", modifier = Modifier.size(24.dp))
            }
        }
    }
}

private fun despues(a: AgendaHoy): String? {
    val sigue = a.proximas.firstOrNull()
    val cuando = sigue?.proximaLlamada
    if (sigue != null && cuando != null) return "Después sigue ${sigue.nombre}: ${Formato.cuando(cuando, a.ahora.toLocalDate())}"
    return when (val n = a.sinAgendar.size) {
        0 -> null
        1 -> "1 cliente no tiene llamada agendada"
        else -> "$n clientes no tienen llamada agendada"
    }
}

private fun tituloFoco(c: Cliente, atrasada: Boolean, ahora: LocalDateTime): String {
    if (atrasada) return "Empieza por esta"
    val d = c.proximaLlamada ?: return "Tu próxima llamada"
    return if (!d.isAfter(ahora.plusMinutes(30))) "Te toca llamar" else "Tu próxima llamada"
}

private fun detalleFoco(c: Cliente, atrasada: Boolean, ahora: LocalDateTime): String {
    val d = c.proximaLlamada ?: return ""
    if (atrasada) return "Atrasada · ${haceCuanto(d, ahora)}"
    val minutos = ceil(Duration.between(ahora, d).toMillis() / 60_000.0).toInt()
    val hora = Formato.fijo(Formato.hora(d))
    return when {
        minutos < 0 -> "Ya pasó la hora: $hora"
        minutos == 0 -> "Ahora · $hora"
        minutos <= 30 -> "En $minutos min · $hora"
        else -> "Hoy, $hora"
    }
}

// ---------------------------------------------------------------------------
// Filtro y contadores
// ---------------------------------------------------------------------------

@Composable
private fun FiltroEquipo(soloMias: Boolean, modifier: Modifier = Modifier, onCambio: (Boolean) -> Unit) {
    val c = LocalColoresEstado.current
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp))
            .padding(3.dp)
            .selectableGroup(),
    ) {
        listOf(false to "Todo el equipo", true to "Solo las mías").forEach { (valor, texto) ->
            val elegido = soloMias == valor
            val forma = RoundedCornerShape(13.dp)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .clip(forma)
                    .background(if (elegido) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .selectable(selected = elegido, role = Role.RadioButton) { onCambio(valor) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    texto,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (elegido) c.acentoTexto else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Los tres números del día en una sola tarjeta. Solo toma color el que pide atención. */
@Composable
private fun Contadores(hoy: Int, atrasadas: Int, porVencer: Int, modifier: Modifier = Modifier) {
    val c = LocalColoresEstado.current
    val datos = listOf(
        Triple(hoy, if (hoy == 1) "llamada hoy" else "llamadas hoy", c.acentoTexto),
        Triple(atrasadas, if (atrasadas == 1) "atrasada" else "atrasadas", c.alertaTexto),
        Triple(porVencer, if (porVencer == 1) "compra por vencer" else "compras por vencer", c.aguaTexto),
    )
    Tarjeta(modifier) {
        if (letraGrande()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                datos.forEach { (n, texto, color) -> Resumen(n, texto, color) }
            }
        } else {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                datos.forEach { (n, texto, color) -> Resumen(n, texto, color, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Resumen(numero: Int, texto: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            "$numero",
            style = MaterialTheme.typography.headlineMedium,
            color = if (numero == 0) MaterialTheme.colorScheme.onSurfaceVariant else color,
        )
        Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------
// Llamadas de hoy
// ---------------------------------------------------------------------------

/** Una llamada de hoy sobre la línea del tiempo: la hora a la izquierda, el punto y su tarjeta. */
@Composable
private fun FilaDeHoy(
    cl: Cliente,
    ahora: LocalDateTime,
    primera: Boolean,
    ultima: Boolean,
    onAbrir: () -> Unit,
    onRegistrar: () -> Unit,
) {
    val c = LocalColoresEstado.current
    val cuando = cl.proximaLlamada ?: ahora
    val pasada = cuando.isBefore(ahora)
    val detalle = listOf(if (pasada) "Ya pasó la hora" else "", soloCiudad(cl)).filter { it.isNotEmpty() }.joinToString(" · ")
    val abajo = if (ultima) 0.dp else 12.dp
    val hora = Formato.hora(cuando)

    if (letraGrande()) {
        TarjetaLlamada(
            nombre = cl.nombre, detalle = detalle, hora = Formato.fijo(hora), estado = cl.estado, atrasada = false,
            onAbrir = onAbrir, onRegistrar = onRegistrar,
            modifier = Modifier.padding(bottom = abajo), conAvatar = false, avisar = pasada,
        )
        return
    }
    val linea = c.acentoTexto.copy(alpha = 0.25f)
    val punto = if (pasada) c.alertaTexto else c.acentoTexto
    val fondo = MaterialTheme.colorScheme.background
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // "6:00 p. m." → "6:00" grande y "p. m." debajo.
        Column(
            Modifier
                .width(50.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
                .padding(top = 13.dp)
                .semantics(mergeDescendants = true) { },
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                hora.substringBefore(' '),
                style = MaterialTheme.typography.titleMedium,
                color = if (pasada) c.alertaTexto else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                Formato.fijo(hora.substringAfter(' ', "")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(
            Modifier
                .width(12.dp)
                .fillMaxHeight()
                .drawBehind {
                    val centro = Offset(size.width / 2, 24.dp.toPx())
                    val desde = if (primera) centro.y else 0f
                    val hasta = if (ultima) centro.y else size.height
                    if (hasta > desde) {
                        drawLine(linea, Offset(centro.x, desde), Offset(centro.x, hasta), strokeWidth = 2.dp.toPx())
                    }
                    drawCircle(fondo, radius = 8.dp.toPx(), center = centro)
                    drawCircle(punto, radius = 5.dp.toPx(), center = centro)
                },
        )
        TarjetaLlamada(
            nombre = cl.nombre, detalle = detalle, hora = null, estado = cl.estado, atrasada = false,
            onAbrir = onAbrir, onRegistrar = onRegistrar,
            modifier = Modifier.weight(1f).padding(bottom = abajo), conAvatar = false, avisar = pasada,
        )
    }
}

// ---------------------------------------------------------------------------
// Listas tranquilas
// ---------------------------------------------------------------------------

/** Clientes en una sola tarjeta con renglones compactos. */
@Composable
private fun GrupoClientes(
    titulo: String,
    icono: ImageVector,
    clientes: List<Cliente>,
    ahora: LocalDateTime,
    conFecha: Boolean = false,
    iconoAccion: ImageVector = Icons.Outlined.Checklist,
    accion: String = "Registrar llamada",
    onAbrir: (String) -> Unit,
    onAccion: (String) -> Unit,
) {
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSeccion(titulo, MaterialTheme.colorScheme.onSurfaceVariant, icono, cuenta = clientes.size)
        Tarjeta {
            Column(Modifier.padding(vertical = 4.dp)) {
                clientes.forEachIndexed { i, cl ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 62.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = "Abrir la ficha") { onAbrir(cl.id) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Avatar(cl.nombre, 36.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(cl.nombre, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                debajo(cl, conFecha, ahora),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BotonRegistrar(iconoAccion, "$accion: ${cl.nombre}", { onAccion(cl.id) }, suave = true)
                    }
                }
            }
        }
    }
}

private fun debajo(c: Cliente, conFecha: Boolean, ahora: LocalDateTime): String {
    val partes = mutableListOf<String>()
    if (conFecha) c.proximaLlamada?.let { partes.add(Formato.cuando(it, ahora.toLocalDate())) }
    partes.add(c.estado.etiqueta)
    if (!conFecha && soloCiudad(c).isNotEmpty()) partes.add(soloCiudad(c))
    return partes.joinToString(" · ")
}

@Composable
private fun AvisoAgua(icono: ImageVector, titulo: String, detalle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalColoresEstado.current
    Tarjeta(modifier, borde = c.aguaFondo, fondo = c.aguaFondo, onClick = onClick) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icono, null, tint = c.aguaTexto)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    titulo,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.aguaTexto,
                )
                Text(detalle, style = MaterialTheme.typography.bodySmall, color = c.aguaTexto)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.aguaTexto)
        }
    }
}
