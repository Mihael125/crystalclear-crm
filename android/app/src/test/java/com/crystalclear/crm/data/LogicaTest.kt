package com.crystalclear.crm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Las mismas pruebas que ios/Pruebas/main.swift: las dos apps tienen que entender lo mismo. */
class LogicaTest {
    // Lunes 21 de diciembre de 2026, 4 p. m.
    private val ahora = LocalDateTime.of(2026, 12, 21, 16, 0)
    private val hoy = ahora.toLocalDate()
    private fun fecha(s: String) = LocalDateTime.parse(s)

    private val catalogo = listOf(
        Sistema("s15", "Suavizador 1.5 cu ft (tanque de sal 15x17)", "sw", "Water softener 1.5 cuft 10% resin brine tank", codigo = "CCW-150-10%", costo = "$521.29"),
        Sistema("s25", "Suavizador 2.5 cu ft (tanque de sal 18x40)", "sw", "Water softener 2.5 cuft 10% resin brine tank", codigo = "CCW-250-10%", costo = "$694.37"),
        Sistema("ro", "Ósmosis inversa IntelliClear RO600 sin tanque", "ww", "IntelliClear RO600 system 600 GPD tankless osmosis", codigo = "SYS-RO600", costo = "$1,209.00"),
        Sistema("sal", "Sal en pellets Southwest Salt 40 lb", "sw", costo = "$6.50", categoria = "Sal"),
    )
    private val gente = listOf(Cliente("m", "María López", ""))
    private val proveedores = listOf(Proveedor("sw", "Safeway"), Proveedor("ww", "Waterworld"))

    // ---------- Cliente rápido ----------

    @Test fun clienteRapido() {
        var c = Organizador.cliente("Roberto Salinas 832 555 0187, vive en Cypress, lo refirió Ana")
        assertEquals("Roberto Salinas", c.nombre); assertEquals("(832) 555-0187", c.telefono)
        assertEquals("Cypress", c.ciudad); assertEquals("Ana", c.referidoPor); assertEquals("Referido", c.origen)
        c = Organizador.cliente("Carlos vive en 12345 Oak Hill Dr, Tomball TX 77375 tel 281-555-1234 quiere osmosis alcalina")
        assertEquals("Carlos", c.nombre); assertEquals("12345 Oak Hill Dr", c.direccion)
        assertEquals("Tomball, TX 77375", c.ciudad); assertEquals("Ósmosis inversa alcalina", c.sistemaInteres)
        c = Organizador.cliente("cliente nuevo se llama maría de león, llegó por facebook, 713 555 0000 maria@correo.com")
        assertEquals("María de León", c.nombre); assertEquals("Facebook", c.origen); assertEquals("maria@correo.com", c.correo)
        c = Organizador.cliente("Juan Carlos Pérez García 346 555 1111 recomendado por Luis Peña")
        assertEquals("Juan Carlos Pérez", c.nombre); assertEquals("Luis Peña", c.referidoPor)
    }

    private fun revisar(texto: String, nombre: String, tel: String = "", dir: String = "", ciudad: String = "") {
        val x = Organizador.cliente(texto)
        assertEquals(texto, listOf(nombre, tel, dir, ciudad), listOf(x.nombre, x.telefono, x.direccion, x.ciudad))
    }

