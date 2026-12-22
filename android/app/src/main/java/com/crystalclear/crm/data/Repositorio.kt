package com.crystalclear.crm.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * Datos de la app en memoria, con ejemplos. En la Fase 1 con Firebase esta clase
 * se cambia por una que lee y escribe en Firestore, sin tocar las pantallas.
 */
class Repositorio {
    val miembros = mutableStateListOf(
        Miembro("m1", "Mihael", "", Rol.DUENO),
        Miembro("m2", "Luis", "", Rol.EQUIPO),
    )

    /** Conexión con Firebase; null mientras no hay sesión (los cambios solo quedan en el teléfono). */
    var nube: Nube? = null

    /** Carpeta de la app donde se guardan las fotos de perfil (perfil/<id>.jpg). */
    var carpetaPerfil: java.io.File? = null

    /** Quién inició sesión (id del miembro), o null si nadie. */
    var sesionId by mutableStateOf<String?>(null)
    val haySesion: Boolean get() = sesionId != null && miembros.any { it.id == sesionId }
    val usuarioActual: Miembro get() = miembros.firstOrNull { it.id == sesionId } ?: miembros.first()
    val esDueno: Boolean get() = usuarioActual.rol == Rol.DUENO

    val proveedores = mutableStateListOf(
        Proveedor(
            "ww", "Waterworld USA", telefono = "281-933-5777", contacto = "Claudia Imamovic",
            notas = "13550 S Gessner Rd, Missouri City, TX 77489 · waterworldusa.com · Cuenta CRYSCLT-TX24 · " +
                "Pago inmediato · Devoluciones en 14 días con número de ticket · Daños o faltantes: reportar en 48 h",
        ),
        Proveedor(
            "sw", "Safeway Water", contacto = "Josiah",
            notas = "18638 Kermier Rd, Hockley, TX 77447 · Pago COD · Se recoge en tienda (Will Call)",
        ),
    )

