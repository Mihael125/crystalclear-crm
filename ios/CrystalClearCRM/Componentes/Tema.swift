import SwiftUI

// Colores de CrystalClear (los mismos de Android), con versión clara y oscura.
extension Color {
    init(claro: UInt32, oscuro: UInt32) {
        self.init(UIColor { rasgos in
            let v = rasgos.userInterfaceStyle == .dark ? oscuro : claro
            return UIColor(red: CGFloat((v >> 16) & 0xFF) / 255, green: CGFloat((v >> 8) & 0xFF) / 255,
                           blue: CGFloat(v & 0xFF) / 255, alpha: 1)
        })
    }

    static let marca = Color(claro: 0x0B5FA5, oscuro: 0x1E5C9E)
    static let marcaTexto = Color(claro: 0x0B5FA5, oscuro: 0x6CB4F0)
    static let marcaSuave = Color(claro: 0xE6F0FA, oscuro: 0x0F2A44)
    static let marcaSuaveTexto = Color(claro: 0x0B4A80, oscuro: 0x8EC5F5)
    static let fondoApp = Color(claro: 0xF4F7FA, oscuro: 0x000000)
    static let superficie = Color(claro: 0xFFFFFF, oscuro: 0x12161C)
    static let borde = Color(claro: 0xE2E8F0, oscuro: 0x232A33)
    static let textoSecundario = Color(claro: 0x475569, oscuro: 0xA7B1BE)
    static let alertaFondo = Color(claro: 0xFFF4E5, oscuro: 0x2A1A0E)
    static let alertaBorde = Color(claro: 0xF5D3A6, oscuro: 0x5A3416)
    static let alertaTexto = Color(claro: 0x9A3412, oscuro: 0xF8A867)
    static let alertaBoton = Color(claro: 0x9A3412, oscuro: 0xB4551C)
    static let bienFondo = Color(claro: 0xE3F5EC, oscuro: 0x0E2A1C)
    static let bienTexto = Color(claro: 0x166534, oscuro: 0x7EE2A8)
    static let neutroFondo = Color(claro: 0xEEF2F6, oscuro: 0x1E2630)
    static let neutroTexto = Color(claro: 0x334155, oscuro: 0xCBD5E1)
    static let aguaFondo = Color(claro: 0xE0F4F6, oscuro: 0x0B2A2E)
    static let aguaTexto = Color(claro: 0x0E6E78, oscuro: 0x7FD6DE)
}

// MARK: - Piezas compartidas

struct Tarjeta<Contenido: View>: View {
    var fondo: Color = .superficie
    var borde: Color = .borde
    @ViewBuilder var contenido: Contenido
    var body: some View {
        contenido
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(fondo, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(borde, lineWidth: 1))
            .shadow(color: .black.opacity(0.04), radius: 3, y: 1)
    }
}

struct Etiqueta: View {
    let texto: String
    var fondo: Color = .neutroFondo
    var color: Color = .neutroTexto
    var icono: String? = nil
    var punto = false
    var body: some View {
        HStack(spacing: 5) {
            if punto { Circle().fill(color).frame(width: 6, height: 6) }
            if let icono { Image(systemName: icono).font(.caption2.weight(.bold)) }
            Text(texto).font(.caption.weight(.semibold)).lineLimit(1)
        }
        .foregroundStyle(color)
        .padding(.horizontal, 9).padding(.vertical, 4)
        .background(fondo, in: Capsule())
    }
}

struct EtiquetaEstado: View {
    let estado: EstadoCliente
    var body: some View {
        switch estado {
        case .COTIZADO, .CONSULTANDO: Etiqueta(texto: estado.etiqueta, fondo: .marcaSuave, color: .marcaSuaveTexto, punto: true)
        case .VENDIDO, .INSTALADO: Etiqueta(texto: estado.etiqueta, fondo: .bienFondo, color: .bienTexto, punto: true)
        case .PERDIDO: Etiqueta(texto: estado.etiqueta, fondo: .alertaFondo, color: .alertaTexto, punto: true)
        default: Etiqueta(texto: estado.etiqueta, punto: true)
        }
    }
}

/// Círculo con iniciales; el color sale siempre igual para el mismo nombre.
struct Avatar: View {
    let nombre: String
    var tamano: CGFloat = 44
    var foto: URL? = nil
    private static let paleta: [(UInt32, UInt32, UInt32, UInt32)] = [
        (0xDCEBFA, 0x0B4A80, 0x12324F, 0x9CCBF5), (0xDDF3F1, 0x0E6E62, 0x0E2E2B, 0x86D9CC),
        (0xFCE8D8, 0x9A4A12, 0x3A2412, 0xF4B27F), (0xEDE4FB, 0x5B3A9A, 0x2A2140, 0xC5B0F2),
        (0xFBE3EA, 0x9B2C4E, 0x3B1A24, 0xF2A5BB), (0xE6EEDC, 0x3F6212, 0x24301A, 0xB5D58B),
    ]
    var iniciales: String {
        let partes = nombre.split(separator: " ").prefix(2)
        return partes.map { String($0.prefix(1)).uppercased() }.joined()
    }
    var body: some View {
        let i = abs(nombre.unicodeScalars.reduce(0) { ($0 &* 31) &+ Int($1.value) }) % Self.paleta.count
        let p = Self.paleta[i]
        ZStack {
            Circle().fill(Color(claro: p.0, oscuro: p.2))
            Text(iniciales.isEmpty ? "?" : iniciales)
                .font(.system(size: tamano * 0.38, weight: .bold, design: .rounded))
                .foregroundStyle(Color(claro: p.1, oscuro: p.3))
            if let foto, let img = UIImage(contentsOfFile: foto.path) {
                Image(uiImage: img).resizable().scaledToFill().clipShape(Circle())
            }
        }
        .frame(width: tamano, height: tamano)
        .accessibilityLabel(nombre)
    }
}

