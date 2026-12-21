import Foundation
import FirebaseAuth
import FirebaseFirestore

/// Todos los datos de la app, sincronizados en tiempo real con Firestore
/// (los mismos que ve la app de Android). Firestore guarda copia en el teléfono
/// para que funcione sin internet.
@MainActor
final class Repositorio: ObservableObject {
    @Published var miembros: [Miembro] = []
    @Published var clientes: [Cliente] = []
    @Published var llamadas: [Llamada] = []
    @Published var compras: [Compra] = []
    @Published var proveedores: [Proveedor] = []
    @Published var sistemas: [Sistema] = []
    @Published var sesionId: String?
    /// Mensaje para mostrar cuando la nube rechaza un cambio.
    @Published var problema: String?
    private(set) var esDemo = false

    private lazy var db = Firestore.firestore()
    private var empresa: DocumentReference { db.collection("empresas").document("crystalclear") }
    private var escuchas: [ListenerRegistration] = []

    var usuarioActual: Miembro {
        miembros.first { $0.id == sesionId }
            ?? Miembro(id: sesionId ?? "", nombre: Auth.auth().currentUser?.displayName ?? "Yo", correo: sesionId ?? "", rol: .EQUIPO)
    }
    var esDueno: Bool { usuarioActual.rol == .DUENO }

    // MARK: Conexión

    enum Resultado { case dentro, sinAcceso(String), error(String) }

    func conectar() async -> Resultado {
        guard let usuario = Auth.auth().currentUser else { return .error("No hay sesión de Google.") }
        guard let correo = usuario.email?.lowercased() else { return .error("La cuenta de Google no tiene correo.") }
        do {
            let doc = try await empresa.collection("miembros").document(correo).getDocument()
            if doc.exists {
                if (doc.data()?["activo"] as? Bool) == false { return .sinAcceso(correo) }
            } else {
                let dueno = try await empresa.collection("config").document("dueno").getDocument()
                if dueno.exists { return .sinAcceso(correo) }
                let yo = Miembro(id: correo, nombre: usuario.displayName ?? String(correo.split(separator: "@").first ?? ""), correo: correo, rol: .DUENO)
                let lote = db.batch()
                lote.setData(["correo": correo], forDocument: empresa.collection("config").document("dueno"))
                lote.setData(mapa(yo), forDocument: empresa.collection("miembros").document(correo))
                try await lote.commit()
            }
            sesionId = correo
            escuchar()
            return .dentro
        } catch {
            return .error(error.localizedDescription)
        }
    }

    func desconectar() {
        escuchas.forEach { $0.remove() }
        escuchas = []
        try? Auth.auth().signOut()
        sesionId = nil
        clientes = []; llamadas = []; compras = []
        Avisos.quitarTodos()
    }

    private func escuchar() {
        escuchas.forEach { $0.remove() }
        escuchas = []
        func escucha<T>(_ col: String, _ convertir: @escaping (QueryDocumentSnapshot) -> T?, _ aplicar: @escaping ([T]) -> Void) {
            escuchas.append(empresa.collection(col).addSnapshotListener { snap, _ in
                guard let snap else { return }
                let lista = snap.documents.compactMap(convertir)
                Task { @MainActor in aplicar(lista) }
            })
        }
        escucha("miembros", Self.miembro) { [weak self] in self?.miembros = $0; self?.sincronizarAvisos() }
        escucha("clientes", Self.cliente) { [weak self] in self?.clientes = $0; self?.sincronizarAvisos() }
        escucha("llamadas", Self.llamada) { [weak self] in self?.llamadas = $0 }
        escucha("compras", Self.compra) { [weak self] in self?.compras = $0; self?.sincronizarAvisos() }
        escucha("proveedores", Self.proveedor) { [weak self] in self?.proveedores = $0.sorted { $0.nombre < $1.nombre } }
        escucha("sistemas", Self.sistema) { [weak self] in self?.sistemas = $0 }
    }

    private var tareaAvisos: Task<Void, Never>?
    func sincronizarAvisos() {
        guard !esDemo, sesionId != nil else { return }
        tareaAvisos?.cancel()
        tareaAvisos = Task { [weak self] in
            try? await Task.sleep(for: .seconds(1))
            guard !Task.isCancelled, let self, self.miembros.contains(where: { $0.id == self.sesionId }) else { return }
            Avisos.sincronizar(clientes: self.clientes, compras: self.compras, sistemas: self.sistemas, yo: self.usuarioActual, miembros: self.miembros)
        }
    }

