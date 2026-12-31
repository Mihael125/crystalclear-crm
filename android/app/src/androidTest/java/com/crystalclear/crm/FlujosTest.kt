package com.crystalclear.crm

import androidx.compose.ui.test.assertCountEquals
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.crystalclear.crm.data.EstadoCliente
import com.crystalclear.crm.data.EstadoCompra
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.theme.CrystalClearTema
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Toca los botones como lo haría una persona, con datos inventados y sin nube. */
@OptIn(ExperimentalTestApi::class)
class FlujosTest {
    @get:Rule val pantalla = createAndroidComposeRule<ComponentActivity>()
    private val repo = Repositorio()

    private fun abrir(inicial: Pantalla) {
        repo.cargarDemo()
        pantalla.setContent { CrystalClearTema { App(repo, inicial = inicial) {} } }
    }
    private fun esperar(texto: String) = pantalla.waitUntilAtLeastOneExists(hasText(texto, substring = true), 8000)
    private fun tocar(texto: String) = pantalla.onAllNodes(hasText(texto, substring = true) and hasClickAction()).onFirst().performClick()

    @Test fun clienteNuevoEscrito() {
        abrir(Pantalla.Hoy)
        esperar("Cliente nuevo"); tocar("Cliente nuevo")
        pantalla.waitUntilAtLeastOneExists(hasSetTextAction(), 8000)
        pantalla.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Pedro Prueba 713 555 0177, vive en Katy")
        tocar("Organizar")
        esperar("Guardar cliente"); tocar("Guardar cliente")
        pantalla.waitUntil(8000) { repo.clientes.any { it.nombre == "Pedro Prueba" } }
        val c = repo.clientes.first { it.nombre == "Pedro Prueba" }
        assertEquals("(713) 555-0177", c.telefono); assertEquals("Katy", c.ciudad)
        assertTrue("La primera llamada queda agendada", c.proximaLlamada != null)
    }

    @Test fun registrarLlamada() {
        abrir(Pantalla.Registrar("2"))
        esperar("Lo va a consultar")
        pantalla.onAllNodes(hasText("Guardar", substring = true) and hasClickAction()).onFirst().assertIsNotEnabled()
        tocar("Lo va a consultar"); esperar("Esposa o esposo")
        tocar("Guardar")
        pantalla.waitUntil(8000) { repo.clientes.first { it.id == "2" }.estado == EstadoCliente.CONSULTANDO }
        assertEquals(1, repo.llamadas.count { it.clienteId == "2" })
    }

    @Test fun vendidoAgregaCompra() {
        abrir(Pantalla.Registrar("1"))
        esperar("Vendido"); tocar("Vendido"); tocar("Guardar")
        esperar("Agregar compra"); tocar("Agregar compra")
        esperar("Cantidad")
        assertEquals(EstadoCliente.VENDIDO, repo.clientes.first { it.id == "1" }.estado)
    }

    @Test fun marcarComprado() {
        abrir(Pantalla.Lista)
        val antes = repo.compras.count { it.estado == EstadoCompra.COMPRADA }
        pantalla.waitUntilAtLeastOneExists(hasContentDescription("Marcar como comprado", substring = true), 8000)
        pantalla.onAllNodesWithContentDescription("Marcar como comprado", substring = true).onFirst().performScrollTo().performClick()
        pantalla.waitUntil(8000) { repo.compras.count { it.estado == EstadoCompra.COMPRADA } == antes + 1 }
    }

    @Test fun avisoNoBorraLaNota() {
        repo.cargarDemo()
        var aviso by mutableStateOf<String?>(null)
        pantalla.setContent { CrystalClearTema { App(repo, aviso, onAbierto = { aviso = null }, inicial = Pantalla.Registrar("1")) {} } }
        pantalla.waitUntilAtLeastOneExists(hasSetTextAction(), 8000)
        pantalla.onAllNodes(hasSetTextAction()).onFirst().performScrollTo().performTextInput("Nota importante")
        pantalla.runOnIdle { aviso = "2" }
        pantalla.waitForIdle()
        esperar("Nota importante")
        tocar("Contestó"); tocar("Guardar")
        esperar("María de León")
        assertEquals(null, aviso)
    }

    @Test fun pestanasYFicha() {
        abrir(Pantalla.Hoy)
        for (p in listOf("Compras", "Lista", "Más", "Clientes")) {
            pantalla.onAllNodes(hasText(p) and hasClickAction()).onFirst().performClick(); pantalla.waitForIdle()
        }
        esperar("Guadalupe"); tocar("Guadalupe")
        esperar("Registrar llamada")
        tocar("Editar"); esperar("Referido por")
    }

    @Test fun filtrosAparteYMarcarCambio() {
        abrir(Pantalla.Filtros)
        esperar("Elena Castro")
        pantalla.onAllNodes(hasText("Rosa Medina", substring = true)).assertCountEquals(0)
        tocar("Ya se cambiaron"); esperar("Sí, hoy"); tocar("Sí, hoy")
        esperar("Todos están al día")
        assertEquals(java.time.LocalDate.now(), repo.clientes.first { it.id == "7" }.ultimoCambioFiltros)
    }

