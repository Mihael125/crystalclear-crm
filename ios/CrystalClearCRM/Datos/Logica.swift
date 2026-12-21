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
    /// Suma de lo que tiene costo en el catálogo.
    var total: Double { lineas.reduce(0) { $0 + ($1.sistema.precio ?? 0) * Double($1.cantidad) } }
    var sinCosto: Int { lineas.filter { $0.sistema.precio == nil }.count }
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

        // El nombre son las primeras palabras, antes de cualquier número, teléfono, correo o dirección.
        var corte = ns.length
        if !correo.isEmpty { corte = min(corte, ns.range(of: correo).location) }
        if let tel { corte = min(corte, tel.range.location) }
        if let dir { corte = min(corte, dir.range.location) }
        let digito = ns.rangeOfCharacter(from: .decimalDigits)
        if digito.location != NSNotFound { corte = min(corte, digito.location) }
        let inicio = ns.substring(to: corte)
        let primero = inicio.split(whereSeparator: { ",.\n".contains($0) }).first.map(String.init) ?? inicio
        let nombre = nombreLimpio(primero)

        var referido = ""
        let re = #"(?:[Rr]efiri[oó]|[Rr]eferid[oa] (?:por|de)|[Rr]ecomend[oó]|[Rr]ecomendad[oa] (?:por|de))\s+((?:mi |su |el |la )?[A-ZÁÉÍÓÚÑ][\wáéíóúñ]+(?:\s+[A-ZÁÉÍÓÚÑ][\wáéíóúñ]+)?)"#
        if let m = try? NSRegularExpression(pattern: re).firstMatch(in: texto, range: todo) { referido = ns.substring(with: m.range(at: 1)) }
        return Cliente(id: UUID().uuidString, nombre: nombre, telefono: telefono, correo: correo,
                       direccion: direccion, ciudad: ciudad,
                       origen: referido.isEmpty ? origen(texto) : "Referido", referidoPor: referido,
                       sistemaInteres: interes(texto),
                       notas: texto.trimmingCharacters(in: .whitespacesAndNewlines))
    }

    private static let palabrasRelleno: Set<String> = ["cliente", "nuevo", "nueva", "nombre", "se", "llama", "es", "el", "la", "senor", "senora", "sr", "sra", "agrega", "agregar", "apunta"]
    private static let palabrasCorte: Set<String> = ["vive", "viven", "tel", "telefono", "celular", "numero", "direccion", "domicilio", "correo", "email",
        "quiere", "quieren", "necesita", "esta", "en", "lo", "le", "me", "con", "su", "que", "referido", "referida", "recomendado", "recomendada", "interesado", "interesada", "busca", "llamar", "llamarle"]
    private static let particulas: Set<String> = ["de", "del", "la", "las", "los", "y"]

    /// Quita "cliente nuevo", "se llama"… y se detiene en palabras como "vive" o "teléfono".
    static func nombreLimpio(_ t: String) -> String {
        var salida: [String] = []
        for p in t.split(whereSeparator: { $0 == " " || $0 == ":" }).map(String.init) {
            let n = normalizar(p).trimmingCharacters(in: .punctuationCharacters)
            if salida.isEmpty && palabrasRelleno.contains(n) { continue }
            if palabrasCorte.contains(n) || salida.count == 5 { break }
            if !salida.isEmpty, !particulas.contains(n), salida.filter({ !particulas.contains(normalizar($0)) }).count == 3 { break }
            salida.append(particulas.contains(n) && !salida.isEmpty ? p.lowercased() : p == p.lowercased() ? p.capitalizedPrimera : p)
        }
        while let u = salida.last, particulas.contains(normalizar(u)) { salida.removeLast() }
        return salida.joined(separator: " ")
    }

    static func interes(_ texto: String) -> String {
        let t = " " + palabras(texto).joined(separator: " ") + " "
        var r: [String] = []
        if ["toda la casa", "casa completa", "casa entera", "whole home", "whole house", "purificacion"].contains(where: t.contains) { r.append("Purificación de toda la casa") }
        if ["osmosis", "alcalin", " ro "].contains(where: t.contains) { r.append(t.contains("alcalin") ? "Ósmosis inversa alcalina" : "Ósmosis inversa") }
        if ["suavizador", "ablandador", "softener"].contains(where: t.contains) { r.append("Suavizador") }
        return r.joined(separator: " + ")
    }

    static func origen(_ texto: String) -> String {
        let t = " " + palabras(texto).joined(separator: " ") + " "
        for (clave, nombre) in [("facebook", "Facebook"), ("instagram", "Instagram"), ("tiktok", "TikTok"), ("tik tok", "TikTok"), ("google", "Google"),
                                (" pagina web ", "Página web"), ("puerta en puerta", "Puerta en puerta"), (" feria ", "Evento"), (" evento ", "Evento")] where t.contains(clave) { return nombre }
        return ""
    }

    /// "llamarle el martes a las 3" → esa fecha. nil si el texto no dice cuándo llamar.
    static func fechaLlamada(_ texto: String, ahora: Date = Date()) -> Date? {
        var t = normalizar(texto).replacingOccurrences(of: "\n", with: ". ")
        guard let r = t.range(of: #"\b(llamar(le|lo|la|les)?|llamenle|llamale|llamen|hablarle|marcarle)\b[^.]*"#, options: .regularExpression) else { return nil }
        t = String(t[r])
        var hora = 10, minuto = 0
        let ns = t as NSString
        let reHora = try! NSRegularExpression(pattern: #"a las? (\d{1,2})(?::(\d{2}))?(?:\s*(?:y media))?\s*(de la manana|de la tarde|de la noche|am\b|pm\b)?"#)
        if let m = reHora.firstMatch(in: t, range: NSRange(location: 0, length: ns.length)), let h = Int(ns.substring(with: m.range(at: 1))), h <= 23 {
            hora = h
            if m.range(at: 2).location != NSNotFound { minuto = min(59, Int(ns.substring(with: m.range(at: 2))) ?? 0) }
            if ns.substring(with: m.range).contains("y media") { minuto = 30 }
            let parte = m.range(at: 3).location == NSNotFound ? "" : ns.substring(with: m.range(at: 3))
            let deTarde = parte.contains("tarde") || parte.contains("noche") || parte.hasPrefix("p")
            let deManana = parte.contains("manana") || parte.hasPrefix("a")
            if hora < 12 && (deTarde || (!deManana && hora < 8)) { hora += 12 }
            t = ns.replacingCharacters(in: m.range, with: " ")
        }
        let p = " " + palabras(t).joined(separator: " ") + " "
        let cal = Fechas.calendario
        let base = cal.startOfDay(for: ahora)
        var dia: Date?
        if p.contains(" pasado manana ") { dia = cal.date(byAdding: .day, value: 2, to: base) }
        else if p.contains(" manana ") { dia = cal.date(byAdding: .day, value: 1, to: base) }
        else if p.contains(" hoy ") { dia = base }
        else if p.contains(" proxima semana ") || p.contains(" semana que viene ") { dia = cal.date(byAdding: .day, value: 7, to: base) }
        else if let (_, n) = diasSemana.first(where: { p.contains(" \($0.key) ") }) {
            dia = cal.nextDate(after: base, matching: DateComponents(weekday: n), matchingPolicy: .nextTime)
        }
        guard let dia else { return nil }
        let f = Seguimiento.a(dia, hora: hora, minuto: minuto)
        return f > ahora ? f : nil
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
        // "suavizador de 2.5" habla del tamaño, no de la cantidad.
        for p in palabras(s.replacingOccurrences(of: #"\d+[.,]\d+"#, with: " ", options: .regularExpression)) {
            if let n = Int(p), n > 0, n < 1000 { return n }
            if let n = numeros[p] { return n }
        }
        return 1
    }

    static func buscarSistema(_ seg: String, _ catalogo: [Sistema]) -> Sistema? {
        let norm = normalizar(seg)
        if let s = catalogo.first(where: { !$0.codigo.isEmpty && norm.contains(normalizar($0.codigo)) }) { return s }
        // Lo que va después de "para" es el cliente, no el producto.
        let producto = norm.range(of: #"\bpara\b"#, options: .regularExpression).map { String(norm[..<$0.lowerBound]) } ?? norm
        let del = Set(palabras(producto).filter { !vacias.contains($0) && Int($0) == nil })
        guard !del.isEmpty else { return nil }
        let tamanos = decimales(seg)
        var mejor: Sistema?
        var puntos = 0.0
        for s in catalogo where s.activo {
            let suyas = Set(palabras(s.nombre + " " + s.modelo).filter { !vacias.contains($0) })
            guard !suyas.isEmpty else { continue }
            var p = del.reduce(0.0) { acc, w in
                if suyas.contains(w) { return acc + 1 }
                if suyas.contains(where: { $0.count >= 4 && w.count >= 4 && ($0.hasPrefix(String(w.prefix(5))) || w.hasPrefix(String($0.prefix(5)))) }) { return acc + 0.8 }
                return acc
            }
            // Pesa más cuánto de lo dicho coincide que lo largo del nombre en el catálogo.
            p = 0.7 * p / Double(del.count) + 0.3 * p / Double(suyas.count)
            // Si se dijo un tamaño (1.5, 2.5…), gana el sistema de ese tamaño.
            if !tamanos.isEmpty, p > 0 { p += tamanos.isDisjoint(with: decimales(s.nombre + " " + s.modelo)) ? -0.1 : 1 }
            if p > puntos { puntos = p; mejor = s }
        }
        return puntos >= 0.35 ? mejor : nil
    }

    private static func decimales(_ t: String) -> Set<String> {
        let re = try! NSRegularExpression(pattern: #"\d+[.,]\d+"#)
        return Set(re.matches(in: t, range: NSRange(t.startIndex..., in: t)).compactMap { Range($0.range, in: t).map { t[$0].replacingOccurrences(of: ",", with: ".") } })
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
        let separado = texto.replacingOccurrences(of: #"(\d),(\d)"#, with: "$1.$2", options: .regularExpression).replacingOccurrences(of: #"\s+y\s+(?=\d|un |una |dos |tres |cuatro |cinco |seis )"#, with: ",", options: .regularExpression)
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
