package com.crystalclear.crm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.crystalclear.crm.data.SugerenciaLlamada
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Avisos programados en el mismo teléfono: salen aunque la app esté cerrada y sin internet.
 * Usa alarmas no exactas (pueden llegar con unos minutos de diferencia) para no pedir
 * el permiso de alarmas exactas.
 */
object Avisos {
    private const val CANAL = "llamadas"

    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(CANAL, "Llamadas pendientes", NotificationManager.IMPORTANCE_HIGH)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
    }

    fun programarLlamada(context: Context, clienteId: String, nombre: String, llamada: LocalDateTime) {
        val aviso = llamada.minusMinutes(SugerenciaLlamada.MINUTOS_AVISO_ANTES)
        val millis = aviso.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (millis <= System.currentTimeMillis()) return
        val intent = Intent(context, ReceptorAvisos::class.java)
            .putExtra("clienteId", clienteId)
            .putExtra("nombre", nombre)
        val pendiente = PendingIntent.getBroadcast(
            context, clienteId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendiente)
    }

    fun mostrar(context: Context, clienteId: String, nombre: String) {
        val abrir = PendingIntent.getActivity(
            context, clienteId.hashCode(),
            Intent(context, MainActivity::class.java).putExtra("clienteId", clienteId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notificacion = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_stat_gota)
            .setContentTitle("Toca llamar a $nombre")
            .setContentText("En 15 minutos. Toca para abrir su ficha.")
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(clienteId.hashCode(), notificacion)
        } catch (e: SecurityException) {
            // El usuario no dio permiso de notificaciones.
        }
    }
}

class ReceptorAvisos : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("clienteId") ?: return
        Avisos.mostrar(context, id, intent.getStringExtra("nombre") ?: "un cliente")
    }
}
