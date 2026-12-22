package com.crystalclear.crm.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Una línea de la lista: varias compras del mismo sistema sumadas. */
data class LineaLista(
    val sistema: Sistema,
    val cantidad: Int,
    val clientes: List<Cliente>,
    val paraInventario: Boolean,
    val fechaLimite: LocalDate,
    val compras: List<Compra>,
) {
    fun diasRestantes(hoy: LocalDate): Long = ChronoUnit.DAYS.between(hoy, fechaLimite)
    fun esUrgente(hoy: LocalDate): Boolean = diasRestantes(hoy) <= 3
}

data class GrupoProveedor(
    val proveedor: Proveedor,
    val lineas: List<LineaLista>,
) {
    /** Texto para el botón Copiar. */
    fun comoTexto(): String = buildString {
        appendLine("Pedido CrystalClear para ${proveedor.nombre}:")
        lineas.forEach { l ->
            val codigo = if (l.sistema.codigo.isBlank()) "" else " [${l.sistema.codigo}]"
            appendLine("• ${l.cantidad} × ${l.sistema.nombre}$codigo")
        }
    }.trim()
}

object ListaCompra {
    /** Arma la lista exacta: compras aprobadas, agrupadas por proveedor y sumadas por sistema. */
    fun armar(
        compras: List<Compra>,
        sistemas: List<Sistema>,
        proveedores: List<Proveedor>,
        clientes: List<Cliente>,
    ): List<GrupoProveedor> {
        val sistemaPorId = sistemas.associateBy { it.id }
        val proveedorPorId = proveedores.associateBy { it.id }
        val clientePorId = clientes.associateBy { it.id }

        return compras
            .filter { it.estado == EstadoCompra.APROBADA }
            .filter { sistemaPorId.containsKey(it.sistemaId) }
            .groupBy { sistemaPorId.getValue(it.sistemaId).proveedorId }
            .mapNotNull { (proveedorId, delProveedor) ->
                val proveedor = proveedorPorId[proveedorId] ?: return@mapNotNull null
                val lineas = delProveedor
                    .groupBy { it.sistemaId }
                    .map { (sistemaId, mismas) ->
                        LineaLista(
                            sistema = sistemaPorId.getValue(sistemaId),
                            cantidad = mismas.sumOf { it.cantidad },
                            clientes = mismas.mapNotNull { c -> c.clienteId?.let(clientePorId::get) },
                            paraInventario = mismas.any { it.clienteId == null },
                            fechaLimite = mismas.minOf { it.fechaLimite },
                            compras = mismas,
                        )
                    }
                    .sortedBy { it.fechaLimite }
                GrupoProveedor(proveedor, lineas)
            }
            .sortedBy { grupo -> grupo.lineas.minOf { it.fechaLimite } }
    }

    fun enCamino(compras: List<Compra>): List<Compra> =
        compras.filter { it.estado == EstadoCompra.COMPRADA }
}
