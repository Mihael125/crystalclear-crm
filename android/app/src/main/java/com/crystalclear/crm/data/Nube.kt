package com.crystalclear.crm.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Conexión con Firebase. Todo vive bajo empresas/crystalclear/…
 *  - miembros/{correo}   el id del documento es el correo en minúsculas
 *  - clientes, llamadas, compras, proveedores, sistemas
 *  - config/dueno        quién es el Dueño (se crea la primera vez)
 * Los cambios de cualquier teléfono llegan solos a los demás (escuchas en tiempo real),
 * y Firestore guarda todo en el teléfono para que funcione sin internet.
 */
class Nube(private val repo: Repositorio) {
    private val db = FirebaseFirestore.getInstance()
    private val empresa = db.collection("empresas").document("crystalclear")
    private val escuchas = mutableListOf<ListenerRegistration>()

    sealed interface Resultado {
        data class Dentro(val correo: String) : Resultado
        data class SinAcceso(val correo: String) : Resultado
        data class Error(val mensaje: String) : Resultado
    }

    /** Después de entrar con Google: revisa si el correo es del equipo, o lo hace Dueño si es el primero. */
    suspend fun conectar(): Resultado {
        val usuario = FirebaseAuth.getInstance().currentUser ?: return Resultado.Error("No hay sesión de Google.")
        val correo = usuario.email?.lowercase() ?: return Resultado.Error("La cuenta de Google no tiene correo.")
        return try {
            val doc = empresa.collection("miembros").document(correo).get().await()
            if (doc.exists()) {
                if (doc.getBoolean("activo") == false) return Resultado.SinAcceso(correo)
            } else {
                val dueno = empresa.collection("config").document("dueno").get().await()
                if (dueno.exists()) return Resultado.SinAcceso(correo)
                // Primera vez: esta persona queda como Dueño y se sube el catálogo.
                val yo = Miembro(correo, usuario.displayName ?: correo.substringBefore("@"), correo, Rol.DUENO)
                db.batch()
                    .set(empresa.collection("config").document("dueno"), mapOf("correo" to correo))
                    .set(empresa.collection("miembros").document(correo), miembroAMapa(yo))
                    .commit().await()
                subirCatalogo()
            }
            repo.limpiarEjemplos()
            repo.sesionId = correo
            escuchar()
            Resultado.Dentro(correo)
        } catch (e: Exception) {
            Resultado.Error(e.message ?: "No se pudo conectar con Firebase.")
        }
    }

    fun desconectar() {
        escuchas.forEach { it.remove() }
        escuchas.clear()
        FirebaseAuth.getInstance().signOut()
    }

    private suspend fun subirCatalogo() {
        val lote = db.batch()
        repo.proveedores.forEach { lote.set(empresa.collection("proveedores").document(it.id), proveedorAMapa(it)) }
        repo.sistemas.forEach { lote.set(empresa.collection("sistemas").document(it.id), sistemaAMapa(it)) }
        lote.commit().await()
    }

