package com.crystalclear.crm.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AssignmentInd
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.FotoProyecto
import com.crystalclear.crm.ui.components.ImagenArchivo
import com.crystalclear.crm.ui.components.Imagenes
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.ResultadoLlamada
import com.crystalclear.crm.ui.components.Avatar
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.EtiquetaEstado
import com.crystalclear.crm.ui.components.FilaDato
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.components.iconoResultado
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDateTime
import java.util.UUID

/** Ficha del cliente (resumen) o ficha completa, según [completa]. */
@Composable
fun ClienteScreen(
    repo: Repositorio,
    clienteId: String,
    completa: Boolean,
    padding: PaddingValues,
    onFichaCompleta: () -> Unit,
    onRegistrar: () -> Unit,
) {
    val cl = repo.cliente(clienteId) ?: return
    val context = LocalContext.current
    val acento = LocalColoresEstado.current.acentoTexto
    val elegirFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val id = UUID.randomUUID().toString()
            val ruta = Imagenes.guardar(context, uri, "fotos/${cl.id}", id)
            if (ruta != null) {
                repo.fotos.add(FotoProyecto(id, cl.id, ruta, LocalDateTime.now(), repo.usuarioActual.nombre))
            }
        }
    }
    val pedirFoto = { elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Column(Modifier.fillMaxSize().padding(padding)) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Cabecera(cl) }
            if (!completa) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Accion("Ficha completa", Icons.Outlined.Badge, true, Modifier.weight(1f), onFichaCompleta)
                        Accion("WhatsApp", Icons.AutoMirrored.Outlined.Chat, false, Modifier.weight(1f)) {
                            val numero = "1" + cl.telefono.filter(Char::isDigit).takeLast(10)
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$numero")))
                        }
                        Accion("Mapa", Icons.Outlined.Place, false, Modifier.weight(1f)) {
                            val q = Uri.encode(listOf(cl.direccion, cl.ciudad).filter { it.isNotBlank() }.joinToString(", "))
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q")))
                        }
                    }
                }
                item {
                    Seccion {
                        FilaDato("Teléfono", cl.telefono, icono = Icons.Outlined.Phone); HorizontalDivider()
                        FilaDato("Origen", cl.origen, icono = Icons.Outlined.Flag); HorizontalDivider()
                        FilaDato("Sistema de interés", cl.sistemaInteres, icono = Icons.Outlined.Opacity); HorizontalDivider()
                        FilaDato("Asignado a", cl.asignadoA, icono = Icons.Outlined.AssignmentInd); HorizontalDivider()
                        FilaDato("Próxima llamada", cl.proximaLlamada?.let(Formato::diaYHora) ?: "", acento, Icons.Outlined.Event)
                    }
                }
                item {
                    val n = repo.fotosDe(cl.id).size
                    Tarjeta(onClick = onFichaCompleta) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MosaicoIcono(Icons.Outlined.PhotoCamera, tamano = 44.dp)
                            Column(Modifier.weight(1f)) {
                                Text("Fotos del proyecto", style = MaterialTheme.typography.titleSmall)
                                Text(if (n == 0) "Sin fotos todavía · agregar" else "$n fotos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                item { DatosCompletos(cl, acento) }
                item { Fotos(repo.fotosDe(cl.id), pedirFoto) }
                item {
                    Column {
                        TituloSeccion("Notas", icono = Icons.Outlined.Edit)
                        Spacer(Modifier.height(8.dp))
                        Seccion {
                            Text(
                                cl.notas.ifBlank { "Sin notas" },
                                Modifier.padding(vertical = 12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (cl.notas.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            item { Historial(repo, cl.id) }
        }
        if (!completa) {
            Button(
                onClick = onRegistrar,
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Outlined.AssignmentTurnedIn, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Registrar llamada", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Encabezado de la ficha: avatar grande, nombre, estado y ciudad. */
@Composable
private fun Cabecera(cl: Cliente) {
    Tarjeta {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Avatar(cl.nombre, 72.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(cl.nombre, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                EtiquetaEstado(cl.estado)
                if (cl.ciudad.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Place, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(cl.ciudad, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Accion(texto: String, icono: ImageVector, principal: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val contenido: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icono, null)
            Text(texto, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val forma = MaterialTheme.shapes.medium
    val relleno = PaddingValues(horizontal = 4.dp, vertical = 12.dp)
    if (principal) Button(onClick, modifier, shape = forma, contentPadding = relleno) { contenido() }
    else FilledTonalButton(onClick, modifier, shape = forma, contentPadding = relleno) { contenido() }
}

@Composable
private fun Seccion(content: @Composable () -> Unit) {
    Tarjeta { Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { content() } }
}

@Composable
private fun DatosCompletos(cl: Cliente, acento: androidx.compose.ui.graphics.Color) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            TituloSeccion("Contacto", icono = Icons.Outlined.ContactPhone); Spacer(Modifier.height(8.dp))
            Seccion {
                FilaDato("Teléfono", cl.telefono, icono = Icons.Outlined.Phone); HorizontalDivider()
                FilaDato("Otro teléfono", cl.otroTelefono, icono = Icons.Outlined.PhoneAndroid); HorizontalDivider()
                FilaDato("Correo", cl.correo, icono = Icons.Outlined.Email); HorizontalDivider()
                FilaDato("Dirección", cl.direccion, icono = Icons.Outlined.Home); HorizontalDivider()
                FilaDato("Ciudad", cl.ciudad, icono = Icons.Outlined.LocationCity)
            }
        }
        Column {
            TituloSeccion("Venta", icono = Icons.Outlined.MonetizationOn); Spacer(Modifier.height(8.dp))
            Seccion {
                FilaDato("Origen", cl.origen, icono = Icons.Outlined.Flag); HorizontalDivider()
                FilaDato("Referido por", cl.referidoPor, icono = Icons.Outlined.PersonAdd); HorizontalDivider()
                FilaDato("Sistema de interés", cl.sistemaInteres, icono = Icons.Outlined.Opacity); HorizontalDivider()
                FilaDato("Cotización", cl.cotizacion, icono = Icons.Outlined.AttachMoney); HorizontalDivider()
                FilaDato("Asignado a", cl.asignadoA, icono = Icons.Outlined.AssignmentInd); HorizontalDivider()
                FilaDato("Próxima llamada", cl.proximaLlamada?.let(Formato::diaYHora) ?: "", acento, Icons.Outlined.Event)
            }
        }
        Column {
            TituloSeccion("Instalación", icono = Icons.Outlined.Build); Spacer(Modifier.height(8.dp))
            Seccion {
                FilaDato("Sistema instalado", cl.sistemaInstalado, icono = Icons.Outlined.Opacity); HorizontalDivider()
                FilaDato("Fecha de instalación", cl.fechaInstalacion?.let(Formato::diaCorto) ?: "", icono = Icons.Outlined.DateRange)
            }
        }
    }
}

@Composable
private fun Fotos(fotos: List<FotoProyecto>, onAgregar: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TituloSeccion("Fotos del proyecto terminado", icono = Icons.Outlined.PhotoLibrary) }
            Text("${fotos.size} fotos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        // TODO Firebase: además subir la foto a Storage para que el equipo la vea.
        // La última celda de la cuadrícula es siempre el cuadro para agregar foto (null).
        val celdas: List<FotoProyecto?> = fotos + listOf<FotoProyecto?>(null)
        celdas.chunked(3).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                fila.forEach { foto ->
                    if (foto != null) {
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            ImagenArchivo(
                                foto.url,
                                "Foto del ${Formato.diaCorto(foto.fecha.toLocalDate())}, subida por ${foto.subidaPor}",
                                Modifier.matchParentSize(),
                            )
                        }
                    } else {
                        CeldaAgregarFoto(Modifier.weight(1f), onAgregar)
                    }
                }
                repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Cuadro con borde punteado para agregar una foto. */
@Composable
private fun CeldaAgregarFoto(modifier: Modifier, onAgregar: () -> Unit) {
    val colorBorde = MaterialTheme.colorScheme.outline
    val colorTexto = LocalColoresEstado.current.acentoTexto
    Column(
        modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
            .drawBehind {
                val grosor = 1.5.dp.toPx()
                val radio = 10.dp.toPx()
                drawRoundRect(
                    color = colorBorde,
                    topLeft = androidx.compose.ui.geometry.Offset(grosor / 2, grosor / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - grosor, size.height - grosor),
                    cornerRadius = CornerRadius(radio, radio),
                    style = Stroke(
                        width = grosor,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f),
                    ),
                )
            }
            .clickable(role = Role.Button, onClick = onAgregar),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.AddAPhoto, null, tint = colorTexto)
        Spacer(Modifier.height(4.dp))
        Text("Agregar foto", style = MaterialTheme.typography.labelMedium, color = colorTexto)
    }
}

@Composable
private fun Historial(repo: Repositorio, clienteId: String) {
    val llamadas = repo.llamadasDe(clienteId)
    val c = LocalColoresEstado.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TituloSeccion("Historial", icono = Icons.Outlined.History)
        if (llamadas.isEmpty()) {
            EstadoVacio(Icons.Outlined.History, "Todavía no hay llamadas.")
        } else {
            Tarjeta {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    llamadas.forEachIndexed { i, ll ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 48.dp))
                        val (fondo, tinte) = when (ll.resultado) {
                            ResultadoLlamada.VENDIDO -> c.bienFondo to c.bienTexto
                            ResultadoLlamada.NO_LE_INTERESA -> c.alertaFondo to c.alertaTexto
                            ResultadoLlamada.NO_CONTESTO, ResultadoLlamada.BUZON -> c.neutroFondo to c.neutroTexto
                            else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        Row(
                            Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            MosaicoIcono(iconoResultado(ll.resultado), fondo, tinte, tamano = 36.dp, circular = true)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${ll.resultado.etiqueta} · ${Formato.diaCorto(ll.fecha.toLocalDate())}",
                                    style = MaterialTheme.typography.titleSmall)
                                if (ll.nota.isNotBlank()) {
                                    Text(ll.nota, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
