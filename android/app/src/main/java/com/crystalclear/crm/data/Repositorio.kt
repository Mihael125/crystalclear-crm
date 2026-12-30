package com.crystalclear.crm.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * Los datos que ven las pantallas. [Nube] los trae de Firestore en tiempo real y guarda los cambios.
 * Todo se llama desde el hilo principal: las listas son estado de Compose.
 */
class Repositorio {
    val miembros = mutableStateListOf<Miembro>()
    val proveedores = mutableStateListOf<Proveedor>()
    val sistemas = mutableStateListOf<Sistema>()
    val clientes = mutableStateListOf<Cliente>()
    val llamadas = mutableStateListOf<Llamada>()
    val compras = mutableStateListOf<Compra>()
    val fotos = mutableStateListOf<FotoProyecto>()

    /** Conexión con Firebase; null en la demostración (los cambios solo quedan en la pantalla). */
    var nube: Nube? = null

    /** Carpeta de la app donde se guardan las fotos de perfil (perfil/<id>.jpg). */
    var carpetaPerfil: java.io.File? = null

    /** Quién inició sesión (id del miembro), o null si nadie. */
    var sesionId by mutableStateOf<String?>(null)
    /** Mensaje para mostrar cuando un cambio no se pudo guardar. */
    var problema by mutableStateOf<String?>(null)
    /** El Dueño quitó el acceso con la app abierta: trae el mensaje completo, y la app cierra la sesión. */
    var accesoPerdido by mutableStateOf<String?>(null)

    val haySesion: Boolean get() = sesionId != null && miembros.any { it.id == sesionId }
    val usuarioActual: Miembro
        get() = miembros.firstOrNull { it.id == sesionId }
            ?: Miembro(sesionId ?: "", nube?.nombreDeGoogle ?: "Yo", sesionId ?: "", Rol.EQUIPO)
    val esDueno: Boolean get() = usuarioActual.rol == Rol.DUENO

    // ---------- Armar pedido ----------

    /** Cuántas de cada pieza, por id. Se queda aunque se cambie de pantalla. */
    val pedido = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    val totalPedido: Double get() = sistemas.sumOf { (it.precio ?: 0.0) * (pedido[it.id] ?: 0) }
    fun pedir(id: String, cantidad: Int) { if (cantidad > 0) pedido[id] = cantidad.coerceAtMost(9999) else pedido.remove(id) }

    /** Lo que se escogió pasa a compras para inventario. */
    fun pasarPedidoALista() {
        val limite = LocalDate.now().plusDays(7)
        agregarCompras(sistemas.mapNotNull { s -> pedido[s.id]?.let { Compra(nuevoId(), s.id, it, null, limite, EstadoCompra.POR_APROBAR) } })
        pedido.clear()
    }

    /** Los catálogos que vienen con la app y todavía no se han cargado. */
    val catalogosPorCargar: List<CatalogoIncluido>
        get() = if (!esDueno || nube?.llego("sistemas") == false) emptyList()
        else CatalogoIncluido.entries.filter { c -> sistemas.none { it.id == c.muestraId || (it.codigo == c.muestraCodigo && it.foto.isNotEmpty()) } }

    /** Cuántos productos quedaron cargados; null (con aviso) si el archivo no sirve. */
    fun importar(texto: String): Int? {
        if (!esDueno) return null
        val archivo = Importador.leer(texto)
        if (archivo == null) { problema = "Ese archivo no es un catálogo de la app."; return null }
        val r = Importador.combinar(archivo, proveedores.toList(), sistemas.toList())
        r.proveedor?.let { guardarProveedor(it) }
        r.sistemas.forEach { guardarSistema(it) }
        return r.sistemas.size
    }

    fun nuevoId(): String = UUID.randomUUID().toString()

    // ---------- Consultas ----------

    fun cliente(id: String): Cliente? = clientes.firstOrNull { it.id == id }
    fun sistema(id: String): Sistema? = sistemas.firstOrNull { it.id == id }
    fun proveedor(id: String): Proveedor? = proveedores.firstOrNull { it.id == id }
    fun llamadasDe(clienteId: String): List<Llamada> = llamadas.filter { it.clienteId == clienteId }.sortedByDescending { it.fecha }
    fun fotosDe(clienteId: String): List<FotoProyecto> = fotos.filter { it.clienteId == clienteId }

