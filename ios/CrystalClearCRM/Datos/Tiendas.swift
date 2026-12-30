import Foundation

/// Tiendas en línea donde la app puede dejar listo el carrito. Nunca paga: eso lo hace la persona en la tienda.
enum Tienda: String, CaseIterable, Identifiable {
    case AMAZON, SUPPLYHOUSE, HOMEDEPOT
    var id: String { rawValue }
    var nombre: String { switch self { case .AMAZON: "Amazon"; case .SUPPLYHOUSE: "SupplyHouse"; case .HOMEDEPOT: "Home Depot" } }
    /// Lo que hay que ponerle al producto para que la tienda lo reconozca.
    var queFalta: String { self == .SUPPLYHOUSE ? "el código" : "el enlace" }

    static let paginaSupplyHouse = "https://www.supplyhouse.com/sh/control/quickOrder"
    static let carritoHomeDepot = "https://www.homedepot.com/cart"

    /// El Internet # de Home Depot: los 9 números al final del enlace del producto.
    static func numeroHomeDepot(_ enlace: String) -> String? {
        let ns = enlace as NSString
        let re = try! NSRegularExpression(pattern: #"homedepot\.com/p/(?:[^/?#]+/)?(\d{9})(?!\d)"#, options: [.caseInsensitive])
        return re.firstMatch(in: enlace, range: NSRange(location: 0, length: ns.length)).map { ns.substring(with: $0.range(at: 1)) }
    }

    /// El código de Amazon (ASIN) sale del enlace del producto o del código del catálogo.
    static func asin(_ s: Sistema) -> String? { asin(enlace: s.enlace) ?? asin(codigo: s.codigo) }

    static func asin(enlace: String) -> String? {
        let ns = enlace as NSString
        let re = try! NSRegularExpression(pattern: #"/(?:dp|gp/product|gp/aw/d|product|exec/obidos/asin)/(?:[^/?#]+/)?([A-Z0-9]{10})(?![A-Z0-9])"#, options: [.caseInsensitive])
        guard let m = re.firstMatch(in: enlace, range: NSRange(location: 0, length: ns.length)) else { return nil }
        return ns.substring(with: m.range(at: 1)).uppercased()
    }
    private static func asin(codigo: String) -> String? {
        let t = codigo.trimmingCharacters(in: .whitespaces).uppercased()
        return t.range(of: #"^B0[A-Z0-9]{8}$"#, options: .regularExpression) == nil ? nil : t
    }

    /// Líneas que la tienda va a poder reconocer.
    func reconocidas(_ g: GrupoProveedor) -> [LineaLista] {
        g.lineas.filter { l in
            switch self {
            case .AMAZON: Tienda.asin(l.sistema) != nil
            case .SUPPLYHOUSE: !l.sistema.codigo.trimmingCharacters(in: .whitespaces).isEmpty
            case .HOMEDEPOT: Tienda.numeroHomeDepot(l.sistema.enlace) != nil
            }
        }
    }
    func faltantes(_ g: GrupoProveedor) -> [LineaLista] {
        let si = Set(reconocidas(g).map(\.id))
        return g.lineas.filter { !si.contains($0.id) }
    }

    /// Abre Amazon con todos los productos y cantidades; allá se confirma.
    static func carritoAmazon(_ g: GrupoProveedor) -> URL? {
        var cantidades: [(asin: String, cantidad: Int)] = []
        for l in Tienda.AMAZON.reconocidas(g) {
            guard let a = asin(l.sistema) else { continue }
            if let i = cantidades.firstIndex(where: { $0.asin == a }) { cantidades[i].cantidad += l.cantidad } else { cantidades.append((a, l.cantidad)) }
        }
        guard !cantidades.isEmpty else { return nil }
        let q = cantidades.enumerated().map { "ASIN.\($0.offset + 1)=\($0.element.asin)&Quantity.\($0.offset + 1)=\($0.element.cantidad)" }.joined(separator: "&")
        return URL(string: "https://www.amazon.com/gp/aws/cart/add.html?" + q)
    }

    /// "PXE050, 4": así lo pide el cuadro Paste Your List de Quick Order.
    static func listaSupplyHouse(_ g: GrupoProveedor) -> String {
        Tienda.SUPPLYHOUSE.reconocidas(g).map { "\($0.sistema.codigo.trimmingCharacters(in: .whitespaces)), \($0.cantidad)" }.joined(separator: "\n")
    }

    /// Los enlaces cortos de "Compartir" (a.co, amzn.to) no traen el código: se siguen hasta el producto.
    static func esEnlaceCorto(_ t: String) -> Bool {
        t.range(of: #"^https?://(?:a\.co|amzn\.to|amzn\.com|www\.a\.co)/"#, options: [.regularExpression, .caseInsensitive]) != nil && asin(enlace: t) == nil
    }
    /// De "Mira esto https://a.co/d/abc" deja solo el enlace.
    static func soloEnlace(_ t: String) -> String {
        guard let r = t.range(of: #"https?://\S+"#, options: .regularExpression) else { return t.trimmingCharacters(in: .whitespacesAndNewlines) }
        return String(t[r])
    }
    /// Un enlace completo y corto a la vez, o el mismo si no se pudo resolver.
    static func resolver(_ texto: String) async -> String {
        let t = soloEnlace(texto)
        if let a = asin(enlace: t) { return "https://www.amazon.com/dp/\(a)" }
        guard esEnlaceCorto(t), let url = URL(string: t) else { return t }
        var pedido = URLRequest(url: url)
        pedido.timeoutInterval = 12
        guard let (_, respuesta) = try? await URLSession.shared.data(for: pedido), let a = asin(enlace: respuesta.url?.absoluteString ?? "") else { return t }
        return "https://www.amazon.com/dp/\(a)"
    }
}

/// Cambio de filtros de los clientes que ya tienen su sistema. No se mezcla con las llamadas de venta.
enum Filtros {
    static let opcionesMeses = [3, 6, 12, 18, 24]
    static let diasAviso = 7

    static func cada(_ meses: Int) -> String { meses == 12 ? "Cada año" : meses == 24 ? "Cada 2 años" : "Cada \(meses) meses" }

    static func mensaje(_ c: Cliente, yo: String) -> String {
        let nombre = c.nombre.split(separator: " ").first.map(String.init) ?? c.nombre
        return "Hola \(nombre), le saluda \(yo) de CrystalClear Water. Ya le toca el cambio de filtros de su sistema. ¿Qué día le queda bien?"
    }
}
extension Cliente {
    var llevaFiltros: Bool { estado == .INSTALADO && filtrosCadaMeses > 0 }
    /// Desde el último cambio o, si no ha habido, desde la instalación.
    var proximoCambioFiltros: Date? {
        guard llevaFiltros, let base = ultimoCambioFiltros ?? fechaInstalacion else { return nil }
        return Fechas.calendario.date(byAdding: .month, value: filtrosCadaMeses, to: Fechas.inicioDelDia(base))
    }
    /// Ya toca o toca en los próximos 7 días.
    func tocanFiltros(_ hoy: Date = Date()) -> Bool {
        guard let p = proximoCambioFiltros else { return llevaFiltros }
        return Fechas.dias(desde: hoy, hasta: p) <= Filtros.diasAviso
    }
}
