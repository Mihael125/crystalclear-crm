package com.crystalclear.crm.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs

// Los mismos datos que la app de iPhone, con los mismos nombres de campos en Firestore.
// Aquí no se usa nada de Android ni de Firebase: así se prueba en cualquier computadora.

enum class Rol { DUENO, EQUIPO }

enum class EstadoCliente(val etiqueta: String) {
    NUEVO("Nuevo"),
    POR_LLAMAR("Por llamar"),
    CONSULTANDO("Consultando"),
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

/** "$1,222.54" */
fun dinero(v: Double): String = (if (v < 0) "-$" else "$") + String.format(Locale.US, "%,.2f", abs(v))

/** Fechas como texto: "2026-12-22T18:00" (con o sin segundos y fracción) y "2026-12-22". Lo ilegible es null. */
object Fechas {
    fun leer(s: String?): LocalDateTime? = s?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    fun leerDia(s: String?): LocalDate? = s?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
}

// ---------- Guardar solo lo que cambió ----------

/** Campos como se guardan en Firestore: texto, entero, lógico o null. */
typealias CamposNube = Map<String, Any?>

/**
 * Lo que se lee de la nube recuerda cómo venía ([original]). Al guardar solo se manda lo que cambió:
 * si dos teléfonos editan al mismo cliente, el que guarda después no borra lo que hizo el otro.
 *
 * `original` va en el constructor de cada data class para que `copy` lo conserve. Por eso, para crear
 * algo nuevo a partir de otro, además del id hay que poner `original = null`.
 * Como se calcula con los datos ya interpretados, un estado desconocido o una fecha ilegible
 * no cuentan como cambio y no se escriben encima.
 */
interface GuardadoEnNube<T> {
    val id: String
    val original: CamposNube?
    val campos: CamposNube

    /** Los campos que cambiaron desde que se leyó. Si es nuevo, todos. */
    val cambios: CamposNube
        get() {
            val antes = original ?: return campos
            return campos.filter { (k, v) -> !antes.containsKey(k) || antes[k] != v }
        }