    private fun activos(): List<Cliente> = clientes.filter {
        it.estado != EstadoCliente.PERDIDO && it.estado != EstadoCliente.INSTALADO && it.proximaLlamada != null
    }.sortedBy { it.proximaLlamada }

    fun atrasadas(ahora: LocalDateTime = LocalDateTime.now()): List<Cliente> =
        activos().filter { it.proximaLlamada!!.toLocalDate() < ahora.toLocalDate() }

    fun llamadasDeHoy(ahora: LocalDateTime = LocalDateTime.now()): List<Cliente> =
        activos().filter { it.proximaLlamada!!.toLocalDate() == ahora.toLocalDate() }

    /** Desde mañana, los próximos `dias` días. */
    fun proximas(ahora: LocalDateTime = LocalDateTime.now(), dias: Int = 7): List<Cliente> {
        val hoy = ahora.toLocalDate()
        return activos().filter { it.proximaLlamada!!.toLocalDate() > hoy && it.proximaLlamada.toLocalDate() <= hoy.plusDays(dias.toLong()) }
    }

    /** Clientes en venta que nadie tiene agendados: se perderían si no salieran en Hoy. */
    fun sinAgendar(): List<Cliente> = clientes.filter { it.enSeguimiento && it.proximaLlamada == null }.sortedByDescending { it.creadoEn }

    fun porInstalar(): List<Cliente> = clientes.filter { it.estado == EstadoCliente.VENDIDO }.sortedBy { it.nombre }

    fun comprasPorVencer(hoy: LocalDate = LocalDate.now()): List<Compra> = compras.filter {
        (it.estado == EstadoCompra.POR_APROBAR || it.estado == EstadoCompra.APROBADA) && it.fechaLimite <= hoy.plusDays(7)
    }

    /** Otro cliente con el mismo teléfono. */
    fun duplicado(de: Cliente): Cliente? {
        fun telefonos(c: Cliente) = listOf(c.telefono, c.otroTelefono)
            .map { t -> t.filter { it.isDigit() }.takeLast(10) }.filter { it.length == 10 }
        val suyos = telefonos(de)
        return clientes.firstOrNull { c -> c.id != de.id && telefonos(c).any { it in suyos } }
    }

    fun listaDeCompra(): List<GrupoProveedor> = ListaCompra.armar(compras, sistemas, proveedores, clientes)

    // ---------- Cambios ----------

    /**
     * Pone el cambio en la lista de la pantalla, encima de lo último que llegó de la nube, y manda solo lo que cambió.
     * Devuelve false (y avisa) si lo eliminaron mientras se editaba.
     */
    private fun <T : GuardadoEnNube<T>> guardar(coleccion: String, x: T, lista: SnapshotStateList<T>): Boolean {
        val i = lista.indexOfFirst { it.id == x.id }
        when {
            i >= 0 -> lista[i] = lista[i].con(x.cambios)
            x.original == null -> lista.add(x.con(emptyMap()))
            else -> { problema = YA_NO_EXISTE; return false }
        }
        nube?.escribir(coleccion, x)
        return true
    }

    fun registrarLlamada(
        clienteId: String,
        resultado: ResultadoLlamada,
        proxima: LocalDateTime?,
        nota: String,
        ahora: LocalDateTime = LocalDateTime.now(),
    ) {
        val c = cliente(clienteId)
        if (c == null) { problema = YA_NO_EXISTE; return }
        // Dos toques seguidos en Guardar son una sola llamada.
        val repetida = llamadas.any {
            it.clienteId == clienteId && it.resultado == resultado && it.nota == nota && Duration.between(it.fecha, ahora).abs().toMillis() < 3000
        }
        if (repetida) return
        guardarCliente(c.copy(estado = Seguimiento.nuevoEstado(c.estado, resultado), ultimaLlamada = ahora, proximaLlamada = proxima))
        val llamada = Llamada(nuevoId(), clienteId, ahora, resultado, nota, usuarioActual.nombre)
        llamadas.add(llamada)
        nube?.crear(llamada)
    }

    fun agregarCliente(cliente: Cliente) {
        val yo = usuarioActual.nombre
        guardarCliente(cliente.copy(creadoPor = yo, asignadoA = cliente.asignadoA.ifEmpty { yo }))
    }

