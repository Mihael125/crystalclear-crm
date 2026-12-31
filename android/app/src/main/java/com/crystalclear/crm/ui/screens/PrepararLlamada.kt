package com.crystalclear.crm.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.Pitch
import com.crystalclear.crm.data.PitchIA
import com.crystalclear.crm.data.ProblemaIA
import com.crystalclear.crm.data.Reconocedor
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.AvisoAlerta
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.coloresChip
import com.crystalclear.crm.ui.components.marcaChip
import kotlinx.coroutines.CancellationException

/** Solo para la muestra y las pruebas. */
internal var pitchAbierto = false
internal val PITCH_DEMO: String = org.json.JSONObject().put("candidates", org.json.JSONArray().put(org.json.JSONObject().put("content", org.json.JSONObject().put("parts", org.json.JSONArray().put(org.json.JSONObject().put("text",
    """{"situacion":"Le gustó el precio y quedó en consultarlo con su esposa.","entrada":"Hola, {nombre}, le llamo de CrystalClear. La última vez me dijo que el precio le había gustado y que lo iba a ver con su esposa. ¿Pudieron platicarlo?","objeciones":[{"dice":"Todavía no lo hemos hablado.","respondes":"Lo entiendo, es una decisión de los dos. ¿Está ella con usted ahora? La pongo al tanto en dos minutos y resuelvo sus dudas de una vez."}],"cierre":"¿Qué les queda mejor para la instalación, entre semana o el sábado?"}"""))))))).toString()

/** Con las notas del cliente arma cómo abrir la llamada, qué contestar y con qué cerrar. */
@Composable
internal fun PrepararLlamada(repo: Repositorio, cl: Cliente) {
    var abierta by remember { mutableStateOf(pitchAbierto) }
    BotonCapsula("Preparar llamada", Icons.Outlined.AutoAwesome, { abierta = true }, Modifier.fillMaxWidth())
    if (abierta) HojaPitch(repo, cl) { abierta = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaPitch(repo: Repositorio, cl: Cliente, onCerrar: () -> Unit) {
    val context = LocalContext.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val notas = remember(cl, repo.llamadas.size) { PitchIA.notas(cl, repo.llamadasDe(cl.id), repo.miembros.toList()) }
    var enIngles by remember { mutableStateOf(false) }
    var intento by remember { mutableIntStateOf(0) }
    var pitch by remember { mutableStateOf<Pitch?>(null) }
    var problema by remember { mutableStateOf<ProblemaIA?>(null) }
    var verNotas by remember { mutableStateOf(false) }

    LaunchedEffect(notas, enIngles, intento) {
        pitch = null; problema = null
        if (notas.isEmpty()) return@LaunchedEffect
        try {
            pitch = PitchIA.leer(Reconocedor.preguntar(context, repo.nube?.permisoIA(), PitchIA.pregunta(notas, enIngles)), cl.nombre)
        } catch (e: CancellationException) { throw e } catch (e: ProblemaIA) { problema = e }
        catch (e: Exception) { problema = ProblemaIA("La IA no pudo contestar. Intenta otra vez.", e.message.orEmpty()) }
    }

    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Preparar llamada", style = MaterialTheme.typography.headlineSmall)
            if (notas.isEmpty()) {
                Text("Este cliente todavía no tiene notas. Escribe qué le interesó y qué lo frenó, en su ficha o al registrar la llamada, y con eso te armo el pitch.", style = MaterialTheme.typography.bodyLarge)
                return@Column
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!enIngles, { enIngles = false }, { Text("Español") }, leadingIcon = marcaChip(!enIngles), colors = coloresChip())
                FilterChip(enIngles, { enIngles = true }, { Text("Inglés") }, leadingIcon = marcaChip(enIngles), colors = coloresChip())
            }
            val p = pitch; val f = problema
            if (f != null) {
                AvisoAlerta(f.message.orEmpty())
                if (f.autorizar) AutorizarIA(repo)
                BotonCapsula("Intentar otra vez", Icons.Outlined.Refresh, { intento++ })
                if (f.detalle.isNotBlank()) SelectionContainer { Text("Detalle: ${f.detalle}", style = MaterialTheme.typography.bodySmall, color = gris) }
            } else if (p == null) {
                Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text("Leyendo tus notas…", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                if (p.situacion.isNotEmpty()) Text(p.situacion, style = MaterialTheme.typography.bodyMedium, color = gris)
                Parte("Abre así", p.entrada, fuerte = true)
                p.objeciones.forEach { Parte("Si te dice: “${it.dice}”", it.respondes) }
                if (p.cierre.isNotEmpty()) Parte("Cierra con", p.cierre, fuerte = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotonCapsula("Otra versión", Icons.Outlined.Refresh, { intento++ })
                    BotonCapsula("Copiar", Icons.Outlined.ContentCopy, {
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Pitch", p.texto))
                    })
                }
                Text("Lo escribió una IA con tus notas. Dale una leída antes de llamar.", style = MaterialTheme.typography.bodySmall, color = gris)
            }
            TextButton({ verNotas = !verNotas }) { Text(if (verNotas) "Ocultar lo que se manda" else "Ver lo que se manda a Google") }
            if (verNotas) Text(notas, style = MaterialTheme.typography.bodySmall, color = gris)
        }
    }
}

@Composable
private fun Parte(titulo: String, texto: String, fuerte: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Tarjeta(fondo = if (fuerte) c.primaryContainer else c.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(titulo, style = MaterialTheme.typography.labelLarge, color = if (fuerte) c.onPrimaryContainer else c.onSurfaceVariant)
            SelectionContainer { Text(texto, style = MaterialTheme.typography.bodyLarge, color = if (fuerte) c.onPrimaryContainer else c.onSurface) }
        }
    }
}
