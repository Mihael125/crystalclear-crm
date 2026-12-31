import Foundation
// Pruebas de la lógica (sin iPhone): swiftc Datos/{Fechas,Modelos,Logica}.swift Pruebas/main.swift
var fallas = 0
func igual<T: Equatable>(_ a: T, _ b: T, _ que: String) {
    if a == b { print("  ok  \(que)") } else { fallas += 1; print("FALLA \(que): salió «\(a)», esperaba «\(b)»") }
}
// Lunes 21 de diciembre de 2026, 4 p. m.
let ahora = Fechas.leer("2026-12-21T16:00")!

var c = Organizador.cliente("Roberto Salinas 832 555 0187, vive en Cypress, lo refirió Ana")
igual(c.nombre, "Roberto Salinas", "nombre"); igual(c.telefono, "(832) 555-0187", "teléfono")
igual(c.ciudad, "Cypress", "ciudad"); igual(c.referidoPor, "Ana", "referido"); igual(c.origen, "Referido", "origen referido")
c = Organizador.cliente("Carlos vive en 12345 Oak Hill Dr, Tomball TX 77375 tel 281-555-1234 quiere osmosis alcalina")
igual(c.nombre, "Carlos", "nombre se detiene en vive"); igual(c.direccion, "12345 Oak Hill Dr", "dirección")
igual(c.ciudad, "Tomball, TX 77375", "ciudad y código postal"); igual(c.sistemaInteres, "Ósmosis inversa alcalina", "interés")
c = Organizador.cliente("cliente nuevo se llama maría de león, llegó por facebook, 713 555 0000 maria@correo.com")
igual(c.nombre, "María de león".replacingOccurrences(of: "león", with: "León"), "nombre dictado en minúsculas")
igual(c.origen, "Facebook", "origen"); igual(c.correo, "maria@correo.com", "correo")
c = Organizador.cliente("Juan Carlos Pérez García 346 555 1111 recomendado por Luis Peña")
igual(c.nombre, "Juan Carlos Pérez", "nombre largo"); igual(c.referidoPor, "Luis Peña", "recomendado por")

igual(Organizador.fechaLlamada("quiere que le llame, llamarle el martes a las 3", ahora: ahora), Fechas.leer("2026-12-22T15:00"), "martes a las 3")
igual(Organizador.fechaLlamada("llamar mañana a las 10 de la mañana", ahora: ahora), Fechas.leer("2026-12-22T10:00"), "mañana 10")
igual(Organizador.fechaLlamada("llamar hoy a las 6:30 pm", ahora: ahora), Fechas.leer("2026-12-21T18:30"), "hoy 6:30 pm")
igual(Organizador.fechaLlamada("llamarla el lunes", ahora: ahora), Fechas.leer("2026-12-28T10:00"), "próximo lunes")
igual(Organizador.fechaLlamada("me llamó el martes, vive en Spring", ahora: ahora), nil, "llamada pasada no agenda")