    /// Guarda sin borrar campos que haya agregado otra versión de la app, y avisa si la nube lo rechaza.
    private func escribir(_ coleccion: String, _ id: String, _ datos: [String: Any]) {
        guard !esDemo else { return }
        empresa.collection(coleccion).document(id).setData(datos, merge: true) { [weak self] e in self?.revisar(e) }
    }
    private func borrar(_ coleccion: String, _ id: String) {
        guard !esDemo else { return }
        empresa.collection(coleccion).document(id).delete { [weak self] e in self?.revisar(e) }
    }
    nonisolated private func revisar(_ e: Error?) {
        guard let e else { return }
        let negado = (e as NSError).domain == FirestoreErrorDomain && (e as NSError).code == FirestoreErrorCode.permissionDenied.rawValue
        let texto = negado ? "No tienes permiso para ese cambio. Pídeselo al Dueño." : "No se pudo guardar: \(e.localizedDescription)"
        Task { @MainActor [weak self] in self?.problema = texto }
    }

    // MARK: Consultas

    func cliente(_ id: String) -> Cliente? { clientes.first { $0.id == id } }
    func sistema(_ id: String) -> Sistema? { sistemas.first { $0.id == id } }
    func proveedor(_ id: String) -> Proveedor? { proveedores.first { $0.id == id } }
    func llamadasDe(_ id: String) -> [Llamada] { llamadas.filter { $0.clienteId == id }.sorted { $0.fecha > $1.fecha } }

    /// Clientes en venta que nadie tiene agendados: se perderían si no salieran en Hoy.
    func sinAgendar() -> [Cliente] {
        clientes.filter { $0.enSeguimiento && $0.proximaLlamada == nil }.sorted { $0.creadoEn > $1.creadoEn }
    }
    func proximas(_ ahora: Date = Date(), dias: Int = 7) -> [Cliente] {
        let manana = Fechas.calendario.date(byAdding: .day, value: 1, to: Fechas.inicioDelDia(ahora))!
        let fin = Fechas.calendario.date(byAdding: .day, value: dias, to: manana)!
        return activos.filter { $0.proximaLlamada! >= manana && $0.proximaLlamada! < fin }.sorted { $0.proximaLlamada! < $1.proximaLlamada! }
    }
    func porInstalar() -> [Cliente] { clientes.filter { $0.estado == .VENDIDO }.sorted { $0.nombre < $1.nombre } }
    /// Otro cliente con el mismo teléfono.
    func duplicado(de c: Cliente) -> Cliente? {
        func diez(_ t: String) -> String { String(t.filter(\.isNumber).suffix(10)) }
        let suyos = Set([diez(c.telefono), diez(c.otroTelefono)].filter { $0.count == 10 })
        guard !suyos.isEmpty else { return nil }
        return clientes.first { $0.id != c.id && !suyos.isDisjoint(with: [diez($0.telefono), diez($0.otroTelefono)]) }
    }

    private var activos: [Cliente] {
        clientes.filter { $0.estado != .PERDIDO && $0.estado != .INSTALADO && $0.proximaLlamada != nil }
    }
    func atrasadas(_ ahora: Date = Date()) -> [Cliente] {
        activos.filter { $0.proximaLlamada! < Fechas.inicioDelDia(ahora) }.sorted { $0.proximaLlamada! < $1.proximaLlamada! }
    }
    func llamadasDeHoy(_ ahora: Date = Date()) -> [Cliente] {
        activos.filter { Fechas.calendario.isDate($0.proximaLlamada!, inSameDayAs: ahora) }.sorted { $0.proximaLlamada! < $1.proximaLlamada! }
    }
    func comprasPorVencer(_ hoy: Date = Date()) -> [Compra] {
        let limite = Fechas.calendario.date(byAdding: .day, value: 7, to: hoy)!
        return compras.filter { ($0.estado == .POR_APROBAR || $0.estado == .APROBADA) && $0.fechaLimite <= limite }
    }
    func listaDeCompra() -> [GrupoProveedor] {
        ListaCompra.armar(compras: compras, sistemas: sistemas, proveedores: proveedores, clientes: clientes)
    }

    // MARK: Cambios (se guardan en Firestore; la escucha actualiza la pantalla)

    func registrarLlamada(_ clienteId: String, _ r: ResultadoLlamada, proxima: Date?, nota: String, ahora: Date = Date()) {
        guard var c = cliente(clienteId) else { return }
        c.estado = Seguimiento.nuevoEstado(c.estado, r)
        c.ultimaLlamada = ahora
        c.proximaLlamada = proxima
        guardar(c)
        let l = Llamada(id: UUID().uuidString, clienteId: clienteId, fecha: ahora, resultado: r, nota: nota, hechaPor: usuarioActual.nombre)
        llamadas.append(l)
        escribir("llamadas", l.id, mapa(l))
        sincronizarAvisos()
    }

