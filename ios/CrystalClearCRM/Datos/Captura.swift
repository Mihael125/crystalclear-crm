import Foundation
import CoreGraphics
import ImageIO
import Vision

/// Un renglón leído en la captura. `y` va de 0 (arriba) a 1 (abajo); `alto` es el tamaño de la letra.
struct LineaCaptura: Identifiable, Equatable, Sendable {
    let id: Int
    let texto: String
    var y: Double = 0.5
    var alto: Double = 0.02
}

/// Saca nombre, teléfonos, correo y dirección de una captura de pantalla.
/// Todo se lee dentro del teléfono: la imagen no se sube ni se guarda.
enum Captura {
    enum Falla: Error { case imagenIlegible }

    // MARK: Leer la imagen

    static func leer(_ datos: Data) async throws -> [LineaCaptura] {
        try await Task.detached(priority: .userInitiated) {
            guard let fuente = CGImageSourceCreateWithData(datos as CFData, nil),
                  let imagen = CGImageSourceCreateImageAtIndex(fuente, 0, nil) else { throw Falla.imagenIlegible }
            let props = CGImageSourceCopyPropertiesAtIndex(fuente, 0, nil) as? [CFString: Any]
            let giro = (props?[kCGImagePropertyOrientation] as? UInt32).flatMap(CGImagePropertyOrientation.init(rawValue:)) ?? .up
            let pedido = VNRecognizeTextRequest()
            pedido.recognitionLevel = .accurate
            pedido.recognitionLanguages = ["es-ES", "en-US"]
            pedido.usesLanguageCorrection = false   // "corregir" cambiaría correos y apellidos
            try VNImageRequestHandler(cgImage: imagen, orientation: giro).perform([pedido])
            var piezas: [(texto: String, caja: CGRect)] = []
            for o in pedido.results ?? [] {
                if let t = o.topCandidates(1).first?.string { piezas.append((t, o.boundingBox)) }
            }
            return ordenar(piezas)
        }.value
    }

    /// Orden de lectura: por renglón y, dentro del renglón, de izquierda a derecha.
    static func ordenar(_ piezas: [(texto: String, caja: CGRect)]) -> [LineaCaptura] {
        var renglones: [[(texto: String, caja: CGRect)]] = []
        for p in piezas.sorted(by: { $0.caja.midY > $1.caja.midY }) {
            if let primero = renglones.last?.first, abs(primero.caja.midY - p.caja.midY) < min(primero.caja.height, p.caja.height) * 0.5 {
                renglones[renglones.count - 1].append(p)
            } else { renglones.append([p]) }
        }
        let enOrden = renglones.flatMap { $0.sorted { $0.caja.minX < $1.caja.minX } }
        return enOrden.enumerated().map { i, p in
            LineaCaptura(id: i, texto: p.texto, y: Double(1 - p.caja.midY), alto: Double(p.caja.height))
        }
    }

    // MARK: Entender los datos

    /// `equipo`: sus nombres, teléfonos y correos salen en las conversaciones, pero no son del cliente.
    static func cliente(_ lineas: [LineaCaptura], equipo: [Miembro] = []) -> Cliente {
        let limpias = lineas.map { LineaCaptura(id: $0.id, texto: limpiar($0.texto), y: $0.y, alto: $0.alto) }.filter { !$0.texto.isEmpty }
        let todo = limpias.map(\.texto).joined(separator: ", ")
        let suyos = Set(equipo.map { String($0.telefono.filter(\.isNumber).suffix(10)) })
        let correosSuyos = Set(equipo.map { $0.correo.lowercased() })
        func ajenos(_ t: [String]) -> [String] { t.filter { !suyos.contains($0.filter(\.isNumber)) } }
        let correo = correos(limpias).first { !correosSuyos.contains($0) } ?? ""
        let quien = nombre(limpias, correo: correo, equipo: equipo)
        var tels = ajenos(telefonos(limpias))
        // Si salen varias personas, el teléfono bueno es el que está junto a ese nombre, no el primero de la pantalla.
        let buscado = Organizador.normalizar(quien)
        if tels.count > 1, !quien.isEmpty, let i = limpias.firstIndex(where: { Organizador.normalizar($0.texto).contains(buscado) }),
           let t = ajenos(telefonos(Array(limpias[i...]))).first {
            tels.removeAll { $0 == t }
            tels.insert(t, at: 0)
        }
        // La dirección se busca sin teléfonos ni correos, para que sus números no confundan.
        let sinContacto = limpias.filter { !etiquetas.contains(Organizador.palabras($0.texto).joined(separator: " ")) }.map { quitar(reTelefono, de: quitar(reCorreo, de: $0.texto)) }.joined(separator: ", ")
        let base = Organizador.cliente(sinContacto)
        return Cliente(id: UUID().uuidString, nombre: quien, telefono: tels.first ?? "",
                       otroTelefono: tels.dropFirst().first ?? "", correo: correo, direccion: base.direccion, ciudad: base.ciudad,
                       origen: Organizador.origen(todo), sistemaInteres: Organizador.interes(todo))
    }