let catalogo = [
    Sistema(id: "s15", nombre: "Suavizador 1.5 cu ft (tanque de sal 15x17)", proveedorId: "sw", modelo: "Water softener 1.5 cuft 10% resin brine tank", codigo: "CCW-150-10%", costo: "$521.29"),
    Sistema(id: "s25", nombre: "Suavizador 2.5 cu ft (tanque de sal 18x40)", proveedorId: "sw", modelo: "Water softener 2.5 cuft 10% resin brine tank", codigo: "CCW-250-10%", costo: "$694.37"),
    Sistema(id: "ro", nombre: "Ósmosis inversa IntelliClear RO600 sin tanque", proveedorId: "ww", modelo: "IntelliClear RO600 system 600 GPD tankless osmosis", codigo: "SYS-RO600", costo: "$1,209.00"),
    Sistema(id: "sal", nombre: "Sal en pellets Southwest Salt 40 lb", proveedorId: "sw", costo: "$6.50", categoria: "Sal"),
]
let gente = [Cliente(id: "m", nombre: "María López", telefono: "")]
var k = Organizador.compras("3 ósmosis sin tanque para María, suavizador de 2.5 para inventario y 10 sal en pellets, para el viernes", catalogo: catalogo, clientes: gente, hoy: ahora)
igual(k.map(\.cantidad), [3, 1, 10], "cantidades"); igual(k.map { $0.sistema?.id ?? "-" }, ["ro", "s25", "sal"], "sistemas y tamaño")
igual(k.first?.cliente?.id, "m", "para María"); igual(k.first.map { Fechas.textoDia($0.fechaLimite) }, "2026-12-25", "para el viernes")
k = Organizador.compras("2 suavizadores de 1.5", catalogo: catalogo, clientes: gente, hoy: ahora)
igual(k.first?.cantidad, 2, "dos de 1.5"); igual(k.first?.sistema?.id, "s15", "tamaño 1.5")
igual(catalogo[2].precio, 1209.0, "precio con coma")

let prov = [Proveedor(id: "sw", nombre: "Safeway"), Proveedor(id: "ww", nombre: "Waterworld")]
let g = ListaCompra.armar(compras: [Compra(id: "1", sistemaId: "s15", cantidad: 2, fechaLimite: ahora, estado: .APROBADA), Compra(id: "2", sistemaId: "sal", cantidad: 10, fechaLimite: ahora, estado: .APROBADA),
                                    Compra(id: "3", sistemaId: "ro", cantidad: 1, fechaLimite: ahora, estado: .POR_APROBAR)], sistemas: catalogo, proveedores: prov, clientes: gente)
igual(g.count, 1, "solo lo aprobado"); igual((g.first.map { ($0.total * 100).rounded() }), 110758, "total del proveedor")

igual(Seguimiento.sugerir(.LO_VA_A_CONSULTAR, ahora: ahora)?.fecha, Fechas.leer("2026-12-23T18:00"), "consultar: 2 días hábiles, 6 p. m.")
igual(Seguimiento.sugerir(.NO_CONTESTO, ahora: ahora)?.fecha, Fechas.leer("2026-12-22T10:00"), "no contestó: otra hora")

// MARK: Fechas de Android y cambio de horario
var houston = Calendar(identifier: .gregorian)
houston.timeZone = TimeZone(identifier: "America/Chicago")!
func ida(_ t: String) -> String? { Fechas.interpretar(t, en: houston).map { Fechas.escribir($0, en: houston) } }
igual(ida("2026-12-22T18:00"), "2026-12-22T18:00:00", "Android sin segundos"); igual(ida("2026-12-22T18:00:05"), "2026-12-22T18:00:05", "con segundos")
igual(ida("2026-12-22T18:00:05.123456789"), "2026-12-22T18:00:05", "con fracción"); igual(ida("2026-12-22T18:00:05.12"), "2026-12-22T18:00:05", "fracción corta")
igual(ida("2026-03-08T02:30").map { String($0.prefix(10)) }, "2026-03-08", "hora que no existe por el cambio de horario")
igual(ida("2026-11-01T18:00"), "2026-11-01T18:00:00", "día de 25 horas")
for malo in ["", "2026-12-22", "2026-02-31T10:00", "2026-12-22T25:00", "2026-13-01T10:00", "2026-12-22T18", "2026-12-22Tab:cd", "T", "hola"] { igual(ida(malo), nil, "fecha mala «\(malo)»") }
igual(Fechas.leerDia("2026-12-22").map(Fechas.textoDia), "2026-12-22", "solo fecha")
igual(Fechas.leer(nil), nil, "sin fecha")

// MARK: Dos teléfonos editan lo mismo
let nube: [String: Any] = ["nombre": "Ana Ruiz", "telefono": "(832) 555-0187", "estado": "ESTADO_NUEVO_DE_ANDROID", "notas": "Agua dura",
                           "proximaLlamada": "2026-12-22T18:00", "creadoEn": "2026-12-01T09:15:30.123456", "fechaInstalacion": NSNull()]
