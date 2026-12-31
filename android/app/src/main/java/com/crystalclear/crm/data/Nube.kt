package com.crystalclear.crm.data

import com.crystalclear.crm.Avisos
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Conexión con Firebase. Todo vive bajo empresas/crystalclear/…
 *  - miembros/{correo}   el id del documento es el correo en minúsculas
 *  - clientes, llamadas, compras, proveedores, sistemas
 *  - config/dueno        quién es el Dueño (se crea la primera vez)
 * Los cambios de cualquier teléfono llegan solos a los demás (escuchas en tiempo real),
 * y Firestore guarda todo en el teléfono para que funcione sin internet.
 * Firestore contesta en el hilo principal, así que las listas del Repositorio solo se tocan ahí.
 */
class Nube(private val repo: Repositorio) {
    private val db = FirebaseFirestore.getInstance()
    private val empresa = db.collection("empresas").document("crystalclear")
    private val contexto = FirebaseApp.getInstance().applicationContext
    private val tareas = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val escuchas = mutableListOf<ListenerRegistration>()
    /** Colecciones que ya llegaron al menos una vez (del teléfono o de la nube). */
    private val llegaron = mutableSetOf<String>()
    /** Firestore apaga una escucha cuando la nube la rechaza; hay que volver a pedirla. */
    private var escuchasCaidas = false
    private var verificando = false
    private var tareaAvisos: Job? = null

    internal val nombreDeGoogle: String? get() = FirebaseAuth.getInstance().currentUser?.displayName?.takeIf { it.isNotBlank() }
    internal fun llego(coleccion: String): Boolean = coleccion in llegaron

    sealed interface Resultado {
        data class Dentro(val correo: String) : Resultado
        data class SinAcceso(val correo: String) : Resultado
        data class Error(val mensaje: String) : Resultado
    }

    /** null si no contestó a tiempo. Sin internet, Firestore contesta con lo guardado en el teléfono o con UNAVAILABLE. */
    private suspend fun leer(doc: DocumentReference): DocumentSnapshot? = withTimeoutOrNull(ESPERA) { doc.get().await() }

