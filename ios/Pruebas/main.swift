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
print(fallas == 0 ? "TODO BIEN" : "\(fallas) FALLAS"); exit(fallas == 0 ? 0 : 1)