let leido = Cliente(id: "c", datos: nube)
igual(leido.cambios, [:], "leer y guardar sin tocar no manda nada")
var telefonoA = leido
telefonoA.notas = "Tiene pozo"
igual(telefonoA.cambios, ["notas": .texto("Tiene pozo")], "solo se manda lo que cambió")
var telefonoB = leido
telefonoB.estado = .VENDIDO; telefonoB.proximaLlamada = nil
igual(telefonoB.cambios, ["estado": .texto("VENDIDO"), "proximaLlamada": .nulo], "quitar la llamada manda nulo")
let juntos = leido.con(telefonoB.cambios).con(telefonoA.cambios)
igual(juntos.estado, .VENDIDO, "queda lo de un teléfono"); igual(juntos.notas, "Tiene pozo", "y lo del otro"); igual(juntos.cambios, [:], "ya guardado no se repite")
igual(Cliente(id: "n", nombre: "Nuevo", telefono: "").cambios.count, 21, "uno nuevo manda todos los campos")
var compraLeida = Compra(id: "k", datos: ["sistemaId": "sal", "cantidad": 3, "clienteId": NSNull(), "fechaLimite": "2026-12-25", "estado": "POR_APROBAR", "agregadaPor": "Ana"])
igual(compraLeida.cambios, [:], "compra sin cambios"); igual(compraLeida.cantidad, 3, "cantidad de la nube")
compraLeida.cantidad = 5
igual(compraLeida.cambios, ["cantidad": .entero(5)], "cambiar la cantidad no toca la aprobación")
var apagado = Miembro(id: "ana@x.com", datos: ["nombre": "Ana", "rol": "EQUIPO", "activo": true])
apagado.activo = false
igual(apagado.cambios, ["activo": .logico(false)], "quitar acceso no toca el rol")
for (correo, bien) in [("ana@gmail.com", true), ("ana @gmail.com", false), ("a/b@c.com", false), ("ana@gmail", false), ("", false)] { igual(Miembro.correoValido(correo), bien, "correo «\(correo)»") }