    /** Guarda un cliente nuevo o editado (editado = copia del que está en la lista). */
    fun guardarCliente(c: Cliente) {
        if (guardar("clientes", c, clientes)) nube?.sincronizarAvisos()
    }

    fun eliminarCliente(id: String) {
        llamadas.filter { it.clienteId == id }.forEach { nube?.borrar("llamadas", it.id) }
        llamadas.removeAll { it.clienteId == id }
        clientes.removeAll { it.id == id }
        nube?.borrar("clientes", id)
        nube?.sincronizarAvisos()
    }

    fun marcarInstalado(id: String, sistema: String, fecha: LocalDate, filtrosCadaMeses: Int = 0) {
        val c = cliente(id)
        if (c == null) { problema = YA_NO_EXISTE; return }
        guardarCliente(c.copy(estado = EstadoCliente.INSTALADO, sistemaInstalado = sistema, fechaInstalacion = fecha, proximaLlamada = null,
            filtrosCadaMeses = filtrosCadaMeses, ultimoCambioFiltros = null))
    }

    /** Clientes con recordatorio de filtros, primero al que le toca antes. */
    fun conFiltros(): List<Cliente> =
        clientes.filter { it.llevaFiltros }.sortedWith(compareBy<Cliente>({ it.proximoCambioFiltros ?: LocalDate.MIN }, { it.nombre }))

    fun filtrosCambiados(id: String, fecha: LocalDate = LocalDate.now()) {
        val c = cliente(id)
        if (c == null) { problema = YA_NO_EXISTE; return }
        guardarCliente(c.copy(ultimoCambioFiltros = fecha))
    }

    /** Agrega o actualiza un proveedor (mismo id = actualizar). */
    fun guardarProveedor(p: Proveedor) { guardar("proveedores", p, proveedores) }

    /** Agrega o actualiza un sistema del catálogo. */
    fun guardarSistema(s: Sistema) { guardar("sistemas", s, sistemas) }

    fun guardarMiembro(m: Miembro) {
        val actual = miembros.firstOrNull { it.id == m.id }
        val enlace = nube
        if (m.original == null && enlace != null) {
            // Escribirlo encima le cambiaría el rol o le devolvería el acceso sin querer.
            problema = when {
                actual != null && actual.activo -> "${actual.nombre} ya está en el equipo con ese correo."
                actual != null -> "${actual.nombre} ya está en la lista, sin acceso. Dáselo otra vez con el botón de los tres puntos."
                !enlace.llego("miembros") -> "El equipo todavía se está cargando. Inténtalo otra vez en un momento."
                !Miembro.correoValido(m.id) -> "Ese correo no está bien escrito. Revísalo y agrégalo otra vez."
                else -> null
            }
            if (problema != null) return
        }
        val cambiaNombre = actual != null && "nombre" in m.cambios && actual.nombre != m.nombre
        if (cambiaNombre && enlace != null && !enlace.llego("clientes")) {
            problema = "Los clientes todavía se están cargando. Inténtalo otra vez en un momento."
            return
        }
        if (!guardar("miembros", m, miembros)) return
        // La foto de perfil no va a la nube: vive en este teléfono.
        val i = miembros.indexOfFirst { it.id == m.id }
        if (i >= 0 && miembros[i].foto != m.foto) miembros[i] = miembros[i].copy(foto = m.foto)
        // Los clientes guardan el nombre del encargado: si cambia de nombre, siguen siendo suyos.
        if (actual != null && cambiaNombre && actual.nombre.isNotEmpty() && miembros.none { it.id != m.id && it.nombre == actual.nombre }) {
            clientes.filter { it.asignadoA == actual.nombre }.forEach { guardarCliente(it.copy(asignadoA = m.nombre)) }
        }
    }

    /** Guarda varias compras de una vez. Las del Dueño quedan aprobadas; las del equipo, por aprobar. */
    fun agregarCompras(nuevas: List<Compra>) {
        val yo = usuarioActual
        val dueno = yo.rol == Rol.DUENO
        nuevas.forEach { k ->
            guardarCompra(k.copy(
                agregadaPor = yo.nombre,
                estado = if (dueno) EstadoCompra.APROBADA else EstadoCompra.POR_APROBAR,
                aprobadaPor = if (dueno) yo.nombre else null,
            ))
        }
    }

