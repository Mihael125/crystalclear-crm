import Foundation

// Los mismos datos que la app de Android, con los mismos nombres de campos en Firestore.

enum Rol: String, Codable { case DUENO, EQUIPO }

enum EstadoCliente: String, CaseIterable, Identifiable {
    case NUEVO, POR_LLAMAR, CONSULTANDO, COTIZADO, VENDIDO, INSTALADO, PERDIDO
    var id: String { rawValue }
    var etiqueta: String {
        switch self {
        case .NUEVO: "Nuevo"
        case .POR_LLAMAR: "Por llamar"
        case .CONSULTANDO: "Consultando"
        case .COTIZADO: "Cotizado"
        case .VENDIDO: "Vendido"
        case .INSTALADO: "Instalado"
        case .PERDIDO: "Perdido"
        }
    }
}

enum ResultadoLlamada: String, CaseIterable, Identifiable {
    case CONTESTO, NO_CONTESTO, BUZON, LO_VA_A_CONSULTAR, COTIZADO, VENDIDO, NO_LE_INTERESA
    var id: String { rawValue }
    var etiqueta: String {
        switch self {
        case .CONTESTO: "Contestó"
        case .NO_CONTESTO: "No contestó"
        case .BUZON: "Buzón"
        case .LO_VA_A_CONSULTAR: "Lo va a consultar"
        case .COTIZADO: "Cotizado"
        case .VENDIDO: "Vendido"
        case .NO_LE_INTERESA: "No le interesa"
        }
    }
    var icono: String {
        switch self {
        case .CONTESTO: "phone.fill"
        case .NO_CONTESTO: "phone.down.fill"
        case .BUZON: "recordingtape"
        case .LO_VA_A_CONSULTAR: "person.2.fill"
        case .COTIZADO: "doc.text.fill"
        case .VENDIDO: "checkmark.seal.fill"
        case .NO_LE_INTERESA: "nosign"
        }
    }
}

enum ConQuienConsulta: String, CaseIterable, Identifiable {
    case PAREJA, FAMILIA, OTRA_PERSONA
    var id: String { rawValue }
    var etiqueta: String {
        switch self { case .PAREJA: "Esposa o esposo"; case .FAMILIA: "Familia"; case .OTRA_PERSONA: "Otra persona" }
    }
    var enFrase: String {
        switch self { case .PAREJA: "su pareja"; case .FAMILIA: "su familia"; case .OTRA_PERSONA: "la otra persona" }
    }
    var icono: String {
        switch self { case .PAREJA: "heart.fill"; case .FAMILIA: "house.fill"; case .OTRA_PERSONA: "person.fill" }
    }
}

enum EstadoCompra: String, CaseIterable, Identifiable {
    case POR_APROBAR, APROBADA, COMPRADA, RECIBIDA, INCOMPLETA
    var id: String { rawValue }
    var etiqueta: String {
        switch self {
        case .POR_APROBAR: "Por aprobar"
        case .APROBADA: "Aprobada"
        case .COMPRADA: "En camino"
        case .RECIBIDA: "Recibida"
        case .INCOMPLETA: "Incompleta"
        }
    }
}

// MARK: - Guardar solo lo que cambió

/// Un dato como se guarda en Firestore.
enum ValorNube: Hashable, Sendable {
    case texto(String), entero(Int), logico(Bool), nulo
    var paraNube: Any {
        switch self {
        case .texto(let s): return s
        case .entero(let n): return n
        case .logico(let b): return b
        case .nulo: return NSNull()
        }
    }
    init(_ s: String?) { if let s { self = .texto(s) } else { self = .nulo } }
    init(_ n: Int?) { if let n { self = .entero(n) } else { self = .nulo } }
}
typealias CamposNube = [String: ValorNube]
extension Dictionary where Key == String, Value == ValorNube {
    var paraNube: [String: Any] {
        var d: [String: Any] = [:]
        for (k, v) in self { d[k] = v.paraNube }
        return d
    }
}