// MARK: Cliente rápido
func revisar(_ texto: String, _ nombre: String, tel: String = "", dir: String = "", ciudad: String = "") {
    let x = Organizador.cliente(texto)
    igual([x.nombre, x.telefono, x.direccion, x.ciudad], [nombre, tel, dir, ciudad], texto)
}
revisar("Sr. Roberto Salinas +1 (832) 555-0187", "Roberto Salinas", tel: "(832) 555-0187")
revisar("Sra. María López 1-832-555-0187 vive en Katy", "María López", tel: "(832) 555-0187", ciudad: "Katy")
revisar("832 555 0187 Roberto Salinas vive en Cypress", "Roberto Salinas", tel: "(832) 555-0187", ciudad: "Cypress")
revisar("8325550187, llegó por Facebook, quiere ósmosis", "", tel: "(832) 555-0187")
revisar("Llamar a Pedro Gómez 281.555.0199 mañana", "Pedro Gómez", tel: "(281) 555-0199")
revisar("María López llamarla el lunes a las 3", "María López")
revisar("juan8325550187@gmail.com Juan Pérez", "Juan Pérez")
revisar("Katy López 832 555 0187", "Katy López", tel: "(832) 555-0187")
revisar("Katy López 832 555 0187 vive en Houston", "Katy López", tel: "(832) 555-0187", ciudad: "Houston")
revisar("Roberto Salinas Tomball 832 555 0187", "Roberto Salinas", tel: "(832) 555-0187", ciudad: "Tomball")
revisar("Ana Ruiz 832 555 0187, 281 555 1234 vive en 100 Main St, Spring TX 77373", "Ana Ruiz", tel: "(832) 555-0187", dir: "100 Main St", ciudad: "Spring, TX 77373")
revisar("José Ruiz 28000 FM 2978 Rd, Magnolia, TX 77354", "José Ruiz", dir: "28000 FM 2978 Rd", ciudad: "Magnolia, TX 77354")
revisar("José Ruiz vive en 21500 State Highway 249 Houston", "José Ruiz", dir: "21500 State Highway 249", ciudad: "Houston")
revisar("José Ruiz vive en 12345 Oak Hill, Tomball TX 77375", "José Ruiz", dir: "12345 Oak Hill", ciudad: "Tomball, TX 77375")
revisar("José Ruiz vive en 12345 Spring Cypress Rd, quiere suavizador", "José Ruiz", dir: "12345 Spring Cypress Rd")
revisar("José Ruiz 12345 Oak Hill Dr en The Woodlands, Texas, 77380-1234", "José Ruiz", dir: "12345 Oak Hill Dr", ciudad: "The Woodlands, TX 77380")
revisar("José Ruiz 500 Main St Apt 4B, Huntsville, TX 77340", "José Ruiz", dir: "500 Main St Apt 4B", ciudad: "Huntsville, TX 77340")
revisar("José Ruiz dirección 9914 Silver Mist, quiere ósmosis", "José Ruiz", dir: "9914 Silver Mist")
revisar("Ana quiere 2 filtros para el Dr. Ruiz en Spring", "Ana", ciudad: "Spring")
revisar("Lupe Vega vive en Cypress TX 77429", "Lupe Vega", ciudad: "Cypress, TX 77429")
revisar("Hola, soy Marta Díaz, mi número es 832-555-0144", "Marta Díaz", tel: "(832) 555-0144")
revisar("Ana Ruiz\n832 555 0187\n12345 Oak Hill Dr.\nTomball, TX 77375", "Ana Ruiz", tel: "(832) 555-0187", dir: "12345 Oak Hill Dr", ciudad: "Tomball, TX 77375")
revisar("", ""); revisar("|", ""); revisar("👍 12345", "")

// MARK: Cuándo llamar
for (texto, espera) in [
    ("llamar mañana a las 8 p. m.", "2026-12-22T20:00"), ("llamarle el jueves a las 11 a.m.", "2026-12-24T11:00"),
    ("llamarle el martes en la mañana", "2026-12-22T10:00"), ("llamarle el miércoles en la tarde", "2026-12-23T16:00"),
    ("mañana llamarle a las 3", "2026-12-22T15:00"), ("el viernes hay que llamarlo a las cinco", "2026-12-25T17:00"),
    ("llamar hoy a las 8", "2026-12-21T20:00"), ("llamarle el jueves a las 6.30", "2026-12-24T18:30"),
    ("llamarle pasado mañana 9 am", "2026-12-23T09:00"), ("llamarle el viernes a la una y cuarto", "2026-12-25T13:15"),
] { igual(Organizador.fechaLlamada(texto, ahora: ahora), Fechas.leer(espera), texto) }
for texto in ["llamar hoy a las 3", "lo llamé el martes", "vino el martes, llamarle a las 3", ""] { igual(Organizador.fechaLlamada(texto, ahora: ahora), nil, "sin fecha: \(texto)") }
let nueveAM = Fechas.leer("2026-12-21T09:00")!
igual(Organizador.fechaLlamada("llamar hoy a las 3", ahora: nueveAM), Fechas.leer("2026-12-21T15:00"), "hoy a las 3")

// MARK: Compra rápida
let codos = catalogo + [Sistema(id: "c1", nombre: "Kit codo 1\" NPT macho", proveedorId: "sw", codigo: "KV3007"), Sistema(id: "c2", nombre: "Kit codo 3/4-1\" socket", proveedorId: "sw", codigo: "KV3007-01"),
                        Sistema(id: "bb", nombre: "Carcasa Big Blue 20\" gris", proveedorId: "sw", codigo: "HYD-BB"), Sistema(id: "cat", nombre: "Suavizador con carbón catalítico", proveedorId: "sw", modelo: "resin catalytic carbon")]
