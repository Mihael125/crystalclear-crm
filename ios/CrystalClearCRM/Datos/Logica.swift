import Foundation

// MARK: - Seguimiento: próxima llamada sugerida (igual que en Android)

struct SugerenciaLlamada {
    let fecha: Date
    let motivo: String
    static let minutosAvisoAntes = 15
    var aviso: Date { fecha.addingTimeInterval(TimeInterval(-60 * Self.minutosAvisoAntes)) }
}

enum Seguimiento {
    static func sumarDiasHabiles(_ desde: Date, _ dias: Int) -> Date {
        let cal = Fechas.calendario
        var fecha = cal.startOfDay(for: desde)
        var faltan = dias
        while faltan > 0 {
            fecha = cal.date(byAdding: .day, value: 1, to: fecha)!
            let dia = cal.component(.weekday, from: fecha) // 1 = domingo, 7 = sábado
            if dia != 1 && dia != 7 { faltan -= 1 }
        }
        return fecha
    }

    static func a(_ dia: Date, hora: Int, minuto: Int = 0) -> Date {
        Fechas.calendario.date(bySettingHour: hora, minute: minuto, second: 0, of: dia)!
    }

    private static func horaContraria(_ ahora: Date) -> Int {
        Fechas.calendario.component(.hour, from: ahora) < 12 ? 16 : 10
    }

    static func sugerir(_ r: ResultadoLlamada, ahora: Date, conQuien: ConQuienConsulta = .PAREJA) -> SugerenciaLlamada? {
        switch r {
        case .CONTESTO:
            return .init(fecha: a(sumarDiasHabiles(ahora, 2), hora: 10), motivo: "Seguimiento normal: 2 días hábiles después.")
        case .NO_CONTESTO, .BUZON:
            return .init(fecha: a(sumarDiasHabiles(ahora, 1), hora: horaContraria(ahora)),
                         motivo: "Se vuelve a intentar el siguiente día hábil, a otra hora.")
        case .LO_VA_A_CONSULTAR:
            return .init(fecha: a(sumarDiasHabiles(ahora, 2), hora: 18),
                         motivo: "Le das 2 días hábiles para que lo hable con \(conQuien.enFrase), y la llamada cae en la tarde, cuando es más fácil que estén juntos.")
        case .COTIZADO:
            return .init(fecha: a(sumarDiasHabiles(ahora, 3), hora: 10), motivo: "Le das 3 días hábiles para revisar la cotización.")
        case .VENDIDO, .NO_LE_INTERESA:
            return nil
        }
    }

    static func nuevoEstado(_ actual: EstadoCliente, _ r: ResultadoLlamada) -> EstadoCliente {
        switch r {
        case .LO_VA_A_CONSULTAR: return .CONSULTANDO
        case .COTIZADO: return .COTIZADO
        case .VENDIDO: return .VENDIDO
        case .NO_LE_INTERESA: return .PERDIDO
        case .CONTESTO, .NO_CONTESTO, .BUZON: return actual == .NUEVO ? .POR_LLAMAR : actual
        }
    }
}

// MARK: - Lista de compra exacta

struct LineaLista: Identifiable {
    var id: String { sistema.id }
    let sistema: Sistema
    let cantidad: Int
    let clientes: [Cliente]
    let paraInventario: Bool
    let fechaLimite: Date
    let compras: [Compra]
    func diasRestantes(_ hoy: Date = Date()) -> Int { Fechas.dias(desde: hoy, hasta: fechaLimite) }
    func esUrgente(_ hoy: Date = Date()) -> Bool { diasRestantes(hoy) <= 3 }
}

struct GrupoProveedor: Identifiable {
    var id: String { proveedor.id }
    let proveedor: Proveedor
    let lineas: [LineaLista]
    func comoTexto() -> String {
        var t = "Pedido CrystalClear para \(proveedor.nombre):"
        for l in lineas {
            let codigo = l.sistema.codigo.isEmpty ? "" : " [\(l.sistema.codigo)]"
            t += "\n• \(l.cantidad) × \(l.sistema.nombre)\(codigo)"
        }
        return t
    }
}