/// Lo que se lee de la nube recuerda cómo venía (`original`). Al guardar solo se manda lo que cambió:
/// si dos teléfonos editan al mismo cliente, el que guarda después no borra lo que hizo el otro.
protocol GuardadoEnNube {
    var id: String { get }
    var original: CamposNube? { get set }
    var campos: CamposNube { get }
    init(id: String, datos: [String: Any])
}
extension GuardadoEnNube {
    /// Los campos que cambiaron desde que se leyó. Si es nuevo, todos.
    var cambios: CamposNube {
        guard let original else { return campos }
        return campos.filter { original[$0.key] != $0.value }
    }
    /// Esta versión más los cambios hechos en otra copia.
    func con(_ cambios: CamposNube) -> Self {
        Self(id: id, datos: campos.merging(cambios) { _, nuevo in nuevo }.paraNube)
    }
}
private func texto(_ d: [String: Any], _ k: String) -> String { d[k] as? String ?? "" }
private func entero(_ d: [String: Any], _ k: String) -> Int? { (d[k] as? NSNumber)?.intValue }

extension Miembro: GuardadoEnNube {
    var campos: CamposNube {
        ["nombre": .texto(nombre), "correo": .texto(correo), "rol": .texto(rol.rawValue), "activo": .logico(activo), "telefono": .texto(telefono)]
    }
    init(id: String, datos d: [String: Any]) {
        self.init(id: id, nombre: texto(d, "nombre"), correo: texto(d, "correo").isEmpty ? id : texto(d, "correo"),
                  rol: Rol(rawValue: texto(d, "rol")) ?? .EQUIPO, activo: d["activo"] as? Bool ?? true, telefono: texto(d, "telefono"))
        original = campos
    }
    /// El correo es el id del documento: sin espacios ni "/".
    static func correoValido(_ c: String) -> Bool {
        c.range(of: #"^[^\s/@]+@[^\s/@]+\.[^\s/@]+$"#, options: .regularExpression) != nil
    }
}

extension Cliente: GuardadoEnNube {
    var campos: CamposNube {
        var c: CamposNube = [:]
        c["nombre"] = .texto(nombre); c["telefono"] = .texto(telefono); c["otroTelefono"] = .texto(otroTelefono)
        c["correo"] = .texto(correo); c["direccion"] = .texto(direccion); c["ciudad"] = .texto(ciudad)
        c["origen"] = .texto(origen); c["referidoPor"] = .texto(referidoPor); c["sistemaInteres"] = .texto(sistemaInteres)
        c["cotizacion"] = .texto(cotizacion); c["estado"] = .texto(estado.rawValue); c["asignadoA"] = .texto(asignadoA)
        c["proximaLlamada"] = ValorNube(proximaLlamada.map { Fechas.texto($0) })
        c["ultimaLlamada"] = ValorNube(ultimaLlamada.map { Fechas.texto($0) })
        c["sistemaInstalado"] = .texto(sistemaInstalado)
        c["fechaInstalacion"] = ValorNube(fechaInstalacion.map { Fechas.textoDia($0) })
        c["filtrosCadaMeses"] = .entero(filtrosCadaMeses)
        c["ultimoCambioFiltros"] = ValorNube(ultimoCambioFiltros.map { Fechas.textoDia($0) })
        c["notas"] = .texto(notas); c["creadoPor"] = .texto(creadoPor); c["creadoEn"] = .texto(Fechas.texto(creadoEn))
        return c
    }
    init(id: String, datos d: [String: Any]) {
        self.init(id: id, nombre: texto(d, "nombre"), telefono: texto(d, "telefono"))
        otroTelefono = texto(d, "otroTelefono"); correo = texto(d, "correo"); direccion = texto(d, "direccion")
        ciudad = texto(d, "ciudad"); origen = texto(d, "origen"); referidoPor = texto(d, "referidoPor")
        sistemaInteres = texto(d, "sistemaInteres"); cotizacion = texto(d, "cotizacion")
        estado = EstadoCliente(rawValue: texto(d, "estado")) ?? .NUEVO
        asignadoA = texto(d, "asignadoA")
        proximaLlamada = Fechas.leer(d["proximaLlamada"] as? String)
        ultimaLlamada = Fechas.leer(d["ultimaLlamada"] as? String)
        sistemaInstalado = texto(d, "sistemaInstalado")
        fechaInstalacion = Fechas.leerDia(d["fechaInstalacion"] as? String)
        filtrosCadaMeses = max(0, entero(d, "filtrosCadaMeses") ?? 0)
        ultimoCambioFiltros = Fechas.leerDia(d["ultimoCambioFiltros"] as? String)
        notas = texto(d, "notas"); creadoPor = texto(d, "creadoPor")
        creadoEn = Fechas.leer(d["creadoEn"] as? String) ?? Date()
        original = campos
    }
}

extension Proveedor: GuardadoEnNube {
    var campos: CamposNube {
        ["nombre": .texto(nombre), "telefono": .texto(telefono), "correo": .texto(correo), "contacto": .texto(contacto),
         "diasEntrega": ValorNube(diasEntrega), "notas": .texto(notas), "tienda": .texto(tienda)]
    }
    init(id: String, datos d: [String: Any]) {
        self.init(id: id, nombre: texto(d, "nombre"), telefono: texto(d, "telefono"), correo: texto(d, "correo"),
                  contacto: texto(d, "contacto"), diasEntrega: entero(d, "diasEntrega"), notas: texto(d, "notas"), tienda: texto(d, "tienda"))
        original = campos
    }
}

extension Sistema: GuardadoEnNube {
    var campos: CamposNube {
        ["nombre": .texto(nombre), "proveedorId": .texto(proveedorId), "modelo": .texto(modelo), "activo": .logico(activo),
         "codigo": .texto(codigo), "costo": .texto(costo), "categoria": .texto(categoria), "enlace": .texto(enlace),
         "descripcion": .texto(descripcion), "caja": .entero(caja), "foto": .texto(foto)]
    }
    init(id: String, datos d: [String: Any]) {
        self.init(id: id, nombre: texto(d, "nombre"), proveedorId: texto(d, "proveedorId"), modelo: texto(d, "modelo"),
                  activo: d["activo"] as? Bool ?? true, codigo: texto(d, "codigo"), costo: texto(d, "costo"),
                  categoria: texto(d, "categoria").isEmpty ? "Sistemas" : texto(d, "categoria"), enlace: texto(d, "enlace"),
                  descripcion: texto(d, "descripcion"), caja: max(0, entero(d, "caja") ?? 0), foto: texto(d, "foto"))
        original = campos
    }
}

extension Compra: GuardadoEnNube {
    var campos: CamposNube {
        var c: CamposNube = [:]
        c["sistemaId"] = .texto(sistemaId); c["cantidad"] = .entero(cantidad); c["clienteId"] = ValorNube(clienteId)
        c["fechaLimite"] = .texto(Fechas.textoDia(fechaLimite)); c["estado"] = .texto(estado.rawValue)
        c["agregadaPor"] = .texto(agregadaPor); c["aprobadaPor"] = ValorNube(aprobadaPor)
        c["compradaEn"] = ValorNube(compradaEn.map { Fechas.textoDia($0) })
        c["recibidaEn"] = ValorNube(recibidaEn.map { Fechas.textoDia($0) })
        c["cantidadRecibida"] = ValorNube(cantidadRecibida)
        return c
    }
    init(id: String, datos d: [String: Any]) {
        self.init(id: id, sistemaId: texto(d, "sistemaId"), cantidad: entero(d, "cantidad") ?? 1, clienteId: d["clienteId"] as? String,
                  fechaLimite: Fechas.leerDia(d["fechaLimite"] as? String) ?? Date(),
                  estado: EstadoCompra(rawValue: texto(d, "estado")) ?? .POR_APROBAR, agregadaPor: texto(d, "agregadaPor"),
                  aprobadaPor: d["aprobadaPor"] as? String, compradaEn: Fechas.leerDia(d["compradaEn"] as? String),
                  recibidaEn: Fechas.leerDia(d["recibidaEn"] as? String), cantidadRecibida: entero(d, "cantidadRecibida"))
        original = campos
    }
}

struct Miembro: Identifiable, Equatable {
    var id: String          // correo en minúsculas
    var nombre: String
    var correo: String
    var rol: Rol
    var activo = true
    var telefono = ""
    /// Cómo venía de la nube; nil si es nuevo.
    var original: CamposNube?
}

struct Cliente: Identifiable, Equatable {
    var id: String
    var nombre: String
    var telefono: String
    var otroTelefono = ""
    var correo = ""
    var direccion = ""
    var ciudad = ""
    var origen = ""
    var referidoPor = ""
    var sistemaInteres = ""
    var cotizacion = ""
    var estado: EstadoCliente = .NUEVO
    var asignadoA = ""
    var proximaLlamada: Date?
    var ultimaLlamada: Date?
    var sistemaInstalado = ""
    var fechaInstalacion: Date?
    /// 0 = sin recordatorio de filtros.
    var filtrosCadaMeses = 0
    var ultimoCambioFiltros: Date?
    var notas = ""
    var creadoPor = ""
    var creadoEn = Date()
    /// Cómo venía de la nube; nil si es nuevo.
    var original: CamposNube?
    /// Sigue en venta (ni vendido, ni instalado, ni perdido).
    var enSeguimiento: Bool { estado != .VENDIDO && estado != .INSTALADO && estado != .PERDIDO }
}

struct Llamada: Identifiable, Equatable {
    var id: String
    var clienteId: String
    var fecha: Date
    var resultado: ResultadoLlamada
    var nota = ""
    var hechaPor = ""
}

struct Proveedor: Identifiable, Equatable {
    var id: String
    var nombre: String
    var telefono = ""
    var correo = ""
    var contacto = ""
    var diasEntrega: Int?
    var notas = ""
    /// "AMAZON", "SUPPLYHOUSE" o "" si se le pide por mensaje.
    var tienda = ""
    /// Cómo venía de la nube; nil si es nuevo.
    var original: CamposNube?
}

struct Sistema: Identifiable, Equatable, Hashable {
    var id: String
    var nombre: String
    var proveedorId: String
    var modelo = ""
    var activo = true
    var codigo = ""
    var costo = ""
    var categoria = "Sistemas"
    /// Página del producto en la tienda.
    var enlace = ""
    /// Para qué sirve, en palabras sencillas.
    var descripcion = ""
    /// Piezas por caja; 0 si se vende suelto.
    var caja = 0
    /// Foto chica (JPEG en base64): viaja con el catálogo a todos los teléfonos.
    var foto = ""
    /// Cómo venía de la nube; nil si es nuevo.
    var original: CamposNube?
    /// "$595.54" → 595.54
    var precio: Double? { Double(costo.filter { $0.isNumber || $0 == "." }) }
}

struct Compra: Identifiable, Equatable {
    var id: String
    var sistemaId: String
    var cantidad: Int
    var clienteId: String?
    var fechaLimite: Date
    var estado: EstadoCompra
    var agregadaPor = ""
    var aprobadaPor: String?
    var compradaEn: Date?
    var recibidaEn: Date?
    var cantidadRecibida: Int?
    /// Cómo venía de la nube; nil si es nuevo.
    var original: CamposNube?
}

let CATEGORIAS = ["Sistemas", "Filtros de repuesto", "Conexiones y accesorios", "Sal"]