    @Test fun clienteRapidoCasos() {
        revisar("Sr. Roberto Salinas +1 (832) 555-0187", "Roberto Salinas", tel = "(832) 555-0187")
        revisar("Sra. María López 1-832-555-0187 vive en Katy", "María López", tel = "(832) 555-0187", ciudad = "Katy")
        revisar("832 555 0187 Roberto Salinas vive en Cypress", "Roberto Salinas", tel = "(832) 555-0187", ciudad = "Cypress")
        revisar("8325550187, llegó por Facebook, quiere ósmosis", "", tel = "(832) 555-0187")
        revisar("Llamar a Pedro Gómez 281.555.0199 mañana", "Pedro Gómez", tel = "(281) 555-0199")
        revisar("María López llamarla el lunes a las 3", "María López")
        revisar("juan8325550187@gmail.com Juan Pérez", "Juan Pérez")
        revisar("Katy López 832 555 0187", "Katy López", tel = "(832) 555-0187")
        revisar("Katy López 832 555 0187 vive en Houston", "Katy López", tel = "(832) 555-0187", ciudad = "Houston")
        revisar("Roberto Salinas Tomball 832 555 0187", "Roberto Salinas", tel = "(832) 555-0187", ciudad = "Tomball")
        revisar("Ana Ruiz 832 555 0187, 281 555 1234 vive en 100 Main St, Spring TX 77373", "Ana Ruiz", tel = "(832) 555-0187", dir = "100 Main St", ciudad = "Spring, TX 77373")
        revisar("José Ruiz 28000 FM 2978 Rd, Magnolia, TX 77354", "José Ruiz", dir = "28000 FM 2978 Rd", ciudad = "Magnolia, TX 77354")
        revisar("José Ruiz vive en 21500 State Highway 249 Houston", "José Ruiz", dir = "21500 State Highway 249", ciudad = "Houston")
        revisar("José Ruiz vive en 12345 Oak Hill, Tomball TX 77375", "José Ruiz", dir = "12345 Oak Hill", ciudad = "Tomball, TX 77375")
        revisar("José Ruiz vive en 12345 Spring Cypress Rd, quiere suavizador", "José Ruiz", dir = "12345 Spring Cypress Rd")
        revisar("José Ruiz 12345 Oak Hill Dr en The Woodlands, Texas, 77380-1234", "José Ruiz", dir = "12345 Oak Hill Dr", ciudad = "The Woodlands, TX 77380")
        revisar("José Ruiz 500 Main St Apt 4B, Huntsville, TX 77340", "José Ruiz", dir = "500 Main St Apt 4B", ciudad = "Huntsville, TX 77340")
        revisar("José Ruiz dirección 9914 Silver Mist, quiere ósmosis", "José Ruiz", dir = "9914 Silver Mist")
        revisar("Ana quiere 2 filtros para el Dr. Ruiz en Spring", "Ana", ciudad = "Spring")
        revisar("Lupe Vega vive en Cypress TX 77429", "Lupe Vega", ciudad = "Cypress, TX 77429")
        revisar("Hola, soy Marta Díaz, mi número es 832-555-0144", "Marta Díaz", tel = "(832) 555-0144")
        revisar("Ana Ruiz\n832 555 0187\n12345 Oak Hill Dr.\nTomball, TX 77375", "Ana Ruiz", tel = "(832) 555-0187", dir = "12345 Oak Hill Dr", ciudad = "Tomball, TX 77375")
        revisar("", ""); revisar("|", ""); revisar("👍 12345", "")
    }

    /** Lo que cambia entre el motor de Java y el del teléfono: acentos pegados, mayúsculas con acento y espacios que no se parten. */
    @Test fun acentosYEspaciosRaros() {
        revisar("José Ruiz 832\u00A0555\u202F0187", "José Ruiz", tel = "(832) 555-0187")
        revisar("José Ruiz 100 Pálida St, Spring", "José Ruiz", dir = "100 Pálida St", ciudad = "Spring")
        revisar("JOSÉ RUIZ DIRECCIÓN 9914 SILVER MIST", "JOSÉ RUIZ", dir = "9914 SILVER MIST")
        revisar("Jose\u0301 Ruiz 832 555 0187", "José Ruiz", tel = "(832) 555-0187")
        assertEquals("maria nunez", Organizador.normalizar("MARÍA Núñez"))
        assertEquals("Ángel Íñiguez", Organizador.cliente("832 555 0187 Ángel Íñiguez").nombre)
    }

    // ---------- Cuándo llamar ----------

