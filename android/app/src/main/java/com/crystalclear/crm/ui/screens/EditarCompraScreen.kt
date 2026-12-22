package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Compra
import com.crystalclear.crm.data.EstadoCompra
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Sistema
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.CampoFecha
import com.crystalclear.crm.ui.components.EstadoVacio
import com.crystalclear.crm.ui.components.FilaDato
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import java.time.LocalDate

/** Editar una compra, o agregar una nueva para [clienteId] cuando [compraId] es null. */
@Composable
fun EditarCompraScreen(
    repo: Repositorio,
    compraId: String?,
    clienteId: String?,
    padding: PaddingValues,
    onListo: () -> Unit,
) {
    val nueva = compraId == null
    val antes = remember(compraId, clienteId) {
        if (compraId == null) {
            Compra(
                id = repo.nuevoId(),
                sistemaId = "",
                cantidad = 1,
                clienteId = clienteId,
                fechaLimite = LocalDate.now().plusDays(7),
                estado = EstadoCompra.POR_APROBAR,
            )
        } else {
            repo.compras.firstOrNull { it.id == compraId }
        }
    }
    if (antes == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            EstadoVacio(Icons.Outlined.Inventory2, "Esta compra ya no existe.")
        }
        return
    }
    val vibrar = LocalHapticFeedback.current
    var k by remember(antes.id) { mutableStateOf<Compra>(antes) }
    var confirmar by remember { mutableStateOf(false) }
    var terminado by remember { mutableStateOf(false) }

    // El estado se mira en vivo: si el Dueño la aprueba mientras alguien del equipo la edita, se bloquea.
    val estadoActual = if (nueva) antes.estado else repo.compras.firstOrNull { it.id == antes.id }?.estado ?: antes.estado
    val puede = nueva || repo.esDueno || estadoActual == EstadoCompra.POR_APROBAR

    fun guardar() {
        if (terminado || !puede || k.sistemaId.isBlank()) return
        terminado = true
        // `k` recuerda cómo venía de la nube: el repositorio manda solo lo que cambió aquí.
        if (nueva) repo.agregarCompras(listOf(k)) else repo.guardarCompra(k)
        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
        onListo()
    }

    val nombreSistema = repo.sistema(k.sistemaId)?.nombre
    val idCliente = k.clienteId
    val nombrePara = if (idCliente == null) "Inventario" else repo.cliente(idCliente)?.nombre ?: "Cliente eliminado"

    PantallaForma(
        padding,
        barra = {
            BotonPrincipal(
                "Guardar",
                { guardar() },
                Modifier.fillMaxWidth(),
                icono = Icons.Outlined.Check,
                habilitado = puede && k.sistemaId.isNotBlank() && !terminado,
            )
        },
    ) {
        if (puede) {
            GrupoForma("Qué se compra") {
                val opciones = repo.sistemas.filter { it.activo || it.id == k.sistemaId }
                    .sortedBy { it.nombre.lowercase() }
                    .map { OpcionElegir(it.id, it.nombre, detalleSistema(repo, it)) }
                CampoElegir(
                    "Sistema",
                    nombreSistema ?: if (k.sistemaId.isBlank()) "Elegir…" else "Sistema que ya no está en el catálogo",
                    opciones,
                    k.sistemaId,
                    { id -> if (id != null) k = k.copy(sistemaId = id) },
                )
                PasoCantidad(k.cantidad, { k = k.copy(cantidad = it) })
            }
            GrupoForma("Para quién y cuándo") {
                CampoElegir("Para", nombrePara, opcionesDeCliente(repo), idCliente, { k = k.copy(clienteId = it) })
                CampoFecha("Comprar antes del", k.fechaLimite, { k = k.copy(fechaLimite = it) })
            }
        } else {
            // Se muestra lo guardado, no lo que se estaba editando.
            val guardada = repo.compras.firstOrNull { it.id == antes.id } ?: antes
            Tarjeta {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Ya está aprobada. Solo el Dueño puede cambiarla.",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Tarjeta {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    val linea = MaterialTheme.colorScheme.outlineVariant
                    FilaDato("Sistema", repo.sistema(guardada.sistemaId)?.nombre ?: "?")
                    HorizontalDivider(color = linea)
                    FilaDato("Cantidad", "${guardada.cantidad}")
                    HorizontalDivider(color = linea)
                    FilaDato("Para", guardada.clienteId?.let { repo.cliente(it)?.nombre ?: "Cliente eliminado" } ?: "Inventario")
                    HorizontalDivider(color = linea)
                    FilaDato("Comprar antes del", Formato.diaCorto(guardada.fechaLimite))
                    HorizontalDivider(color = linea)
                    FilaDato("Estado", guardada.estado.etiqueta)
                }
            }
        }
        if (!nueva && estadoActual == EstadoCompra.COMPRADA && repo.esDueno) {
            OutlinedButton(
                {
                    if (!terminado) {
                        terminado = true
                        repo.regresarALista(antes.id)
                        onListo()
                    }
                },
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    "Todavía no lo compro, regresarlo a la lista",
                    textAlign = TextAlign.Center,
                    color = LocalColoresEstado.current.acentoTexto,
                )
            }
        }
        if (!nueva && puede) BotonEliminar("Eliminar compra") { confirmar = true }
    }

    if (confirmar) {
        DialogoConfirmar(
            titulo = "¿Eliminar esta compra?",
            texto = null,
            accion = "Eliminar",
            onConfirmar = {
                confirmar = false
                if (!terminado) {
                    terminado = true
                    repo.eliminarCompra(antes.id)
                    onListo()
                }
            },
            onCancelar = { confirmar = false },
        )
    }
}

/** "Inventario" y todos los clientes por nombre, para elegir para quién es una compra. */
internal fun opcionesDeCliente(repo: Repositorio): List<OpcionElegir> =
    listOf(OpcionElegir(null, "Inventario")) +
        repo.clientes.sortedBy { it.nombre.lowercase() }.map { OpcionElegir(it.id, it.nombre, it.ciudad) }

/** "RO-600 · Waterworld USA · $209.00", sin lo que esté vacío. */
internal fun detalleSistema(repo: Repositorio, s: Sistema): String =
    listOf(s.codigo, repo.proveedor(s.proveedorId)?.nombre ?: "", s.costo).filter { it.isNotBlank() }.joinToString(" · ")
