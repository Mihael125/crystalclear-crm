package com.crystalclear.crm

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.crystalclear.crm.data.Captura
import com.crystalclear.crm.data.Cliente
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Lee capturas inventadas con el lector real de la app. */
class CapturasTest {
    private fun leer(archivo: String): Cliente = runBlocking {
        val inst = InstrumentationRegistry.getInstrumentation()
        val copia = File(inst.targetContext.cacheDir, archivo)
        inst.context.assets.open(archivo).use { de -> copia.outputStream().use { de.copyTo(it) } }
        val lineas = Captura.leer(inst.targetContext, Uri.fromFile(copia))
        println("$archivo: " + lineas.joinToString(" | ") { it.texto })
        Captura.cliente(lineas)
    }
    private fun revisar(archivo: String, nombre: String, telefono: String, correo: String): Cliente {
        val c = leer(archivo)
        assertEquals("$archivo · $nombre · $telefono · $correo", "$archivo · ${c.nombre} · ${c.telefono} · ${c.correo}")
        return c
    }

    @Test fun formulario() {
        val c = revisar("formulario.png", "Roberto Salinas", "(832) 555-0187", "roberto.salinas84@gmail.com")
        assertEquals("12345 Oak Hill Dr", c.direccion); assertEquals("Tomball, TX 77375", c.ciudad)
    }
    @Test fun contacto() { assertEquals("(713) 555-0199", revisar("contacto.png", "María de León", "(281) 555-0142", "mdeleon@yahoo.com").otroTelefono) }
    @Test fun whatsapp() { assertEquals("", revisar("whatsapp.png", "Carmen Ortiz", "(346) 555-0133", "carmen_ortiz@outlook.com").otroTelefono) }
    @Test fun correo() { revisar("correo.png", "Luis Peña", "(832) 555-0144", "luis.pena@crystalmail.net") }
}