    /// Lo escrito o dictado manda; la captura llena lo que falte.
    static func juntar(_ escrito: Cliente, _ leido: Cliente) -> Cliente {
        var c = escrito
        func llenar(_ k: WritableKeyPath<Cliente, String>) { if c[keyPath: k].isEmpty { c[keyPath: k] = leido[keyPath: k] } }
        let campos: [WritableKeyPath<Cliente, String>] = [\.nombre, \.telefono, \.correo, \.direccion, \.ciudad, \.origen, \.sistemaInteres]
        campos.forEach(llenar)
        for t in [leido.telefono, leido.otroTelefono] where !t.isEmpty && t != c.telefono && c.otroTelefono.isEmpty { c.otroTelefono = t }
        return c
    }

    // MARK: Piezas

    // Los datos de la propia empresa salen en muchas capturas: no son del cliente.
    private static let etiquetas: Set<String> = ["city", "ciudad", "state", "estado", "zip", "zip code", "codigo postal", "address", "street address", "direccion",
        "home", "work", "email", "phone", "phone number", "street", "calle", "county", "country"]
    private static let telefonoPropio = "3467949398"
    private static let dominioPropio = "crystalclearwatertech.com"

    private static let reTelefono = try! NSRegularExpression(pattern: #"(?<!\d)(?:\+?1[\s.\-]*)?\(?([2-9]\d{2})\)?[\s.\-]*([2-9]\d{2})[\s.\-]*(\d{4})(?!\d)"#)
    private static let reCorreo = try! NSRegularExpression(pattern: #"[A-Za-z0-9._%+\-]+\s?@\s?[A-Za-z0-9\-]+(?:\.[A-Za-z0-9\-]+)*\.[A-Za-z]{2,}"#)
    private static let reEtiquetaNombre = try! NSRegularExpression(
        pattern: #"^(?:nombre completo|nombre y apellidos?|nombre del cliente|full[ _]?name|first[ _]?name|nombres?|name|(?:cliente|customer|contacto|contact)(?=\s*(?::|$))|(?:de|from)(?=\s*:))\b\s*[:\-]?\s*(.*)$"#, options: [.caseInsensitive])
    private static let reEtiquetaApellido = try! NSRegularExpression(pattern: #"^(?:last[ _]?name|apellidos?)\s*[:\-]?\s*(.*)$"#, options: [.caseInsensitive])
    private static let rePresentacion = try! NSRegularExpression(
        pattern: #"\b(?:[Mm]e llamo|[Mm]i nombre es|[Ss]oy|[Mm]y name is|[Tt]his is|I am|I['’]m)\s+([A-ZÁÉÍÓÚÑ][\p{L}'’\-]+(?:\s+(?:(?:de|del|la|los)\s+)*[A-ZÁÉÍÓÚÑ][\p{L}'’\-]+){0,3})"#)

    private static let noEsNombre: Set<String> = Set("""
        mensaje mensajes message messages mobile movil celular cell phone telefono home casa work trabajo info call calls llamar llamada llamadas video facetime mail
        contact contacts contacto contactos editar edit done listo atras back share compartir notes notas hoy today ayer yesterday lunes martes miercoles jueves viernes
        sabado domingo monday tuesday wednesday thursday friday saturday sunday enero febrero marzo abril mayo junio julio agosto septiembre octubre noviembre diciembre
        january february march april may june july august september october november december jan feb mar apr jun jul aug sep oct nov dec dic ene abr ago whatsapp facebook
        instagram messenger google tiktok lead leads form formulario nuevo nueva new water agua system sistema sistemas enviar send sent enviado delivered entregado read leido
        gracias thanks thank hola hi hello hey buenas buenos buen dias tardes noches good morning afternoon crystalclear crystal clear technology texas tx united states usa
        search buscar status estado created creado date fecha email correo name nombre address direccion domicilio city ciudad state zip code codigo postal inbox reply
        forward responder reenviar interested interesado interesada quote cotizacion free gratis test type text texto photo foto photos fotos add agregar block bloquear
        favorites favoritos emergency location ubicacion online linea last first full apellido apellidos cliente customer details detalles more mas less menos unread
        street drive road lane avenue court boulevard source origen campaign ad anuncio osmosis softener suavizador filter filtro quiero necesito want need please favor
        recents recientes voicemail buzon keypad teclado llc inc company empresa menu close cerrar cancel cancelar save guardar view ver open abrir pay request music
        """.split(whereSeparator: \.isWhitespace).map(String.init))
    private static let particulas: Set<String> = ["de", "del", "la", "las", "los", "y", "da", "van", "von"]

    private static func limpiar(_ t: String) -> String {
        var s = t.replacingOccurrences(of: "\u{00A0}", with: " ").replacingOccurrences(of: "\u{202F}", with: " ")
        for g in ["–", "—", "‑", "‐", "−"] { s = s.replacingOccurrences(of: g, with: "-") }
        return s.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines.union(CharacterSet(charactersIn: "~•·|<>›‹")))
    }
    private static func grupos(_ re: NSRegularExpression, _ t: String) -> [[String]] {
        let ns = t as NSString
        return re.matches(in: t, range: NSRange(location: 0, length: ns.length)).map { m in
            (0..<m.numberOfRanges).map { m.range(at: $0).location == NSNotFound ? "" : ns.substring(with: m.range(at: $0)) }
        }
    }
    private static func quitar(_ re: NSRegularExpression, de t: String) -> String {
        re.stringByReplacingMatches(in: t, range: NSRange(location: 0, length: (t as NSString).length), withTemplate: " ")
    }

    static func telefonos(_ lineas: [LineaCaptura]) -> [String] {
        var salida: [String] = []
        for l in lineas {
            for g in grupos(reTelefono, l.texto) where g[1] + g[2] + g[3] != telefonoPropio {
                let t = "(\(g[1])) \(g[2])-\(g[3])"
                if !salida.contains(t) { salida.append(t) }
            }
        }
        return salida
    }

    static func correos(_ lineas: [LineaCaptura]) -> [String] {
        var salida: [String] = []
        for l in lineas {
            for g in grupos(reCorreo, l.texto) {
                var c = g[0].replacingOccurrences(of: " ", with: "").lowercased()
                if c.hasSuffix(".con") { c = String(c.dropLast()) + "m" }
                if !c.hasSuffix("@" + dominioPropio) && !salida.contains(c) { salida.append(c) }
            }
        }
        return salida
    }

    static func nombre(_ lineas: [LineaCaptura], correo: String, equipo: [Miembro] = []) -> String {
        let delEquipo = equipo.map { Set(Organizador.palabras($0.nombre)) }.filter { !$0.isEmpty }
        /// "Mihael" o "Mihael Pérez" es del equipo; "Mihael López" puede ser un cliente.
        func esDelEquipo(_ t: String) -> Bool {
            let p = Set(Organizador.palabras(t))
            return !p.isEmpty && delEquipo.contains { p.isSubset(of: $0) }
        }
        // 1. Formularios: "Nombre: …" en el mismo renglón, al lado o abajo.
        if var n = conEtiqueta(reEtiquetaNombre, lineas), !esDelEquipo(n) {
            if !n.contains(" "), let ap = conEtiqueta(reEtiquetaApellido, lineas) { n += " " + ap }
            return bonito(n)
        }
        // 2. Mensajes: "Hola, soy…"
        let seguido = lineas.map(\.texto).joined(separator: " ")
        for g in grupos(rePresentacion, seguido) {
            var palabras: [String] = []
            for p in g[1].split(separator: " ").map(String.init) {
                if noEsNombre.contains(Organizador.normalizar(p)) { break }
                palabras.append(p)
            }
            while let u = palabras.last, particulas.contains(Organizador.normalizar(u)) { palabras.removeLast() }
            let n = palabras.joined(separator: " ")
            if !palabras.isEmpty && !esDelEquipo(n) { return bonito(n) }
        }
        // 3. Lo que más parece un nombre: letra grande, arriba, cerca del teléfono o parecido al correo.
        let usuario = Organizador.normalizar(correo.split(separator: "@").first.map(String.init) ?? "")
        let altoMayor = max(lineas.map(\.alto).max() ?? 1, 0.0001)
        let conDato = lineas.indices.filter { !grupos(reTelefono, lineas[$0].texto).isEmpty || lineas[$0].texto.contains("@") }
        var mejor: (texto: String, puntos: Double)?
        for (i, l) in lineas.enumerated() {
            let t = quitar(reTelefono, de: quitar(reCorreo, de: l.texto)).trimmingCharacters(in: CharacterSet(charactersIn: " ,:;-()<>"))
            guard pareceNombre(t, minimo: 1), !esDelEquipo(t) else { continue }
            let palabras = Organizador.palabras(t)
            let enCorreo = palabras.contains { $0.count >= 3 && usuario.contains($0) }
            if palabras.count == 1 && !enCorreo { continue }
            var p = 2 * l.alto / altoMayor + 0.5 * (1 - l.y)
            if enCorreo { p += 2 }
            if conDato.contains(where: { abs($0 - i) <= 2 }) { p += 1 }
            if palabras.count == 1 { p -= 1 }
            if p > (mejor?.puntos ?? 0) { mejor = (t, p) }
        }
        return mejor.map { bonito($0.texto) } ?? ""
    }

    private static func conEtiqueta(_ re: NSRegularExpression, _ lineas: [LineaCaptura]) -> String? {
        for (i, l) in lineas.enumerated() {
            guard let g = grupos(re, l.texto).first else { continue }
            let resto = g[1].trimmingCharacters(in: CharacterSet(charactersIn: " :*-"))
            if resto.isEmpty {
                if i + 1 < lineas.count, pareceNombre(lineas[i + 1].texto, minimo: 1, etiquetado: true) { return lineas[i + 1].texto }
            } else if pareceNombre(resto, minimo: 1, etiquetado: true) { return resto }
        }
        return nil
    }

    private static func pareceNombre(_ t: String, minimo: Int, etiquetado: Bool = false) -> Bool {
        let palabras = t.split(separator: " ").map(String.init)
        guard palabras.count >= minimo, palabras.count <= 5, t.count >= 3, t.count <= 45 else { return false }
        guard !Organizador.ciudadesZona.contains(where: { Organizador.normalizar($0) == Organizador.normalizar(t) }) else { return false }
        for p in palabras {
            guard p.allSatisfy({ $0.isLetter || "'’-.".contains($0) }), let inicial = p.first, inicial.isLetter else { return false }
            let n = Organizador.normalizar(p).trimmingCharacters(in: .punctuationCharacters)
            if noEsNombre.contains(n) { return false }
            if !etiquetado && !inicial.isUppercase && !particulas.contains(n) { return false }
        }
        return true
    }

    /// "ROBERTO SALINAS" o "roberto salinas" → "Roberto Salinas". Si ya trae mayúsculas mezcladas, se respeta.
    private static func bonito(_ t: String) -> String {
        guard t == t.uppercased() || t == t.lowercased() else { return t }
        return t.lowercased().split(separator: " ").enumerated().map { i, p in
            i > 0 && particulas.contains(String(p)) ? String(p) : p.prefix(1).uppercased() + p.dropFirst()
        }.joined(separator: " ")
    }
}
