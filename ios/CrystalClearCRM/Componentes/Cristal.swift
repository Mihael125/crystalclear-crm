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
    /// Acento de agua para barras y trazos. Con texto blanco encima no alcanza el contraste.
    static let cristalClaro = Color(claro: 0x2FA6CF, oscuro: 0x2A8FB0)
    /// El tono de agua más claro que todavía deja leer texto blanco encima.
    static let cristalAgua = Color(claro: 0x0C6C88, oscuro: 0x134F63)
}

/// Fondo de facetas: siempre sale el mismo dibujo para la misma semilla.
/// El texto blanco se lee en todo el fondo. `brillo` (0 a 1) enciende las facetas de la esquina
/// de arriba a la derecha, como luz que entra: ahí no va texto.
struct FondoCristal: View {
    var semilla: UInt64 = 7
    var columnas = 6
    var filas = 3
    var brillo: Double = 0

    var body: some View {
        Canvas { ctx, tam in
            for faceta in facetas(tam) {
                ctx.fill(faceta.camino, with: .color(faceta.sombra))
                if faceta.luz > 0 { ctx.fill(faceta.camino, with: .color(Self.aguaPalida.opacity(faceta.luz))) }
                ctx.stroke(faceta.camino, with: .color(Color.white.opacity(0.05)), lineWidth: 0.5)
            }
        }
        .background(LinearGradient(colors: [Color.cristalHondo, Color.cristalMedio, Color.cristalAgua],
                                   startPoint: .topLeading, endPoint: .bottomTrailing))
        .accessibilityHidden(true)
    }

    private static let aguaPalida = Color(claro: 0xC4F1FA, oscuro: 0x9FD9EA)

    private struct Faceta {
        let camino: Path
        let sombra: Color
        let luz: Double
    }

    private func facetas(_ tam: CGSize) -> [Faceta] {
        guard tam.width > 0, tam.height > 0 else { return [] }
        var azar: UInt64 = (semilla &* 0x9E3779B97F4A7C15) | 1
        func siguiente() -> Double {
            azar ^= azar << 13
            azar ^= azar >> 7
            azar ^= azar << 17
            return Double(azar % 1000) / 1000
        }
        let dx: Double = Double(tam.width) / Double(columnas)
        let dy: Double = Double(tam.height) / Double(filas)
        var puntos: [[CGPoint]] = []
        for f in 0...filas {
            var fila: [CGPoint] = []
            for c in 0...columnas {
                // Los puntos de la orilla se mueven solo a lo largo de ella, para no dejar huecos.
                let jx: Double = (c == 0 || c == columnas) ? 0 : (siguiente() - 0.5) * dx * 0.8
                let jy: Double = (f == 0 || f == filas) ? 0 : (siguiente() - 0.5) * dy * 0.8
                fila.append(CGPoint(x: Double(c) * dx + jx, y: Double(f) * dy + jy))
            }
            puntos.append(fila)
        }
        var salida: [Faceta] = []
        for f in 0..<filas {
            for c in 0..<columnas {
                let a = puntos[f][c], b = puntos[f][c + 1], d = puntos[f + 1][c], e = puntos[f + 1][c + 1]
                // La diagonal cambia de lado: así no se ve como una cuadrícula.
                let triangulos: [[CGPoint]] = siguiente() > 0.5 ? [[a, b, d], [b, e, d]] : [[a, b, e], [a, e, d]]
                for t in triangulos {
                    var camino = Path()
                    camino.addLines(t)
                    camino.closeSubpath()
                    let tono: Double = siguiente()
                    let sombra: Color = tono > 0.5 ? Color.white.opacity((tono - 0.5) * 0.18) : Color.black.opacity((0.5 - tono) * 0.44)
                    salida.append(Faceta(camino: camino, sombra: sombra, luz: brilloEn(t, tam, siguiente())))
                }
            }
        }
        return salida
    }

    private func brilloEn(_ t: [CGPoint], _ tam: CGSize, _ tono: Double) -> Double {
        guard brillo > 0 else { return 0 }
        let mx: Double = Double(t[0].x + t[1].x + t[2].x) / 3 / Double(tam.width)
        let my: Double = Double(t[0].y + t[1].y + t[2].y) / 3 / Double(tam.height)
        let ex: Double = (mx - 0.92) / 0.28
        let ey: Double = (my - 0.12) / 0.75
        let cerca: Double = max(0, 1 - (ex * ex + ey * ey).squareRoot())
        return brillo * cerca * (0.10 + 0.32 * tono)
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
            ForEach(Array(["Contacto", "Decisión", "Vendido", "Instalado"].enumerated()), id: \.offset) { i, nombre in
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
