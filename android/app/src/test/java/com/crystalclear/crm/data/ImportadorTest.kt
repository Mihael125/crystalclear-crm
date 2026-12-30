package com.crystalclear.crm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImportadorTest {
    private fun pieza(codigo: String) = Sistema("sh_$codigo", "Pieza $codigo", "supplyhouse", codigo = codigo, costo = "\$7.03", descripcion = "Une", caja = 10, foto = "abc", enlace = "https://x")
    private val archivo = Importador.Archivo(Proveedor("supplyhouse", "SupplyHouse", tienda = "SUPPLYHOUSE"), listOf(pieza("A"), pieza("B")))

    @Test fun catalogoNuevo() {
        val r = Importador.combinar(archivo, emptyList(), emptyList())
        assertEquals("supplyhouse", r.proveedor?.id); assertEquals(2, r.nuevos); assertEquals(listOf("supplyhouse", "supplyhouse"), r.sistemas.map { it.proveedorId })
    }

    @Test fun noRepiteLoQueYaEstaba() {
        val mio = Sistema.deNube("x9", mapOf("nombre" to "Mi adaptador", "proveedorId" to "sh2", "codigo" to "A", "costo" to "\$5.85"))
        val r = Importador.combinar(archivo, listOf(Proveedor("sh2", "Supply", tienda = "SUPPLYHOUSE")), listOf(mio))
        assertNull(r.proveedor); assertEquals(1, r.nuevos)
        val a = r.sistemas.first { it.id == "x9" }
        assertEquals("Mi adaptador", a.nombre); assertEquals("\$7.03", a.costo)
        assertEquals(setOf("costo", "enlace", "descripcion", "caja", "foto"), a.cambios.keys)
        assertEquals("sh2", r.sistemas.first { it.codigo == "B" }.proveedorId)
    }
}
