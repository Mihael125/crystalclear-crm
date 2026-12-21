import SwiftUI

// Lenguaje visual "Cristal": las facetas de la gota del logo, números redondeados y tarjetas suaves.

extension Font {
    static let titulo = Font.system(.title2, design: .rounded).weight(.bold)
    static let subtitulo = Font.system(.headline, design: .rounded)
    static let numero = Font.system(.title, design: .rounded).weight(.bold)
}

extension Color {
    static let cristalHondo = Color(claro: 0x083B70, oscuro: 0x0A1E38)
    static let cristalMedio = Color(claro: 0x0B5FA5, oscuro: 0x10406F)
    static let cristalClaro = Color(claro: 0x2FA6CF, oscuro: 0x17667F)
}

/// Fondo de facetas: siempre sale el mismo dibujo para la misma semilla.
struct FondoCristal: View {
    var semilla: UInt64 = 7
    var columnas = 6
    var filas = 3

    var body: some View {
        Canvas { ctx, tam in
            var azar = semilla &* 0x9E3779B97F4A7C15 | 1
            func siguiente() -> CGFloat {
                azar ^= azar << 13; azar ^= azar >> 7; azar ^= azar << 17
                return CGFloat(azar % 1000) / 1000
            }
            let dx = tam.width / CGFloat(columnas), dy = tam.height / CGFloat(filas)
            var puntos: [[CGPoint]] = []
            for f in 0...filas {
                var fila: [CGPoint] = []
                for c in 0...columnas {
                    let borde = f == 0 || f == filas || c == 0 || c == columnas
                    let jx = borde ? 0 : (siguiente() - 0.5) * dx * 0.7
                    let jy = borde ? 0 : (siguiente() - 0.5) * dy * 0.7
                    fila.append(CGPoint(x: CGFloat(c) * dx + jx, y: CGFloat(f) * dy + jy))
                }
                puntos.append(fila)
            }
            for f in 0..<filas {
                for c in 0..<columnas {
                    let a = puntos[f][c], b = puntos[f][c + 1], d = puntos[f + 1][c], e = puntos[f + 1][c + 1]
                    for t in [[a, b, d], [b, e, d]] {
                        var camino = Path()
                        camino.addLines(t); camino.closeSubpath()
                        let luz = siguiente()
                        let color: Color = luz > 0.5 ? .white.opacity(Double(luz - 0.5) * 0.34) : .black.opacity(Double(0.5 - luz) * 0.22)
                        ctx.fill(camino, with: .color(color))
                    }
                }
            }
        }
        .background(LinearGradient(colors: [.cristalHondo, .cristalMedio, .cristalClaro], startPoint: .topLeading, endPoint: .bottomTrailing))
        .accessibilityHidden(true)
    }
}

/// En qué paso va la venta: Contacto → Cotizado → Vendido → Instalado.
struct EtapasVenta: View {
    let estado: EstadoCliente
    private var paso: Int {
        switch estado {
        case .NUEVO, .POR_LLAMAR: 0
        case .CONSULTANDO, .COTIZADO: 1
        case .VENDIDO: 2
        case .INSTALADO: 3
        case .PERDIDO: -1
        }
    }
    var body: some View {
        HStack(alignment: .top, spacing: 6) {
            ForEach(Array(["Contacto", "Cotizado", "Vendido", "Instalado"].enumerated()), id: \.offset) { i, nombre in
                VStack(alignment: .leading, spacing: 5) {
                    Capsule().fill(i <= paso ? Color.cristalClaro : Color.neutroFondo).frame(height: 6)
                    Text(nombre).font(.caption2.weight(i == paso ? .bold : .regular))
                        .foregroundStyle(i == paso ? Color.marcaTexto : Color.textoSecundario)
                        .lineLimit(1).minimumScaleFactor(0.8)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Etapa de la venta: \(estado.etiqueta)")
    }
}

/// Se hunde un poco al tocarlo. Para tarjetas y botones que abren algo.
struct AlTocar: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var sinMovimiento
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !sinMovimiento ? 0.975 : 1)
            .opacity(configuration.isPressed ? 0.88 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.75), value: configuration.isPressed)
    }
}
