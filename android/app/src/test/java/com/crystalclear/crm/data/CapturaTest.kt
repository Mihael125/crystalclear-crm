package com.crystalclear.crm.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Los casos sin imagen de ios/PruebasCaptura/main.swift, y el orden de lectura. */
class CapturaTest {
    private fun renglones(vararg t: String) = t.mapIndexed { i, x -> LineaCaptura(i, x, i / 10.0) }

    @Test fun guionBajoPerdido() {
        val l = renglones("Hola buenas tardes, soy Carmen Ortiz.", "Mi correo es carmen ortiz@outlook.com", "346 555 0133")
        val c = Captura.cliente(l)
        org.junit.Assert.assertEquals("carmen_ortiz@outlook.com", c.correo)
        org.junit.Assert.assertTrue(Captura.correoDudoso(l, c.correo))
    }
    @Test fun correoNormalNoCambia() {
        for (t in listOf("Mi correo es carmen.ortiz@outlook.com", "Carmen Ortiz ortiz@outlook.com", "Email: ortiz@outlook.com", "ortiz@outlook.com")) {
            val l = renglones("Soy Carmen Ortiz.", t)
            val c = Captura.cliente(l)
            org.junit.Assert.assertEquals(if ("carmen.ortiz" in t) "carmen.ortiz@outlook.com" else "ortiz@outlook.com", c.correo)
            org.junit.Assert.assertFalse(t, Captura.correoDudoso(l, c.correo))
        }
    }
    @Test fun palabraDesconocidaSoloAvisa() {
        val l = renglones("Soy Carmen Ortiz.", "azul casa77@outlook.com")
        org.junit.Assert.assertEquals("casa77@outlook.com", Captura.cliente(l).correo)
        org.junit.Assert.assertTrue(Captura.correoDudoso(l, "casa77@outlook.com"))
    }

    private fun l(vararg t: String) = t.mapIndexed { i, x -> LineaCaptura(i, x, y = i / 10.0) }

    @Test fun casosSueltos() {
        assertEquals("José Ruiz", Captura.cliente(l("Nombre", "José", "Apellido", "Ruiz", "Tel", "7135550122")).nombre)
        assertEquals("ana.torres@gmail.com", Captura.cliente(l("Ana Torres", "ana.torres@gmail.con")).correo)
        assertEquals("", Captura.cliente(l("Search", "Messages", "Today", "832 555 0100")).nombre)
        assertEquals("", Captura.cliente(l("Order 12345678901234", "Total $1,234.00")).telefono)
        assertEquals("", Captura.cliente(l("Contact me anytime", "346 555 0133")).nombre)
        assertEquals("", Captura.cliente(emptyList()).nombre)
        assertEquals("Roberto Salinas", Captura.cliente(l("Full name: ROBERTO SALINAS")).nombre)
        assertEquals("(832) 555-0187", Captura.cliente(l("+1\u00A0(832)\u00A0555‑0187")).telefono)
    }

    /** Lo que dicen las cuatro capturas de ios/Pruebas/capturas, con su lugar y tamaño (píxeles de 1170 × 2000), en desorden. */
    private fun imagen(vararg p: Pair<String, Triple<Int, Int, Int>>) =
        Captura.cliente(Captura.ordenar(p.reversed().map { (t, m) -> Pieza(t, m.first / 1170.0, m.second / 2000.0, m.third / 2000.0) }))

    @Test fun formulario() {
        val c = imagen("9:41" to Triple(90, 78, 40), "Lead details" to Triple(60, 205, 50), "Facebook Lead Form" to Triple(60, 284, 34), "Full name" to Triple(60, 421, 30),
            "Roberto Salinas" to Triple(60, 475, 38), "Phone number" to Triple(60, 591, 30), "+1 832-555-0187" to Triple(60, 645, 38), "Email" to Triple(60, 761, 30),
            "roberto.salinas84@gmail.com" to Triple(60, 815, 40), "Street address" to Triple(60, 931, 30), "12345 Oak Hill Dr" to Triple(60, 985, 38),
            "City" to Triple(60, 1101, 30), "Tomball, TX 77375" to Triple(60, 1155, 40))
        assertEquals(listOf("Roberto Salinas", "(832) 555-0187", "roberto.salinas84@gmail.com", "12345 Oak Hill Dr", "Tomball, TX 77375", "Facebook"),
            listOf(c.nombre, c.telefono, c.correo, c.direccion, c.ciudad, c.origen))
    }

