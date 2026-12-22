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
    static let grabando = Color(claro: 0xB42318, oscuro: 0xB42318)
    static let sombra = Color(claro: 0x0B2B4A, oscuro: 0x000000)
}

// MARK: - Piezas compartidas

/// En claro flota con una sombra suave; en oscuro la separa un borde fino.
/// Un `borde` propio (por ejemplo el de alerta) se ve siempre.
struct Tarjeta<Contenido: View>: View {
    var fondo: Color = .superficie
    var borde: Color = .borde
    @ViewBuilder var contenido: Contenido
    @Environment(\.colorScheme) private var esquema

    var body: some View {
        let forma = RoundedRectangle(cornerRadius: 20, style: .continuous)
        let oscuro = esquema == .dark
        let conSombra = !oscuro && fondo == Color.superficie
        contenido
            .frame(maxWidth: .infinity, alignment: .leading)
            .background {
                forma.fill(fondo)
                    .shadow(color: Color.sombra.opacity(conSombra ? 0.08 : 0), radius: 12, y: 5)
                    .shadow(color: Color.sombra.opacity(conSombra ? 0.06 : 0), radius: 1.5, y: 1)
            }
            .overlay {
                if oscuro || borde != Color.borde { forma.strokeBorder(borde, lineWidth: 1) }
            }
    }
}

/// Dato corto con color de significado. Si no cabe, baja a otra línea en vez de cortarse.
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
            Text(texto).font(.system(.caption, design: .rounded).weight(.semibold))
                .fixedSize(horizontal: false, vertical: true)
        }
        .foregroundStyle(color)
        .padding(.horizontal, 10).padding(.vertical, 5)
        .background(fondo, in: RoundedRectangle(cornerRadius: 13, style: .continuous))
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
    private var colores: (UInt32, UInt32, UInt32, UInt32) {
        let suma: Int = nombre.unicodeScalars.reduce(0) { ($0 &* 31) &+ Int($1.value) }
        return Self.paleta[Int(suma.magnitude % UInt(Self.paleta.count))]
    }
    var body: some View {
        let p = colores
        let tinta = Color(claro: p.1, oscuro: p.3)
        ZStack {
            Circle().fill(Color(claro: p.0, oscuro: p.2))
            Text(iniciales.isEmpty ? "?" : iniciales)
                .font(.system(size: tamano * 0.38, weight: .bold, design: .rounded))
                .foregroundStyle(tinta)
            if let foto, let img = UIImage(contentsOfFile: foto.path) {
                Image(uiImage: img).resizable().scaledToFill()
                    .frame(width: tamano, height: tamano).clipShape(Circle())
            }
            Circle().strokeBorder(tinta.opacity(0.14), lineWidth: 1)
        }
        .frame(width: tamano, height: tamano)
        .accessibilityElement(children: .ignore)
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
            .background(fondo, in: RoundedRectangle(cornerRadius: tamano * 0.32, style: .continuous))
    }
}

struct TituloSeccion: View {
    let texto: String
    var icono: String? = nil
    var color: Color = .primary
    var cuenta: Int? = nil
    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 7) {
            if let icono { Image(systemName: icono).font(.subheadline.weight(.semibold)).accessibilityHidden(true) }
            Text(texto).font(.subtitulo)
            if let cuenta {
                Text("\(cuenta)").font(.system(.subheadline, design: .rounded).weight(.semibold))
                    .monospacedDigit().opacity(0.75)
            }
        }
        .foregroundStyle(color)
        .padding(.top, 8)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}

/// Sin nada que mostrar: el ícono descansa sobre ondas de agua. `titulo` es opcional.
struct EstadoVacio: View {
    let icono: String
    let texto: String
    var titulo: String? = nil
    var body: some View {
        VStack(spacing: 6) {
            ZStack {
                ondas
                Image(systemName: icono)
                    .font(.system(size: 26, weight: .semibold))
                    .foregroundStyle(Color.marcaSuaveTexto)
                    .frame(width: 60, height: 60)
                    .background(Color.marcaSuave, in: Circle())
                    .offset(y: -12)
            }
            .frame(width: 180, height: 92)
            .accessibilityHidden(true)
            if let titulo { Text(titulo).font(.subtitulo).multilineTextAlignment(.center) }
            Text(texto).font(.subheadline).foregroundStyle(Color.textoSecundario).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity).padding(.vertical, 18).padding(.horizontal, 16)
    }

    private var ondas: some View {
        ZStack {
            Ellipse().stroke(Color.marcaTexto.opacity(0.32), lineWidth: 1.5).frame(width: 76, height: 16)
            Ellipse().stroke(Color.marcaTexto.opacity(0.20), lineWidth: 1.5).frame(width: 122, height: 26)
            Ellipse().stroke(Color.marcaTexto.opacity(0.10), lineWidth: 1.5).frame(width: 170, height: 36)
        }
        .offset(y: 24)
    }
}

struct FilaDato: View {
    let etiqueta: String
    let valor: String
    var icono: String? = nil
    var colorValor: Color = .primary
    @Environment(\.dynamicTypeSize) private var letra

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            if let icono { Image(systemName: icono).foregroundStyle(Color.textoSecundario).frame(width: 20).accessibilityHidden(true) }
            if letra.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 2) {
                    nombreDato
                    textoValor.multilineTextAlignment(.leading)
                }
                Spacer(minLength: 0)
            } else {
                nombreDato
                Spacer(minLength: 12)
                textoValor.multilineTextAlignment(.trailing)
            }
        }
        .font(.subheadline)
        .padding(.vertical, 12)
    }

    private var nombreDato: some View { Text(etiqueta).foregroundStyle(Color.textoSecundario) }

    private var textoValor: some View {
        Text(valor.isEmpty ? "—" : valor).fontWeight(.semibold)
            .foregroundStyle(valor.isEmpty ? Color.textoSecundario : colorValor)
            .fixedSize(horizontal: false, vertical: true)
    }
}