    /** Después de entrar con Google: revisa si el correo es del equipo, o lo hace Dueño si es el primero. */
    suspend fun conectar(): Resultado {
        val usuario = FirebaseAuth.getInstance().currentUser ?: return Resultado.Error("No hay sesión de Google.")
        val correo = usuario.email?.lowercase() ?: return Resultado.Error("La cuenta de Google no tiene correo.")
        val sinInternet = Resultado.Error(SIN_INTERNET)
        return try {
            val yo: Miembro
            val miDoc = empresa.collection("miembros").document(correo)
            val doc = leer(miDoc) ?: return sinInternet
            if (doc.exists()) {
                // Las reglas piden activo == true: sin eso no se podría leer nada.
                if (doc.get("activo") != true) return if (doc.metadata.isFromCache) sinInternet else sinAcceso(correo)
                yo = Miembro.deNube(correo, doc.data.orEmpty())
            } else {
                // Sin internet no se puede saber si es la primera vez, y crear al Dueño se quedaría esperando para siempre.
                if (doc.metadata.isFromCache) return sinInternet
                val docDueno = empresa.collection("config").document("dueno")
                val dueno = leer(docDueno) ?: return sinInternet
                if (dueno.exists()) return sinAcceso(correo)
                if (dueno.metadata.isFromCache) return sinInternet
                // Primera vez: esta persona queda como Dueño y se sube el catálogo.
                val nombre = usuario.displayName?.trim().orEmpty().ifEmpty { correo.substringBefore("@") }
                yo = Miembro(correo, nombre, correo, Rol.DUENO).con(emptyMap())
                val alta = db.batch().set(docDueno, mapOf("correo" to correo)).set(miDoc, yo.campos).commit()
                // Se manda enseguida, sin esperar: Firestore respeta el orden, y así no se queda a medias si se va la señal.
                subirCatalogo()
                withTimeoutOrNull(ESPERA) { alta.await(); true } ?: return sinInternet
            }
            // Desde el primer momento se sabe quién es y si es Dueño, sin esperar la lista del equipo.
            if (repo.miembros.none { it.id == correo }) repo.miembros.add(yo.copy(foto = repo.fotoPerfilLocal(correo)))
            repo.sesionId = correo
            escuchar()
            Resultado.Dentro(correo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if ((e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.UNAVAILABLE) sinInternet
            else Resultado.Error(e.localizedMessage ?: "No se pudo conectar con Firebase.")
        }
    }

    /** También quita los avisos que quedaron de cuando sí tenía acceso. */
    private fun sinAcceso(correo: String): Resultado {
        Avisos.quitarTodos(contexto)
        return Resultado.SinAcceso(correo)
    }

    /** Deja de escuchar sin cerrar la sesión: cuando Android destruye la pantalla (por ejemplo, al girarla). */
    fun soltar() {
        escuchas.forEach { it.remove() }
        escuchas.clear()
        llegaron.clear()
        escuchasCaidas = false
        verificando = false
        tareas.coroutineContext.cancelChildren()
    }

    /** Cierra la sesión: apaga las escuchas, vacía las listas y quita los avisos del teléfono. */
    fun desconectar() {
        soltar()
        FirebaseAuth.getInstance().signOut()
        repo.vaciar()
        Avisos.quitarTodos(contexto)
    }

    private fun subirCatalogo() {
        val lote = db.batch()
        Catalogo.proveedores.forEach { lote.set(empresa.collection("proveedores").document(it.id), it.campos) }
        Catalogo.sistemas.forEach { lote.set(empresa.collection("sistemas").document(it.id), it.campos) }
        lote.commit().addOnFailureListener { revisar(it) }
    }

    private fun escuchar() {
        escuchas.forEach { it.remove() }
        escuchas.clear()
        escuchasCaidas = false
        fun <T : Any> escucha(coleccion: String, convertir: (String, CamposNube) -> T?, aplicar: (List<T>) -> Unit) {
            escuchas += empresa.collection(coleccion).addSnapshotListener { snap, error ->
                if (repo.sesionId == null) return@addSnapshotListener
                if (error != null) {
                    escuchasCaidas = true
                    verificarAcceso()
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                llegaron += coleccion
                aplicar(snap.documents.mapNotNull { d -> convertir(d.id, d.data.orEmpty()) })
                sincronizarAvisos()
            }
        }
        escucha("miembros", { id, d -> Miembro.deNube(id, d) }) { repo.reemplazarMiembros(it); revisarMiAcceso() }
        escucha("clientes", { id, d -> Cliente.deNube(id, d) }) { repo.reemplazar(repo.clientes, it) }
        escucha("llamadas", { id, d -> Llamada.deNube(id, d) }) { repo.reemplazar(repo.llamadas, it) }
        escucha("compras", { id, d -> Compra.deNube(id, d) }) { repo.reemplazar(repo.compras, it) }
        escucha("proveedores", { id, d -> Proveedor.deNube(id, d) }) { x -> repo.reemplazar(repo.proveedores, x.sortedBy { it.nombre }) }
        escucha("sistemas", { id, d -> Sistema.deNube(id, d) }) { repo.reemplazar(repo.sistemas, it) }
    }

    // ---------- Acceso ----------

    /** Si en la lista del equipo ya no estoy, o estoy sin acceso, se confirma con la nube. */
    private fun revisarMiAcceso() {
        if (repo.miembros.firstOrNull { it.id == repo.sesionId }?.activo != true) verificarAcceso()
    }

    private fun verificarAcceso() {
        val correo = repo.sesionId ?: return
        if (verificando) return
        verificando = true
        tareas.launch {
            // Sin internet no se decide nada: se vuelve a revisar al regresar a la app.
            val doc = try {
                withTimeoutOrNull(ESPERA) { empresa.collection("miembros").document(correo).get(Source.SERVER).await() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val vigente = doc != null && doc.exists() && doc.get("activo") == true
            if (vigente && escuchasCaidas) delay(10_000)
            verificando = false
            if (repo.sesionId != correo) return@launch
            if (doc != null && !vigente) repo.accesoPerdido = "Tu correo $correo ya no tiene acceso. Pídele al Dueño que te lo dé otra vez en Más → Equipo."
            else if (vigente && escuchasCaidas) escuchar()
        }
    }

    fun alVolver() {
        if (escuchasCaidas) verificarAcceso()
        sincronizarAvisos()
    }

    /** Pone al día los avisos del teléfono, un segundo después del último cambio. */
    fun sincronizarAvisos() {
        // Con datos a medias se borrarían avisos que sí van.
        if (repo.sesionId == null || !llegaron.containsAll(NECESARIAS)) return
        tareaAvisos?.cancel()
        tareaAvisos = tareas.launch {
            delay(1000)
            if (!repo.haySesion) return@launch
            Avisos.sincronizar(contexto, repo.clientes.toList(), repo.compras.toList(), repo.sistemas.toList(), repo.usuarioActual, repo.miembros.toList())
        }
    }

    // ---------- Guardar (lo llama el Repositorio en cada cambio) ----------

    /**
     * Manda solo los campos que cambiaron. Lo nuevo se crea; lo que ya existía se actualiza,
     * y así un cliente que otro eliminó no reaparece a medias.
     */
    internal fun escribir(coleccion: String, x: GuardadoEnNube<*>) {
        val datos = x.cambios
        if (datos.isEmpty() || !idValido(x.id)) return
        val doc = empresa.collection(coleccion).document(x.id)
        val tarea = if (x.original == null) doc.set(datos, SetOptions.merge()) else doc.update(datos)
        tarea.addOnFailureListener { revisar(it) }
    }

    /** null si el Dueño todavía no lo ha creado o no hay internet. */
    internal suspend fun permisoIA(): PermisoIA? = try {
        val d = leer(empresa.collection("config").document("ia"))
        d?.getString("clave")?.takeIf { it.isNotBlank() }?.let { PermisoIA(it, d.getString("modelo").orEmpty()) }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    /** Crea la clave una sola vez; después sirve para todos los teléfonos del equipo. */
    internal suspend fun crearPermisoIA(): PermisoIA? {
        permisoIA()?.let { return it }
        val clave = java.util.UUID.randomUUID().toString()
        return try {
            val doc = empresa.collection("config").document("ia")
            // Revisa en la nube antes de escribir, para no cambiar una clave que ya está registrada.
            val puesta = db.runTransaction { t ->
                val ya = t.get(doc).getString("clave").orEmpty()
                if (ya.isEmpty()) t.set(doc, mapOf("clave" to clave), SetOptions.merge())
                ya.ifEmpty { clave }
            }.await()
            PermisoIA(puesta, "")
        } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }

    internal fun crear(l: Llamada) {
        empresa.collection("llamadas").document(l.id).set(l.campos).addOnFailureListener { revisar(it) }
    }

    internal fun borrar(coleccion: String, id: String) {
        if (idValido(id)) empresa.collection(coleccion).document(id).delete().addOnFailureListener { revisar(it) }
    }

    /** Firestore cierra la app si el id está vacío o trae "/". */
    private fun idValido(id: String) = id.isNotEmpty() && '/' !in id

    private fun revisar(e: Exception) {
        if (repo.sesionId == null) return
        repo.problema = when ((e as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "No tienes permiso para ese cambio. Pídeselo al Dueño."
            FirebaseFirestoreException.Code.NOT_FOUND -> Repositorio.YA_NO_EXISTE
            else -> "No se pudo guardar: ${e.localizedMessage}"
        }
    }

    private companion object {
        const val ESPERA = 20_000L
        const val SIN_INTERNET = "No hay internet. Conéctate para entrar la primera vez."
        val NECESARIAS = setOf("miembros", "clientes", "compras", "sistemas")
    }
}