    // Catálogo sacado de las facturas de Waterworld y Safeway (dic. 2026).
    // Costo = precio por unidad que se paga, ya con descuento. En "modelo" va la descripción
    // original en inglés para que la compra rápida también entienda esos nombres.
    val sistemas = mutableStateListOf(
        // Waterworld USA
        Sistema("w_soft15", "Suavizador HydroSpring 1.5 cu ft", "ww", "Softener WS1CSM 1.5 cuft resin", codigo = "SYS-HYDROSPRING-L", costo = "$595.54"),
        Sistema("w_soft10cat", "Suavizador HydroSpring 1.0 cu ft con carbón catalítico", "ww", "Softener WS1CSM 1.0 cuft resin 0.5 catalytic carbon", codigo = "SYS-HYDROSPRING-L-CAT", costo = "$641.87"),
        Sistema("w_poe", "Filtro casa completa Clack 10x54 con carbón catalítico", "ww", "POE Clack 1.25 in/out 10x54 42 lbs cat carbon whole house", codigo = "SYS-POE-1054-IOTH125-CAT", costo = "$394.15"),
        Sistema("w_ro600", "Ósmosis inversa IntelliClear RO600 sin tanque", "ww", "IntelliClear RO600 system 600 GPD tankless osmosis", codigo = "SYS-INTELLICLEAR-RO600-01", costo = "$209.00"),
        Sistema("w_alk", "Filtro alcalino IntelliClear RO600", "ww", "IntelliClear RO600 alkaline filter", codigo = "IC-PCB-ALK", costo = "$22.33", categoria = "Filtros de repuesto"),
        Sistema("w_bypass", "Válvula bypass Clack WS1", "ww", "Clack WS1 bypass valve", codigo = "CLK-V3006", costo = "$28.99", categoria = "Conexiones y accesorios"),
        Sistema("w_codo1", "Codo Clack WS1 1\" NPT macho", "ww", "Clack WS1 fitting 1 plastic male threaded elbow", codigo = "CLK-V3007", costo = "$6.98", categoria = "Conexiones y accesorios"),
        Sistema("w_codo34", "Codos Clack WS1 3/4\"x1\" PVC (par)", "ww", "Clack WS1 fitting 3/4x1 PVC solvent elbow set of two", codigo = "CLK-V300701", costo = "$6.77", categoria = "Conexiones y accesorios"),
        Sistema("w_cubierta", "Cubierta para clima Clack WS1 blanca", "ww", "Clack WS1 weather cover white", codigo = "CLK-V3175WCW", costo = "$10.93", categoria = "Conexiones y accesorios"),
        Sistema("w_chaqueta", "Chaqueta negra para tanque 10x54", "ww", "Plastic welded round jacket black 10x54", codigo = "JKT-1054-BK", costo = "$24.65", categoria = "Conexiones y accesorios"),
        Sistema("w_sal", "Sal en pellets Tru-Soft 40 lb", "ww", "Yellow bag Tru-Soft evaporated sodium pellets salt", codigo = "SALT-NACL-40P", costo = "$8.15", categoria = "Sal"),
        // Safeway Water
        Sistema("s_soft15", "Suavizador 1.5 cu ft (tanque de sal 15x17)", "sw", "Water softener 1.5 cuft 10% resin brine tank", codigo = "CCW-150-10%", costo = "$521.29"),
        Sistema("s_soft25", "Suavizador 2.5 cu ft (tanque de sal 18x40)", "sw", "Water softener 2.5 cuft 10% resin brine tank", codigo = "CCW-250-10%", costo = "$694.37"),
        Sistema("s_casa15", "Filtro casa completa 1.5 cu ft con carbón catalítico", "sw", "Whole house filter in/out head 1.5 cuft cat carbon", codigo = "CCW-150-NE-CAT", costo = "$350.00"),
        Sistema("s_casa25", "Filtro casa completa 2.5 cu ft Katalox Light", "sw", "Whole house filter backwashing valve 2.5 cuft Katalox Light", codigo = "CCW-250-IZL", costo = "$628.06"),
        Sistema("s_mixbed", "Unidad Mixbed (resina + carbón catalítico)", "sw", "Mixbed unit 1 cuft 10% resin 1/2 cuft cat carbon", codigo = "CCW-MIXBED-150", costo = "$550.00"),
        Sistema("s_ro50", "Ósmosis inversa Hydronix 4 etapas 50 GPD", "sw", "Hydronix 4 stage RO 3/8 complete 50 GPD osmosis", codigo = "HYD-RO-450Q38", costo = "$120.00"),
        Sistema("s_uv21", "Sistema UV 21 GPM", "sw", "UV system disinfection 21 GPM 1 MNPT ultravioleta", codigo = "SWUV-21E", costo = "$586.57"),
        Sistema("s_bigblue", "Carcasa Big Blue 20\" gris con kit", "sw", "20 Big Blue grey housing mounting kit wrench", codigo = "HYD-BBGR20-NF", costo = "$66.10", categoria = "Filtros de repuesto"),
        Sistema("s_sed", "Filtro de sedimento 4.5x20, 20 micras", "sw", "Hydronix NSF sediment filter 4.5 x 20 20M", codigo = "HYD-SDC-45-2020", costo = "$15.55", categoria = "Filtros de repuesto"),
        Sistema("s_codo1", "Kit codo 1\" NPT macho", "sw", "Fitting kit 1 NPT male threaded elbow", codigo = "KV3007", costo = "$5.27", categoria = "Conexiones y accesorios"),
        Sistema("s_codo34", "Kit codo 3/4-1\" socket", "sw", "Fitting kit 3/4-1 solv female socket elbow", codigo = "KV3007-01", costo = "$5.27", categoria = "Conexiones y accesorios"),
        Sistema("s_sal", "Sal en pellets Southwest Salt 40 lb", "sw", "Salt pellets 40lb bags Southwest Salt", codigo = "SWSALT40", costo = "$6.50", categoria = "Sal"),
    )

    private val hoy: LocalDate = LocalDate.now()
    private fun hoyA(h: Int, m: Int = 0) = hoy.atTime(h, m)