func pedir(_ texto: String) -> [String] { Organizador.compras(texto, catalogo: codos, clientes: gente, hoy: ahora).map { "\($0.cantidad) \($0.sistema?.id ?? "-") \($0.cliente?.id ?? "-")" } }
igual(pedir("sal de 40 libras para María"), ["1 sal m"], "40 libras no son 40 sacos")
igual(pedir("CCW-150-10% para María"), ["1 s15 m"], "el número del código no es la cantidad")
igual(pedir("2 KV3007-01 para inventario"), ["2 c2 -"], "gana el código más largo")
igual(pedir("ósmosis y suavizador para María"), ["1 ro m", "1 cat m"], "lista separada por y, sin números")
igual(pedir("suavizador con resina y carbón catalítico"), ["1 cat -"], "un producto con y no se parte")
igual(pedir("dos docenas de sal"), ["24 sal -"], "docenas"); igual(pedir("quince sal y siete ósmosis"), ["15 sal -", "7 ro -"], "números en palabras")
igual(pedir("Big Blue 20 para María"), ["1 bb m"], "20 es del nombre"); igual(pedir("20 Big Blue"), ["20 bb -"], "20 es la cantidad")
igual(pedir("3 sal, para pasado mañana, gracias"), ["3 sal -"], "la fecha no es otra compra")
igual(pedir("sal para María y José"), ["1 sal m"], "dos personas no son dos compras"); igual(pedir(""), [], "nada")
igual(Organizador.compras("sal para mañana.", catalogo: codos, clientes: [], hoy: ahora).first.map { Fechas.textoDia($0.fechaLimite) }, "2026-12-22", "mañana con punto")
igual(Organizador.compras("2 sal", catalogo: [], clientes: [], hoy: ahora).count, 1, "catálogo vacío no falla")
let variasMarias = [Cliente(id: "ml", nombre: "María López", telefono: ""), Cliente(id: "mg", nombre: "María García", telefono: "")]
igual(Organizador.compras("sal para María García", catalogo: codos, clientes: variasMarias, hoy: ahora).first?.cliente?.id, "mg", "la María correcta")

// MARK: Lista con cosas eliminadas
let huerfanas = [Compra(id: "1", sistemaId: "sal", cantidad: 2, clienteId: "eliminado", fechaLimite: ahora, estado: .APROBADA),
                 Compra(id: "2", sistemaId: "no-existe", cantidad: 1, fechaLimite: ahora, estado: .APROBADA)]
let lista = ListaCompra.armar(compras: huerfanas, sistemas: catalogo + catalogo, proveedores: prov + prov, clientes: gente + gente)
igual(lista.map(\.proveedor.nombre).sorted(), ["Safeway", "Sin proveedor"], "lo aprobado no desaparece, y los ids repetidos no fallan")
igual(lista.first { $0.proveedor.id == "sw" }?.lineas.first?.paraInventario, true, "la compra de un cliente eliminado queda para inventario")
igual(ListaCompra.armar(compras: huerfanas, sistemas: [], proveedores: [], clientes: []).count, 0, "primer arranque vacío")