    @Test fun armarPedidoConFotos() {
        abrir(Pantalla.ArmarPedido)
        esperar("Cargar las 17 piezas"); tocar("Cargar las 17 piezas")
        pantalla.waitUntil(8000) { repo.sistemas.count { it.id.startsWith("sh_") } == 17 }
        val s = repo.sistemas.first { it.codigo == "UC594LF" }
        assertEquals("\$7.03", s.costo); assertEquals(10, s.caja); assertTrue(s.foto.length > 1000); assertEquals("sh", s.proveedorId)
        pantalla.waitForIdle(); pantalla.onAllNodes(hasText("Caja de", substring = true) and hasClickAction()).onFirst().performClick()
        esperar("Agregar a la lista"); tocar("Agregar a la lista")
        esperar("Ver la lista"); tocar("Ver la lista")
        pantalla.waitUntil(8000) { repo.compras.any { it.sistemaId.startsWith("sh_") && it.cantidad >= 10 && it.estado == EstadoCompra.APROBADA } }
        esperar("Lista de compra")
    }

    @Test fun llenarCarritoHomeDepot() {
        com.crystalclear.crm.ui.screens.paginaDePrueba = """<meta name=viewport content="width=device-width"><body><a href="/cart">Cart <span></span></a><h2>Pieza</h2>
            <div><div><input type="text" value="1"></div><button id=b onclick="setTimeout(()=>{d.hidden=false;d.textContent='Added to Cart'},300)">Add to Cart</button></div><div role=dialog id=d hidden></div>
            <script>setTimeout(()=>b.click(),4000)</script>"""
        try {
            repo.cargarDemo()
            val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
            repo.importar(ctx.assets.open("catalogo-homedepot.json").bufferedReader().use { it.readText() })
            repo.pedir("hd_301541234", 10); repo.pedir("hd_100344359", 2); repo.pasarPedidoALista()
            pantalla.setContent { CrystalClearTema { App(repo, inicial = Pantalla.Lista) {} } }
            pantalla.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Llenar carrito en Home Depot"))
            pantalla.waitForIdle(); tocar("Llenar carrito en Home Depot")
            pantalla.waitUntilAtLeastOneExists(hasText("La cantidad ya está puesta", substring = true), 20000)
            pantalla.waitUntilAtLeastOneExists(hasText("2 de 2", substring = true), 20000)
            pantalla.waitUntilAtLeastOneExists(hasText("Carrito listo", substring = true), 25000)
            tocar("Ya pagué"); esperar("Sí, marcar"); tocar("Sí, marcar")
            pantalla.waitUntil(8000) { repo.compras.count { it.sistemaId.startsWith("hd_") && it.estado == EstadoCompra.COMPRADA } == 2 }
        } finally { com.crystalclear.crm.ui.screens.paginaDePrueba = null }
    }

    @Test fun catalogosIncluidos() {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        for (c in com.crystalclear.crm.data.CatalogoIncluido.entries) {
            val a = com.crystalclear.crm.data.Importador.leer(ctx.assets.open(c.archivo).bufferedReader().use { it.readText() })!!
            assertEquals(c.cuantas, a.productos.size); assertEquals(c.name, a.proveedor.tienda)
            val m = a.productos.first { it.id == c.muestraId }
            assertEquals(c.muestraCodigo, m.codigo); assertTrue(m.foto.isNotEmpty())
            if (c.name == "AMAZON") for (p in a.productos) assertEquals(p.codigo, com.crystalclear.crm.data.Tienda.asin(p))
            if (c.name == "HOMEDEPOT") for (p in a.productos) assertEquals(p.codigo, com.crystalclear.crm.data.Tienda.numeroHomeDepot(p.enlace))
        }
    }

    @Test fun fotoDeLaPieza() {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        repo.cargarDemo()
        repo.importar(ctx.assets.open("catalogo-homedepot.json").bufferedReader().use { it.readText() })
        var enviado = ""
        com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = { enviado = it; com.crystalclear.crm.ui.screens.respuestaDemo(repo.sistemas) }
        com.crystalclear.crm.ui.screens.fotoDemo = android.util.Base64.decode(repo.sistemas.first { it.id == "hd_305103988" }.foto, 0)
        try {
            pantalla.setContent { CrystalClearTema { App(repo, inicial = Pantalla.ArmarPedido) {} } }
            esperar("Buscar con una foto"); tocar("Buscar con una foto")
            esperar("Codo negro de 90"); esperar("Escoge la tuya")
            val clientes = repo.clientes.flatMap { listOf(it.nombre, it.telefono) }.filter { it.length > 4 }
            assertTrue("No se mandan datos de clientes", clientes.none { it in enviado })
            assertTrue("Va la foto", "inlineData" in enviado)
            pantalla.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst().performScrollToNode(hasContentDescription("Agregar una de Codo negro PEX 3/4", substring = true))
            pantalla.onAllNodes(hasContentDescription("Agregar una de Codo negro PEX 3/4", substring = true)).onFirst().performClick()
            esperar("Seguir con el pedido (1 pieza)"); tocar("Seguir con el pedido")
            esperar("Agregar a la lista")
            assertEquals(1, repo.pedido["hd_305103988"])
        } finally { com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = null; com.crystalclear.crm.ui.screens.fotoDemo = null }
    }