    val clientes = mutableStateListOf(
        Cliente(
            id = "c1", nombre = "María González", telefono = "(281) 555-0142",
            correo = "maria.g@ejemplo.com", ciudad = "Tomball, TX", origen = "Referido",
            referidoPor = "Carmen Díaz", sistemaInteres = "Ósmosis inversa IntelliClear RO600 sin tanque",
            estado = EstadoCliente.COTIZADO, asignadoA = "Mihael", proximaLlamada = hoyA(10),
            notas = "Agua con mucho sarro. Prefiere que le llamen en la mañana.",
        ),
        Cliente(
            id = "c2", nombre = "José Ramírez", telefono = "(281) 555-0110", ciudad = "Spring, TX",
            estado = EstadoCliente.POR_LLAMAR, asignadoA = "Mihael",
            proximaLlamada = hoy.minusDays(1).atTime(16, 0),
        ),
        Cliente(
            id = "c3", nombre = "Ana Torres", telefono = "(832) 555-0133", ciudad = "Humble, TX",
            estado = EstadoCliente.POR_LLAMAR, asignadoA = "Luis",
            proximaLlamada = hoy.minusDays(2).atTime(10, 0),
        ),
        Cliente(
            id = "c4", nombre = "Luis Herrera", telefono = "(281) 555-0175", ciudad = "Cypress, TX",
            estado = EstadoCliente.NUEVO, asignadoA = "Luis", proximaLlamada = hoyA(12, 30),
        ),
        Cliente(
            id = "c5", nombre = "Carmen Díaz", telefono = "(713) 555-0191", ciudad = "Tomball, TX",
            estado = EstadoCliente.VENDIDO, asignadoA = "Mihael", proximaLlamada = hoyA(16),
        ),
    )

    val llamadas = mutableStateListOf(
        Llamada("l1", "c1", hoy.minusDays(3).atTime(11, 0), ResultadoLlamada.COTIZADO,
            "Le mandé precio del sistema sin tanque. Lo va a hablar con su esposo.", "Mihael"),
        Llamada("l2", "c1", hoy.minusDays(7).atTime(17, 0), ResultadoLlamada.CONTESTO,
            "Interesada, agua con mucho sarro. Pidió cotización.", "Mihael"),
    )

    val fotos = mutableStateListOf<FotoProyecto>()

    val compras = mutableStateListOf(
        Compra("k1", "s_casa15", 1, "c5", hoy.plusDays(6), EstadoCompra.POR_APROBAR, "Luis"),
        Compra("k2", "w_ro600", 1, "c4", hoy.plusDays(3), EstadoCompra.POR_APROBAR, "Luis"),
        Compra("k3", "w_ro600", 1, "c1", hoy.plusDays(3), EstadoCompra.APROBADA, "Mihael", "Mihael"),
        Compra("k4", "w_ro600", 1, "c2", hoy.plusDays(4), EstadoCompra.APROBADA, "Mihael", "Mihael"),
        Compra("k5", "w_alk", 4, null, hoy.plusDays(12), EstadoCompra.APROBADA, "Mihael", "Mihael"),
        Compra("k6", "s_soft15", 1, "c3", hoy.plusDays(10), EstadoCompra.APROBADA, "Mihael", "Mihael"),
        Compra("k7", "w_sal", 6, null, hoy.plusDays(5), EstadoCompra.COMPRADA, "Mihael", "Mihael",
            compradaEn = hoy.minusDays(2)),
    )

    // ---------- Consultas ----------

    fun cliente(id: String): Cliente? = clientes.firstOrNull { it.id == id }
    fun sistema(id: String): Sistema? = sistemas.firstOrNull { it.id == id }
    fun proveedor(id: String): Proveedor? = proveedores.firstOrNull { it.id == id }
    fun llamadasDe(clienteId: String) = llamadas.filter { it.clienteId == clienteId }.sortedByDescending { it.fecha }
    fun fotosDe(clienteId: String) = fotos.filter { it.clienteId == clienteId }

    private fun activos() = clientes.filter {
        it.estado != EstadoCliente.PERDIDO && it.estado != EstadoCliente.INSTALADO && it.proximaLlamada != null
    }

    fun atrasadas(ahora: LocalDateTime = LocalDateTime.now()) =
        activos().filter { it.proximaLlamada!!.toLocalDate().isBefore(ahora.toLocalDate()) }
            .sortedBy { it.proximaLlamada }

    fun llamadasDeHoy(ahora: LocalDateTime = LocalDateTime.now()) =
        activos().filter { it.proximaLlamada!!.toLocalDate() == ahora.toLocalDate() }
            .sortedBy { it.proximaLlamada }

    fun comprasPorVencer(hoy: LocalDate = LocalDate.now()) = compras.filter {
        (it.estado == EstadoCompra.POR_APROBAR || it.estado == EstadoCompra.APROBADA) &&
            !it.fechaLimite.isAfter(hoy.plusDays(7))
    }

    fun listaDeCompra() = ListaCompra.armar(compras, sistemas, proveedores, clientes)

    // ---------- Cambios ----------