struct MosaicoIcono: View {
    let icono: String
    var fondo: Color = .marcaSuave
    var color: Color = .marcaSuaveTexto
    var tamano: CGFloat = 42
    var body: some View {
        Image(systemName: icono)
            .font(.system(size: tamano * 0.45, weight: .semibold))
            .foregroundStyle(color)
            .frame(width: tamano, height: tamano)
            .background(fondo, in: RoundedRectangle(cornerRadius: tamano * 0.3, style: .continuous))
    }
}

struct TituloSeccion: View {
    let texto: String
    var icono: String? = nil
    var color: Color = .primary
    var body: some View {
        HStack(spacing: 6) {
            if let icono { Image(systemName: icono).font(.subheadline.weight(.semibold)) }
            Text(texto).font(.headline)
        }
        .foregroundStyle(color)
        .padding(.top, 6)
    }
}

struct EstadoVacio: View {
    let icono: String
    let texto: String
    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: icono).font(.title2).foregroundStyle(Color.marcaSuaveTexto)
                .frame(width: 56, height: 56).background(Color.marcaSuave, in: Circle())
            Text(texto).font(.subheadline).foregroundStyle(Color.textoSecundario).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity).padding(.vertical, 24)
    }
}

struct FilaDato: View {
    let etiqueta: String
    let valor: String
    var icono: String? = nil
    var colorValor: Color = .primary
    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            if let icono { Image(systemName: icono).foregroundStyle(Color.textoSecundario).frame(width: 20) }
            Text(etiqueta).foregroundStyle(Color.textoSecundario)
            Spacer(minLength: 12)
            Text(valor.isEmpty ? "—" : valor).fontWeight(.semibold).multilineTextAlignment(.trailing)
                .foregroundStyle(valor.isEmpty ? Color.textoSecundario : colorValor)
        }
        .font(.subheadline)
        .padding(.vertical, 10)
    }
}

/// Botón ancho de dictado (micrófono). Mientras escucha, muestra lo que va entendiendo.
struct BotonDictar: View {
    @StateObject private var dictado = Dictado()
    let alTexto: (String) -> Void
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if dictado.escuchando && !dictado.parcial.isEmpty {
                Text(dictado.parcial).font(.footnote).foregroundStyle(Color.textoSecundario)
            }
            if let p = dictado.problema { Label(p, systemImage: "exclamationmark.triangle.fill").font(.footnote).foregroundStyle(Color.alertaTexto) }
            Button { dictado.alternar(alTexto) } label: {
                Label(dictado.escuchando ? "Listo, terminar" : "Dictar", systemImage: dictado.escuchando ? "stop.circle.fill" : "mic.fill")
                    .font(.body.weight(.semibold))
                    .frame(maxWidth: .infinity, minHeight: 50)
            }
            .buttonStyle(.bordered)
            .tint(dictado.escuchando ? .red : .marca)
        }
        .onDisappear { dictado.detener() }
    }
}

struct BotonPrincipal: ButtonStyle {
    var color: Color = .marca
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.body.weight(.semibold))
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(color.opacity(configuration.isPressed ? 0.8 : 1), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

struct Chip: View {
    let texto: String
    var icono: String? = nil
    let seleccionado: Bool
    let accion: () -> Void
    var body: some View {
        Button(action: accion) {
            HStack(spacing: 6) {
                if seleccionado { Image(systemName: "checkmark").font(.caption.weight(.bold)) }
                else if let icono { Image(systemName: icono).font(.caption) }
                Text(texto).font(.subheadline.weight(.medium))
            }
            .padding(.horizontal, 12).frame(minHeight: 40)
            .foregroundStyle(seleccionado ? Color.marcaSuaveTexto : .primary)
            .background(seleccionado ? Color.marcaSuave : Color.superficie, in: Capsule())
            .overlay(Capsule().stroke(seleccionado ? Color.marca : Color.borde, lineWidth: seleccionado ? 1.5 : 1))
        }
        .buttonStyle(.plain)
    }
}

/// Acomoda chips en varias líneas.
struct FilaFluida: Layout {
    var espacio: CGFloat = 8
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let ancho = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, alto: CGFloat = 0
        for v in subviews {
            let t = v.sizeThatFits(.unspecified)
            if x + t.width > ancho, x > 0 { x = 0; y += alto + espacio; alto = 0 }
            x += t.width + espacio; alto = max(alto, t.height)
        }
        return CGSize(width: ancho == .infinity ? x : ancho, height: y + alto)
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, alto: CGFloat = 0
        for v in subviews {
            let t = v.sizeThatFits(.unspecified)
            if x + t.width > bounds.maxX, x > bounds.minX { x = bounds.minX; y += alto + espacio; alto = 0 }
            v.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(t))
            x += t.width + espacio; alto = max(alto, t.height)
        }
    }
}