    func agregarCliente(_ c: Cliente) {
        var nuevo = c
        nuevo.creadoPor = usuarioActual.nombre
        if nuevo.asignadoA.isEmpty { nuevo.asignadoA = usuarioActual.nombre }
        guardar(nuevo)
    }

    func guardar(_ c: Cliente) {
        if let i = clientes.firstIndex(where: { $0.id == c.id }) { clientes[i] = c } else { clientes.append(c) }
        escribir("clientes", c.id, mapa(c))
        sincronizarAvisos()
    }
    func guardar(_ p: Proveedor) { escribir("proveedores", p.id, mapa(p)) }
    func guardar(_ s: Sistema) { escribir("sistemas", s.id, mapa(s)) }
    func guardar(_ m: Miembro) { escribir("miembros", m.id, mapa(m)) }

    func eliminarCliente(_ id: String) {
        llamadas.filter { $0.clienteId == id }.forEach { borrar("llamadas", $0.id) }
        clientes.removeAll { $0.id == id }
        borrar("clientes", id)
        sincronizarAvisos()
    }
    func marcarInstalado(_ id: String, sistema: String, fecha: Date) {
        guard var c = cliente(id) else { return }
        c.estado = .INSTALADO; c.sistemaInstalado = sistema; c.fechaInstalacion = fecha; c.proximaLlamada = nil
        guardar(c)
    }
    func eliminarCompra(_ id: String) { compras.removeAll { $0.id == id }; borrar("compras", id); sincronizarAvisos() }
    func regresarALista(_ id: String) {
        guard var k = compras.first(where: { $0.id == id }) else { return }
        k.estado = .APROBADA; k.compradaEn = nil; guardar(k)
    }
    func guardar(_ k: Compra) {
        if let i = compras.firstIndex(where: { $0.id == k.id }) { compras[i] = k } else { compras.append(k) }
        escribir("compras", k.id, mapa(k))
        sincronizarAvisos()
    }

    func agregarCompras(_ nuevas: [Compra]) {
        let yo = usuarioActual
        for var k in nuevas {
            k.agregadaPor = yo.nombre
            k.estado = yo.rol == .DUENO ? .APROBADA : .POR_APROBAR
            k.aprobadaPor = yo.rol == .DUENO ? yo.nombre : nil
            guardar(k)
        }
    }
    func aprobarCompra(_ id: String) {
        guard var k = compras.first(where: { $0.id == id }) else { return }
        k.estado = .APROBADA; k.aprobadaPor = usuarioActual.nombre; guardar(k)
    }
    func marcarComprado(_ ids: [String]) {
        for id in ids { if var k = compras.first(where: { $0.id == id }) { k.estado = .COMPRADA; k.compradaEn = Date(); guardar(k) } }
    }
    func marcarRecibido(_ id: String) {
        guard var k = compras.first(where: { $0.id == id }) else { return }
        k.estado = .RECIBIDA; k.recibidaEn = Date(); k.cantidadRecibida = k.cantidad; guardar(k)
    }

    // MARK: Conversión a Firestore (mismos campos que Android)

    private func opt(_ v: Any?) -> Any { v ?? NSNull() }