    @Test fun respuestasDeLaIA() {
        val r = com.crystalclear.crm.data.Reconocedor
        val piezas = listOf(com.crystalclear.crm.data.Sistema(id = "a", nombre = "Codo", proveedorId = "p"), com.crystalclear.crm.data.Sistema(id = "b", nombre = "Te", proveedorId = "p"))
        fun dicho(t: String) = org.json.JSONObject().put("candidates", org.json.JSONArray().put(org.json.JSONObject().put("content", org.json.JSONObject().put("parts",
            org.json.JSONArray().put(org.json.JSONObject().put("text", "pensando").put("thought", true)).put(org.json.JSONObject().put("text", t)))))).toString()
        val v = r.leer(dicho("""{"es_pieza":true,"descripcion":"Te","medida":"1 in","busqueda":"tee","numeros":[2,2,99,0,1]}"""), piezas)
        assertEquals(listOf("b", "a"), v.piezas.map { it.id }); assertEquals("1 in", v.medida)
        assertEquals(0, r.leer(dicho("""{"es_pieza":false,"descripcion":"","medida":"","busqueda":"","numeros":[1]}"""), piezas).piezas.size)
        assertTrue(runCatching { r.leer("{}", piezas) }.exceptionOrNull() is com.crystalclear.crm.data.ProblemaIA)
        assertTrue(r.problema(403, "{}").autorizar); assertEquals(false, r.problema(429, "").autorizar)
    }

    @Test fun prepararLlamada() {
        var enviado = ""
        com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = { enviado = it; com.crystalclear.crm.ui.screens.PITCH_DEMO }
        try {
            abrir(Pantalla.Cliente("1"))
            esperar("Preparar llamada"); tocar("Preparar llamada")
            esperar("Hola, Roberto"); esperar("Cierra con")
            assertTrue("Van las notas", "Lo consulta con su esposa" in enviado && "Le gust" in enviado)
            for (dato in listOf("Roberto", "Salinas", "555", "Oak Hill", "Tomball", "Ana")) assertTrue("No se manda $dato", dato !in enviado)
        } finally { com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = null }
    }

    @Test fun prepararLlamadaSinNotas() {
        com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = { error("No debe preguntar sin notas") }
        try {
            abrir(Pantalla.Cliente("3"))
            esperar("Preparar llamada"); tocar("Preparar llamada")
            esperar("todavía no tiene notas")
        } finally { com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = null }
    }

    @Test fun notasSinDatosPersonales() {
        val cl = com.crystalclear.crm.data.Cliente("x", "José de la Garza", "(832) 555-0187", correo = "jose@x.com", direccion = "123 Pine St", ciudad = "Katy", referidoPor = "Lucía Mora")
        val equipo = listOf(com.crystalclear.crm.data.Miembro("m", "Mihael Pérez", "m@x.com", com.crystalclear.crm.data.Rol.DUENO))
        val t = com.crystalclear.crm.data.PitchIA.limpiar(
            "Jose dice que 2499 es caro, paga 3 cuotas. Llamar al 832.555.0187 o 555-0187, jose@x.com. Vive en 45 Old Mill Rd, Katy TX 77449. Lo mandó Lucia. Mihaél le ofreció el 1/4 de enero.", cl, equipo)
        for (dato in listOf("Jose", "832", "0187", "@", "Old Mill", "Katy", "77449", "Lucia", "Miha")) assertTrue("$dato sigue en: $t", dato !in t)
        for (dato in listOf("2499 es caro", "3 cuotas", "1/4 de enero")) assertTrue("$dato se perdió en: $t", dato in t)
    }

    @Test fun escribirMensaje() {
        var enviado = ""
        com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = { enviado = it; com.crystalclear.crm.ui.screens.MENSAJE_DEMO }
        try {
            abrir(Pantalla.Cliente("1"))
            esperar("Escribir mensaje")
            pantalla.onAllNodes(hasText("Escribir mensaje") and hasClickAction()).onFirst().performScrollTo().performClick()
            esperar("Cerrar la venta"); assertEquals("No pregunta hasta tocar el botón", "", enviado)
            tocar("Cerrar la venta"); tocar("Escribir con IA")
            esperar("Hola, Roberto, le escribo"); esperar("WhatsApp")
            assertTrue("Va el motivo", "entre semana" in enviado); assertTrue("Van las notas", "Lo consulta con su esposa" in enviado)
            for (dato in listOf("Roberto", "Salinas", "555", "Oak Hill", "Tomball")) assertTrue("No se manda $dato", dato !in enviado)
        } finally { com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = null }
    }
}
