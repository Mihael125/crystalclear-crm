package com.crystalclear.crm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.crystalclear.crm.data.Aviso
import com.crystalclear.crm.data.Cliente
import com.crystalclear.crm.data.Compra
import com.crystalclear.crm.data.Fechas
import com.crystalclear.crm.data.Miembro
import com.crystalclear.crm.data.PlanAvisos
import com.crystalclear.crm.data.Sistema
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Avisos programados en el mismo teléfono: salen aunque la app esté cerrada y sin internet.
 * Usa alarmas no exactas (pueden llegar más tarde de lo previsto) para no pedir el permiso de alarmas
 * exactas; por eso el texto se decide cuando el aviso sale.
 *
 * AlarmManager no deja ver qué hay programado: la lista se guarda en el teléfono.
 * Cada aviso se distingue por su id completo (en la dirección del Intent), no por un número que se pueda repetir.
 */
object Avisos {
    private const val CANAL = "llamadas"
    private const val GUARDADOS = "programados"
    private const val EXTRA_ID = "avisoId"
    private const val NUMERO = 1

    /** Zona horaria con la que se pusieron las alarmas en este arranque; null = todavía no se han puesto. */
    private var zonaPuesta: String? = null

    fun crearCanal(context: Context) {
        val canal = NotificationChannel(CANAL, "Llamadas pendientes", NotificationManager.IMPORTANCE_HIGH)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    /**
     * Deja programado en este teléfono exactamente lo que dicen los datos del equipo: si alguien movió,
     * registró o cerró una llamada desde otro teléfono, el aviso viejo se quita.
     */
    @Synchronized
    fun sincronizar(
        context: Context, clientes: List<Cliente>, compras: List<Compra>, sistemas: List<Sistema>,
        yo: Miembro, miembros: List<Miembro>, ahora: LocalDateTime = LocalDateTime.now(),
    ) {
        val nuevos = PlanAvisos.armar(clientes, compras, sistemas, yo, miembros, ahora)
        val viejos = leer(context).associateBy { it.id }
        val ids = nuevos.map { it.id }.toSet()
        viejos.keys.filter { it !in ids }.forEach { cancelarAlarma(context, it) }
        // Tras "Forzar detención" Android borra las alarmas: la primera vez de cada arranque se ponen todas.
        val zona = ZoneId.systemDefault().id
        val todas = zonaPuesta != zona
        nuevos.filter { todas || viejos[it.id] != it }.forEach { ponerAlarma(context, it) }
        zonaPuesta = zona
        guardar(context, nuevos)

        val vigentes = PlanAvisos.llamadasVigentes(clientes, ahora)
        val central = context.getSystemService(NotificationManager::class.java)
        central.activeNotifications.forEach { n ->
            val tag = n.tag
            if (tag != null && tag.startsWith(PlanAvisos.idLlamada("")) && tag !in vigentes) central.cancel(tag, n.id)
        }
    }

    /** Al cerrar sesión: ni avisos pendientes ni avisos a la vista. */
    @Synchronized
    fun quitarTodos(context: Context) {
        leer(context).forEach { cancelarAlarma(context, it.id) }
        guardar(context, emptyList())
        NotificationManagerCompat.from(context).cancelAll()
    }

    /** Después de reiniciar el teléfono, actualizar la app o cambiar la hora, las alarmas se ponen otra vez. */
    @Synchronized
    fun reprogramar(context: Context) {
        // Sin sesión (por ejemplo, datos restaurados en otro teléfono) no se muestran nombres de clientes.
        if (FirebaseAuth.getInstance().currentUser == null) { quitarTodos(context); return }
        val ahora = LocalDateTime.now()
        val sirven = leer(context).filter { it.fecha.isAfter(ahora) || it.cuerpoAl(ahora) != null }
        sirven.forEach { ponerAlarma(context, it) }
        guardar(context, sirven)
    }

    /** Programa una sola llamada; la próxima [sincronizar] la confirma con los datos del equipo. */
    @Synchronized
    fun programarLlamada(context: Context, clienteId: String, nombre: String, llamada: LocalDateTime) {
        val aviso = PlanAvisos.deLlamada(clienteId, nombre, llamada, LocalDateTime.now()) ?: return
        ponerAlarma(context, aviso)
        guardar(context, leer(context).filter { it.id != aviso.id } + aviso)
    }

    /** Muestra ya el aviso de una llamada. */
    fun mostrar(context: Context, clienteId: String, nombre: String) =
        notificar(context, PlanAvisos.idLlamada(clienteId), "Toca llamar a $nombre", "En 15 minutos. ${Aviso.ABRIR}", clienteId)

    /** Sonó la alarma. Si el aviso ya no está en la lista, se canceló mientras tanto. */
    @Synchronized
    internal fun salio(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val todos = leer(context)
        val aviso = todos.firstOrNull { it.id == id } ?: return
        val ahora = LocalDateTime.now()
        // Una alarma vieja que se cruzó con un cambio de hora: la nueva sigue puesta.
        if (aviso.fecha.isAfter(ahora.plusMinutes(1))) return
        guardar(context, todos - aviso)
        aviso.cuerpoAl(ahora)?.let { notificar(context, id, aviso.titulo, it, aviso.clienteId) }
    }

    private fun notificar(context: Context, id: String, titulo: String, cuerpo: String, clienteId: String?) {
        crearCanal(context)
        val abrir = Intent(context, MainActivity::class.java).setData(direccion(id))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (clienteId != null) abrir.putExtra("clienteId", clienteId)
        val alTocar = PendingIntent.getActivity(context, 0, abrir, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notificacion = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_stat_gota)
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cuerpo))
            .setContentIntent(alTocar)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, NUMERO, notificacion)
        } catch (e: SecurityException) {
            // El usuario no dio permiso de notificaciones.
        }
    }

    // ---------- Alarmas ----------

    /** Con una dirección distinta por aviso, Android nunca confunde dos avisos. */
    private fun direccion(id: String): Uri = Uri.fromParts("crystalclear", id, null)

    private fun intentDe(context: Context, id: String) =
        Intent(context, ReceptorAvisos::class.java).setData(direccion(id)).putExtra(EXTRA_ID, id)

    private fun ponerAlarma(context: Context, aviso: Aviso) {
        val pendiente = PendingIntent.getBroadcast(
            context, 0, intentDe(context, aviso.id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val millis = aviso.fecha.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendiente)
    }

    private fun cancelarAlarma(context: Context, id: String) {
        val pendiente = PendingIntent.getBroadcast(
            context, 0, intentDe(context, id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pendiente)
        pendiente.cancel()
    }

    // ---------- Lo programado, guardado en el teléfono ----------

    private fun prefs(context: Context) = context.getSharedPreferences("avisos", Context.MODE_PRIVATE)

    private fun leer(context: Context): List<Aviso> = runCatching {
        val a = JSONArray(prefs(context).getString(GUARDADOS, null) ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            fun texto(k: String): String? = if (o.has(k)) o.getString(k) else null
            Aviso(
                id = o.getString("id"), fecha = Fechas.leer(texto("fecha")) ?: return@mapNotNull null,
                titulo = o.getString("titulo"), cuerpo = o.getString("cuerpo"),
                clienteId = texto("clienteId"), llamada = Fechas.leer(texto("llamada")),
            )
        }
    }.getOrDefault(emptyList())

    private fun guardar(context: Context, avisos: List<Aviso>) {
        val a = JSONArray()
        avisos.forEach { v ->
            val o = JSONObject().put("id", v.id).put("fecha", v.fecha.toString()).put("titulo", v.titulo).put("cuerpo", v.cuerpo)
            if (v.clienteId != null) o.put("clienteId", v.clienteId)
            if (v.llamada != null) o.put("llamada", v.llamada.toString())
            a.put(o)
        }
        prefs(context).edit().putString(GUARDADOS, a.toString()).apply()
    }
}

/** Suena una alarma. */
class ReceptorAvisos : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Avisos.salio(context, intent)
}

/** El teléfono se reinició, se actualizó la app o cambió la hora. */
class ReceptorSistema : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED -> Avisos.reprogramar(context)
        }
    }
}
