package com.crystalclear.crm.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.Filtros
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.proximoCambioFiltros
import com.crystalclear.crm.data.tocanFiltros
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.MosaicoIcono
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.TituloSeccion
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Cambio de filtros: su propia pantalla, aparte de las llamadas de venta. */
@Composable
fun FiltrosScreen(repo: Repositorio, padding: PaddingValues, onAbrirCliente: (String) -> Unit) {
    val (tocan, despues) = repo.conFiltros().partition { it.tocanFiltros() }
    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (tocan.isEmpty() && despues.isEmpty()) {
            item(key = "vacio") {
                EstadoVacio(
                    Icons.Outlined.Autorenew,
                    "Al marcar un cliente como instalado, activa Avisarme del cambio de filtros. También puedes activarlo en Editar.",
                    titulo = "Nadie tiene recordatorio",
                )
            }
        } else {
            item(key = "t-tocan") {
                TituloSeccion("Ya toca o toca esta semana", LocalColoresEstado.current.aguaTexto, Icons.Filled.Error, cuenta = tocan.size)
            }
            if (tocan.isEmpty()) item(key = "al-dia") { EstadoVacio(Icons.Outlined.CheckCircle, "Todos están al día.") }
            items(tocan, key = { "f" + it.id }) { cl -> TarjetaFiltros(repo, cl) { onAbrirCliente(cl.id) } }
            if (despues.isNotEmpty()) {
                item(key = "t-despues") { TituloSeccion("Más adelante", icono = Icons.Outlined.DateRange, cuenta = despues.size) }
                items(despues, key = { "f" + it.id }) { cl -> TarjetaFiltros(repo, cl) { onAbrirCliente(cl.id) } }
            }
        }
    }
}

private fun cuandoFiltros(cl: Cliente): String {
    val fecha = cl.proximoCambioFiltros ?: return "Falta la fecha del último cambio"
    val dia = Formato.diaCorto(fecha)
    return when (val d = ChronoUnit.DAYS.between(LocalDate.now(), fecha)) {
        0L -> "Le toca hoy"
        1L -> "Le toca mañana, $dia"
        -1L -> "Le tocaba ayer, $dia"
        else -> if (d < 0) "Le tocaba el $dia, hace ${-d} días" else "Le toca el $dia, en $d días"
    }
}

/** Cuándo le toca, escribirle por WhatsApp y marcar que ya se cambiaron. Con [onAbrir] muestra el nombre y abre la ficha. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TarjetaFiltros(repo: Repositorio, cl: Cliente, onAbrir: (() -> Unit)? = null) {
    val c = LocalColoresEstado.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val context = LocalContext.current
    val vibrar = LocalHapticFeedback.current
    var confirmar by remember { mutableStateOf(false) }
    val toca = cl.tocanFiltros()
    val numero = cl.telefono.filter { it.isDigit() }.takeLast(10).takeIf { it.length == 10 }
    Tarjeta {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth().then(if (onAbrir != null) Modifier.clickable(role = Role.Button, onClick = onAbrir) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MosaicoIcono(Icons.Outlined.Autorenew, if (toca) c.aguaFondo else c.neutroFondo, if (toca) c.aguaTexto else c.neutroTexto)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        if (onAbrir != null) cl.nombre else "Cambio de filtros",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(cuandoFiltros(cl), style = MaterialTheme.typography.bodyMedium, color = if (toca) c.aguaTexto else gris)
                    Text(
                        listOf(Filtros.cada(cl.filtrosCadaMeses), if (onAbrir != null) cl.sistemaInstalado else "").filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = gris,
                    )
                }
                if (onAbrir != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.align(Alignment.CenterVertically), tint = gris)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (numero != null) {
                    BotonCapsula("Escribirle", Icons.Outlined.Forum, { escribir(context, numero, Filtros.mensaje(cl, repo.usuarioActual.nombre)) })
                }
                BotonCapsula("Ya se cambiaron", Icons.Outlined.Check, { confirmar = true })
            }
        }
    }
    if (confirmar) DialogoConfirmar(
        titulo = "¿Ya se cambiaron los filtros de ${cl.nombre}?",
        texto = "El siguiente aviso se cuenta desde hoy. Si fue otro día, cámbialo en Editar.",
        accion = "Sí, hoy",
        onConfirmar = {
            confirmar = false
            repo.filtrosCambiados(cl.id)
            vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
        },
        onCancelar = { confirmar = false },
    )
}

/** Abre WhatsApp con el mensaje escrito; la persona lo revisa y lo envía. */
private fun escribir(context: Context, numero: String, mensaje: String) = abrirOtraApp(
    context, "No hay una app para abrir WhatsApp.",
    Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/1$numero?text=${Uri.encode(mensaje)}")),
)

/** "Avisarme del cambio de filtros" y cada cuánto. Va dentro de un GrupoForma. */
@Composable
internal fun AjusteFiltros(meses: Int, onCambio: (Int) -> Unit) {
    RenglonInterruptor("Avisarme del cambio de filtros", meses > 0) { onCambio(if (it) 6 else 0) }
    if (meses > 0) {
        CampoElegir(
            "Cada cuánto", Filtros.cada(meses),
            (Filtros.OPCIONES_MESES + meses).distinct().sorted().map { OpcionElegir(it.toString(), Filtros.cada(it)) },
            meses.toString(), { id -> id?.toIntOrNull()?.let(onCambio) },
        )
    }
}
