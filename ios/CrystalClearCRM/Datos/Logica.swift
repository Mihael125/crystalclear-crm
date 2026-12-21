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
            fecha = cal.date(byAdding: .day, value: 1, to: fecha) ?? fecha.addingTimeInterval(86_400)
            let dia = cal.component(.weekday, from: fecha) // 1 = domingo, 7 = sábado
            if dia != 1 && dia != 7 { faltan -= 1 }
        }
        return fecha
    }

    static func a(_ dia: Date, hora: Int, minuto: Int = 0) -> Date {
        Fechas.calendario.date(bySettingHour: hora, minute: minuto, second: 0, of: dia) ?? dia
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
    /// Lo aprobado nunca desaparece de la lista: si el sistema o el proveedor ya no existen, sale en "Sin proveedor".
    static func armar(compras: [Compra], sistemas: [Sistema], proveedores: [Proveedor], clientes: [Cliente]) -> [GrupoProveedor] {
        // Al abrir la app el catálogo puede llegar después que las compras.
        guard !sistemas.isEmpty, !proveedores.isEmpty else { return [] }
        let sistemaPorId = Dictionary(sistemas.map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })
        let proveedorPorId = Dictionary(proveedores.map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })
        let clientePorId = Dictionary(clientes.map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })
        let sinProveedor = Proveedor(id: "", nombre: "Sin proveedor")
        func sistema(_ id: String) -> Sistema {
            sistemaPorId[id] ?? Sistema(id: id, nombre: "Sistema que ya no está en el catálogo", proveedorId: "")
        }
        func proveedor(_ k: Compra) -> String {
            let id = sistema(k.sistemaId).proveedorId
            return proveedorPorId[id] == nil ? "" : id
        }
        let aprobadas = compras.filter { $0.estado == .APROBADA }
        let porProveedor: [String: [Compra]] = Dictionary(grouping: aprobadas, by: proveedor)
        var grupos: [GrupoProveedor] = []
        for (provId, delProveedor) in porProveedor {
            var lineas: [LineaLista] = []
            for (sid, mismas) in Dictionary(grouping: delProveedor, by: { $0.sistemaId }) {
                guard let vence = mismas.map(\.fechaLimite).min() else { continue }
                let suyos: [Cliente] = mismas.compactMap { k in k.clienteId.flatMap { clientePorId[$0] } }
                // La compra de un cliente que se eliminó queda para inventario.
                let inventario = mismas.contains { k in k.clienteId.flatMap { clientePorId[$0] } == nil }
                lineas.append(LineaLista(sistema: sistema(sid), cantidad: mismas.reduce(0) { $0 + $1.cantidad },
                                         clientes: suyos, paraInventario: inventario, fechaLimite: vence, compras: mismas))
            }
            lineas.sort { ($0.fechaLimite, $0.sistema.nombre, $0.id) < ($1.fechaLimite, $1.sistema.nombre, $1.id) }
            grupos.append(GrupoProveedor(proveedor: proveedorPorId[provId] ?? sinProveedor, lineas: lineas))
        }
        return grupos.sorted {
            ($0.lineas.first?.fechaLimite ?? .distantFuture, $0.proveedor.nombre) < ($1.lineas.first?.fechaLimite ?? .distantFuture, $1.proveedor.nombre)
        }
    }
}

// MARK: - Organizadores sin IA (cliente rápido y compra rápida)