    @Test fun cuandoLlamar() {
        listOf(
            "quiere que le llame, llamarle el martes a las 3" to "2026-12-22T15:00",
            "llamar mañana a las 10 de la mañana" to "2026-12-22T10:00", "llamar hoy a las 6:30 pm" to "2026-12-21T18:30",
            "llamarla el lunes" to "2026-12-28T10:00",
            "llamar mañana a las 8 p. m." to "2026-12-22T20:00", "llamarle el jueves a las 11 a.m." to "2026-12-24T11:00",
            "llamarle el martes en la mañana" to "2026-12-22T10:00", "llamarle el miércoles en la tarde" to "2026-12-23T16:00",
            "mañana llamarle a las 3" to "2026-12-22T15:00", "el viernes hay que llamarlo a las cinco" to "2026-12-25T17:00",
            "llamar hoy a las 8" to "2026-12-21T20:00", "llamarle el jueves a las 6.30" to "2026-12-24T18:30",
            "llamarle pasado mañana 9 am" to "2026-12-23T09:00", "llamarle el viernes a la una y cuarto" to "2026-12-25T13:15",
        ).forEach { (texto, espera) -> assertEquals(texto, fecha(espera), Organizador.fechaLlamada(texto, ahora)) }
        for (texto in listOf("me llamó el martes, vive en Spring", "llamar hoy a las 3", "lo llamé el martes", "vino el martes, llamarle a las 3", ""))
            assertNull(texto, Organizador.fechaLlamada(texto, ahora))
        assertEquals(fecha("2026-12-21T15:00"), Organizador.fechaLlamada("llamar hoy a las 3", fecha("2026-12-21T09:00")))
    }

    // ---------- Compra rápida ----------

    @Test fun compraRapida() {
        var k = OrganizadorCompras.organizar("3 ósmosis sin tanque para María, suavizador de 2.5 para inventario y 10 sal en pellets, para el viernes", catalogo, gente, hoy)
        assertEquals(listOf(3, 1, 10), k.map { it.cantidad }); assertEquals(listOf("ro", "s25", "sal"), k.map { it.sistema?.id })
        assertEquals("m", k.first().cliente?.id); assertEquals(LocalDate.of(2026, 12, 25), k.first().fechaLimite)
        assertTrue(k[1].paraInventario)
        k = OrganizadorCompras.organizar("2 suavizadores de 1.5", catalogo, gente, hoy)
        assertEquals(2, k.first().cantidad); assertEquals("s15", k.first().sistema?.id)
        assertEquals(1209.0, catalogo[2].precio!!, 0.0)
    }

    @Test fun compraRapidaCasos() {
        val codos = catalogo + listOf(
            Sistema("c1", "Kit codo 1\" NPT macho", "sw", codigo = "KV3007"), Sistema("c2", "Kit codo 3/4-1\" socket", "sw", codigo = "KV3007-01"),
            Sistema("bb", "Carcasa Big Blue 20\" gris", "sw", codigo = "HYD-BB"),
            Sistema("cat", "Suavizador con carbón catalítico", "sw", "resin catalytic carbon"),
        )
        fun pedir(texto: String) = OrganizadorCompras.organizar(texto, codos, gente, hoy).map { "${it.cantidad} ${it.sistema?.id ?: "-"} ${it.cliente?.id ?: "-"}" }
        listOf(
            "sal de 40 libras para María" to listOf("1 sal m"),
            "CCW-150-10% para María" to listOf("1 s15 m"),
            "2 KV3007-01 para inventario" to listOf("2 c2 -"),
            "ósmosis y suavizador para María" to listOf("1 ro m", "1 cat m"),
            "suavizador con resina y carbón catalítico" to listOf("1 cat -"),
            "dos docenas de sal" to listOf("24 sal -"),
            "quince sal y siete ósmosis" to listOf("15 sal -", "7 ro -"),
            "Big Blue 20 para María" to listOf("1 bb m"),
            "20 Big Blue" to listOf("20 bb -"),
            "3 sal, para pasado mañana, gracias" to listOf("3 sal -"),
            "sal para María y José" to listOf("1 sal m"),
            "" to emptyList(),
        ).forEach { (texto, espera) -> assertEquals(texto, espera, pedir(texto)) }
        assertEquals(LocalDate.of(2026, 12, 22), OrganizadorCompras.organizar("sal para mañana.", codos, emptyList(), hoy).first().fechaLimite)
        assertEquals(1, OrganizadorCompras.organizar("2 sal", emptyList(), emptyList(), hoy).size)
        val marias = listOf(Cliente("ml", "María López", ""), Cliente("mg", "María García", ""))
        assertEquals("mg", OrganizadorCompras.organizar("sal para María García", codos, marias, hoy).first().cliente?.id)
    }