enum ListaCompra {
    static func armar(compras: [Compra], sistemas: [Sistema], proveedores: [Proveedor], clientes: [Cliente]) -> [GrupoProveedor] {
        let sistemaPorId = Dictionary(uniqueKeysWithValues: sistemas.map { ($0.id, $0) })
        let proveedorPorId = Dictionary(uniqueKeysWithValues: proveedores.map { ($0.id, $0) })
        let clientePorId = Dictionary(uniqueKeysWithValues: clientes.map { ($0.id, $0) })
        let aprobadas = compras.filter { $0.estado == .APROBADA && sistemaPorId[$0.sistemaId] != nil }
        let porProveedor = Dictionary(grouping: aprobadas) { sistemaPorId[$0.sistemaId]!.proveedorId }
        return porProveedor.compactMap { (provId, delProveedor) -> GrupoProveedor? in
            guard let prov = proveedorPorId[provId] else { return nil }
            let lineas = Dictionary(grouping: delProveedor) { $0.sistemaId }.map { (sid, mismas) in
                LineaLista(
                    sistema: sistemaPorId[sid]!,
                    cantidad: mismas.reduce(0) { $0 + $1.cantidad },
                    clientes: mismas.compactMap { $0.clienteId.flatMap { clientePorId[$0] } },
                    paraInventario: mismas.contains { $0.clienteId == nil },
                    fechaLimite: mismas.map(\.fechaLimite).min()!,
                    compras: mismas
                )
            }.sorted { $0.fechaLimite < $1.fechaLimite }
            return GrupoProveedor(proveedor: prov, lineas: lineas)
        }.sorted { ($0.lineas.first?.fechaLimite ?? .distantFuture) < ($1.lineas.first?.fechaLimite ?? .distantFuture) }
    }
}

// MARK: - Organizadores sin IA (cliente rápido y compra rápida)

