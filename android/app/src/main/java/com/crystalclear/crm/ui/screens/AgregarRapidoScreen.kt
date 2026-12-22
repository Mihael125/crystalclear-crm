package com.crystalclear.crm.ui.screens

import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Captura
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.LineaCaptura
import com.crystalclear.crm.data.Organizador
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Seguimiento
import com.crystalclear.crm.ui.components.AvisoAlerta
import com.crystalclear.crm.ui.components.BarraInferior
import com.crystalclear.crm.ui.components.BotonDictar
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.CampoFechaHora
import com.crystalclear.crm.ui.components.CampoForma
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.components.miniaturaDe
import com.crystalclear.crm.ui.components.unirDictado
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

// Lo que se guarda si se gira el teléfono: los textos de la ficha y los renglones leídos.
private val GuardarBorrador: Saver<Cliente?, ArrayList<String>> = Saver(
    save = { c ->
        c?.let {
            arrayListOf(
                it.id, it.nombre, it.telefono, it.otroTelefono, it.correo, it.direccion,
                it.ciudad, it.origen, it.referidoPor, it.sistemaInteres, it.notas,
            )
        }
    },
    restore = { v ->
        Cliente(
            id = v[0], nombre = v[1], telefono = v[2], otroTelefono = v[3], correo = v[4], direccion = v[5],
            ciudad = v[6], origen = v[7], referidoPor = v[8], sistemaInteres = v[9], notas = v[10],
        )
    },
)

private val GuardarLineas: Saver<List<LineaCaptura>, ArrayList<String>> = Saver(
    save = { lineas -> ArrayList(lineas.map { it.texto }) },
    restore = { v -> v.mapIndexed { i, t -> LineaCaptura(id = i, texto = t) } },
)