// MARK: Cambio de filtros
func instalado(_ fecha: String?, _ meses: Int, ultimo: String? = nil, estado: EstadoCliente = .INSTALADO) -> Cliente {
    Cliente(id: "f", nombre: "Elena Castro", telefono: "", estado: estado, fechaInstalacion: Fechas.leerDia(fecha), filtrosCadaMeses: meses, ultimoCambioFiltros: Fechas.leerDia(ultimo))
}
func toca(_ c: Cliente) -> String? { c.proximoCambioFiltros.map { Fechas.textoDia($0) } }
igual(toca(instalado("2026-06-25", 6)), "2026-12-25", "6 meses desde la instalación")
igual(toca(instalado("2026-01-10", 6, ultimo: "2026-07-15")), "2027-01-15", "cuenta desde el último cambio")
igual(toca(instalado("2026-08-31", 6)), "2027-02-28", "fin de mes")
igual(toca(instalado("2026-06-25", 0)), nil, "sin recordatorio no toca")
igual(toca(instalado("2026-06-25", 6, estado: .COTIZADO)), nil, "solo clientes instalados")
igual(instalado("2026-06-28", 6).tocanFiltros(ahora), true, "avisa 7 días antes"); igual(instalado("2026-06-29", 6).tocanFiltros(ahora), false, "8 días antes todavía no")
igual(instalado(nil, 6).tocanFiltros(ahora), true, "sin fecha se muestra para completarla")
var antes = Cliente(id: "a", datos: ["nombre": "Vieja", "estado": "INSTALADO"])
igual(antes.llevaFiltros, false, "los clientes de antes no reciben recordatorio")
antes.filtrosCadaMeses = 6; igual(antes.cambios.keys.sorted(), ["filtrosCadaMeses"], "solo se guarda lo que cambió")

// MARK: Tiendas
for (e, a) in [("https://www.amazon.com/Filtro-Algo/dp/B0ABCD1234/ref=sr_1_1?th=1", "B0ABCD1234"), ("https://www.amazon.com/gp/product/B0ABCD1234?psc=1", "B0ABCD1234"),
               ("https://www.amazon.com/gp/aw/d/b0abcd1234", "B0ABCD1234")] { igual(Tienda.asin(enlace: e), a, "enlace \(e.suffix(18))") }
igual(Tienda.asin(enlace: "https://www.amazon.com/s?k=filtro"), nil, "una búsqueda no es un producto")
igual(Tienda.soloEnlace("Mira esto https://a.co/d/abc123 está bueno"), "https://a.co/d/abc123", "enlace dentro de un texto")
igual(Tienda.esEnlaceCorto("https://a.co/d/abc123"), true, "enlace corto")
func linea(_ s: Sistema, _ n: Int) -> LineaLista { LineaLista(sistema: s, cantidad: n, clientes: [], paraInventario: true, fechaLimite: ahora, compras: []) }
let carrito = GrupoProveedor(proveedor: Proveedor(id: "am", nombre: "Amazon", tienda: "AMAZON"), lineas: [
    linea(Sistema(id: "1", nombre: "A", proveedorId: "am", enlace: "https://www.amazon.com/dp/B0ABCD1234"), 2), linea(Sistema(id: "2", nombre: "B", proveedorId: "am", codigo: "b0zzzz9999"), 1),
    linea(Sistema(id: "3", nombre: "Mismo que A", proveedorId: "am", codigo: "B0ABCD1234"), 3), linea(Sistema(id: "4", nombre: "Sin enlace", proveedorId: "am", codigo: "PXE050"), 1)])
igual(Tienda.carritoAmazon(carrito)?.absoluteString, "https://www.amazon.com/gp/aws/cart/add.html?ASIN.1=B0ABCD1234&Quantity.1=5&ASIN.2=B0ZZZZ9999&Quantity.2=1", "carrito de Amazon")
igual(Tienda.AMAZON.faltantes(carrito).map(\.sistema.nombre), ["Sin enlace"], "dice cuál no va")
igual(Tienda.listaSupplyHouse(GrupoProveedor(proveedor: Proveedor(id: "sh", nombre: "S"), lineas: [linea(Sistema(id: "1", nombre: "A", proveedorId: "sh", codigo: " PXE050 "), 4), linea(Sistema(id: "2", nombre: "B", proveedorId: "sh", codigo: "Q-1"), 1), linea(Sistema(id: "3", nombre: "C", proveedorId: "sh"), 1)])), "PXE050, 4\nQ-1, 1", "lista de SupplyHouse")