    fun guardarCompra(k: Compra) {
        // La aprobaron mientras alguien del equipo la editaba: no se cambia lo aprobado.
        val actual = compras.firstOrNull { it.id == k.id }
        if (!esDueno && k.estado == EstadoCompra.POR_APROBAR && k.original != null && actual != null && actual.estado != EstadoCompra.POR_APROBAR) {
            problema = YA_APROBADA
            return
        }
        if (guardar("compras", k, compras)) nube?.sincronizarAvisos()
    }

    fun eliminarCompra(id: String) {
        val k = compras.firstOrNull { it.id == id } ?: return
        if (!esDueno && k.estado != EstadoCompra.POR_APROBAR) { problema = YA_APROBADA; return }
        compras.remove(k)
        nube?.borrar("compras", id)
        nube?.sincronizarAvisos()
    }

    /** Cambia el estado solo si la compra sigue como se veía en la pantalla. */
    private fun cambiarCompra(id: String, desde: EstadoCompra, cambio: (Compra) -> Compra) {
        compras.firstOrNull { it.id == id && it.estado == desde }?.let { guardarCompra(cambio(it)) }
    }

    fun regresarALista(id: String) = cambiarCompra(id, EstadoCompra.COMPRADA) { it.copy(estado = EstadoCompra.APROBADA, compradaEn = null) }

    fun aprobarCompra(id: String) = cambiarCompra(id, EstadoCompra.POR_APROBAR) {
        it.copy(estado = EstadoCompra.APROBADA, aprobadaPor = usuarioActual.nombre)
    }

    fun marcarComprado(ids: List<String>) = ids.forEach { id ->
        cambiarCompra(id, EstadoCompra.APROBADA) { it.copy(estado = EstadoCompra.COMPRADA, compradaEn = LocalDate.now()) }
    }

    fun marcarRecibido(id: String) = cambiarCompra(id, EstadoCompra.COMPRADA) {
        it.copy(estado = EstadoCompra.RECIBIDA, recibidaEn = LocalDate.now(), cantidadRecibida = it.cantidad)
    }

    // ---------- Sincronización con la nube ----------

    /** Al regresar a la app: avisos al día y, si se cayó la conexión con los datos, se vuelve a pedir. */
    fun alVolver() { nube?.alVolver() }

    /** Al cerrar sesión no queda nada en la pantalla. */
    internal fun vaciar() {
        sesionId = null
        accesoPerdido = null
        problema = null
        miembros.clear(); clientes.clear(); llamadas.clear(); compras.clear(); proveedores.clear(); sistemas.clear(); fotos.clear(); pedido.clear()
    }

    internal fun <T> reemplazar(lista: SnapshotStateList<T>, nuevos: List<T>) {
        lista.clear()
        lista.addAll(nuevos)
    }

    /** Los miembros llegan de la nube sin foto: la foto de perfil vive en el teléfono. */
    internal fun reemplazarMiembros(nuevos: List<Miembro>) {
        reemplazar(miembros, nuevos.map { m -> m.copy(foto = fotoPerfilLocal(m.id)) })
    }

    fun fotoPerfilLocal(id: String): String {
        val f = carpetaPerfil?.let { java.io.File(it, "$id.jpg") }
        return if (f != null && f.exists()) f.absolutePath else ""
    }

    // ---------- Demostración ----------

