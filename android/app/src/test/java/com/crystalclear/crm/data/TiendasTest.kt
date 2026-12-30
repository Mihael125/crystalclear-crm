package com.crystalclear.crm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TiendasTest {
    private val hoy = LocalDate.of(2026, 12, 21)
    private fun c(fecha: String?, meses: Int, ultimo: String? = null, estado: EstadoCliente = EstadoCliente.INSTALADO) =
        Cliente("f", "Elena Castro", "", estado = estado, fechaInstalacion = Fechas.leerDia(fecha), filtrosCadaMeses = meses, ultimoCambioFiltros = Fechas.leerDia(ultimo))
    private fun toca(c: Cliente) = c.proximoCambioFiltros?.toString()

    @Test fun cuandoTocanLosFiltros() {
        assertEquals("2026-12-25", toca(c("2026-06-25", 6)))
        assertEquals("2027-01-15", toca(c("2026-01-10", 6, "2026-07-15")))
        assertEquals("2027-02-28", toca(c("2026-08-31", 6)))
        assertNull(toca(c("2026-06-25", 0))); assertNull(toca(c("2026-06-25", 6, estado = EstadoCliente.COTIZADO)))
        assertTrue(c("2026-06-28", 6).tocanFiltros(hoy)); assertFalse(c("2026-06-29", 6).tocanFiltros(hoy)); assertTrue(c(null, 6).tocanFiltros(hoy))
    }

    @Test fun losClientesDeAntesSiguenIgual() {
        val viejo = Cliente.deNube("a", mapOf("nombre" to "Vieja", "estado" to "INSTALADO"))
        assertFalse(viejo.llevaFiltros)
        assertEquals(setOf("filtrosCadaMeses"), viejo.copy(filtrosCadaMeses = 6).cambios.keys)
    }

    @Test fun avisoDeFiltros() {
        val yo = Miembro("yo", "Mihael", "yo@x.com", Rol.DUENO)
        val luis = Miembro("l", "Luis", "l@x.com", Rol.EQUIPO)
        fun plan(c: Cliente, ahora: LocalDateTime) = PlanAvisos.armar(listOf(c), emptyList(), emptyList(), yo, listOf(yo, luis), ahora)
        val ahora = hoy.atTime(16, 0)
        val a = plan(c("2026-07-20", 6), ahora).single()
        assertEquals("filtro-f", a.id); assertEquals(LocalDateTime.of(2027, 1, 13, 9, 0), a.fecha)
        assertEquals("Cambio de filtros: Elena Castro", a.titulo); assertEquals("Fecha del cambio: 20 de enero. Toca para abrir su ficha.", a.cuerpo)
        assertEquals("sirve aunque salga otro día", a.cuerpo, a.cuerpoAl(LocalDateTime.of(2027, 1, 15, 8, 0)))
        assertEquals(LocalDateTime.of(2026, 12, 25, 9, 0), plan(c("2026-06-25", 6), ahora).single().fecha)
        assertEquals(0, plan(c("2026-06-01", 6), ahora).size); assertEquals(0, plan(c("2026-07-20", 6).copy(asignadoA = "Luis"), ahora).size)
        assertEquals(setOf("filtro-f"), PlanAvisos.llamadasVigentes(listOf(c("2026-06-25", 6)), ahora)); assertEquals(emptySet<String>(), PlanAvisos.llamadasVigentes(listOf(c("2026-07-20", 6)), ahora))
    }

    @Test fun codigoDelEnlace() {
        for (e in listOf("https://www.amazon.com/Filtro-Algo/dp/B0ABCD1234/ref=sr_1_1?th=1", "https://www.amazon.com/gp/product/B0ABCD1234?psc=1", "https://www.amazon.com/gp/aw/d/b0abcd1234"))
            assertEquals("B0ABCD1234", Tienda.asinDeEnlace(e))
        assertNull(Tienda.asinDeEnlace("https://www.amazon.com/s?k=filtro"))
        assertEquals("https://a.co/d/abc123", Tienda.soloEnlace("Mira esto https://a.co/d/abc123 está bueno")); assertTrue(Tienda.esEnlaceCorto("https://a.co/d/abc123"))
        assertEquals("https://www.amazon.com/dp/B0ABCD1234", Tienda.resolver("https://www.amazon.com/Filtro/dp/B0ABCD1234/ref=x?y=1"))
    }

    private fun linea(s: Sistema, n: Int) = LineaLista(s, n, emptyList(), true, hoy, emptyList())

    @Test fun carritos() {
        val g = GrupoProveedor(Proveedor("am", "Amazon", tienda = "AMAZON"), listOf(
            linea(Sistema("1", "A", "am", enlace = "https://www.amazon.com/dp/B0ABCD1234"), 2), linea(Sistema("2", "B", "am", codigo = "b0zzzz9999"), 1),
            linea(Sistema("3", "Mismo que A", "am", codigo = "B0ABCD1234"), 3), linea(Sistema("4", "Sin enlace", "am", codigo = "PXE050"), 1)))
        assertEquals(Tienda.AMAZON, Tienda.de(g.proveedor))
        assertEquals("https://www.amazon.com/gp/aws/cart/add.html?ASIN.1=B0ABCD1234&Quantity.1=5&ASIN.2=B0ZZZZ9999&Quantity.2=1", Tienda.carritoAmazon(g))
        assertEquals(listOf("Sin enlace"), Tienda.AMAZON.faltantes(g).map { it.sistema.nombre })
        val s = GrupoProveedor(Proveedor("sh", "S"), listOf(linea(Sistema("1", "A", "sh", codigo = " PXE050 "), 4), linea(Sistema("2", "B", "sh", codigo = "Q-1"), 1), linea(Sistema("3", "C", "sh"), 1)))
        assertEquals("PXE050, 4\nQ-1, 1", Tienda.listaSupplyHouse(s)); assertNull(Tienda.de(s.proveedor))
    }

    @Test fun homeDepot() {
        assertEquals("301541234", Tienda.numeroHomeDepot("https://www.homedepot.com/p/Apollo-1-in-x-10-ft-White-PEX-B-Pipe-APPW101/301541234"))
        assertEquals("301541234", Tienda.numeroHomeDepot("https://www.homedepot.com/p/301541234?x=1"))
        assertEquals(null, Tienda.numeroHomeDepot("https://www.homedepot.com/cart"))
    }

    @Test fun catalogosIncluidos() {
        for (c in CatalogoIncluido.entries) {
            val a = Importador.leer(java.io.File("src/main/assets/" + c.archivo).readText())!!
            assertEquals(c.cuantas, a.productos.size); assertEquals(c.name, a.proveedor.tienda)
            val m = a.productos.first { it.id == c.muestraId }
            assertEquals(c.muestraCodigo, m.codigo); assertEquals(true, m.foto.isNotEmpty())
            if (c == CatalogoIncluido.HOMEDEPOT) for (p in a.productos) assertEquals(p.codigo, Tienda.numeroHomeDepot(p.enlace))
        }
    }
}
