package com.crystalclear.crm.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.MensajeIA
import com.crystalclear.crm.data.MotivoMensaje
import com.crystalclear.crm.data.PitchIA
import com.crystalclear.crm.data.ProblemaIA
import com.crystalclear.crm.data.Reconocedor
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.AvisoAlerta
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.marcaChip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Solo para la muestra y las pruebas. */
internal var mensajeAbierto = false
private const val MENSAJE_DEMO_DENTRO = """{"mensajes":["Hola, {nombre}, le escribo de CrystalClear. ¿Pudo platicar con su esposa sobre el sistema? Si les parece bien, vemos el día de la instalación.","Buenas tardes, {nombre}. Soy de CrystalClear. Me quedé pensando en lo que me dijo de consultarlo en casa. ¿Les quedó alguna duda que les pueda resolver?","Hola, {nombre}, de CrystalClear. ¿Ya lo platicaron en casa?"]}"""
internal val MENSAJE_DEMO: String = """{"candidates":[{"content":{"parts":[{"text":${org.json.JSONObject.quote(MENSAJE_DEMO_DENTRO)}}]}}]}"""

/** Con las notas del cliente escribe tres mensajes para escoger. La app no manda nada: abre el mensaje escrito y la persona lo envía. */
@Composable
internal fun EscribirMensaje(repo: Repositorio, cl: Cliente) {
    var abierta by remember { mutableStateOf(mensajeAbierto) }
    BotonCapsula("Escribir mensaje", Icons.Outlined.EditNote, { abierta = true }, Modifier.fillMaxWidth())
    if (abierta) HojaMensaje(repo, cl) { abierta = false }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HojaMensaje(repo: Repositorio, cl: Cliente, onCerrar: () -> Unit) {
    val context = LocalContext.current
    val alcance = rememberCoroutineScope()
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val notas = remember(cl, repo.llamadas.size) { PitchIA.notas(cl, repo.llamadasDe(cl.id), repo.miembros.toList()) }
    var motivo by remember { mutableStateOf(MotivoMensaje.SEGUIMIENTO) }
    var enIngles by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var mensajes by remember { mutableStateOf(emptyList<String>()) }
    var problema by remember { mutableStateOf<ProblemaIA?>(null) }
    var verNotas by remember { mutableStateOf(false) }

    // Se pide solo al tocar el botón: el nivel gratis tiene un tope de preguntas al día.
    fun escribir() {
        if (ocupado) return
        ocupado = true; problema = null; mensajes = emptyList()
        alcance.launch {
            try {
                mensajes = MensajeIA.leer(Reconocedor.preguntar(context, repo.nube?.permisoIA(), MensajeIA.pregunta(notas, motivo, enIngles)), cl.nombre)
            } catch (e: CancellationException) { throw e } catch (e: ProblemaIA) { problema = e }
            catch (e: Exception) { problema = ProblemaIA("La IA no pudo contestar. Intenta otra vez.", e.message.orEmpty()) }
            finally { ocupado = false }
        }
    }

    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Escribir mensaje", style = MaterialTheme.typography.headlineSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MotivoMensaje.entries.forEach { m -> FilterChip(motivo == m, { motivo = m }, { Text(m.etiqueta) }, leadingIcon = marcaChip(motivo == m), colors = coloresChip()) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!enIngles, { enIngles = false }, { Text("Español") }, leadingIcon = marcaChip(!enIngles), colors = coloresChip())
                FilterChip(enIngles, { enIngles = true }, { Text("Inglés") }, leadingIcon = marcaChip(enIngles), colors = coloresChip())
            }
            if (notas.isEmpty()) Text("Este cliente todavía no tiene notas, así que el mensaje va a salir general.", style = MaterialTheme.typography.bodyMedium, color = gris)
            BotonPrincipal(
                if (ocupado) "Escribiendo…" else if (mensajes.isEmpty()) "Escribir con IA" else "Escribir otros", { escribir() },
                Modifier.fillMaxWidth(), icono = Icons.Outlined.AutoAwesome, habilitado = !ocupado, ocupado = ocupado,
            )
            problema?.let { f ->
                AvisoAlerta(f.message.orEmpty())
                if (f.autorizar) AutorizarIA(repo)
                if (f.detalle.isNotBlank()) SelectionContainer { Text("Detalle: ${f.detalle}", style = MaterialTheme.typography.bodySmall, color = gris) }
            }
            val numero = diezDigitos(cl.telefono)
            mensajes.forEach { t ->
                Tarjeta(fondo = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SelectionContainer { Text(t, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (numero != null) {
                                BotonCapsula("Texto", Icons.Outlined.Sms, {
                                    abrirOtraApp(context, "No hay una app de mensajes.", Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:+1$numero")).putExtra("sms_body", t))
                                })
                                BotonCapsula("WhatsApp", Icons.AutoMirrored.Outlined.Chat, {
                                    abrirOtraApp(context, "No hay una app para abrir WhatsApp.", Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/1$numero?text=${Uri.encode(t)}")))
                                })
                            }
                            BotonCapsula("Copiar", Icons.Outlined.ContentCopy, {
                                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Mensaje", t))
                            })
                        }
                    }
                }
            }
            if (mensajes.isNotEmpty()) Text("Se abre escrito y tú lo envías. Ahí mismo lo puedes cambiar.", style = MaterialTheme.typography.bodySmall, color = gris)
            if (notas.isNotEmpty()) TextButton({ verNotas = !verNotas }) { Text(if (verNotas) "Ocultar lo que se manda a la IA" else "Ver lo que se manda a la IA") }
            if (verNotas) Text(notas, style = MaterialTheme.typography.bodySmall, color = gris)
        }
    }
}