    /** Datos inventados para revisar las pantallas, sin tocar la nube ni poner avisos. */
    fun cargarDemo(vacio: Boolean = false) {
        nube = null
        vaciar()
        sesionId = "demo"
        miembros.add(Miembro("demo", "Dueño Demo", "demo@ejemplo.com", Rol.DUENO))
        if (vacio) return
        val hoy = LocalDate.now()
        fun dia(dias: Long) = hoy.plusDays(dias)
        fun d(dias: Long, hora: Int) = dia(dias).atTime(hora, 0)
        miembros.add(Miembro("b", "Ana Demo", "ana@ejemplo.com", Rol.EQUIPO))
        clientes.addAll(listOf(
            Cliente("1", "Roberto Salinas", "(832) 555-0187", direccion = "12345 Oak Hill Dr", ciudad = "Tomball, TX 77375", origen = "Referido", referidoPor = "Ana",
                sistemaInteres = "Ósmosis inversa", estado = EstadoCliente.CONSULTANDO, asignadoA = "Dueño Demo", proximaLlamada = d(0, 18), notas = "Lo consulta con su esposa."),
            Cliente("2", "María de León", "(281) 555-0111", ciudad = "Cypress", estado = EstadoCliente.COTIZADO, asignadoA = "Ana Demo", proximaLlamada = d(-2, 10)),
            Cliente("3", "José Ruiz", "(713) 555-0122", ciudad = "Spring", asignadoA = "Dueño Demo"),
            Cliente("4", "Carmen Ortiz", "(346) 555-0133", ciudad = "Katy", estado = EstadoCliente.POR_LLAMAR, asignadoA = "Dueño Demo", proximaLlamada = d(2, 10)),
            Cliente("6", "Guadalupe Hernández de la Garza", "(832) 555-0166", ciudad = "The Woodlands, TX 77389", estado = EstadoCliente.POR_LLAMAR, asignadoA = "Dueño Demo", proximaLlamada = d(0, 20)),
            Cliente("5", "Luis Peña", "(832) 555-0144", ciudad = "Humble", sistemaInteres = "Suavizador", estado = EstadoCliente.VENDIDO, asignadoA = "Dueño Demo"),
            Cliente("7", "Elena Castro", "(832) 555-0177", ciudad = "Cypress", estado = EstadoCliente.INSTALADO, asignadoA = "Dueño Demo",
                sistemaInstalado = "Ósmosis inversa", fechaInstalacion = dia(-190), filtrosCadaMeses = 6),
            Cliente("8", "Tomás Vega", "(281) 555-0188", ciudad = "Katy", estado = EstadoCliente.INSTALADO, asignadoA = "Ana Demo",
                sistemaInstalado = "Ósmosis inversa", fechaInstalacion = dia(-160), filtrosCadaMeses = 6),
            Cliente("9", "Rosa Medina", "(713) 555-0199", ciudad = "Spring", estado = EstadoCliente.INSTALADO, asignadoA = "Dueño Demo",
                sistemaInstalado = "Suavizador", fechaInstalacion = dia(-30)),
        ))
        llamadas.add(Llamada("l", "1", d(-2, 11), ResultadoLlamada.LO_VA_A_CONSULTAR, "Le gustó el precio.", "Dueño Demo"))
        proveedores.addAll(listOf(Proveedor("p", "Proveedor Demo"), Proveedor("q", "Segundo Proveedor de Agua"),
            Proveedor("am", "Amazon", tienda = "AMAZON"), Proveedor("sh", "SupplyHouse", tienda = "SUPPLYHOUSE")))
        sistemas.addAll(listOf(
            Sistema("a", "Suavizador 1.5 cu ft", "p", codigo = "SUA-15", costo = "$595.54"),
            Sistema("b", "Ósmosis inversa IntelliClear RO600 sin tanque", "q", codigo = "RO-600", costo = "$209.00"),
            Sistema("x1", "Producto de prueba Amazon", "am", costo = "$12.00", categoria = "Conexiones y accesorios", enlace = "https://www.amazon.com/dp/B000000001"),
            Sistema("x2", "Producto sin enlace", "am", categoria = "Conexiones y accesorios"),
            Sistema("x3", "Conexión de prueba 1/2", "sh", codigo = "PRUEBA-1", costo = "$3.50", categoria = "Conexiones y accesorios"),
        ))
        compras.addAll(listOf(
            Compra("k1", "a", 1, "5", dia(2), EstadoCompra.APROBADA, "Dueño Demo"),
            Compra("k2", "b", 3, null, dia(6), EstadoCompra.APROBADA, "Dueño Demo"),
            Compra("k3", "b", 1, "1", dia(4), EstadoCompra.POR_APROBAR, "Ana Demo"),
            Compra("k4", "a", 2, null, dia(1), EstadoCompra.COMPRADA, "Dueño Demo", compradaEn = dia(-1)),
            Compra("k5", "x1", 2, null, dia(5), EstadoCompra.APROBADA, "Dueño Demo"),
            Compra("k6", "x2", 1, null, dia(5), EstadoCompra.APROBADA, "Dueño Demo"),
            Compra("k7", "x3", 4, null, dia(6), EstadoCompra.APROBADA, "Dueño Demo"),
        ))
    }

    companion object {
        internal const val YA_NO_EXISTE = "Eso ya no existe: lo eliminaron desde otro teléfono."
        private const val YA_APROBADA = "El Dueño ya aprobó esa compra. Solo el Dueño puede cambiarla."
    }
}
