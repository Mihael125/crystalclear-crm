import XCTest

/// Toca los botones como lo haría una persona, con datos inventados y sin nube.
final class Flujos: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    private func abrir(_ pantalla: String, _ extra: String = "x") -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments = ["-demo", pantalla, extra]
        app.launch()
        return app
    }
    private func espera(_ e: XCUIElement, _ que: String, _ s: TimeInterval = 10) { XCTAssertTrue(e.waitForExistence(timeout: s), "No apareció: \(que)") }
    private func boton(_ app: XCUIApplication, _ texto: String) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label CONTAINS %@", texto)).firstMatch
    }
    private func texto(_ app: XCUIApplication, _ t: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", t)).firstMatch
    }

    func testClienteNuevoEscrito() {
        let app = abrir("hoy")
        espera(boton(app, "Cliente nuevo"), "Cliente nuevo"); boton(app, "Cliente nuevo").tap()
        let campo = app.textViews.firstMatch.waitForExistence(timeout: 5) ? app.textViews.firstMatch : app.textFields.firstMatch
        campo.tap(); campo.typeText("Pedro Prueba 713 555 0177, vive en Katy")
        boton(app, "Organizar").tap()
        espera(boton(app, "Guardar cliente"), "pantalla de revisar")
        XCTAssertEqual(app.textFields["Teléfono"].value as? String, "(713) 555-0177")
        boton(app, "Guardar cliente").tap()
        app.tabBars.buttons["Clientes"].tap()
        let buscar = app.searchFields.firstMatch
        espera(buscar, "buscador"); buscar.tap(); buscar.typeText("pedro")
        espera(texto(app, "Pedro Prueba"), "el cliente guardado")
    }

    func testRegistrarLlamadaAtrasada() {
        let app = abrir("hoy")
        espera(texto(app, "Hace 2 días"), "la llamada atrasada")
        boton(app, "Registrar llamada: María").tap()
        espera(boton(app, "Lo va a consultar"), "resultados")
        XCTAssertFalse(app.buttons["Guardar"].isEnabled, "Guardar debe esperar un resultado")
        boton(app, "Lo va a consultar").tap()
        espera(boton(app, "Esposa o esposo"), "con quién consulta")
        app.buttons["Guardar"].tap()
        XCTAssertTrue(texto(app, "Hace 2 días").waitForNonExistence(timeout: 8), "Debe salir de Atrasadas")
    }

    func testVendidoAgregaCompra() {
        let app = abrir("registrar")
        espera(app.buttons["Vendido"], "Vendido"); app.buttons["Vendido"].tap()
        app.buttons["Guardar"].tap()
        espera(app.alerts.buttons["Agregar compra"], "aviso de vendido"); app.alerts.buttons["Agregar compra"].tap()
        espera(app.navigationBars["Agregar compra"], "formulario de compra")
    }

    func testMarcarCompradoYRecibido() {
        let app = abrir("lista")
        espera(boton(app, "Marcar como comprado"), "la lista")
        let antes = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Marcar como comprado")).count
        boton(app, "Marcar como comprado").tap()
        sleep(2)
        XCTAssertEqual(app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Marcar como comprado")).count, antes - 1)
        for _ in 0..<3 where !boton(app, "Recibido").isHittable { app.swipeUp() }
        boton(app, "Recibido").tap()
    }

    func testEditarCliente() {
        let app = abrir("cliente")
        espera(app.buttons["Editar"], "Editar"); app.buttons["Editar"].tap()
        let nombre = app.textFields["Nombre"]
        espera(nombre, "campo nombre"); nombre.tap(); nombre.typeText(" Editado")
        app.navigationBars.buttons["Guardar"].tap()
        espera(texto(app, "Editado"), "el nombre nuevo en la ficha")
    }

    func testCambiarPestanasYAbrirCliente() {
        let app = abrir("hoy")
        for p in ["Clientes", "Compras", "Lista", "Más", "Clientes"] { espera(app.tabBars.buttons[p], p); app.tabBars.buttons[p].tap() }
        texto(app, "Guadalupe").tap()
        espera(boton(app, "Registrar llamada"), "la ficha")
    }

    func testFiltrosAparteYMarcarCambio() {
        let app = abrir("filtros")
        espera(texto(app, "Elena Castro"), "cliente al que ya le toca")
        XCTAssertFalse(texto(app, "Rosa Medina").exists, "Quien no tiene recordatorio no debe salir")
        boton(app, "Ya se cambiaron").firstMatch.tap()
        espera(boton(app, "Sí, hoy"), "confirmación")
        boton(app, "Sí, hoy").tap()
        espera(texto(app, "Todos están al día"), "ya no queda nadie pendiente")
    }

    func testArmarPedidoConFotos() {
        let app = abrir("pedido", "vacio")
        espera(boton(app, "Cargar las 17 piezas"), "botón de cargar")
        boton(app, "Cargar las 17 piezas").tap()
        espera(texto(app, "Adaptador blanco"), "piezas cargadas")
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Agregar una de Adaptador")).firstMatch.tap()
        espera(boton(app, "Agregar a la lista"), "barra del pedido")
        boton(app, "Agregar a la lista").tap()
        espera(texto(app, "Agregado a la lista"), "confirmación")
    }

    func testLlenarCarritoHomeDepot() {
        let app = abrir("tiendahd")
        espera(texto(app, "La cantidad ya está puesta"), "cantidad puesta", 20)
        espera(texto(app, "1 de 2"), "primera pieza")
        app.webViews.buttons["Add to Cart"].firstMatch.tap()
        espera(texto(app, "2 de 2"), "pasa sola a la segunda", 12)
        espera(texto(app, "La cantidad ya está puesta"), "segunda cantidad", 20)
        app.webViews.buttons["Add to Cart"].firstMatch.tap()
        espera(texto(app, "Carrito listo"), "carrito listo", 12)
        app.buttons["Ya pagué"].tap()
        espera(boton(app, "Sí, marcar 2 productos"), "confirmación"); boton(app, "Sí, marcar 2 productos").tap()
        XCTAssertTrue(texto(app, "Carrito listo").waitForNonExistence(timeout: 8), "Se cierra y queda comprado")
    }

    func testFotoDeLaPieza() {
        let app = abrir("foto")
        espera(texto(app, "Codo negro de 90"), "lo que vio la IA")
        espera(texto(app, "Escoge la tuya"), "pide escoger la medida")
        let mas = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Agregar una de Codo negro PEX 3/4")).firstMatch
        espera(mas, "la pieza del catálogo"); mas.tap()
        espera(boton(app, "Seguir con el pedido (1 pieza)"), "botón para seguir")
    }

    func testPrepararLlamada() {
        let app = abrir("cliente")
        espera(boton(app, "Preparar llamada"), "el botón en la ficha")
        app.terminate()
        let otra = abrir("pitch")
        espera(texto(otra, "Hola, Roberto"), "la entrada con el nombre puesto")
        boton(otra, "Ver lo que se manda").tap()
        espera(texto(otra, "Lo consulta con su esposa"), "las notas")
    }

    func testEscribirMensaje() {
        let app = abrir("mensaje")
        espera(boton(app, "Cerrar la venta"), "para qué es"); boton(app, "Cerrar la venta").tap()
        boton(app, "Escribir con IA").tap()
        espera(texto(app, "Hola, Roberto, le escribo"), "el mensaje con el nombre puesto")
        espera(boton(app, "WhatsApp"), "por dónde mandarlo")
    }
}