enum Organizador {
    static func normalizar(_ t: String) -> String {
        t.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "es")).lowercased()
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
    // Palabras que no van dentro del nombre de una calle: "2 filtros para el Dr. Ruiz" no es una dirección.
    private static let noCalle = "(?!(?:para|por|con|que|quiere|quieren|vive|viven|en|es|su|sus|tiene|tienen|y|sistemas?|filtros?|suavizador(?:es)?|hijos?|personas?|a[ñn]os?|llamar\\w*|tel|telefono|teléfono|cel|celular|casas?|am|pm|a|p)\\b)"
    private static let palabraCalle = "[A-Za-zÀ-ÿ0-9'’.-]+"
    private static let esp = "[ \\t\\u00A0]+"
    private static let numeroCasa = #"(?<![\d.,:$-])\b\d{1,6}"#
    private static let rumbo = "(?:(?:[NSEW]\\.?|North|South|East|West)[ \\t\\u00A0]+)?"
    private static let rumboFinal = "(?:[ \\t\\u00A0]+(?-i:NE|NW|SE|SW|N|S|E|W)\\b)?"
    private static let unidad = #"(?:,?[ \t]*(?:(?:Apt|Apartment|Apartamento|Departamento|Depto|Unit|Suite|Ste)\b\.?[ \t]*#?|#)[ \t]*[A-Za-z0-9-]+)?"#

    private static func expresion(_ patron: String) -> NSRegularExpression {
        do { return try NSRegularExpression(pattern: patron, options: [.caseInsensitive]) }
        catch { preconditionFailure("Patrón mal escrito: \(patron)") }
    }
    private static let reTelefono = expresion(#"(?<!\d)(?:\+?1[\s.–-]{0,3})?\(?([2-9]\d{2})\)?[\s.–-]{0,3}(\d{3})[\s.–-]{0,3}(\d{4})(?!\d)"#)
    private static let reCorreo = expresion(#"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"#)
    private static let reTitulo = expresion(#"\b(sra?|srta|dra?|ing|lic)\."#)
    /// "28000 FM 2978 Rd", "21500 State Highway 249": el número de la carretera es parte de la calle.
    private static let reCarretera = expresion(numeroCasa + esp + rumbo
        + #"(?:F\.?[ ]?M\.?|State[ ]+(?:Highway|Hwy|Loop)|SH|US|Highway|Hwy|County[ ]+(?:Road|Rd)|CR|Interstate|IH?|Loop)[ -]*\d{1,4}\b(?:[ ]+(?:Road|Rd)\b\.?)?"# + rumboFinal + unidad)
    private static let reDireccion = expresion(numeroCasa + esp + rumbo + "(?:" + noCalle + palabraCalle + esp + "){1,5}" + sufijosCalle + #"\b\.?"# + rumboFinal + unidad)
    /// Sin "St" ni "Dr", pero con la ciudad después: "12345 Oak Hill, Tomball".
    private static let reAntesDeCiudad = expresion(#"(?<![\d.,:$-])\b\d{3,6}"# + "(?:" + esp + noCalle + palabraCalle + "){1,4}"
        + #"(?=[ \t]*[,\n]?[ \t]*(?:(?:en|in)[ \t]+)?(?:"# + patronCiudades + #")\b)"#)
    /// Sin "St" ni ciudad, pero dicho como dirección: "vive en 12345 Oak Hill".
    private static let reViveEn = expresion(#"(?:\bviven? en(?: el| la)?|\bdirecci[oó]n(?: es)?:?|\bdomicilio:?)[ \t]+(\d{2,6}(?:"# + esp + noCalle + palabraCalle + #"){1,4})(?=[ \t]*(?:[,.;|\n]|$))"#)
    private static let reCalle = expresion(#"\b(?:calle|avenida)"# + "(?:" + esp + noCalle + palabraCalle + "){1,4}?" + esp + #"(?:(?:n[uú]mero|no\.?)[ ]+|#[ ]*)?\d{1,6}\b"#)
    /// Lo que sigue a la calle: ciudad (de la zona, o cualquiera si después dice TX), estado y código postal.
    private static let reCola = expresion(#"^[\s,.]*(?:(?:en|in)\s+)?(?:("# + patronCiudades + #")\b|((?:"# + noCalle + #"[A-Za-zÀ-ÿ'’-]+[ ]+){0,2}"# + noCalle
        + #"(?!(?:TX|Texas|Tejas)\b)[A-Za-zÀ-ÿ'’-]+)(?=[\s,]+(?:TX|Texas|Tejas)\b))?[\s,]*(?:(?:TX|Texas|Tejas)\b\.?)?[\s,]*(?:(\d{5})(?!\d)(?:-\d{4})?)?"#)
    private static let reEnCiudad = expresion(#"\b(?:en|in|ciudad:?|city:?)\s+("# + patronCiudades + #")\b"#)
    private static let reCiudad = expresion(#"\b("# + patronCiudades + #")\b"#)
    private static let reSeLlama = expresion(#"\b(?:se llama|me llamo|nombre(?: es)?\s*:?|soy)\s+([^,.;|\n\d]+)"#)

    private static func todo(_ t: String) -> NSRange { NSRange(location: 0, length: (t as NSString).length) }
    private static func tapar(_ r: NSRange, en t: String) -> String {
        (t as NSString).replacingCharacters(in: r, with: String(repeating: "|", count: r.length))
    }
    /// Tapa sin mover de lugar lo demás: las posiciones siguen siendo las del texto original.
    private static func tapar(_ re: NSRegularExpression, en t: String) -> String {
        re.matches(in: t, range: todo(t)).reduce(t) { tapar($1.range, en: $0) }
    }
    private static func grupo(_ m: NSTextCheckingResult, _ i: Int, _ t: String) -> String {
        m.range(at: i).location == NSNotFound ? "" : (t as NSString).substring(with: m.range(at: i))
    }
    private static func direccion(en t: String) -> NSRange? {
        for re in [reCarretera, reDireccion, reAntesDeCiudad] {
            if let m = re.firstMatch(in: t, range: todo(t)) { return m.range }
        }
        if let m = reViveEn.firstMatch(in: t, range: todo(t)) { return m.range(at: 1) }
        return reCalle.firstMatch(in: t, range: todo(t))?.range
    }

    /// Cliente rápido: saca teléfono, dirección, ciudad, correo, nombre y "lo refirió X".
    static func cliente(_ texto: String) -> Cliente {
        // Primero el correo: "juan8325550187@gmail.com" no trae un teléfono.
        let correo = reCorreo.firstMatch(in: texto, range: todo(texto)).map { grupo($0, 0, texto) } ?? ""
        var resto = tapar(reCorreo, en: texto)
        // "Sr. Roberto": el punto no termina la frase.
        for m in reTitulo.matches(in: resto, range: todo(resto)) {
            resto = (resto as NSString).replacingCharacters(in: NSRange(location: m.range.location + m.range.length - 1, length: 1), with: " ")
        }
        let telefono = reTelefono.firstMatch(in: resto, range: todo(resto)).map { "(\(grupo($0, 1, resto))) \(grupo($0, 2, resto))-\(grupo($0, 3, resto))" } ?? ""
        resto = tapar(reTelefono, en: resto)

        var calle = "", ciudad = "", zip = ""
        func leerCola(desde: Int) {
            guard let c = reCola.firstMatch(in: resto, range: NSRange(location: desde, length: (resto as NSString).length - desde)) else { return }
            ciudad = grupo(c, 1, resto).isEmpty ? grupo(c, 2, resto) : grupo(c, 1, resto)
            zip = grupo(c, 3, resto)
            if c.range.length > 0 && !(ciudad + zip).isEmpty { resto = tapar(c.range, en: resto) }
        }
        if let r = direccion(en: resto) {
            calle = (resto as NSString).substring(with: r).trimmingCharacters(in: CharacterSet(charactersIn: " ,."))
            leerCola(desde: r.location + r.length)
            resto = tapar(r, en: resto)
        }

        var referido = ""
        let re = #"(?:[Rr]efiri[oó]|[Rr]eferid[oa] (?:por|de)|[Rr]ecomend[oó]|[Rr]ecomendad[oa] (?:por|de))\s+((?:mi |su |el |la )?[A-ZÁÉÍÓÚÑ][\wáéíóúñ]+(?:\s+[A-ZÁÉÍÓÚÑ][\wáéíóúñ]+)?)"#
        if let m = try? NSRegularExpression(pattern: re).firstMatch(in: resto, range: todo(resto)) { referido = grupo(m, 1, resto) }

        var nombre = sacarNombre(resto)
        if ciudad.isEmpty {
            // "Roberto Salinas Tomball": la ciudad quedó pegada al nombre. "Katy López" sí es un nombre.
            for c in ciudadesZona where nombre.lowercased().hasSuffix(" " + c.lowercased()) {
                let antes = String(nombre.dropLast(c.count + 1))
                if antes.contains(" ") { nombre = antes; break }
            }
            var busca = resto
            for n in [nombre, referido] where !n.isEmpty {
                let r = (busca as NSString).range(of: n, options: .caseInsensitive)
                if r.location != NSNotFound { busca = tapar(r, en: busca) }
            }
            if let m = reEnCiudad.firstMatch(in: busca, range: todo(busca)) ?? reCiudad.firstMatch(in: busca, range: todo(busca)) {
                leerCola(desde: m.range(at: 1).location)
            }
        }
        if let oficial = ciudadesZona.first(where: { $0.lowercased() == ciudad.lowercased() }) { ciudad = oficial }
        if !zip.isEmpty { ciudad = ciudad.isEmpty ? "TX \(zip)" : "\(ciudad), TX \(zip)" }

        return Cliente(id: UUID().uuidString, nombre: nombre, telefono: telefono, correo: correo,
                       direccion: calle, ciudad: ciudad,
                       origen: referido.isEmpty ? origen(texto) : "Referido", referidoPor: referido,
                       sistemaInteres: interes(texto),
                       notas: texto.trimmingCharacters(in: .whitespacesAndNewlines))
    }

    /// `t` ya trae tapados con "|" el correo, los teléfonos y la dirección.
    private static func sacarNombre(_ t: String) -> String {
        func partes(_ s: String) -> [String] { s.split(whereSeparator: { ",.;|\n".contains($0) }).map(String.init) }
        // Normalmente son las primeras palabras, antes de cualquier dato.
        let inicio = String(t.prefix { $0 != "|" && !("0"..."9").contains($0) })
        for p in partes(inicio) {
            let n = nombreLimpio(p)
            if !n.isEmpty { return n }
        }
        if let m = reSeLlama.firstMatch(in: t, range: todo(t)) {
            let n = nombreLimpio(grupo(m, 1, t))
            if !n.isEmpty { return n }
        }
        // Empezó por el teléfono: "832 555 0187 Roberto Salinas". Solo cuenta si viene con mayúsculas.
        let sinNumeros: [Character] = t.map { ("0"..."9").contains($0) ? "|" : $0 }
        for (i, p) in partes(String(sinNumeros)).filter({ !$0.trimmingCharacters(in: .whitespaces).isEmpty }).enumerated() {
            let n = nombreLimpio(p)
            let fuertes = n.split(separator: " ").map(String.init).filter { !particulas.contains(normalizar($0)) }
            guard !fuertes.isEmpty, i == 0 || fuertes.count >= 2, fuertes.allSatisfy({ p.contains($0) }),
                  origen(p).isEmpty, interes(p).isEmpty,
                  !ciudadesZona.contains(where: { normalizar($0) == normalizar(n) }) else { continue }
            return n
        }
        return ""
    }

    private static let palabrasRelleno: Set<String> = ["cliente", "nuevo", "nueva", "nombre", "se", "llama", "llamo", "es", "el", "la", "senor", "senora", "sr", "sra", "srta",
        "agrega", "agregar", "apunta", "anota", "hola", "soy", "mi", "buenas", "buenos", "dias", "tardes", "noches", "hable", "con", "llamar", "llamarle", "a", "al", "prospecto", "contacto"]
    private static let palabrasCorte: Set<String> = ["vive", "viven", "tel", "telefono", "cel", "celular", "movil", "numero", "direccion", "domicilio", "calle", "correo", "email", "whatsapp",
        "quiere", "quieren", "necesita", "necesitan", "esta", "en", "lo", "le", "me", "con", "su", "que", "referido", "referida", "recomendado", "recomendada", "interesado", "interesada",
        "interesados", "busca", "cita", "tiene", "tienen", "pidio", "pide", "dice", "llego", "por", "para", "llamo", "llamar", "llamarle", "llamarlo", "llamarla", "llamarles", "llamenle", "llamale",
        "llamen", "hablarle", "marcarle", "hoy", "manana", "pasado", "proxima", "domingo", "lunes", "martes", "miercoles", "jueves", "viernes", "sabado",
        "facebook", "instagram", "google", "tiktok"]
    private static let particulas: Set<String> = ["de", "del", "la", "las", "los", "y"]

    /// Quita "cliente nuevo", "se llama"… y se detiene en palabras como "vive" o "teléfono".
    static func nombreLimpio(_ t: String) -> String {
        var salida: [String] = []
        for p in t.split(whereSeparator: { $0 == " " || $0 == ":" }).map(String.init) {
            let n = normalizar(p).trimmingCharacters(in: .punctuationCharacters)
            if !n.contains(where: { $0.isLetter }) || (salida.isEmpty && palabrasRelleno.contains(n)) { continue }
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

    private static func cambiar(_ t: String, _ patron: String, _ por: String) -> String {
        t.replacingOccurrences(of: patron, with: por, options: .regularExpression)
    }
    private static let partesDelDia = #"\b(?:de|por|en) la (manana|tarde|noche)\b"#

    /// El día de la semana que se dijo: primero el de "para el viernes", si no, el primero que salga.
    private static func diaSemana(_ palabras: [String]) -> Int? {
        var primero: Int?
        for (i, p) in palabras.enumerated() {
            guard let n = diasSemana[p] else { continue }
            if palabras[max(0, i - 3)..<i].contains("para") { return n }
            primero = primero ?? n
        }
        return primero
    }

    /// "llamarle el martes a las 3" → esa fecha. nil si el texto no dice cuándo llamar.
    static func fechaLlamada(_ texto: String, ahora: Date = Date()) -> Date? {
        var t = normalizar(texto).replacingOccurrences(of: "\n", with: ". ")
        // "8 p. m." y "6.30" llevan puntos que no terminan la frase.
        t = cambiar(t, #"(\d)\s*([ap])\s?\.?\s?m\b\.?"#, "$1 $2m")
        t = cambiar(t, #"\b(a las? \d{1,2})\.(\d{2})\b"#, "$1:$2")
        for (nombre, n) in numeros where n <= 12 { t = cambiar(t, #"\b(a las?) "# + nombre + #"\b"#, "$1 \(n)") }
        guard let r = t.range(of: #"\b(llamar(le|lo|la|les)?|llamenle|llamale|llamen|hablarle|marcarle)\b[^.]*"#, options: .regularExpression) else { return nil }
        let despues = momento(String(t[r]), ahora)
        if despues.dia != nil { return despues.fecha }
        // "mañana llamarle a las 3": el día se dijo antes, en la misma frase.
        let antes = t[..<r.lowerBound].split(omittingEmptySubsequences: false, whereSeparator: { ",.;".contains($0) }).last.map(String.init) ?? ""
        return momento(antes + " " + String(t[r]), ahora).fecha
    }

    private static func momento(_ original: String, _ ahora: Date) -> (dia: Date?, fecha: Date?) {
        var t = original
        var hora = 10, minuto = 0
        var parte = "", conHora = false
        for patron in [#"\ba las? (\d{1,2})(?::(\d{2}))?(?:\s*y (media|cuarto))?\s*((?:de|por|en) la (?:manana|tarde|noche)|am\b|pm\b)?"#,
                       #"\b(\d{1,2})(?::(\d{2}))?(?:\s*y (media|cuarto))?\s*(am|pm)\b"#] {
            guard let m = expresion(patron).firstMatch(in: t, range: todo(t)), let h = Int(grupo(m, 1, t)), h <= 23 else { continue }
            hora = h
            conHora = true
            minuto = min(59, Int(grupo(m, 2, t)) ?? 0)
            if grupo(m, 3, t) == "media" { minuto = 30 }
            if grupo(m, 3, t) == "cuarto" { minuto = 15 }
            parte = grupo(m, 4, t)
            t = (t as NSString).replacingCharacters(in: m.range, with: " ")
            break
        }
        // "el martes en la mañana" habla de la hora, no del día de mañana.
        if let r = t.range(of: partesDelDia, options: .regularExpression) {
            if parte.isEmpty { parte = String(t[r]) }
            t = cambiar(t, partesDelDia, " ")
        }
        let deTarde = parte.contains("tarde") || parte.contains("noche") || parte == "pm"
        let deManana = parte.contains("manana") || parte == "am"
        if !conHora { hora = parte.contains("noche") ? 19 : deTarde ? 16 : 10 }
        else if hora < 12 && (deTarde || (!deManana && hora < 8)) { hora += 12 }

        let dichas = palabras(t)
        let p = " " + dichas.joined(separator: " ") + " "
        let cal = Fechas.calendario
        let base = cal.startOfDay(for: ahora)
        var dia: Date?
        if p.contains(" pasado manana ") { dia = cal.date(byAdding: .day, value: 2, to: base) }
        else if p.contains(" manana ") { dia = cal.date(byAdding: .day, value: 1, to: base) }
        else if p.contains(" hoy ") { dia = base }
        else if p.contains(" proxima semana ") || p.contains(" semana que viene ") { dia = cal.date(byAdding: .day, value: 7, to: base) }
        else if let n = diaSemana(dichas) {
            dia = cal.nextDate(after: base, matching: DateComponents(weekday: n), matchingPolicy: .nextTime)
        }
        guard let dia else { return (nil, nil) }
        var f = Seguimiento.a(dia, hora: hora, minuto: minuto)
        // Son las 4 y dice "hoy a las 8": es a las 8 de la noche.
        if dia == base, conHora, parte.isEmpty, hora < 12, f <= ahora { f = Seguimiento.a(dia, hora: hora + 12, minuto: minuto) }
        return (dia, f > ahora ? f : nil)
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
                                  "siete": 7, "ocho": 8, "nueve": 9, "diez": 10, "once": 11, "doce": 12,
                                  "trece": 13, "catorce": 14, "quince": 15, "dieciseis": 16, "diecisiete": 17, "dieciocho": 18, "diecinueve": 19, "veinte": 20]
    private static let diasSemana = ["domingo": 1, "lunes": 2, "martes": 3, "miercoles": 4, "jueves": 5, "viernes": 6, "sabado": 7]
    private static let vacias: Set<String> = ["de", "del", "la", "el", "los", "las", "para", "con", "sin", "y", "a", "en",
                                              "un", "una", "por", "sistema", "sistemas", "todo", "favor", "comprar", "pedir", "necesito"]
    /// Palabras que dicen cuándo, no qué comprar.
    private static let deTiempo: Set<String> = ["hoy", "manana", "pasado", "proxima", "proximo", "semana", "que", "viene", "este", "esta", "tarde", "noche", "urgente", "gracias"]

    static func fecha(del texto: String, hoy: Date = Date()) -> Date {
        let dichas = palabras(cambiar(normalizar(texto), partesDelDia, " "))
        let t = " " + dichas.joined(separator: " ") + " "
        let cal = Fechas.calendario
        let base = cal.startOfDay(for: hoy)
        func en(_ dias: Int) -> Date { cal.date(byAdding: .day, value: dias, to: base) ?? base }
        if t.contains(" pasado manana ") { return en(2) }
        if t.contains(" manana ") { return en(1) }
        if t.contains(" hoy ") { return base }
        if let dia = diaSemana(dichas) {
            return cal.nextDate(after: base, matching: DateComponents(weekday: dia), matchingPolicy: .nextTime) ?? base
        }
        return en(7)
    }

    /// Lo que va antes de "para": el producto. Lo de después es el cliente o la fecha.
    private static func antesDePara(_ norm: String) -> String {
        guard let r = norm.range(of: #"\bpara\b"#, options: .regularExpression) else { return norm }
        return String(norm[..<r.lowerBound])
    }

    private static func cantidad(_ seg: String, _ sistema: Sistema?) -> Int {
        var s = normalizar(seg)
        // Los números del código ("CCW-150") y de las medidas ("40 libras", "3/4", "2.5") no son la cantidad.
        if let c = sistema?.codigo, !c.isEmpty { s = s.replacingOccurrences(of: normalizar(c), with: " ") }
        let producto = antesDePara(s)
        if palabras(producto).contains(where: { !vacias.contains($0) }) { s = producto }
        s = cambiar(s, #"\d+\s*(?:x|/)\s*\d+|\d+[.,]\d+"#, " ")
        s = cambiar(s, #"\b\d+\s*(?:lbs?|libras?|gpd|gpm|pulgadas?|micras?|micrones|etapas?|galones|pies|cu|kg|kilos?)\b"#, " ")
        let dichas = palabras(s)
        if let i = dichas.firstIndex(where: { $0 == "docena" || $0 == "docenas" }) {
            let previa = i > 0 ? dichas[i - 1] : ""
            return previa == "media" ? 6 : 12 * min(80, max(1, Int(previa) ?? numeros[previa] ?? 1))
        }
        let delNombre = Set(palabras((sistema?.nombre ?? "") + " " + (sistema?.modelo ?? "")))
        for (i, p) in dichas.enumerated() {
            // "Big Blue 20" es el nombre del producto; "20 Big Blue" sí es la cantidad.
            if let n = Int(p), n > 0, n < 1000, i == 0 || !delNombre.contains(p) { return n }
            if let n = numeros[p] { return n }
        }
        return 1
    }

    static func buscarSistema(_ seg: String, _ catalogo: [Sistema]) -> Sistema? { mejorSistema(seg, catalogo)?.sistema }

    /// `parecido` dice cuánto de lo dicho coincide (0 a 1), sin contar código ni tamaño.
    private static func mejorSistema(_ seg: String, _ catalogo: [Sistema]) -> (sistema: Sistema, parecido: Double, porCodigo: Bool)? {
        let norm = normalizar(seg)
        // El código más largo gana: "KV3007-01" también contiene "KV3007".
        let porCodigo = catalogo.filter { $0.activo && $0.codigo.count >= 3 && norm.contains(normalizar($0.codigo)) }.max { $0.codigo.count < $1.codigo.count }
        if let porCodigo { return (porCodigo, 1, true) }
        let deCantidad: Set<String> = Set(numeros.keys).union(["docena", "docenas", "media"])
        let del = Set(palabras(antesDePara(norm)).filter { !vacias.contains($0) && !deTiempo.contains($0) && !deCantidad.contains($0) && Int($0) == nil })
        guard !del.isEmpty else { return nil }
        let tamanos = decimales(seg)
        var mejor: (sistema: Sistema, parecido: Double, porCodigo: Bool)?
        var puntos = 0.0
        for s in catalogo where s.activo {
            let suyas = Set(palabras(s.nombre + " " + s.modelo).filter { !vacias.contains($0) })
            guard !suyas.isEmpty else { continue }
            var aciertos = 0.0
            for w in del {
                if suyas.contains(w) { aciertos += 1 }
                else if suyas.contains(where: { $0.count >= 4 && w.count >= 4 && ($0.hasPrefix(String(w.prefix(5))) || w.hasPrefix(String($0.prefix(5)))) }) { aciertos += 0.8 }
            }
            // Pesa más cuánto de lo dicho coincide que lo largo del nombre en el catálogo.
            let parecido = 0.7 * aciertos / Double(del.count) + 0.3 * aciertos / Double(suyas.count)
            var p = parecido
            // Si se dijo un tamaño (1.5, 2.5…), gana el sistema de ese tamaño.
            if !tamanos.isEmpty, p > 0 { p += tamanos.isDisjoint(with: decimales(s.nombre + " " + s.modelo)) ? -0.1 : 1 }
            if p > puntos { puntos = p; mejor = (s, parecido, false) }
        }
        return puntos >= 0.35 ? mejor : nil
    }

    private static func decimales(_ t: String) -> Set<String> {
        let re = try! NSRegularExpression(pattern: #"\d+[.,]\d+"#)
        return Set(re.matches(in: t, range: NSRange(t.startIndex..., in: t)).compactMap { Range($0.range, in: t).map { t[$0].replacingOccurrences(of: ",", with: ".") } })
    }

    private static func buscarCliente(_ seg: String, _ clientes: [Cliente]) -> Cliente? {
        let n = normalizar(seg)
        guard let r = n.range(of: #"\bpara\s"#, options: .regularExpression) else { return nil }
        let despues = String(n[r.upperBound...])
        if despues.hasPrefix("inventario") { return nil }
        let dichas = Set(palabras(despues).filter { !vacias.contains($0) && !deTiempo.contains($0) && diasSemana[$0] == nil })
        guard !dichas.isEmpty else { return nil }
        // Gana el que tenga más palabras iguales; si empatan, el de nombre más corto ("María" antes que "María López").
        var mejor: (cliente: Cliente, iguales: Int, sobran: Int)?
        for c in clientes {
            let suyas = palabras(c.nombre).filter { !vacias.contains($0) }
            let iguales = suyas.filter { dichas.contains($0) }.count
            guard iguales > 0 else { continue }
            let sobran = suyas.count - iguales
            if let m = mejor, (m.iguales, -m.sobran) >= (iguales, -sobran) { continue }
            mejor = (c, iguales, sobran)
        }
        return mejor?.cliente
    }

    /// "ósmosis y suavizador para María" son dos compras. "resina y carbón catalítico" es un solo producto.
    private static func separarPorY(_ seg: String, _ catalogo: [Sistema]) -> [String] {
        guard let r = seg.range(of: #"\s+[yY]\s+"#, options: .regularExpression) else { return [seg] }
        let izq = String(seg[..<r.lowerBound]), der = String(seg[r.upperBound...])
        guard let a = mejorSistema(izq, catalogo), let b = mejorSistema(der, catalogo), a.sistema.id != b.sistema.id else { return [seg] }
        if let junto = mejorSistema(seg, catalogo), !junto.porCodigo, junto.parecido >= min(a.parecido, b.parecido) { return [seg] }
        var primera = izq
        if izq.range(of: #"\bpara\b"#, options: [.regularExpression, .caseInsensitive]) == nil,
           let p = der.range(of: #"\bpara\b"#, options: [.regularExpression, .caseInsensitive]) { primera += " " + String(der[p.lowerBound...]) }
        return [primera] + separarPorY(der, catalogo)
    }

    static func compras(_ texto: String, catalogo: [Sistema], clientes: [Cliente], hoy: Date = Date()) -> [LineaBorrador] {
        let f = fecha(del: texto, hoy: hoy)
        let nombresNumero = numeros.keys.joined(separator: "|")
        var separado = cambiar(texto, #"(\d),(\d)"#, "$1.$2")
        separado = cambiar(separado, #"(?i)\s+y\s+(?=\d|(?:"# + nombresNumero + #"|media docena)\b)"#, ",")
        let segmentos = separado.components(separatedBy: CharacterSet(charactersIn: ",;\n"))
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { seg in palabras(seg).contains { !vacias.contains($0) && !deTiempo.contains($0) && diasSemana[$0] == nil } }
            .flatMap { separarPorY($0, catalogo) }
        return segmentos.map { seg in
            let inventario = normalizar(seg).contains("inventario")
            let sistema = buscarSistema(seg, catalogo)
            return LineaBorrador(textoOriginal: seg, cantidad: cantidad(seg, sistema), sistema: sistema,
                                 cliente: inventario ? nil : buscarCliente(seg, clientes), paraInventario: inventario, fechaLimite: f)
        }
    }
}