for (e, n) in [("https://www.homedepot.com/p/Apollo-1-in-x-10-ft-White-PEX-B-Pipe-APPW101/301541234", "301541234"), ("https://www.homedepot.com/p/301541234?x=1", "301541234")] { igual(Tienda.numeroHomeDepot(e), n, "enlace de Home Depot") }
igual(Tienda.numeroHomeDepot("https://www.homedepot.com/cart"), nil, "el carrito no es un producto")

// MARK: Foto de una pieza
let codo = Sistema(id: "a", nombre: "Codo", proveedorId: "p"), te = Sistema(id: "b", nombre: "Te | rara", proveedorId: "p")
func dicho(_ t: String) -> Data { try! JSONSerialization.data(withJSONObject: ["candidates": [["content": ["parts": [["text": "pensando", "thought": true], ["text": t]]]]]]) }
let vista = try! Reconocedor.leer(dicho("{\"es_pieza\":true,\"descripcion\":\"Te\",\"medida\":\"1 in\",\"busqueda\":\"tee\",\"numeros\":[2,2,99,0,1]}"), piezas: [codo, te])
igual(vista.piezas.map(\.id), ["b", "a"], "sin repetidas ni números que no existen"); igual(vista.medida, "1 in", "medida leída")
igual((try! Reconocedor.leer(dicho("{\"es_pieza\":false,\"numeros\":[1]}"), piezas: [codo])).piezas.count, 0, "si no es pieza, no propone nada")
igual((try? Reconocedor.leer(Data("{}".utf8), piezas: [codo])) == nil, true, "respuesta rara da aviso")
igual(Reconocedor.problema(403, Data()).autorizar, true, "403 pide autorizar"); igual(Reconocedor.problema(429, Data()).autorizar, false, "429 es el límite")
igual(String(decoding: Reconocedor.pregunta(foto: "AAA", piezas: [codo, te]), as: UTF8.self).contains("2 | Te rara |"), true, "la lista va numerada y limpia")

// MARK: Preparar llamada
let jose = Cliente(id: "x", nombre: "José de la Garza", telefono: "(832) 555-0187", correo: "jose@x.com", direccion: "123 Pine St", ciudad: "Katy", referidoPor: "Lucía Mora")
let sinDatos = PitchIA.limpiar("Jose dice que 2499 es caro, paga 3 cuotas. Llamar al 832.555.0187 o 555-0187, jose@x.com. Vive en 45 Old Mill Rd, Katy TX 77449. Lo mandó Lucia. Mihaél le ofreció el 1/4 de enero.", jose, equipo: [Miembro(id: "m", nombre: "Mihael Pérez", correo: "m@x.com", rol: .DUENO)])
for d in ["Jose", "832", "0187", "@", "Old Mill", "Katy", "77449", "Lucia", "Miha"] { igual(sinDatos.contains(d), false, "no se manda \(d): \(sinDatos)") }
for d in ["2499 es caro", "3 cuotas", "1/4 de enero"] { igual(sinDatos.contains(d), true, "se queda \(d)") }
igual(PitchIA.notas(jose, llamadas: [], equipo: []), "", "sin notas no hay nada que mandar")
let pitch = try! PitchIA.leer(dicho("{\"situacion\":\"s\",\"entrada\":\"Hola, {nombre}.\",\"objeciones\":[{\"dice\":\"Caro\",\"respondes\":\"¿Comparado con qué?\"},{\"dice\":\"\",\"respondes\":\"x\"}],\"cierre\":\"¿Sábado?\"}"), nombre: "José de la Garza")
igual(try! MensajeIA.leer(dicho("```json\n{\"mensajes\":[\"Hola, {nombre}.\",\"\",\"Hola, {nombre}.\",\"Dos\"]}\n```"), nombre: "José de la Garza"), ["Hola, José.", "Dos"], "mensajes sin vacíos ni repetidos")
igual((try? MensajeIA.leer(dicho("{}"), nombre: "J")) == nil, true, "sin mensajes da aviso")
igual(pitch.entrada, "Hola, José.", "el nombre se pone en el teléfono"); igual(pitch.objeciones.count, 1, "sin objeciones vacías")

