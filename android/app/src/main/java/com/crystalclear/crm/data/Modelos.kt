package com.crystalclear.crm.data

import java.time.LocalDate
import java.time.LocalDateTime

enum class Rol { DUENO, EQUIPO }

enum class EstadoCliente(val etiqueta: String) {
    NUEVO("Nuevo"),
    POR_LLAMAR("Por llamar"),
    CONSULTANDO("Lo está consultando"),
    COTIZADO("Cotizado"),
    VENDIDO("Vendido"),
    INSTALADO("Instalado"),
    PERDIDO("Perdido"),
}

enum class ResultadoLlamada(val etiqueta: String) {
    CONTESTO("Contestó"),
    NO_CONTESTO("No contestó"),
    BUZON("Buzón"),
    LO_VA_A_CONSULTAR("Lo va a consultar"),
    COTIZADO("Cotizado"),
    VENDIDO("Vendido"),
    NO_LE_INTERESA("No le interesa"),
}

enum class ConQuienConsulta(val etiqueta: String, val enFrase: String) {
    PAREJA("Esposa o esposo", "su pareja"),
    FAMILIA("Familia", "su familia"),
    OTRA_PERSONA("Otra persona", "la otra persona"),
}

enum class EstadoCompra(val etiqueta: String) {
    POR_APROBAR("Por aprobar"),
    APROBADA("Aprobada"),
    COMPRADA("En camino"),
    RECIBIDA("Recibida"),
    INCOMPLETA("Incompleta"),
}

data class Miembro(
    val id: String,
    val nombre: String,
    val correo: String,
    val rol: Rol,
    val activo: Boolean = true,
    val telefono: String = "",
    val foto: String = "", // ruta del archivo dentro de la app
)

data class Cliente(
    val id: String,
    val nombre: String,
    val telefono: String,
    val otroTelefono: String = "",
    val correo: String = "",
    val direccion: String = "",
    val ciudad: String = "",
    val origen: String = "",
    val referidoPor: String = "",
    val sistemaInteres: String = "",
    val cotizacion: String = "",
    val estado: EstadoCliente = EstadoCliente.NUEVO,
    val asignadoA: String = "",
    val proximaLlamada: LocalDateTime? = null,
    val ultimaLlamada: LocalDateTime? = null,
    val sistemaInstalado: String = "",
    val fechaInstalacion: LocalDate? = null,
    val notas: String = "",
    val creadoPor: String = "",
    val creadoEn: LocalDateTime = LocalDateTime.now(),
)

data class Llamada(
    val id: String,
    val clienteId: String,
    val fecha: LocalDateTime,
    val resultado: ResultadoLlamada,
    val nota: String = "",
    val hechaPor: String = "",
)

data class FotoProyecto(
    val id: String,
    val clienteId: String,
    val url: String,
    val fecha: LocalDateTime,
    val subidaPor: String,
)

data class Proveedor(
    val id: String,
    val nombre: String,
    val telefono: String = "",
    val correo: String = "",
    val contacto: String = "",
    val diasEntrega: Int? = null,
    val notas: String = "",
)

data class Sistema(
    val id: String,
    val nombre: String,
    val proveedorId: String,
    val modelo: String = "",
    val activo: Boolean = true,
    val codigo: String = "", // código del proveedor, sale de las facturas
    val costo: String = "", // precio de compra por unidad, ya con descuento
    val categoria: String = "Sistemas",
)

data class Compra(
    val id: String,
    val sistemaId: String,
    val cantidad: Int,
    val clienteId: String? = null, // null = para inventario
    val fechaLimite: LocalDate,
    val estado: EstadoCompra,
    val agregadaPor: String = "",
    val aprobadaPor: String? = null,
    val compradaEn: LocalDate? = null,
    val recibidaEn: LocalDate? = null,
    val cantidadRecibida: Int? = null,
)
