import Foundation
// Lee capturas inventadas con el mismo lector de la app (Vision) y revisa lo que saca.
var fallas = 0
func igual(_ a: String, _ b: String, _ que: String) {
    if a == b { print("  ok  \(que): \(a)") } else { fallas += 1; print("FALLA \(que): salió «\(a)», esperaba «\(b)»") }
}
let carpeta = URL(fileURLWithPath: CommandLine.arguments[1])
func revisar(_ archivo: String, _ nombre: String, _ tel: String, _ correo: String, _ extra: (Cliente) -> Void = { _ in }) async throws {
    let lineas = try await Captura.leer(Data(contentsOf: carpeta.appendingPathComponent(archivo)))
    print("\(archivo): " + lineas.map(\.texto).joined(separator: " | "))
    let c = Captura.cliente(lineas)
    igual(c.nombre, nombre, "\(archivo) nombre"); igual(c.telefono, tel, "\(archivo) teléfono"); igual(c.correo, correo, "\(archivo) correo")
    extra(c)
}
try await revisar("formulario.png", "Roberto Salinas", "(832) 555-0187", "roberto.salinas84@gmail.com") {
    igual($0.direccion, "12345 Oak Hill Dr", "dirección"); igual($0.ciudad, "Tomball, TX 77375", "ciudad"); igual($0.origen, "Facebook", "origen")
}
try await revisar("contacto.png", "María de León", "(281) 555-0142", "mdeleon@yahoo.com") { igual($0.otroTelefono, "(713) 555-0199", "otro teléfono") }
try await revisar("whatsapp.png", "Carmen Ortiz", "(346) 555-0133", "carmen_ortiz@outlook.com") {
    igual($0.otroTelefono, "", "no toma el teléfono de la empresa"); igual($0.ciudad, "Katy", "ciudad"); igual($0.sistemaInteres, "Suavizador", "interés")
}
try await revisar("correo.png", "Luis Peña", "(832) 555-0144", "luis.pena@crystalmail.net")

// Sin imagen: casos sueltos.
func l(_ t: [String]) -> [LineaCaptura] { t.enumerated().map { LineaCaptura(id: $0, texto: $1, y: Double($0) / 10) } }
igual(Captura.cliente(l(["Nombre", "José", "Apellido", "Ruiz", "Tel", "7135550122"])).nombre, "José Ruiz", "nombre y apellido separados")
igual(Captura.cliente(l(["Ana Torres", "ana.torres@gmail.con"])).correo, "ana.torres@gmail.com", "correo con .con")
igual(Captura.cliente(l(["Search", "Messages", "Today", "832 555 0100"])).nombre, "", "no inventa un nombre")
igual(Captura.cliente(l(["Order 12345678901234", "Total $1,234.00"])).telefono, "", "no inventa un teléfono")
let dos = Captura.cliente(l(["Leads", "Marta Ruiz", "(832) 555-0101", "Pedro Gómez", "(713) 555-0202", "pedro.gomez@gmail.com"]))
igual(dos.nombre, "Pedro Gómez", "dos personas: nombre"); igual(dos.telefono, "(713) 555-0202", "dos personas: su teléfono")
let yo = [Miembro(id: "m@x.com", nombre: "Mihael Pérez", correo: "m@x.com", rol: .DUENO, telefono: "832 555 0999")]
let chat = Captura.cliente(l(["Carmen Ortiz", "Hola, soy Mihael de CrystalClear", "Mi número es 832-555-0999 o m@x.com", "346 555 0133"]), equipo: yo)
igual(chat.nombre, "Carmen Ortiz", "no toma tu nombre"); igual(chat.telefono, "(346) 555-0133", "no toma tu teléfono"); igual(chat.correo, "", "no toma tu correo")
igual(Captura.cliente(l(["Contact me anytime", "346 555 0133"])).nombre, "", "frase no es nombre")
print(fallas == 0 ? "CAPTURAS BIEN" : "\(fallas) FALLAS EN CAPTURAS"); exit(fallas == 0 ? 0 : 1)