// MARK: Catálogo desde archivo
let hd = Importador.leer(try! Data(contentsOf: URL(fileURLWithPath: "CrystalClearCRM/catalogo-homedepot.json")), proveedores: [], sistemas: [])!
igual(hd.sistemas.count, CatalogoIncluido.homedepot.cuantas, "las de Home Depot"); igual(hd.proveedor?.tienda, "HOMEDEPOT", "con su tienda")
igual(hd.sistemas.allSatisfy { Tienda.numeroHomeDepot($0.enlace) == $0.codigo && $0.precio ?? 0 > 0 && !$0.descripcion.isEmpty && !$0.foto.isEmpty }, true, "con enlace, precio, descripción e imagen")
for c in CatalogoIncluido.allCases {
    let r = Importador.leer(try! Data(contentsOf: URL(fileURLWithPath: "CrystalClearCRM/\(c.archivo).json")), proveedores: [], sistemas: [])!
    igual(r.sistemas.count, c.cuantas, "cuántas trae \(c.tienda)"); igual(r.proveedor?.nombre, c.tienda, "proveedor \(c.tienda)")
    igual(r.sistemas.contains { $0.id == c.muestra.id && $0.codigo == c.muestra.codigo && !$0.foto.isEmpty }, true, "la muestra de \(c.tienda) existe")
    if c == .amazon { igual(r.sistemas.allSatisfy { Tienda.asin($0) == $0.codigo && !$0.foto.isEmpty }, true, "código de Amazon en cada pieza") }
}
let archivo = try! Data(contentsOf: URL(fileURLWithPath: "CrystalClearCRM/catalogo-supplyhouse.json"))
let carga = Importador.leer(archivo, proveedores: [], sistemas: [])!
igual(carga.sistemas.count, 17, "las 17 piezas"); igual(carga.nuevos, 17, "todas nuevas"); igual(carga.proveedor?.tienda, "SUPPLYHOUSE", "con su tienda")
igual(carga.sistemas.allSatisfy { Data(base64Encoded: $0.foto)?.prefix(2) == Data([0xFF, 0xD8]) && $0.precio ?? 0 > 0 && !$0.descripcion.isEmpty && $0.original == nil }, true, "con foto, precio y descripción")
igual(carga.sistemas.first { $0.codigo == "UC594LF" }.map { "\($0.costo) \($0.caja) \($0.proveedorId)" }, "$7.03 10 supplyhouse", "precio por caja")
var yaEstaba = Sistema(id: "x9", datos: ["nombre": "Mi adaptador", "proveedorId": "sh2", "codigo": "UC594LF", "costo": "$5.85", "categoria": "Sistemas"])
let otra = Importador.leer(archivo, proveedores: [Proveedor(id: "sh2", nombre: "Supply", tienda: "SUPPLYHOUSE")], sistemas: [yaEstaba])!
igual(otra.proveedor, nil, "no repite el proveedor"); igual(otra.nuevos, 16, "no repite la pieza")
igual(otra.sistemas.first { $0.id == "x9" }.map { "\($0.nombre) \($0.costo) \($0.categoria)" }, "Mi adaptador $7.03 Sistemas", "conserva el nombre y pone el precio nuevo")
igual(otra.sistemas.first { $0.id == "x9" }?.cambios.keys.sorted(), ["caja", "costo", "descripcion", "enlace", "foto"], "solo guarda lo que cambió")
igual(Importador.leer(Data("{}".utf8), proveedores: [], sistemas: []) == nil, true, "otro archivo no se carga")
yaEstaba = Sistema(id: "v", datos: ["nombre": "De antes"]); igual(yaEstaba.caja, 0, "los productos de antes siguen igual")

print(fallas == 0 ? "TODO BIEN" : "\(fallas) FALLAS"); exit(fallas == 0 ? 0 : 1)