enum Organizador {
    static func normalizar(_ t: String) -> String {
        t.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: .current).lowercased()
    }
    static func palabras(_ t: String) -> [String] {
        normalizar(t).components(separatedBy: CharacterSet.alphanumerics.inverted).filter { !$0.isEmpty }
    }

    // ----- Cliente rápido -----

    static let ciudadesZona = ["The Woodlands", "Sugar Land", "League City", "Missouri City", "Jersey Village", "Deer Park", "La Porte",
        "New Caney", "Houston", "Tomball", "Cypress", "Spring", "Katy", "Humble", "Kingwood", "Conroe", "Magnolia", "Pearland",
        "Pasadena", "Baytown", "Friendswood", "Richmond", "Rosenberg", "Atascocita", "Klein", "Montgomery", "Waller", "Hockley",
        "Porter", "Fulshear", "Bellaire", "Stafford", "Channelview", "Crosby", "Huffman", "Willis", "Galveston", "Webster",
        "Seabrook", "Hempstead", "Brookshire", "Manvel", "Alvin", "Splendora", "Pinehurst", "Prairie View", "Aldine", "Copperfield",
        "Bridgeland", "Cinco Ranch", "Shenandoah", "Oak Ridge North", "Dickinson", "Texas City", "Santa Fe", "Kemah", "Sealy",
        "Navasota", "Cleveland", "Dayton", "Mont Belvieu", "South Houston", "Galena Park", "Meadows Place", "West University Place",
        "Hedwig Village", "Spring Valley", "Bunker Hill Village", "Piney Point Village", "Hunters Creek Village", "Nassau Bay",
        "Clear Lake", "Rosharon", "Needville", "Sienna"]
    private static let sufijosCalle = "(?:Street|St|Road|Rd|Drive|Dr|Lane|Ln|Avenue|Ave|Av|Boulevard|Blvd|Court|Ct|Way|Parkway|Pkwy|Circle|Cir|Trail|Trl|Highway|Hwy|Freeway|Fwy|Loop|Place|Pl|Terrace|Ter|Crossing|Xing|Bend|Cove|Cv|Run|Path|Pass|Point|Pt|Ridge|Square|Sq|Hollow|Holw|Landing|Ldg|Manor|Walk|Row|Alley|Aly|Expressway|Expy|Trace|Trce|Plaza|Plz)"
    private static var patronCiudades: String {
        ciudadesZona.sorted { $0.count > $1.count }.map { NSRegularExpression.escapedPattern(for: $0) }.joined(separator: "|")
    }
    private static let reTelefono = try! NSRegularExpression(pattern: #"(\+?1[\s.-]?)?\(?(\d{3})\)?[\s.-]?(\d{3})[\s.-]?(\d{4})"#)
    private static let reDireccion = try! NSRegularExpression(
        pattern: #"\b\d{1,6}\s+(?:[NSEW]\.?\s+|North\s+|South\s+|East\s+|West\s+)?(?:[A-Za-zÀ-ÿ0-9'.-]+\s+){0,4}"# + sufijosCalle +
            #"\b\.?(?:,?\s*(?:Apt|Apartment|Unit|Suite|Ste|#)\.?\s*#?\s*[A-Za-z0-9-]+)?"#, options: [.caseInsensitive])
    private static let reCola = try! NSRegularExpression(
        pattern: #"^\s*,?\s*(?:("# + patronCiudades + #")\b)?\s*,?\s*(?:(?:TX|Texas)\b\.?)?\s*,?\s*(\d{5})?(?:-\d{4})?"#, options: [.caseInsensitive])
    private static let reCiudad = try! NSRegularExpression(pattern: #"\b("# + patronCiudades + #")\b"#, options: [.caseInsensitive])
    private static let reCorreo = try! NSRegularExpression(pattern: #"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"#)

    /// Cliente rápido: saca teléfono, dirección, ciudad, correo, nombre y "lo refirió X".
    static func cliente(_ texto: String) -> Cliente {
        let ns = texto as NSString
        let todo = NSRange(location: 0, length: ns.length)
        var telefono = ""
        var resto = texto
        let tel = reTelefono.firstMatch(in: texto, range: todo)
        if let tel {
            telefono = "(\(ns.substring(with: tel.range(at: 2)))) \(ns.substring(with: tel.range(at: 3)))-\(ns.substring(with: tel.range(at: 4)))"
            resto = ns.replacingCharacters(in: tel.range, with: String(repeating: " ", count: tel.range.length))
        }
        let nr = resto as NSString
        var direccion = "", ciudad = "", zip = ""
        let dir = reDireccion.firstMatch(in: resto, range: NSRange(location: 0, length: nr.length))
        if let dir {
            direccion = nr.substring(with: dir.range).trimmingCharacters(in: CharacterSet(charactersIn: " ,."))
            let desde = dir.range.location + dir.range.length
            if let c = reCola.firstMatch(in: resto, range: NSRange(location: desde, length: nr.length - desde)) {
                if c.range(at: 1).location != NSNotFound { ciudad = nr.substring(with: c.range(at: 1)) }
                if c.range(at: 2).location != NSNotFound { zip = nr.substring(with: c.range(at: 2)) }
            }
        }
        if ciudad.isEmpty, let c = reCiudad.firstMatch(in: resto, range: NSRange(location: 0, length: nr.length)) {
            ciudad = nr.substring(with: c.range(at: 1))
        }
        if let oficial = ciudadesZona.first(where: { $0.lowercased() == ciudad.lowercased() }) { ciudad = oficial }
        if !zip.isEmpty { ciudad = ciudad.isEmpty ? "TX \(zip)" : "\(ciudad), TX \(zip)" }
        let correo = reCorreo.firstMatch(in: texto, range: todo).map { ns.substring(with: $0.range) } ?? ""

        // El nombre son las primeras palabras, antes de cualquier número, teléfono o dirección.
        var corte = ns.length
        if let tel { corte = min(corte, tel.range.location) }
        if let dir { corte = min(corte, dir.range.location) }
        let digito = ns.rangeOfCharacter(from: .decimalDigits)
        if digito.location != NSNotFound { corte = min(corte, digito.location) }
        let inicio = ns.substring(to: corte)
        let primero = inicio.split(whereSeparator: { ",.\n".contains($0) }).first.map(String.init) ?? inicio
        let nombre = primero.split(separator: " ").prefix(3).joined(separator: " ").trimmingCharacters(in: .whitespaces)

        var referido = ""
        if let r = texto.range(of: #"refiri[oó]\s+[A-ZÁÉÍÓÚÑ][\wáéíóúñ]+(\s+[A-ZÁÉÍÓÚÑ][\wáéíóúñ]+)?"#, options: .regularExpression) {
            referido = String(texto[r]).components(separatedBy: " ").dropFirst().joined(separator: " ")
        }
        return Cliente(id: UUID().uuidString, nombre: nombre, telefono: telefono, correo: correo,
                       direccion: direccion, ciudad: ciudad,
                       origen: referido.isEmpty ? "" : "Referido", referidoPor: referido,
                       notas: texto.trimmingCharacters(in: .whitespacesAndNewlines))
    }

    // ----- Compra rápida -----

    struct LineaBorrador: Identifiable {
        let id = UUID()
        let textoOriginal: String
        var cantidad: Int
        var sistema: Sistema?
        var cliente: Cliente?
        var paraInventario: Bool
        var fechaLimite: Date
    }

    private static let numeros = ["un": 1, "una": 1, "uno": 1, "dos": 2, "tres": 3, "cuatro": 4, "cinco": 5, "seis": 6,
                                  "siete": 7, "ocho": 8, "nueve": 9, "diez": 10, "once": 11, "doce": 12]
    private static let diasSemana = ["domingo": 1, "lunes": 2, "martes": 3, "miercoles": 4, "jueves": 5, "viernes": 6, "sabado": 7]
    private static let vacias: Set<String> = ["de", "del", "la", "el", "los", "las", "para", "con", "sin", "y", "a", "en",
                                              "un", "una", "por", "sistema", "sistemas", "todo", "favor", "comprar", "pedir", "necesito"]

    static func fecha(del texto: String, hoy: Date = Date()) -> Date {
        let t = " " + normalizar(texto) + " "
        let cal = Fechas.calendario
        let base = cal.startOfDay(for: hoy)
        if t.contains(" pasado manana ") { return cal.date(byAdding: .day, value: 2, to: base)! }
        if t.contains(" manana ") { return cal.date(byAdding: .day, value: 1, to: base)! }
        if t.contains(" hoy ") { return base }
        for (nombre, dia) in diasSemana where t.contains(" \(nombre) ") {
            return cal.nextDate(after: base, matching: DateComponents(weekday: dia), matchingPolicy: .nextTime) ?? base
        }
        if t.contains("proxima semana") || t.contains("semana que viene") { return cal.date(byAdding: .day, value: 7, to: base)! }
        return cal.date(byAdding: .day, value: 7, to: base)!
    }

    private static func cantidad(_ s: String) -> Int {
        for p in palabras(s) {
            if let n = Int(p), n > 0, n < 1000 { return n }
            if let n = numeros[p] { return n }
        }
        return 1
    }

    static func buscarSistema(_ seg: String, _ catalogo: [Sistema]) -> Sistema? {
        let norm = normalizar(seg)
        if let s = catalogo.first(where: { !$0.codigo.isEmpty && norm.contains(normalizar($0.codigo)) }) { return s }
        let del = Set(palabras(seg).filter { !vacias.contains($0) && Int($0) == nil })
        guard !del.isEmpty else { return nil }
        var mejor: Sistema?
        var puntos = 0.0
        for s in catalogo where s.activo {
            let suyas = Set(palabras(s.nombre + " " + s.modelo).filter { !vacias.contains($0) })
            guard !suyas.isEmpty else { continue }
            let p = del.reduce(0.0) { acc, w in
                if suyas.contains(w) { return acc + 1 }
                if suyas.contains(where: { $0.count >= 4 && w.count >= 4 && ($0.hasPrefix(String(w.prefix(5))) || w.hasPrefix(String($0.prefix(5)))) }) { return acc + 0.8 }
                return acc
            } / Double(suyas.count)
            if p > puntos { puntos = p; mejor = s }
        }
        return puntos >= 0.25 ? mejor : nil
    }

    private static func buscarCliente(_ seg: String, _ clientes: [Cliente]) -> Cliente? {
        let n = normalizar(seg)
        guard let r = n.range(of: "para ") else { return nil }
        let despues = String(n[r.upperBound...])
        if despues.hasPrefix("inventario") { return nil }
        let dichas = Set(palabras(despues).filter { !vacias.contains($0) && diasSemana[$0] == nil })
        guard !dichas.isEmpty else { return nil }
        return clientes.map { c in (c, palabras(c.nombre).filter { dichas.contains($0) }.count) }
            .filter { $0.1 > 0 }.max { $0.1 < $1.1 }?.0
    }

    static func compras(_ texto: String, catalogo: [Sistema], clientes: [Cliente], hoy: Date = Date()) -> [LineaBorrador] {
        let f = fecha(del: texto, hoy: hoy)
        let separado = texto.replacingOccurrences(of: #"\s+y\s+(?=\d|un |una |dos |tres |cuatro |cinco |seis )"#, with: ",", options: .regularExpression)
        let segmentos = separado.components(separatedBy: CharacterSet(charactersIn: ",;\n"))
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { seg in !seg.isEmpty && palabras(seg).contains { !vacias.contains($0) && diasSemana[$0] == nil && $0 != "manana" && $0 != "hoy" } }
        return segmentos.map { seg in
            let inventario = normalizar(seg).contains("inventario")
            return LineaBorrador(textoOriginal: seg, cantidad: cantidad(seg), sistema: buscarSistema(seg, catalogo),
                                 cliente: inventario ? nil : buscarCliente(seg, clientes), paraInventario: inventario, fechaLimite: f)
        }
    }
}
