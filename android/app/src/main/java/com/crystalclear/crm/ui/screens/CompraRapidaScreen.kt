package com.crystalclear.crm.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Compra
import com.crystalclear.crm.data.EstadoCompra
import com.crystalclear.crm.data.LineaCompraBorrador
import com.crystalclear.crm.data.OrganizadorCompras
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.BarraInferior
import com.crystalclear.crm.ui.components.BotonDictar
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.CampoFecha
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.Etiqueta
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.components.unirDictado
import com.crystalclear.crm.ui.theme.LocalColoresEstado

/**
 * Compra rápida: se escribe o dicta lo que hay que comprar, todo junto, y la app lo
 * acomoda en compras separadas (cantidad, sistema del catálogo, cliente y fecha).
 */
@Composable
fun CompraRapidaScreen(repo: Repositorio, padding: PaddingValues, onGuardado: (Int) -> Unit) {
    val vibrar = LocalHapticFeedback.current
    var texto by remember { mutableStateOf("") }
    val lineas = remember { mutableStateListOf<LineaCompraBorrador>() }
    var revisando by remember { mutableStateOf(false) }
    var guardado by remember { mutableStateOf(false) }

    // Atrás regresa a lo escrito, sin perderlo.
    BackHandler(enabled = revisando && !guardado) { revisando = false }

    fun guardar() {
        if (guardado) return
        val compras = lineas.mapNotNull { l ->
            l.sistema?.let { s ->
                Compra(
                    id = repo.nuevoId(),
                    sistemaId = s.id,
                    cantidad = l.cantidad,
                    clienteId = l.cliente?.id,
                    fechaLimite = l.fechaLimite,
                    estado = EstadoCompra.POR_APROBAR,
                )
            }
        }
        if (compras.isEmpty()) return
        guardado = true
        repo.agregarCompras(compras)
        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
        onGuardado(compras.size)
    }

    if (!revisando) {
        PantallaForma(
            padding,
            barra = {
                BotonPrincipal(
                    "Organizar",
                    {
                        lineas.clear()
                        lineas.addAll(OrganizadorCompras.organizar(texto, repo.sistemas, repo.clientes))
                        revisando = true
                    },
                    Modifier.fillMaxWidth(),
                    icono = Icons.Outlined.AutoAwesome,
                    habilitado = texto.isNotBlank(),
                )
            },
        ) {
            TituloPaso(
                "¿Qué hay que comprar?",
                "Escríbelo o díctalo todo junto. Ej.: \"3 ósmosis sin tanque para María, 6 filtros para inventario, para el viernes\".",
            )
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Lo que hay que pedir…") },
                minLines = 5,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
            BotonDictar({ texto = unirDictado(texto, it) })
        }
    } else {
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    TituloPaso(
                        "Revisa y guarda",
                        if (repo.esDueno) "Al guardar quedan aprobadas y pasan a la Lista de compra."
                        else "Al guardar quedan por aprobar hasta que el Dueño las revise.",
                    )
                }
                if (lineas.isEmpty()) {
                    item {
                        EstadoVacio(Icons.Outlined.Search, "No encontré nada que comprar en el texto. Regresa y escríbelo de otra forma.")
                    }
                }
                itemsIndexed(lineas) { i, l ->
                    LineaEditable(
                        repo,
                        l,
                        onCambio = { nueva -> if (i in lineas.indices) lineas[i] = nueva },
                        onQuitar = { if (i in lineas.indices) lineas.removeAt(i) },
                    )
                }
            }
            BarraInferior {
                BotonCapsula("Volver", Icons.AutoMirrored.Outlined.ArrowBack, { revisando = false })
                BotonPrincipal(
                    if (lineas.size == 1) "Guardar compra" else "Guardar ${lineas.size} compras",
                    { guardar() },
                    Modifier.weight(1f),
                    habilitado = lineas.isNotEmpty() && lineas.all { it.sistema != null } && !guardado,
                )
            }
        }
    }
}

@Composable
private fun TituloPaso(titulo: String, detalle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            titulo,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LineaEditable(
    repo: Repositorio,
    l: LineaCompraBorrador,
    onCambio: (LineaCompraBorrador) -> Unit,
    onQuitar: () -> Unit,
) {
    val c = LocalColoresEstado.current
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val sistema = l.sistema
    Tarjeta(borde = if (sistema == null) c.alertaBorde else Color.Unspecified) {
        Column(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("“${l.textoOriginal}”", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = gris)
                IconButton(onQuitar) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Quitar esta línea", tint = c.alertaTexto)
                }
            }
            if (sistema == null) {
                Etiqueta("No lo encontré en el catálogo: elige cuál es", c.alertaFondo, c.alertaTexto, icono = Icons.Outlined.WarningAmber)
            }
            val opciones = repo.sistemas.filter { it.activo }.sortedBy { it.nombre.lowercase() }.map { s ->
                OpcionElegir(s.id, s.nombre, detalleSistema(repo, s))
            }
            CampoElegir(
                if (sistema == null) "¿Cuál sistema?" else "Sistema",
                sistema?.nombre ?: "Elegir…",
                opciones,
                sistema?.id ?: "",
                { id -> onCambio(l.copy(sistema = id?.let { repo.sistema(it) })) },
            )
            if (sistema != null) {
                val detalle = detalleSistema(repo, sistema)
                if (detalle.isNotEmpty()) Text(detalle, style = MaterialTheme.typography.bodySmall, color = gris)
            }
            PasoCantidad(l.cantidad, { onCambio(l.copy(cantidad = it)) })
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CampoElegir(
                "Para",
                l.cliente?.nombre ?: "Inventario",
                opcionesDeCliente(repo),
                l.cliente?.id,
                { id -> onCambio(l.copy(cliente = id?.let { repo.cliente(it) }, paraInventario = id == null)) },
            )
            CampoFecha("Comprar antes del", l.fechaLimite, { onCambio(l.copy(fechaLimite = it)) })
        }
    }
}