/** Cliente nuevo: escrito, dictado o leído de una captura de pantalla. Primero se junta todo; después se revisa y se guarda. */
@Composable
fun AgregarRapidoScreen(
    repo: Repositorio,
    padding: PaddingValues,
    capturaInicial: Uri? = null,
    onGuardado: (String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var texto by rememberSaveable { mutableStateOf("") }
    var borrador by rememberSaveable(stateSaver = GuardarBorrador) { mutableStateOf<Cliente?>(null) }
    var lineas by rememberSaveable(stateSaver = GuardarLineas) { mutableStateOf<List<LineaCaptura>>(emptyList()) }
    var conOtroTelefono by rememberSaveable { mutableStateOf(false) }
    var corregido by rememberSaveable { mutableStateOf(false) }
    var agendar by rememberSaveable { mutableStateOf(true) }
    var fecha by rememberSaveable { mutableStateOf(LocalDateTime.now()) }
    var aviso by rememberSaveable { mutableStateOf<String?>(null) }
    // La imagen que falta por leer: si se gira el teléfono a la mitad, se vuelve a leer.
    var porLeer by rememberSaveable(capturaInicial) { mutableStateOf(capturaInicial) }
    var captura by rememberSaveable { mutableStateOf<Uri?>(null) }
    var confirmarVolver by rememberSaveable { mutableStateOf(false) }
    var guardado by remember { mutableStateOf(false) }
    val leyendo = porLeer != null

    fun organizar(leido: Cliente?) {
        aviso = null
        val escrito = Organizador.cliente(texto)
        val listo = if (leido == null) escrito else Captura.juntar(escrito, leido)
        borrador = listo
        conOtroTelefono = listo.otroTelefono.isNotEmpty()
        corregido = false
        agendar = true
        fecha = Organizador.fechaLlamada(texto) ?: Seguimiento.sumarDiasHabiles(LocalDate.now(), 1).atTime(10, 0)
    }

    fun volver() {
        borrador = null
        lineas = emptyList()
        captura = null
        corregido = false
        confirmarVolver = false
    }

    fun pedirVolver() {
        if (lineas.isEmpty() && !corregido) volver() else confirmarVolver = true
    }

    LaunchedEffect(porLeer) {
        val uri = porLeer ?: return@LaunchedEffect
        aviso = null
        val leidas: List<LineaCaptura>? = try {
            Captura.leer(context, uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (leidas == null) {
            aviso = "No pude abrir esa imagen. Prueba con otra."
        } else if (leidas.isEmpty()) {
            aviso = "No encontré texto en esa imagen. Prueba con una captura más clara."
        } else {
            captura = uri
            lineas = leidas
            organizar(Captura.cliente(leidas, repo.miembros))
        }
        porLeer = null
    }

    val actual = borrador
    BackHandler(enabled = actual != null) { pedirVolver() }

    Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
        if (actual == null) {
            Entrada(
                texto = texto,
                onTexto = { texto = it },
                aviso = aviso,
                leyendo = leyendo,
                onCaptura = { porLeer = it },
                modifier = Modifier.weight(1f),
            )
            BarraInferior {
                BotonPrincipal(
                    "Organizar", { organizar(null) },
                    icono = Icons.Outlined.AutoAwesome,
                    habilitado = texto.isNotBlank() && !leyendo,
                )
            }
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Revisa y guarda",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                repo.duplicado(actual)?.let { otro ->
                    AvisoAlerta("Ese teléfono ya es de ${otro.nombre} (${otro.estado.etiqueta}). Revisa antes de guardarlo dos veces.")
                }
                if (lineas.isNotEmpty()) ResumenCaptura(actual, captura, lineas)
                Ficha(actual, conOtroTelefono) { borrador = it; corregido = true }
                PrimeraLlamada(agendar, { agendar = it }, fecha) { fecha = it }
                CampoForma("Notas", actual.notas, { borrador = actual.copy(notas = it); corregido = true }, lineas = 3)
                if (lineas.isNotEmpty()) TextoLeido(lineas, actual) { borrador = it; corregido = true }
            }
            BarraInferior {
                FilledTonalButton(
                    onClick = { pedirVolver() },
                    modifier = Modifier.heightIn(min = 56.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Volver", style = MaterialTheme.typography.labelLarge)
                }
                BotonPrincipal(
                    "Guardar cliente",
                    {
                        if (!guardado) {
                            guardado = true
                            repo.agregarCliente(actual.copy(proximaLlamada = if (agendar) fecha else null))
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            onGuardado(actual.id)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    habilitado = actual.nombre.isNotBlank() && !leyendo,
                )
            }
        }
    }

    if (confirmarVolver) {
        AlertDialog(
            onDismissRequest = { confirmarVolver = false },
            title = { Text("¿Volver a empezar?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    if (lineas.isEmpty()) "Se pierden tus correcciones. Lo que escribiste o dictaste se queda."
                    else "Se pierden los datos que saqué de la captura y tus correcciones.",
                )
            },
            confirmButton = {
                TextButton(onClick = { volver() }) {
                    Text(if (lineas.isEmpty()) "Descartar" else "Descartar lo leído", color = LocalColoresEstado.current.alertaTexto)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmarVolver = false }) {
                    Text("Seguir revisando", color = LocalColoresEstado.current.acentoTexto)
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Paso 1: captura, texto o dictado
// ---------------------------------------------------------------------------

@Composable
private fun Entrada(
    texto: String,
    onTexto: (String) -> Unit,
    aviso: String?,
    leyendo: Boolean,
    onCaptura: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onCaptura(uri)
    }
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val contexto = LocalContext.current
        BotonCaptura(leyendo) {
            try {
                elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (e: android.content.ActivityNotFoundException) {
                android.widget.Toast.makeText(contexto, "Este teléfono no tiene una app para elegir fotos.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
        if (aviso != null) AvisoAlerta(aviso)
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "O escribe o dicta lo que sepas",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "En el orden que sea. La app lo acomoda en la ficha.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = texto,
            onValueChange = onTexto,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Ej.: Roberto Salinas 832 555 0187, vive en Cypress, lo refirió Ana, llamarle el martes a las 3…")
            },
            minLines = 5,
            maxLines = 12,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = MaterialTheme.shapes.large,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = LocalColoresEstado.current.acentoTexto,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                cursorColor = LocalColoresEstado.current.acentoTexto,
            ),
        )
        BotonDictar({ onTexto(unirDictado(texto, it)) }, habilitado = !leyendo)
    }
}

@Composable
private fun BotonCaptura(leyendo: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = !leyendo,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primary,
        contentColor = Color.White,
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (leyendo) CircularProgressIndicator(Modifier.size(28.dp), color = Color.White, strokeWidth = 3.dp)
                else Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(30.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    if (leyendo) "Leyendo la captura…" else "Leer una captura de pantalla",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text("Saca nombre, teléfono y correo", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Paso 2: revisar
// ---------------------------------------------------------------------------

/** Qué se encontró en la captura y qué falta, junto a la imagen para comparar. */
@Composable
private fun ResumenCaptura(b: Cliente, captura: Uri?, lineas: List<LineaCaptura>) {
    val correoDudoso = remember(lineas, b.correo) { Captura.correoDudoso(lineas, b.correo) }
    val context = LocalContext.current
    val imagen by produceState<ImageBitmap?>(null, captura) {
        value = captura?.let { uri -> withContext(Dispatchers.IO) { miniaturaDe(context, uri) } }
    }
    val faltan = faltantes(b)
    Tarjeta {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            imagen?.let {
                val forma = RoundedCornerShape(10.dp)
                Image(
                    it,
                    contentDescription = null,
                    modifier = Modifier
                        .size(width = 52.dp, height = 72.dp)
                        .clip(forma)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, forma),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (faltan.isEmpty()) "Encontré nombre, teléfono y correo" else "No encontré $faltan",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    if (correoDudoso) "Compara bien el correo: puede llevar un guion bajo (_) que no se alcanza a leer."
                    else if (b.otroTelefono.isEmpty()) "Compáralo con la captura: a veces confunde una letra o un número."
                    else "Hay más de un teléfono. Revisa que el principal sea el correcto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "el nombre, el teléfono ni el correo" */
private fun faltantes(b: Cliente): String {
    val f = listOf(b.nombre to "el nombre", b.telefono to "el teléfono", b.correo to "el correo")
        .filter { it.first.isEmpty() }.map { it.second }
    return if (f.size < 2) f.joinToString("") else f.dropLast(1).joinToString(", ") + " ni " + f.last()
}

@Composable
private fun Ficha(b: Cliente, conOtroTelefono: Boolean, onCambio: (Cliente) -> Unit) {
    val nombres = KeyboardCapitalization.Words
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSeccion("Datos")
        CampoForma("Nombre", b.nombre, { onCambio(b.copy(nombre = it)) }, mayusculas = nombres)
        CampoForma("Teléfono", b.telefono, { onCambio(b.copy(telefono = it)) }, teclado = KeyboardType.Phone)
        if (conOtroTelefono || b.otroTelefono.isNotEmpty()) {
            CampoForma("Otro teléfono", b.otroTelefono, { onCambio(b.copy(otroTelefono = it)) }, teclado = KeyboardType.Phone)
        }
        CampoForma("Correo", b.correo, { onCambio(b.copy(correo = it)) }, teclado = KeyboardType.Email)
        CampoForma("Dirección", b.direccion, { onCambio(b.copy(direccion = it)) }, mayusculas = nombres)
        CampoForma("Ciudad", b.ciudad, { onCambio(b.copy(ciudad = it)) }, mayusculas = nombres)
        CampoForma("Origen", b.origen, { onCambio(b.copy(origen = it)) })
        CampoForma("Referido por", b.referidoPor, { onCambio(b.copy(referidoPor = it)) }, mayusculas = nombres)
        CampoForma("Sistema", b.sistemaInteres, { onCambio(b.copy(sistemaInteres = it)) })
    }
}

@Composable
private fun PrimeraLlamada(agendar: Boolean, onAgendar: (Boolean) -> Unit, fecha: LocalDateTime, onFecha: (LocalDateTime) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSeccion("Primera llamada")
        Tarjeta {
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = agendar, role = Role.Switch, onValueChange = onAgendar)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Agendar y avisarme", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = agendar, onCheckedChange = null)
            }
        }
        AnimatedVisibility(visible = agendar) { CampoFechaHora("Cuándo", fecha, onFecha) }
    }
}

/** Cada renglón leído se puede mandar al campo que le toca. */
@Composable
private fun TextoLeido(lineas: List<LineaCaptura>, b: Cliente, onCambio: (Cliente) -> Unit) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    val acento = LocalColoresEstado.current.acentoTexto
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Tarjeta {
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = if (abierto) "Cerrar" else "Abrir", role = Role.Button) { abierto = !abierto }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Todo lo que leí", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(if (abierto) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = acento)
                }
                if (abierto) {
                    lineas.forEach { l ->
                        HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        RenglonLeido(l.texto, b, onCambio)
                    }
                    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    TextButton(
                        onClick = { onCambio(conNota(b, lineas.joinToString("\n") { it.texto })) },
                        modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 48.dp),
                    ) { Text("Agregar todo a las notas", color = acento) }
                }
            }
        }
        Text(
            "Toca un renglón para mandarlo al campo que le toca. La captura se lee en tu teléfono: no se sube ni se guarda.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun RenglonLeido(texto: String, b: Cliente, onCambio: (Cliente) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val destinos: List<Pair<String, () -> Cliente>> = listOf(
        "Es el nombre" to { b.copy(nombre = texto) },
        "Es el teléfono" to { b.copy(telefono = texto) },
        "Es el correo" to { b.copy(correo = texto.replace(" ", "").lowercase()) },
        "Es la dirección" to { b.copy(direccion = texto) },
        "Es la ciudad" to { b.copy(ciudad = texto) },
        "Agregar a las notas" to { conNota(b, texto) },
    )
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "Elegir a qué campo va", role = Role.Button) { menu = true }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(texto, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = LocalColoresEstado.current.acentoTexto, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            destinos.forEach { (nombre, cambio) ->
                DropdownMenuItem(text = { Text(nombre) }, onClick = { menu = false; onCambio(cambio()) })
            }
        }
    }
}

private fun conNota(b: Cliente, nota: String): Cliente = b.copy(notas = if (b.notas.isEmpty()) nota else b.notas + "\n" + nota)
