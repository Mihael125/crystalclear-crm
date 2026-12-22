package com.crystalclear.crm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Fechas de las dos apps y "guardar solo lo que cambió" (ios/Pruebas/main.swift). */
class ModelosTest {
    @Test fun fechasDeLasDosApps() {
        listOf(
            "2026-12-22T18:00" to "2026-12-22T18:00", "2026-12-22T18:00:00" to "2026-12-22T18:00", "2026-12-22T18:00:05" to "2026-12-22T18:00:05",
            "2026-12-22T18:00:05.123456789" to "2026-12-22T18:00:05.123456789", "2026-12-22T18:00:05.12" to "2026-12-22T18:00:05.120",
            "2026-03-08T02:30" to "2026-03-08T02:30", "2026-11-01T18:00" to "2026-11-01T18:00",
        ).forEach { (entra, sale) -> assertEquals(entra, sale, Fechas.leer(entra)?.toString()) }
        for (malo in listOf("", "2026-12-22", "2026-02-31T10:00", "2026-12-22T25:00", "2026-13-01T10:00", "2026-12-22T18", "2026-12-22Tab:cd", "T", "hola"))
            assertNull(malo, Fechas.leer(malo))
        assertEquals(LocalDate.of(2026, 12, 22), Fechas.leerDia("2026-12-22"))
        assertEquals(LocalDate.of(2026, 12, 22), Fechas.leerDia("2026-12-22T00:00:00"))
        assertNull(Fechas.leer(null)); assertNull(Fechas.leerDia("")); assertNull(Fechas.leerDia("mañana"))
    }

    private val nube = mapOf(
        "nombre" to "Ana Ruiz", "telefono" to "(832) 555-0187", "estado" to "ESTADO_NUEVO_DE_IPHONE", "notas" to "Agua dura",
        "proximaLlamada" to "2026-12-22T18:00:00", "ultimaLlamada" to "fecha rota", "creadoEn" to "2026-12-01T09:15:30.123456", "fechaInstalacion" to null,
    )

    @Test fun dosTelefonosEditanLoMismo() {
        val leido = Cliente.deNube("c", nube)
        assertEquals("leer y guardar sin tocar no manda nada", emptyMap<String, Any?>(), leido.cambios)
        assertEquals(EstadoCliente.NUEVO, leido.estado); assertNull(leido.ultimaLlamada)
        val telefonoA = leido.copy(notas = "Tiene pozo")
        assertEquals(mapOf("notas" to "Tiene pozo"), telefonoA.cambios)
        val telefonoB = leido.copy(estado = EstadoCliente.VENDIDO, proximaLlamada = null)
        assertEquals(mapOf("estado" to "VENDIDO", "proximaLlamada" to null), telefonoB.cambios)
        val juntos = leido.con(telefonoB.cambios).con(telefonoA.cambios)
        assertEquals(EstadoCliente.VENDIDO, juntos.estado); assertEquals("Tiene pozo", juntos.notas)
        assertEquals("ya guardado no se repite", emptyMap<String, Any?>(), juntos.cambios)
        assertEquals("uno nuevo manda todos los campos", 21, Cliente("n", "Nuevo", "").cambios.size)
    }

    @Test fun compras() {
        val leida = Compra.deNube("k", mapOf("sistemaId" to "sal", "cantidad" to 3L, "clienteId" to null, "fechaLimite" to "2026-12-25", "estado" to "POR_APROBAR", "agregadaPor" to "Ana"))!!
        assertEquals(emptyMap<String, Any?>(), leida.cambios); assertEquals(3, leida.cantidad)
        assertEquals(mapOf("cantidad" to 5), leida.copy(cantidad = 5).cambios)
        assertNull("un estado desconocido no se muestra ni se pisa", Compra.deNube("k", mapOf("estado" to "OTRO")))
        assertNull(Llamada.deNube("l", mapOf("resultado" to "OTRO")))
        assertNotNull(Llamada.deNube("l", mapOf("resultado" to "BUZON", "fecha" to "rota")))
    }

    @Test fun miembros() {
        val ana = Miembro.deNube("ana@x.com", mapOf("nombre" to "Ana", "rol" to "EQUIPO", "activo" to true))
        assertEquals("ana@x.com", ana.correo)
        assertEquals("quitar acceso no toca el rol", mapOf("activo" to false), ana.copy(activo = false).cambios)
        assertEquals("la foto no se sube", emptyMap<String, Any?>(), ana.copy(foto = "/x.jpg").cambios)
        assertEquals("/x.jpg", ana.copy(foto = "/x.jpg").con(mapOf("nombre" to "Ana R")).foto)
        for ((correo, bien) in listOf("ana@gmail.com" to true, "ana @gmail.com" to false, "a/b@c.com" to false, "ana@gmail" to false, "" to false, "ana@gmail.com\n" to false))
            assertEquals(correo, bien, Miembro.correoValido(correo))
    }

    @Test fun tiposInesperadosNoFallan() {
        val c = Cliente.deNube("c", mapOf("nombre" to 5L, "estado" to null, "proximaLlamada" to 12.5, "creadoEn" to true))
        assertEquals("", c.nombre); assertNull(c.proximaLlamada)
        assertEquals(1, Compra.deNube("k", mapOf("estado" to "APROBADA", "cantidad" to "tres"))!!.cantidad)
        assertEquals(Rol.EQUIPO, Miembro.deNube("a@b.c", mapOf("rol" to "JEFE")).rol)
        assertEquals(LocalDateTime.of(2026, 12, 1, 9, 15, 30, 123456000), Cliente.deNube("c", nube).creadoEn)
    }
}