    /** Esta versión más los cambios hechos en otra copia. */
    fun con(cambios: CamposNube): T
}

private fun CamposNube.texto(k: String): String = this[k] as? String ?: ""
private fun CamposNube.entero(k: String): Int? = (this[k] as? Number)?.toInt()
private fun CamposNube.fechaHora(k: String): LocalDateTime? = Fechas.leer(this[k] as? String)
private fun CamposNube.fecha(k: String): LocalDate? = Fechas.leerDia(this[k] as? String)

data class Miembro(
    override val id: String, // correo en minúsculas
    val nombre: String,
    val correo: String,
    val rol: Rol,
    val activo: Boolean = true,
    val telefono: String = "",
    val foto: String = "", // ruta del archivo dentro de la app; no se sube
    /** Cómo venía de la nube; null si es nuevo. */
    override val original: CamposNube? = null,
) : GuardadoEnNube<Miembro> {
    override val campos: CamposNube
        get() = mapOf("nombre" to nombre, "correo" to correo, "rol" to rol.name, "activo" to activo, "telefono" to telefono)

    override fun con(cambios: CamposNube): Miembro = deNube(id, campos + cambios).copy(foto = foto)

    companion object {
        private val CORREO = Regex("""[^\s\p{Z}/@]+@[^\s\p{Z}/@]+\.[^\s\p{Z}/@]+""")

        /** El correo es el id del documento: sin espacios ni "/". */
        fun correoValido(c: String): Boolean = CORREO.matches(c)

        fun deNube(id: String, d: CamposNube): Miembro {
            val m = Miembro(
                id = id, nombre = d.texto("nombre"), correo = d.texto("correo").ifEmpty { id },
                rol = Rol.entries.firstOrNull { it.name == d["rol"] } ?: Rol.EQUIPO,
                activo = d["activo"] as? Boolean ?: true, telefono = d.texto("telefono"),
            )
            return m.copy(original = m.campos)
        }
    }
}

data class Cliente(
    override val id: String,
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
    val filtrosCadaMeses: Int = 0, // 0 = sin recordatorio de filtros
    val ultimoCambioFiltros: LocalDate? = null,
    /** Cómo venía de la nube; null si es nuevo. */
    override val original: CamposNube? = null,
) : GuardadoEnNube<Cliente> {
    /** Sigue en venta (ni vendido, ni instalado, ni perdido). */
    val enSeguimiento: Boolean
        get() = estado != EstadoCliente.VENDIDO && estado != EstadoCliente.INSTALADO && estado != EstadoCliente.PERDIDO

    override val campos: CamposNube
        get() = mapOf(
            "nombre" to nombre, "telefono" to telefono, "otroTelefono" to otroTelefono, "correo" to correo,
            "direccion" to direccion, "ciudad" to ciudad, "origen" to origen, "referidoPor" to referidoPor,
            "sistemaInteres" to sistemaInteres, "cotizacion" to cotizacion, "estado" to estado.name,
            "asignadoA" to asignadoA, "proximaLlamada" to proximaLlamada?.toString(),
            "ultimaLlamada" to ultimaLlamada?.toString(), "sistemaInstalado" to sistemaInstalado,
            "fechaInstalacion" to fechaInstalacion?.toString(), "notas" to notas, "creadoPor" to creadoPor,
            "creadoEn" to creadoEn.toString(),
            "filtrosCadaMeses" to filtrosCadaMeses, "ultimoCambioFiltros" to ultimoCambioFiltros?.toString(),
        )

    override fun con(cambios: CamposNube): Cliente = deNube(id, campos + cambios)

    companion object {
        fun deNube(id: String, d: CamposNube): Cliente {
            val c = Cliente(
                id = id, nombre = d.texto("nombre"), telefono = d.texto("telefono"), otroTelefono = d.texto("otroTelefono"),
                correo = d.texto("correo"), direccion = d.texto("direccion"), ciudad = d.texto("ciudad"),
                origen = d.texto("origen"), referidoPor = d.texto("referidoPor"), sistemaInteres = d.texto("sistemaInteres"),
                cotizacion = d.texto("cotizacion"),
                estado = EstadoCliente.entries.firstOrNull { it.name == d["estado"] } ?: EstadoCliente.NUEVO,
                asignadoA = d.texto("asignadoA"), proximaLlamada = d.fechaHora("proximaLlamada"),
                ultimaLlamada = d.fechaHora("ultimaLlamada"), sistemaInstalado = d.texto("sistemaInstalado"),
                fechaInstalacion = d.fecha("fechaInstalacion"), notas = d.texto("notas"), creadoPor = d.texto("creadoPor"),
                creadoEn = d.fechaHora("creadoEn") ?: LocalDateTime.now(),
                filtrosCadaMeses = (d.entero("filtrosCadaMeses") ?: 0).coerceAtLeast(0), ultimoCambioFiltros = d.fecha("ultimoCambioFiltros"),
            )
            return c.copy(original = c.campos)
        }
    }
}

data class Llamada(
    val id: String,
    val clienteId: String,
    val fecha: LocalDateTime,
    val resultado: ResultadoLlamada,
    val nota: String = "",
    val hechaPor: String = "",
) {
    val campos: CamposNube
        get() = mapOf(
            "clienteId" to clienteId, "fecha" to fecha.toString(), "resultado" to resultado.name,
            "nota" to nota, "hechaPor" to hechaPor,
        )

    companion object {
        /** null si el resultado es uno que esta versión no conoce. */
        fun deNube(id: String, d: CamposNube): Llamada? {
            val r = ResultadoLlamada.entries.firstOrNull { it.name == d["resultado"] } ?: return null
            return Llamada(id, d.texto("clienteId"), d.fechaHora("fecha") ?: LocalDateTime.now(), r, d.texto("nota"), d.texto("hechaPor"))
        }
    }
}

data class FotoProyecto(
    val id: String,
    val clienteId: String,
    val url: String,
    val fecha: LocalDateTime,
    val subidaPor: String,
)

data class Proveedor(
    override val id: String,
    val nombre: String,
    val telefono: String = "",
    val correo: String = "",
    val contacto: String = "",
    val diasEntrega: Int? = null,
    val notas: String = "",
    val tienda: String = "", // "AMAZON", "SUPPLYHOUSE" o "" si se le pide por mensaje
    /** Cómo venía de la nube; null si es nuevo. */
    override val original: CamposNube? = null,
) : GuardadoEnNube<Proveedor> {
    override val campos: CamposNube
        get() = mapOf(
            "nombre" to nombre, "telefono" to telefono, "correo" to correo, "contacto" to contacto,
            "diasEntrega" to diasEntrega, "notas" to notas, "tienda" to tienda,
        )

    override fun con(cambios: CamposNube): Proveedor = deNube(id, campos + cambios)

    companion object {
        fun deNube(id: String, d: CamposNube): Proveedor {
            val p = Proveedor(
                id = id, nombre = d.texto("nombre"), telefono = d.texto("telefono"), correo = d.texto("correo"),
                contacto = d.texto("contacto"), diasEntrega = d.entero("diasEntrega"), notas = d.texto("notas"),
                tienda = d.texto("tienda"),
            )
            return p.copy(original = p.campos)
        }
    }
}

data class Sistema(
    override val id: String,
    val nombre: String,
    val proveedorId: String,
    val modelo: String = "",
    val activo: Boolean = true,
    val codigo: String = "", // código del proveedor, sale de las facturas
    val costo: String = "", // precio de compra por unidad, ya con descuento
    val categoria: String = "Sistemas",
    val enlace: String = "", // página del producto en la tienda
    val descripcion: String = "", // para qué sirve, en palabras sencillas
    val caja: Int = 0, // piezas por caja; 0 si se vende suelto
    val foto: String = "", // JPEG chico en base64: viaja con el catálogo a todos los teléfonos
    /** Cómo venía de la nube; null si es nuevo. */
    override val original: CamposNube? = null,
) : GuardadoEnNube<Sistema> {
    /** "$1,595.54" → 1595.54; null si no tiene costo. */
    val precio: Double? get() = costo.filter { it.isDigit() || it == '.' }.toDoubleOrNull()

    override val campos: CamposNube
        get() = mapOf(
            "nombre" to nombre, "proveedorId" to proveedorId, "modelo" to modelo, "activo" to activo,
            "codigo" to codigo, "costo" to costo, "categoria" to categoria, "enlace" to enlace,
            "descripcion" to descripcion, "caja" to caja, "foto" to foto,
        )

    override fun con(cambios: CamposNube): Sistema = deNube(id, campos + cambios)

    companion object {
        fun deNube(id: String, d: CamposNube): Sistema {
            val s = Sistema(
                id = id, nombre = d.texto("nombre"), proveedorId = d.texto("proveedorId"), modelo = d.texto("modelo"),
                activo = d["activo"] as? Boolean ?: true, codigo = d.texto("codigo"), costo = d.texto("costo"),
                categoria = d.texto("categoria").ifEmpty { "Sistemas" }, enlace = d.texto("enlace"),
                descripcion = d.texto("descripcion"), caja = (d.entero("caja") ?: 0).coerceAtLeast(0), foto = d.texto("foto"),
            )
            return s.copy(original = s.campos)
        }
    }
}

data class Compra(
    override val id: String,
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
    /** Cómo venía de la nube; null si es nueva. */
    override val original: CamposNube? = null,
) : GuardadoEnNube<Compra> {
    override val campos: CamposNube
        get() = mapOf(
            "sistemaId" to sistemaId, "cantidad" to cantidad, "clienteId" to clienteId,
            "fechaLimite" to fechaLimite.toString(), "estado" to estado.name, "agregadaPor" to agregadaPor,
            "aprobadaPor" to aprobadaPor, "compradaEn" to compradaEn?.toString(), "recibidaEn" to recibidaEn?.toString(),
            "cantidadRecibida" to cantidadRecibida,
        )

    override fun con(cambios: CamposNube): Compra = interpretar(id, campos + cambios, estado)

    companion object {
        /** null si el estado es uno que esta versión no conoce: mejor no mostrarla que tratarla como otra cosa. */
        fun deNube(id: String, d: CamposNube): Compra? =
            EstadoCompra.entries.firstOrNull { it.name == d["estado"] }?.let { interpretar(id, d, it) }

        private fun interpretar(id: String, d: CamposNube, siNoSeSabe: EstadoCompra): Compra {
            val k = Compra(
                id = id, sistemaId = d.texto("sistemaId"), cantidad = d.entero("cantidad") ?: 1, clienteId = d["clienteId"] as? String,
                fechaLimite = d.fecha("fechaLimite") ?: LocalDate.now(),
                estado = EstadoCompra.entries.firstOrNull { it.name == d["estado"] } ?: siNoSeSabe,
                agregadaPor = d.texto("agregadaPor"), aprobadaPor = d["aprobadaPor"] as? String,
                compradaEn = d.fecha("compradaEn"), recibidaEn = d.fecha("recibidaEn"),
                cantidadRecibida = d.entero("cantidadRecibida"),
            )
            return k.copy(original = k.campos)
        }
    }
}