    fun registrarLlamada(
        clienteId: String,
        resultado: ResultadoLlamada,
        proxima: LocalDateTime?,
        nota: String,
        ahora: LocalDateTime = LocalDateTime.now(),
    ) {
        val i = clientes.indexOfFirst { it.id == clienteId }
        if (i < 0) return
        val actual = clientes[i]
        clientes[i] = actual.copy(
            estado = Seguimiento.nuevoEstado(actual.estado, resultado),
            ultimaLlamada = ahora,
            proximaLlamada = proxima,
        )
        val llamada = Llamada(UUID.randomUUID().toString(), clienteId, ahora, resultado, nota, usuarioActual.nombre)
        llamadas.add(llamada)
        nube?.guardar(clientes[i])
        nube?.guardar(llamada)
    }

    fun agregarCliente(cliente: Cliente) {
        val nuevo = cliente.copy(creadoPor = usuarioActual.nombre, asignadoA = cliente.asignadoA.ifBlank { usuarioActual.nombre })
        clientes.add(nuevo)
        nube?.guardar(nuevo)
    }

    fun aprobarCompra(id: String) = cambiarCompra(id) {
        it.copy(estado = EstadoCompra.APROBADA, aprobadaPor = usuarioActual.nombre)
    }

    fun marcarComprado(compraIds: List<String>) = compraIds.forEach { id ->
        cambiarCompra(id) { it.copy(estado = EstadoCompra.COMPRADA, compradaEn = LocalDate.now()) }
    }

    fun marcarRecibido(id: String) = cambiarCompra(id) {
        it.copy(estado = EstadoCompra.RECIBIDA, recibidaEn = LocalDate.now(), cantidadRecibida = it.cantidad)
    }

    fun nuevoId(): String = UUID.randomUUID().toString()

    // ---------- Sincronización con la nube ----------

    /** Al conectar con Firebase se quitan los datos de ejemplo; lo real llega de la nube. */
    fun limpiarEjemplos() {
        clientes.clear(); llamadas.clear(); compras.clear(); fotos.clear()
    }

    fun <T> reemplazar(lista: androidx.compose.runtime.snapshots.SnapshotStateList<T>, nuevos: List<T>) {
        lista.clear(); lista.addAll(nuevos)
    }

    /** Los miembros llegan de la nube sin foto: la foto de perfil vive en el teléfono. */
    fun reemplazarMiembros(nuevos: List<Miembro>) {
        reemplazar(miembros, nuevos.map { m -> m.copy(foto = fotoPerfilLocal(m.id)) })
    }

    fun fotoPerfilLocal(id: String): String {
        val f = carpetaPerfil?.let { java.io.File(it, "$id.jpg") }
        return if (f != null && f.exists()) f.absolutePath else ""
    }

    /** Agrega o actualiza un proveedor (mismo id = actualizar). */
    fun guardarProveedor(p: Proveedor) {
        val i = proveedores.indexOfFirst { it.id == p.id }
        if (i >= 0) proveedores[i] = p else proveedores.add(p)
        nube?.guardar(p)
    }

    /** Agrega o actualiza un sistema del catálogo. */
    fun guardarSistema(s: Sistema) {
        val i = sistemas.indexOfFirst { it.id == s.id }
        if (i >= 0) sistemas[i] = s else sistemas.add(s)
        nube?.guardar(s)
    }

    fun guardarMiembro(m: Miembro) {
        val i = miembros.indexOfFirst { it.id == m.id }
        if (i >= 0) miembros[i] = m else miembros.add(m)
        nube?.guardar(m)
    }

    /** Guarda varias compras de una vez. Las del Dueño quedan aprobadas; las del equipo, por aprobar. */
    fun agregarCompras(nuevas: List<Compra>) {
        val yo = usuarioActual
        nuevas.forEach { k ->
            val compra = k.copy(
                    agregadaPor = yo.nombre,
                    estado = if (yo.rol == Rol.DUENO) EstadoCompra.APROBADA else EstadoCompra.POR_APROBAR,
                    aprobadaPor = if (yo.rol == Rol.DUENO) yo.nombre else null,
                )
            compras.add(compra)
            nube?.guardar(compra)
        }
    }

    private fun cambiarCompra(id: String, cambio: (Compra) -> Compra) {
        val i = compras.indexOfFirst { it.id == id }
        if (i >= 0) {
            compras[i] = cambio(compras[i])
            nube?.guardar(compras[i])
        }
    }
}
