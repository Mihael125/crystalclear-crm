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
        case .CONSULTANDO: "Lo está consultando"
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

struct Miembro: Identifiable, Equatable {
    var id: String          // correo en minúsculas
    var nombre: String
    var correo: String
    var rol: Rol
    var activo = true
    var telefono = ""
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
    var notas = ""
    var creadoPor = ""
    var creadoEn = Date()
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
}

let CATEGORIAS = ["Sistemas", "Filtros de repuesto", "Conexiones y accesorios", "Sal"]