/// Botón ancho de dictado (micrófono). Mientras escucha, la onda se mueve y se lee lo que va entendiendo.
struct BotonDictar: View {
    @StateObject private var dictado = Dictado()
    /// Para que la pantalla espere las últimas palabras antes de guardar.
    var escuchando: Binding<Bool> = .constant(false)
    let alTexto: (String) -> Void
    @Environment(\.accessibilityReduceMotion) private var sinMovimiento

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if dictado.escuchando { oyendo }
            if let p = dictado.problema {
                Label(p, systemImage: "exclamationmark.triangle.fill").font(.footnote).foregroundStyle(Color.alertaTexto)
            }
            Button { dictado.alternar(alTexto) } label: { boton }
                .buttonStyle(AlTocar())
        }
        .animation(sinMovimiento ? nil : .snappy(duration: 0.28), value: dictado.escuchando)
        .onChange(of: dictado.escuchando) { _, v in escuchando.wrappedValue = v }
        .onDisappear { dictado.detener(); escuchando.wrappedValue = false }
    }

    private var oyendo: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "waveform")
                .font(.title2.weight(.semibold))
                .foregroundStyle(Color.marcaTexto)
                .symbolEffect(.variableColor.iterative, isActive: !sinMovimiento)
                .accessibilityHidden(true)
            Text(dictado.parcial.isEmpty ? "Te escucho…" : dictado.parcial)
                .font(.subheadline)
                .foregroundStyle(dictado.parcial.isEmpty ? Color.textoSecundario : Color.primary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(14)
        .background(Color.marcaSuave, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .transition(.opacity)
    }

    private var boton: some View {
        let activo = dictado.escuchando
        return HStack(spacing: 8) {
            Image(systemName: activo ? "stop.circle.fill" : "mic.fill")
                .contentTransition(.symbolEffect(.replace))
            Text(activo ? "Listo, terminar" : "Dictar")
        }
        .font(.body.weight(.semibold))
        .foregroundStyle(activo ? Color.white : Color.marcaSuaveTexto)
        .padding(.vertical, 6)
        .frame(maxWidth: .infinity, minHeight: 52)
        .background(activo ? Color.grabando : Color.marcaSuave, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .contentShape(Rectangle())
    }
}

/// La acción principal de la pantalla. Desactivado se ve neutro; con `ocupado` conserva su color.
struct BotonPrincipal: ButtonStyle {
    var color: Color = .marca
    var ocupado = false
    @Environment(\.isEnabled) private var activo
    @Environment(\.colorScheme) private var esquema
    @Environment(\.accessibilityReduceMotion) private var sinMovimiento

    func makeBody(configuration: Configuration) -> some View {
        let encendido = activo || ocupado
        let forma = RoundedRectangle(cornerRadius: 18, style: .continuous)
        let sombra: Double = encendido && esquema == .light && !configuration.isPressed ? 0.28 : 0
        return configuration.label
            .font(.system(.body, design: .rounded).weight(.semibold))
            .multilineTextAlignment(.center)
            .foregroundStyle(encendido ? Color.white : Color.textoSecundario)
            .padding(.horizontal, 16).padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background {
                forma.fill(encendido ? color : Color.neutroFondo)
                    .shadow(color: color.opacity(sombra), radius: 10, y: 5)
            }
            .overlay { forma.fill(Color.black.opacity(configuration.isPressed ? 0.14 : 0)) }
            .scaleEffect(configuration.isPressed && !sinMovimiento ? 0.98 : 1)
            .animation(.easeOut(duration: 0.15), value: configuration.isPressed)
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
                else if let icono { Image(systemName: icono).font(.caption.weight(.semibold)).foregroundStyle(Color.marcaTexto) }
                Text(texto).font(.system(.subheadline, design: .rounded).weight(.medium))
            }
            .padding(.horizontal, 14).padding(.vertical, 6).frame(minHeight: 44)
            .foregroundStyle(seleccionado ? Color.white : Color.primary)
            .background(seleccionado ? Color.marca : Color.superficie, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .strokeBorder(seleccionado ? Color.clear : Color.borde, lineWidth: 1)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(AlTocar())
        .accessibilityAddTraits(seleccionado ? .isSelected : [])
    }
}

/// Acomoda chips en varias líneas. Uno más ancho que la pantalla se parte en renglones.
struct FilaFluida: Layout {
    var espacio: CGFloat = 8

    private func medida(_ v: LayoutSubview, _ ancho: CGFloat) -> CGSize {
        let libre = v.sizeThatFits(.unspecified)
        if libre.width <= ancho { return libre }
        return v.sizeThatFits(ProposedViewSize(width: ancho, height: nil))
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let ancho = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, alto: CGFloat = 0, mayor: CGFloat = 0
        for v in subviews {
            let t = medida(v, ancho)
            if x + t.width > ancho, x > 0 { x = 0; y += alto + espacio; alto = 0 }
            mayor = max(mayor, x + t.width)
            x += t.width + espacio; alto = max(alto, t.height)
        }
        return CGSize(width: ancho == .infinity ? mayor : ancho, height: y + alto)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, alto: CGFloat = 0
        for v in subviews {
            let t = medida(v, bounds.width)
            if x + t.width > bounds.maxX, x > bounds.minX { x = bounds.minX; y += alto + espacio; alto = 0 }
            v.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(t))
            x += t.width + espacio; alto = max(alto, t.height)
        }
    }
}