    private func mapa(_ m: Miembro) -> [String: Any] {
        ["nombre": m.nombre, "correo": m.correo, "rol": m.rol.rawValue, "activo": m.activo, "telefono": m.telefono]
    }
    private func mapa(_ c: Cliente) -> [String: Any] {
        ["nombre": c.nombre, "telefono": c.telefono, "otroTelefono": c.otroTelefono, "correo": c.correo,
         "direccion": c.direccion, "ciudad": c.ciudad, "origen": c.origen, "referidoPor": c.referidoPor,
         "sistemaInteres": c.sistemaInteres, "cotizacion": c.cotizacion, "estado": c.estado.rawValue,
         "asignadoA": c.asignadoA, "proximaLlamada": opt(c.proximaLlamada.map(Fechas.texto)),
         "ultimaLlamada": opt(c.ultimaLlamada.map(Fechas.texto)), "sistemaInstalado": c.sistemaInstalado,
         "fechaInstalacion": opt(c.fechaInstalacion.map(Fechas.textoDia)), "notas": c.notas, "creadoPor": c.creadoPor,
         "creadoEn": Fechas.texto(c.creadoEn)]
    }
    private func mapa(_ l: Llamada) -> [String: Any] {
        ["clienteId": l.clienteId, "fecha": Fechas.texto(l.fecha), "resultado": l.resultado.rawValue, "nota": l.nota, "hechaPor": l.hechaPor]
    }
    private func mapa(_ k: Compra) -> [String: Any] {
        ["sistemaId": k.sistemaId, "cantidad": k.cantidad, "clienteId": opt(k.clienteId),
         "fechaLimite": Fechas.textoDia(k.fechaLimite), "estado": k.estado.rawValue, "agregadaPor": k.agregadaPor,
         "aprobadaPor": opt(k.aprobadaPor), "compradaEn": opt(k.compradaEn.map(Fechas.textoDia)),
         "recibidaEn": opt(k.recibidaEn.map(Fechas.textoDia)), "cantidadRecibida": opt(k.cantidadRecibida)]
    }
    private func mapa(_ p: Proveedor) -> [String: Any] {
        ["nombre": p.nombre, "telefono": p.telefono, "correo": p.correo, "contacto": p.contacto, "diasEntrega": opt(p.diasEntrega), "notas": p.notas]
    }
    private func mapa(_ s: Sistema) -> [String: Any] {
        ["nombre": s.nombre, "proveedorId": s.proveedorId, "modelo": s.modelo, "activo": s.activo,
         "codigo": s.codigo, "costo": s.costo, "categoria": s.categoria]
    }

    nonisolated private static func t(_ d: [String: Any], _ k: String) -> String { d[k] as? String ?? "" }
    nonisolated private static func n(_ d: [String: Any], _ k: String) -> Int? { (d[k] as? NSNumber)?.intValue }

    nonisolated static func miembro(_ s: QueryDocumentSnapshot) -> Miembro? {
        let d = s.data()
        return Miembro(id: s.documentID, nombre: t(d, "nombre"), correo: t(d, "correo").isEmpty ? s.documentID : t(d, "correo"),
                       rol: Rol(rawValue: t(d, "rol")) ?? .EQUIPO, activo: d["activo"] as? Bool ?? true, telefono: t(d, "telefono"))
    }
    nonisolated static func cliente(_ s: QueryDocumentSnapshot) -> Cliente? {
        let d = s.data()
        return Cliente(id: s.documentID, nombre: t(d, "nombre"), telefono: t(d, "telefono"), otroTelefono: t(d, "otroTelefono"),
                       correo: t(d, "correo"), direccion: t(d, "direccion"), ciudad: t(d, "ciudad"), origen: t(d, "origen"),
                       referidoPor: t(d, "referidoPor"), sistemaInteres: t(d, "sistemaInteres"), cotizacion: t(d, "cotizacion"),
                       estado: EstadoCliente(rawValue: t(d, "estado")) ?? .NUEVO, asignadoA: t(d, "asignadoA"),
                       proximaLlamada: Fechas.leer(d["proximaLlamada"] as? String), ultimaLlamada: Fechas.leer(d["ultimaLlamada"] as? String),
                       sistemaInstalado: t(d, "sistemaInstalado"), fechaInstalacion: Fechas.leerDia(d["fechaInstalacion"] as? String),
                       notas: t(d, "notas"), creadoPor: t(d, "creadoPor"), creadoEn: Fechas.leer(d["creadoEn"] as? String) ?? Date())
    }
    nonisolated static func llamada(_ s: QueryDocumentSnapshot) -> Llamada? {
        let d = s.data()
        guard let r = ResultadoLlamada(rawValue: t(d, "resultado")) else { return nil }
        return Llamada(id: s.documentID, clienteId: t(d, "clienteId"), fecha: Fechas.leer(d["fecha"] as? String) ?? Date(),
                       resultado: r, nota: t(d, "nota"), hechaPor: t(d, "hechaPor"))
    }
    nonisolated static func compra(_ s: QueryDocumentSnapshot) -> Compra? {
        let d = s.data()
        guard let e = EstadoCompra(rawValue: t(d, "estado")) else { return nil }
        return Compra(id: s.documentID, sistemaId: t(d, "sistemaId"), cantidad: n(d, "cantidad") ?? 1, clienteId: d["clienteId"] as? String,
                      fechaLimite: Fechas.leerDia(d["fechaLimite"] as? String) ?? Date(), estado: e, agregadaPor: t(d, "agregadaPor"),
                      aprobadaPor: d["aprobadaPor"] as? String, compradaEn: Fechas.leerDia(d["compradaEn"] as? String),
                      recibidaEn: Fechas.leerDia(d["recibidaEn"] as? String), cantidadRecibida: n(d, "cantidadRecibida"))
    }
    nonisolated static func proveedor(_ s: QueryDocumentSnapshot) -> Proveedor? {
        let d = s.data()
        return Proveedor(id: s.documentID, nombre: t(d, "nombre"), telefono: t(d, "telefono"), correo: t(d, "correo"),
                         contacto: t(d, "contacto"), diasEntrega: n(d, "diasEntrega"), notas: t(d, "notas"))
    }
    nonisolated static func sistema(_ s: QueryDocumentSnapshot) -> Sistema? {
        let d = s.data()
        return Sistema(id: s.documentID, nombre: t(d, "nombre"), proveedorId: t(d, "proveedorId"), modelo: t(d, "modelo"),
                       activo: d["activo"] as? Bool ?? true, codigo: t(d, "codigo"), costo: t(d, "costo"),
                       categoria: t(d, "categoria").isEmpty ? "Sistemas" : t(d, "categoria"))
    }
}

