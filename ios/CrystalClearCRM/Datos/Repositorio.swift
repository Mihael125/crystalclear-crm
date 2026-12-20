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
        escucha("miembros", Self.miembro) { [weak self] in self?.miembros = $0 }
        escucha("clientes", Self.cliente) { [weak self] in self?.clientes = $0 }
        escucha("llamadas", Self.llamada) { [weak self] in self?.llamadas = $0 }
        escucha("compras", Self.compra) { [weak self] in self?.compras = $0 }
        escucha("proveedores", Self.proveedor) { [weak self] in self?.proveedores = $0.sorted { $0.nombre < $1.nombre } }
        escucha("sistemas", Self.sistema) { [weak self] in self?.sistemas = $0 }
    }

    // MARK: Consultas

    func cliente(_ id: String) -> Cliente? { clientes.first { $0.id == id } }
    func sistema(_ id: String) -> Sistema? { sistemas.first { $0.id == id } }
    func proveedor(_ id: String) -> Proveedor? { proveedores.first { $0.id == id } }
    func llamadasDe(_ id: String) -> [Llamada] { llamadas.filter { $0.clienteId == id }.sorted { $0.fecha > $1.fecha } }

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
        empresa.collection("llamadas").document(l.id).setData(mapa(l))
    }

    func agregarCliente(_ c: Cliente) {
        var nuevo = c
        nuevo.creadoPor = usuarioActual.nombre
        if nuevo.asignadoA.isEmpty { nuevo.asignadoA = usuarioActual.nombre }
        guardar(nuevo)
    }

    func guardar(_ c: Cliente) {
        if let i = clientes.firstIndex(where: { $0.id == c.id }) { clientes[i] = c } else { clientes.append(c) }
        empresa.collection("clientes").document(c.id).setData(mapa(c))
    }
    func guardar(_ p: Proveedor) { empresa.collection("proveedores").document(p.id).setData(mapa(p)) }
    func guardar(_ s: Sistema) { empresa.collection("sistemas").document(s.id).setData(mapa(s)) }
    func guardar(_ m: Miembro) { empresa.collection("miembros").document(m.id).setData(mapa(m)) }
    func guardar(_ k: Compra) {
        if let i = compras.firstIndex(where: { $0.id == k.id }) { compras[i] = k } else { compras.append(k) }
        empresa.collection("compras").document(k.id).setData(mapa(k))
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
