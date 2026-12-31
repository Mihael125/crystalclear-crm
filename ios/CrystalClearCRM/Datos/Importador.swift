import Foundation

/// Las piezas de las facturas de cada tienda, que vienen dentro de la app.
enum CatalogoIncluido: String, CaseIterable, Identifiable {
    case supplyhouse, homedepot, amazon
    var id: String { rawValue }
    var archivo: String { "catalogo-" + rawValue }
    var tienda: String { switch self { case .supplyhouse: "SupplyHouse"; case .homedepot: "Home Depot"; case .amazon: "Amazon" } }
    var cuantas: Int { switch self { case .supplyhouse: 17; case .homedepot: 91; case .amazon: 6 } }
    /// Si esta pieza ya está, el catálogo ya se cargó.
    var muestra: (id: String, codigo: String) {
        switch self {
        case .supplyhouse: ("sh_UC594LF", "UC594LF")
        case .homedepot: ("hd_301541234", "301541234")
        case .amazon: ("amz_B0DP4KGFL1", "B0DP4KGFL1")
        }
    }
}

/// Carga un catálogo desde un archivo (.json): el proveedor y sus productos con foto, sin tener que escribirlos.
enum Importador {
    struct Resultado {
        /// nil si el proveedor ya existía.
        var proveedor: Proveedor?
        var sistemas: [Sistema]
        var nuevos: Int
    }

    /// nil si el archivo no es un catálogo de esta app.
    static func leer(_ datos: Data, proveedores: [Proveedor], sistemas: [Sistema]) -> Resultado? {
        guard let d = (try? JSONSerialization.jsonObject(with: datos)) as? [String: Any], d["formato"] as? String == "catalogo-crystalclear",
              let p = d["proveedor"] as? [String: Any], let productos = d["productos"] as? [[String: Any]] else { return nil }
        let nuevo = Proveedor(id: p["id"] as? String ?? "", datos: p)
        guard !nuevo.nombre.isEmpty, idValido(nuevo.id) else { return nil }
        let actual = proveedores.first { $0.id == nuevo.id } ?? proveedores.first { !nuevo.tienda.isEmpty && $0.tienda == nuevo.tienda }
            ?? proveedores.first { $0.nombre.lowercased() == nuevo.nombre.lowercased() }
        let provId = actual?.id ?? nuevo.id
        var salida: [Sistema] = [], cuantosNuevos = 0
        for x in productos {
            var s = Sistema(id: x["id"] as? String ?? "", datos: x)
            s.proveedorId = provId
            guard !s.nombre.isEmpty, idValido(s.id) else { continue }
            if var ya = sistemas.first(where: { $0.id == s.id }) ?? sistemas.first(where: { $0.proveedorId == provId && !s.codigo.isEmpty && $0.codigo == s.codigo }) {
                // Lo que ya estaba conserva el nombre y la categoría que le hayan puesto.
                ya.costo = s.costo; ya.enlace = s.enlace; ya.descripcion = s.descripcion; ya.caja = s.caja; ya.foto = s.foto
                salida.append(ya)
            } else {
                s.original = nil
                salida.append(s); cuantosNuevos += 1
            }
        }
        var agregar: Proveedor?
        if actual == nil { agregar = nuevo; agregar?.original = nil }
        return salida.isEmpty ? nil : Resultado(proveedor: agregar, sistemas: salida, nuevos: cuantosNuevos)
    }
    private static func idValido(_ id: String) -> Bool { !id.isEmpty && !id.contains("/") && !id.hasPrefix(".") && !id.hasPrefix("__") }
}