#if DEBUG
extension Repositorio {
    /// Datos inventados para revisar las pantallas en el simulador, sin tocar la nube.
    func cargarDemo() {
        esDemo = true
        sesionId = "demo"
        let hoy = Fechas.inicioDelDia(Date())
        func d(_ dias: Int, _ h: Int) -> Date { Seguimiento.a(Fechas.calendario.date(byAdding: .day, value: dias, to: hoy)!, hora: h) }
        miembros = [Miembro(id: "demo", nombre: "Dueño Demo", correo: "demo@ejemplo.com", rol: .DUENO), Miembro(id: "b", nombre: "Ana Demo", correo: "ana@ejemplo.com", rol: .EQUIPO)]
        clientes = [
            Cliente(id: "1", nombre: "Roberto Salinas", telefono: "(832) 555-0187", direccion: "12345 Oak Hill Dr", ciudad: "Tomball, TX 77375", origen: "Referido", referidoPor: "Ana", sistemaInteres: "Ósmosis inversa", estado: .CONSULTANDO, asignadoA: "Dueño Demo", proximaLlamada: d(0, 18), notas: "Lo consulta con su esposa."),
            Cliente(id: "2", nombre: "María de León", telefono: "(281) 555-0111", ciudad: "Cypress", estado: .COTIZADO, asignadoA: "Ana Demo", proximaLlamada: d(-2, 10)),
            Cliente(id: "3", nombre: "José Ruiz", telefono: "(713) 555-0122", ciudad: "Spring", asignadoA: "Dueño Demo"),
            Cliente(id: "4", nombre: "Carmen Ortiz", telefono: "(346) 555-0133", ciudad: "Katy", estado: .POR_LLAMAR, asignadoA: "Dueño Demo", proximaLlamada: d(2, 10)),
            Cliente(id: "5", nombre: "Luis Peña", telefono: "(832) 555-0144", ciudad: "Humble", sistemaInteres: "Suavizador", estado: .VENDIDO, asignadoA: "Dueño Demo"),
        ]
        llamadas = [Llamada(id: "l", clienteId: "1", fecha: d(-2, 11), resultado: .LO_VA_A_CONSULTAR, nota: "Le gustó el precio.", hechaPor: "Dueño Demo")]
        proveedores = [Proveedor(id: "p", nombre: "Proveedor Demo")]
        sistemas = [Sistema(id: "a", nombre: "Suavizador 1.5 cu ft", proveedorId: "p", codigo: "SUA-15", costo: "$595.54"), Sistema(id: "b", nombre: "Ósmosis inversa sin tanque", proveedorId: "p", codigo: "RO-600", costo: "$209.00")]
        compras = [
            Compra(id: "k1", sistemaId: "a", cantidad: 1, clienteId: "5", fechaLimite: d(2, 0), estado: .APROBADA, agregadaPor: "Dueño Demo"),
            Compra(id: "k2", sistemaId: "b", cantidad: 3, fechaLimite: d(6, 0), estado: .APROBADA, agregadaPor: "Dueño Demo"),
            Compra(id: "k3", sistemaId: "b", cantidad: 1, clienteId: "1", fechaLimite: d(4, 0), estado: .POR_APROBAR, agregadaPor: "Ana Demo"),
            Compra(id: "k4", sistemaId: "a", cantidad: 2, fechaLimite: d(1, 0), estado: .COMPRADA, agregadaPor: "Dueño Demo", compradaEn: d(-1, 0)),
        ]
    }
}
#endif