    @Test fun contacto() {
        val c = imagen("9:41" to Triple(90, 78, 40), "< Contacts" to Triple(60, 177, 38), "Edit" to Triple(960, 177, 38), "MD" to Triple(500, 412, 90),
            "María de León" to Triple(330, 657, 66), "message" to Triple(90, 813, 36), "call" to Triple(360, 813, 32), "video" to Triple(630, 813, 32), "mail" to Triple(900, 813, 32),
            "mobile" to Triple(60, 974, 32), "(281) 555-0142" to Triple(60, 1029, 46), "home" to Triple(60, 1144, 32), "(713) 555-0199" to Triple(60, 1199, 46),
            "email" to Triple(60, 1314, 32), "mdeleon@yahoo.com" to Triple(60, 1369, 46), "Notes" to Triple(60, 1524, 32))
        assertEquals(listOf("María de León", "(281) 555-0142", "(713) 555-0199", "mdeleon@yahoo.com"), listOf(c.nombre, c.telefono, c.otroTelefono, c.correo))
    }

    @Test fun whatsapp() {
        val c = imagen("9:41" to Triple(90, 78, 40), "+1 (346) 555-0133" to Triple(200, 182, 50), "TODAY" to Triple(480, 350, 26), "Hola buenas tardes, soy Carmen Ortiz." to Triple(75, 477, 44),
            "Vi su anuncio en Facebook, quiero un" to Triple(75, 553, 44), "suavizador para mi casa en Katy." to Triple(75, 629, 44), "Mi correo es carmen_ortiz@outlook.com" to Triple(75, 705, 44),
            "Gracias" to Triple(75, 781, 34), "Claro, mi numero es 346-794-9398" to Triple(330, 967, 40))
        assertEquals(listOf("Carmen Ortiz", "(346) 555-0133", "", "carmen_ortiz@outlook.com", "Katy", "Suavizador"),
            listOf(c.nombre, c.telefono, c.otroTelefono, c.correo, c.ciudad, c.sistemaInteres))
    }

    @Test fun correoDelSitio() {
        val c = imagen("9:41" to Triple(90, 78, 40), "New website request" to Triple(60, 207, 56), "Name:" to Triple(60, 356, 34), "LUIS PEÑA" to Triple(420, 352, 42),
            "Phone:" to Triple(60, 466, 34), "832.555.0144" to Triple(420, 466, 34), "Email:" to Triple(60, 576, 34), "luis.pena@crystalmail.net" to Triple(420, 578, 44),
            "Message:" to Triple(60, 688, 42), "Need a water softener" to Triple(420, 686, 34), "info@crystalclearwatertech.com" to Triple(60, 875, 40))
        assertEquals(listOf("Luis Peña", "(832) 555-0144", "luis.pena@crystalmail.net"), listOf(c.nombre, c.telefono, c.correo))
    }

    @Test fun dosPersonas() {
        val c = Captura.cliente(l("Leads", "Marta Ruiz", "(832) 555-0101", "Pedro Gómez", "(713) 555-0202", "pedro.gomez@gmail.com"))
        assertEquals("Pedro Gómez", c.nombre); assertEquals("(713) 555-0202", c.telefono); assertEquals("(832) 555-0101", c.otroTelefono)
    }

    @Test fun losDatosDelEquipoNoSonDelCliente() {
        val yo = listOf(Miembro("m@x.com", "Mihael Pérez", "m@x.com", Rol.DUENO, telefono = "832 555 0999"))
        val c = Captura.cliente(l("Carmen Ortiz", "Hola, soy Mihael de CrystalClear", "Mi número es 832-555-0999 o m@x.com", "346 555 0133"), yo)
        assertEquals("Carmen Ortiz", c.nombre); assertEquals("(346) 555-0133", c.telefono); assertEquals("", c.correo)
        assertEquals("", Captura.cliente(l("346-794-9398", "info@crystalclearwatertech.com")).run { telefono + correo })
    }

    @Test fun ordenDeLectura() {
        val piezas = listOf(Pieza("Ruiz", 0.5, 0.101, 0.03), Pieza("abajo", 0.1, 0.3, 0.03), Pieza("José", 0.1, 0.105, 0.03))
        assertEquals(listOf("José", "Ruiz", "abajo"), Captura.ordenar(piezas).map { it.texto })
    }

    @Test fun juntarNoPisaLoEscrito() {
        val c = Captura.juntar(
            Cliente("a", "Ana", "(832) 555-0101", notas = "n"),
            Cliente("b", "Otra", "(832) 555-0101", otroTelefono = "(713) 555-0202", correo = "ana@x.com", ciudad = "Katy"))
        assertEquals(listOf("a", "Ana", "(832) 555-0101", "(713) 555-0202", "ana@x.com", "Katy", "n"), listOf(c.id, c.nombre, c.telefono, c.otroTelefono, c.correo, c.ciudad, c.notas))
        assertEquals("(832) 555-0101", Captura.juntar(Cliente("a", "", ""), Cliente("b", "Ana", "(832) 555-0101")).run { telefono + otroTelefono })
    }
}
