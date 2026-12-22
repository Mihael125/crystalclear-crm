package com.crystalclear.crm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PlanAvisosTest {
    private val ahora = LocalDateTime.of(2026, 12, 21, 16, 0)
    private val yo = Miembro("yo", "Mihael", "yo@x.com", Rol.DUENO)
    private val luis = Miembro("l", "Luis", "l@x.com", Rol.EQUIPO)
    private fun c(id: String, minutos: Long, estado: EstadoCliente = EstadoCliente.POR_LLAMAR, de: String = "Mihael") =
        Cliente(id, "Ana", "", estado = estado, asignadoA = de, proximaLlamada = ahora.plusMinutes(minutos))
    private fun armar(clientes: List<Cliente>, compras: List<Compra> = emptyList(), quien: Miembro = yo) =
        PlanAvisos.armar(clientes, compras, listOf(Sistema("s", "Sal", "p")), quien, listOf(yo, luis), ahora)

    @Test fun llamadas() {
        val plan = armar(listOf(c("a", 60), c("b", 10), c("c", -5), c("d", 60, EstadoCliente.PERDIDO), c("e", 60, de = "Luis"), c("f", 90, de = "Ya no está")))
        assertEquals(listOf("llamada-b", "llamada-a", "llamada-f"), plan.map { it.id })
        assertEquals(ahora.plusMinutes(10), plan[0].fecha); assertEquals("Es ahora. Toca para abrir su ficha.", plan[0].cuerpo)
        assertEquals(ahora.plusMinutes(45), plan[1].fecha); assertEquals("En 15 minutos. Toca para abrir su ficha.", plan[1].cuerpo)
        assertEquals("Toca llamar a Ana", plan[1].titulo)
    }

    @Test fun comprasPorVencerSoloAlDueno() {
        val dia = LocalDate.of(2026, 12, 25)
        val compras = listOf(Compra("1", "s", 2, null, dia, EstadoCompra.APROBADA), Compra("2", "x", 1, null, dia, EstadoCompra.POR_APROBAR),
            Compra("3", "s", 1, null, dia, EstadoCompra.COMPRADA), Compra("4", "s", 1, null, LocalDate.of(2026, 12, 22), EstadoCompra.APROBADA))
        val plan = armar(emptyList(), compras)
        assertEquals(listOf("compra-2026-12-25"), plan.map { it.id })
        assertEquals(LocalDateTime.of(2026, 12, 24, 9, 0), plan[0].fecha)
        assertEquals("Mañana vencen 2 compras", plan[0].titulo); assertEquals("2 × Sal, 1 × sistema", plan[0].cuerpo)
        assertEquals(emptyList<Aviso>(), armar(emptyList(), compras, luis))
        assertNull("si sale al día siguiente ya no es mañana", plan[0].cuerpoAl(LocalDateTime.of(2026, 12, 25, 8, 0)))
    }

    @Test fun siElAvisoSaleTardeDiceLaVerdad() {
        val a = armar(listOf(c("a", 60))).first() // llamada a las 5 p. m., aviso a las 4:45
        val fin = " Toca para abrir su ficha."
        fun a(minuto: Long) = a.cuerpoAl(ahora.plusMinutes(minuto))
        assertEquals("En 15 minutos.$fin", a(45)); assertEquals("En 5 minutos.$fin", a(55)); assertEquals("En 1 minuto.$fin", a(59))
        assertEquals("Es ahora.$fin", a(60)); assertEquals("Era a las 5:00 p. m.$fin", a(120)); assertNull(a(24 * 60))
    }

    @Test fun avisosQueYaSalieron() {
        assertEquals(setOf("llamada-a", "llamada-b"), PlanAvisos.llamadasVigentes(listOf(c("a", -30), c("b", 15), c("c", 60), c("d", 5, EstadoCliente.INSTALADO)), ahora))
    }
}
