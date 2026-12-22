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
    fun diasRestantes(hoy: LocalDate = LocalDate.now()): Long = ChronoUnit.DAYS.between(hoy, fechaLimite)
    fun esUrgente(hoy: LocalDate = LocalDate.now()): Boolean = diasRestantes(hoy) <= 3
}

data class GrupoProveedor(
    val proveedor: Proveedor,
    val lineas: List<LineaLista>,
) {
    /** Suma de lo que tiene costo en el catálogo. */
    val total: Double get() = lineas.sumOf { (it.sistema.precio ?: 0.0) * it.cantidad }
    /** Cuántas líneas no tienen costo en el catálogo. */
    val sinCosto: Int get() = lineas.count { it.sistema.precio == null }

    /** Texto para el botón Copiar. */
    fun comoTexto(): String = buildString {
        append("Pedido CrystalClear para ${proveedor.nombre}:")
        lineas.forEach { l ->
            val codigo = if (l.sistema.codigo.isEmpty()) "" else " [${l.sistema.codigo}]"
            append("\n• ${l.cantidad} × ${l.sistema.nombre}$codigo")
        }
    }
}

object ListaCompra {
    /**
     * Compras aprobadas, agrupadas por proveedor y sumadas por sistema.
     * Lo aprobado nunca desaparece: si el sistema o el proveedor ya no existen, sale en "Sin proveedor" (id "").
     */
    fun armar(
        compras: List<Compra>,
        sistemas: List<Sistema>,
        proveedores: List<Proveedor>,
        clientes: List<Cliente>,
    ): List<GrupoProveedor> {
        // Al abrir la app el catálogo puede llegar después que las compras.
        if (sistemas.isEmpty() || proveedores.isEmpty()) return emptyList()
        val sistemaPorId = sistemas.distinctBy { it.id }.associateBy { it.id }
        val proveedorPorId = proveedores.distinctBy { it.id }.associateBy { it.id }
        val clientePorId = clientes.distinctBy { it.id }.associateBy { it.id }
        fun sistema(id: String) = sistemaPorId[id] ?: Sistema(id, "Sistema que ya no está en el catálogo", "")

        return compras
            .filter { it.estado == EstadoCompra.APROBADA }
            .groupBy { k -> sistema(k.sistemaId).proveedorId.takeIf { it in proveedorPorId } ?: "" }
            .map { (proveedorId, delProveedor) ->
                val lineas = delProveedor.groupBy { it.sistemaId }.map { (sistemaId, mismas) ->
                    LineaLista(
                        sistema = sistema(sistemaId),
                        cantidad = mismas.sumOf { it.cantidad },
                        clientes = mismas.mapNotNull { clientePorId[it.clienteId] },
                        // La compra de un cliente que se eliminó queda para inventario.
                        paraInventario = mismas.any { clientePorId[it.clienteId] == null },
                        fechaLimite = mismas.minOf { it.fechaLimite },
                        compras = mismas,
                    )
                }.sortedWith(compareBy({ it.fechaLimite }, { it.sistema.nombre }, { it.sistema.id }))
                GrupoProveedor(proveedorPorId[proveedorId] ?: Proveedor("", "Sin proveedor"), lineas)
            }
            .sortedWith(compareBy({ it.lineas.first().fechaLimite }, { it.proveedor.nombre }))
    }

    fun enCamino(compras: List<Compra>): List<Compra> = compras.filter { it.estado == EstadoCompra.COMPRADA }
}