    @Test fun catalogoInicial() {
        assertEquals(23, Catalogo.sistemas.size); assertEquals(23, Catalogo.sistemas.map { it.id }.toSet().size)
        assertEquals(listOf("ww", "sw"), Catalogo.proveedores.map { it.id })
        assertTrue(Catalogo.sistemas.all { it.precio != null && it.proveedorId in setOf("ww", "sw") })
        // Cada código encuentra su propio sistema.
        Catalogo.sistemas.forEach { assertEquals(it.codigo, it.id, OrganizadorCompras.buscarSistema(it.codigo, Catalogo.sistemas)?.id) }
    }

    // ---------- Lista de compra ----------

    @Test fun listaDeCompra() {
        val g = ListaCompra.armar(
            listOf(Compra("1", "s15", 2, fechaLimite = hoy, estado = EstadoCompra.APROBADA), Compra("2", "sal", 10, fechaLimite = hoy, estado = EstadoCompra.APROBADA),
                Compra("3", "ro", 1, fechaLimite = hoy, estado = EstadoCompra.POR_APROBAR)),
            catalogo, proveedores, gente)
        assertEquals(1, g.size); assertEquals(1107.58, g.first().total, 0.001); assertEquals(0, g.first().sinCosto)
        assertEquals("Pedido CrystalClear para Safeway:\n• 10 × Sal en pellets Southwest Salt 40 lb\n• 2 × Suavizador 1.5 cu ft (tanque de sal 15x17) [CCW-150-10%]", g.first().comoTexto())
    }

    @Test fun listaConCosasEliminadas() {
        val huerfanas = listOf(Compra("1", "sal", 2, "eliminado", hoy, EstadoCompra.APROBADA), Compra("2", "no-existe", 1, null, hoy, EstadoCompra.APROBADA))
        val lista = ListaCompra.armar(huerfanas, catalogo + catalogo, proveedores + proveedores, gente + gente)
        assertEquals(listOf("Safeway", "Sin proveedor"), lista.map { it.proveedor.nombre }.sorted())
        assertEquals(true, lista.first { it.proveedor.id == "sw" }.lineas.first().paraInventario)
        assertEquals(1, lista.first { it.proveedor.id == "" }.sinCosto)
        assertEquals(0, ListaCompra.armar(huerfanas, emptyList(), emptyList(), emptyList()).size)
    }

    // ---------- Seguimiento ----------

    @Test fun seguimiento() {
        assertEquals(fecha("2026-12-23T18:00"), Seguimiento.sugerir(ResultadoLlamada.LO_VA_A_CONSULTAR, ahora)?.fecha)
        assertEquals(fecha("2026-12-22T10:00"), Seguimiento.sugerir(ResultadoLlamada.NO_CONTESTO, ahora)?.fecha)
        assertNull(Seguimiento.sugerir(ResultadoLlamada.VENDIDO, ahora))
    }

    @Test fun dineroConComas() {
        assertEquals("$1,222.54", dinero(1222.54)); assertEquals("$0.00", dinero(0.0)); assertEquals("-$5.50", dinero(-5.5))
    }
}