    private fun escuchar() {
        escuchas.forEach { it.remove() }
        escuchas.clear()
        fun <T> escucha(coleccion: String, convertir: (DocumentSnapshot) -> T?, aplicar: (List<T>) -> Unit) {
            escuchas += empresa.collection(coleccion).addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                aplicar(snap.documents.mapNotNull { d -> runCatching { convertir(d) }.getOrNull() })
            }
        }
        escucha("miembros", this::mapaAMiembro) { repo.reemplazarMiembros(it) }
        escucha("clientes", this::mapaACliente) { repo.reemplazar(repo.clientes, it) }
        escucha("llamadas", this::mapaALlamada) { repo.reemplazar(repo.llamadas, it) }
        escucha("compras", this::mapaACompra) { repo.reemplazar(repo.compras, it) }
        escucha("proveedores", this::mapaAProveedor) { repo.reemplazar(repo.proveedores, it) }
        escucha("sistemas", this::mapaASistema) { repo.reemplazar(repo.sistemas, it) }
    }

    // ---------- Guardar (lo llama el Repositorio en cada cambio) ----------

    fun guardar(c: Cliente) { empresa.collection("clientes").document(c.id).set(clienteAMapa(c)) }
    fun guardar(l: Llamada) { empresa.collection("llamadas").document(l.id).set(llamadaAMapa(l)) }
    fun guardar(k: Compra) { empresa.collection("compras").document(k.id).set(compraAMapa(k)) }
    fun guardar(p: Proveedor) { empresa.collection("proveedores").document(p.id).set(proveedorAMapa(p)) }
    fun guardar(s: Sistema) { empresa.collection("sistemas").document(s.id).set(sistemaAMapa(s)) }
    fun guardar(m: Miembro) { empresa.collection("miembros").document(m.id).set(miembroAMapa(m)) }

    // ---------- Conversión a mapas y de regreso ----------
    // Las fechas se guardan como texto ISO (2026-12-22T18:00) para que sean fáciles de leer.

    private fun DocumentSnapshot.texto(campo: String) = getString(campo) ?: ""
    private fun DocumentSnapshot.fechaHora(campo: String) = getString(campo)?.takeIf { it.isNotBlank() }?.let(LocalDateTime::parse)
    private fun DocumentSnapshot.fecha(campo: String) = getString(campo)?.takeIf { it.isNotBlank() }?.let(LocalDate::parse)
    private fun DocumentSnapshot.entero(campo: String) = getLong(campo)?.toInt()

    private fun miembroAMapa(m: Miembro) = mapOf(
        "nombre" to m.nombre, "correo" to m.correo, "rol" to m.rol.name, "activo" to m.activo, "telefono" to m.telefono,
    )
    private fun mapaAMiembro(d: DocumentSnapshot) = Miembro(
        id = d.id, nombre = d.texto("nombre"), correo = d.texto("correo").ifBlank { d.id },
        rol = Rol.valueOf(d.getString("rol") ?: Rol.EQUIPO.name), activo = d.getBoolean("activo") ?: true,
        telefono = d.texto("telefono"),
    )

    private fun clienteAMapa(c: Cliente) = mapOf(
        "nombre" to c.nombre, "telefono" to c.telefono, "otroTelefono" to c.otroTelefono, "correo" to c.correo,
        "direccion" to c.direccion, "ciudad" to c.ciudad, "origen" to c.origen, "referidoPor" to c.referidoPor,
        "sistemaInteres" to c.sistemaInteres, "cotizacion" to c.cotizacion, "estado" to c.estado.name,
        "asignadoA" to c.asignadoA, "proximaLlamada" to c.proximaLlamada?.toString(),
        "ultimaLlamada" to c.ultimaLlamada?.toString(), "sistemaInstalado" to c.sistemaInstalado,
        "fechaInstalacion" to c.fechaInstalacion?.toString(), "notas" to c.notas, "creadoPor" to c.creadoPor,
        "creadoEn" to c.creadoEn.toString(),
    )
    private fun mapaACliente(d: DocumentSnapshot) = Cliente(
        id = d.id, nombre = d.texto("nombre"), telefono = d.texto("telefono"), otroTelefono = d.texto("otroTelefono"),
        correo = d.texto("correo"), direccion = d.texto("direccion"), ciudad = d.texto("ciudad"), origen = d.texto("origen"),
        referidoPor = d.texto("referidoPor"), sistemaInteres = d.texto("sistemaInteres"), cotizacion = d.texto("cotizacion"),
        estado = runCatching { EstadoCliente.valueOf(d.texto("estado")) }.getOrDefault(EstadoCliente.NUEVO),
        asignadoA = d.texto("asignadoA"), proximaLlamada = d.fechaHora("proximaLlamada"),
        ultimaLlamada = d.fechaHora("ultimaLlamada"), sistemaInstalado = d.texto("sistemaInstalado"),
        fechaInstalacion = d.fecha("fechaInstalacion"), notas = d.texto("notas"), creadoPor = d.texto("creadoPor"),
        creadoEn = d.fechaHora("creadoEn") ?: LocalDateTime.now(),
    )

    private fun llamadaAMapa(l: Llamada) = mapOf(
        "clienteId" to l.clienteId, "fecha" to l.fecha.toString(), "resultado" to l.resultado.name,
        "nota" to l.nota, "hechaPor" to l.hechaPor,
    )
    private fun mapaALlamada(d: DocumentSnapshot) = Llamada(
        id = d.id, clienteId = d.texto("clienteId"), fecha = d.fechaHora("fecha") ?: LocalDateTime.now(),
        resultado = ResultadoLlamada.valueOf(d.texto("resultado")), nota = d.texto("nota"), hechaPor = d.texto("hechaPor"),
    )

    private fun compraAMapa(k: Compra) = mapOf(
        "sistemaId" to k.sistemaId, "cantidad" to k.cantidad, "clienteId" to k.clienteId,
        "fechaLimite" to k.fechaLimite.toString(), "estado" to k.estado.name, "agregadaPor" to k.agregadaPor,
        "aprobadaPor" to k.aprobadaPor, "compradaEn" to k.compradaEn?.toString(), "recibidaEn" to k.recibidaEn?.toString(),
        "cantidadRecibida" to k.cantidadRecibida,
    )
    private fun mapaACompra(d: DocumentSnapshot) = Compra(
        id = d.id, sistemaId = d.texto("sistemaId"), cantidad = d.entero("cantidad") ?: 1, clienteId = d.getString("clienteId"),
        fechaLimite = d.fecha("fechaLimite") ?: LocalDate.now(),
        estado = EstadoCompra.valueOf(d.texto("estado")), agregadaPor = d.texto("agregadaPor"),
        aprobadaPor = d.getString("aprobadaPor"), compradaEn = d.fecha("compradaEn"), recibidaEn = d.fecha("recibidaEn"),
        cantidadRecibida = d.entero("cantidadRecibida"),
    )

    private fun proveedorAMapa(p: Proveedor) = mapOf(
        "nombre" to p.nombre, "telefono" to p.telefono, "correo" to p.correo, "contacto" to p.contacto,
        "diasEntrega" to p.diasEntrega, "notas" to p.notas,
    )
    private fun mapaAProveedor(d: DocumentSnapshot) = Proveedor(
        id = d.id, nombre = d.texto("nombre"), telefono = d.texto("telefono"), correo = d.texto("correo"),
        contacto = d.texto("contacto"), diasEntrega = d.entero("diasEntrega"), notas = d.texto("notas"),
    )

    private fun sistemaAMapa(s: Sistema) = mapOf(
        "nombre" to s.nombre, "proveedorId" to s.proveedorId, "modelo" to s.modelo, "activo" to s.activo,
        "codigo" to s.codigo, "costo" to s.costo, "categoria" to s.categoria,
    )
    private fun mapaASistema(d: DocumentSnapshot) = Sistema(
        id = d.id, nombre = d.texto("nombre"), proveedorId = d.texto("proveedorId"), modelo = d.texto("modelo"),
        activo = d.getBoolean("activo") ?: true, codigo = d.texto("codigo"), costo = d.texto("costo"),
        categoria = d.texto("categoria").ifBlank { "Sistemas" },
    )
}
