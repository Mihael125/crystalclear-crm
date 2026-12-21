import SwiftUI

struct LoginView: View {
    let cargando: Bool
    let error: String?
    let alEntrar: () -> Void

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                portada
                VStack(spacing: 16) {
                    Text("Clientes y compras del equipo")
                        .font(.titulo).multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                    if let error { aviso(error) }
                    Button(action: alEntrar) {
                        HStack(spacing: 10) {
                            if cargando { ProgressView().tint(.white) } else { Image(systemName: "person.crop.circle.fill") }
                            Text(cargando ? "Entrando…" : "Entrar con Google")
                        }
                    }
                    .buttonStyle(BotonPrincipal(ocupado: cargando))
                    .disabled(cargando)
                    Text("Solo para el equipo de CrystalClear. Si tu correo no está registrado, pídele acceso al Dueño.")
                        .font(.footnote).foregroundStyle(Color.textoSecundario).multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(.horizontal, 8)
            }
            .padding(16)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(Color.fondoApp.ignoresSafeArea())
    }

    /// El logo sobre las facetas, con luz detrás de la gota. Crece con la pantalla.
    private var portada: some View {
        // Todo va en capas encima: así el fondo manda el ancho y nada se sale de la pantalla.
        FondoCristal(semilla: 11, columnas: 5, filas: 6, brillo: 0.8)
            .overlay { LuzDeAgua(intensidad: 0.42).frame(width: 360, height: 360).offset(y: -46) }
            .overlay { Ondas(color: .white).frame(width: 330, height: 210).offset(y: 8) }
            .overlay {
                Image("LogoOscuro")
                    .resizable().scaledToFit().frame(width: 220)
                    .accessibilityLabel("CrystalClear Water Technology")
            }
            .containerRelativeFrame(.vertical) { alto, _ in max(330, alto * 0.56) }
            .clipShape(RoundedRectangle(cornerRadius: 32, style: .continuous))
            .background {
                RoundedRectangle(cornerRadius: 32, style: .continuous).fill(Color.cristalMedio)
                    .shadow(color: Color.sombra.opacity(0.24), radius: 18, y: 10)
            }
    }

    private func aviso(_ texto: String) -> some View {
        Tarjeta(fondo: .alertaFondo, borde: .alertaBorde) {
            Label(texto, systemImage: "exclamationmark.triangle.fill")
                .font(.subheadline).foregroundStyle(Color.alertaTexto)
                .fixedSize(horizontal: false, vertical: true)
                .padding(14)
        }
    }
}

/// Ondas de agua suaves detrás del logo.
struct Ondas: View {
    var color: Color = .marca
    var body: some View {
        Canvas { ctx, tam in
            for i in 0..<4 {
                let f = 1 - CGFloat(i) * 0.2
                let r = CGRect(x: tam.width * (1 - f) / 2, y: tam.height * 0.62 - tam.height * 0.16 * f,
                               width: tam.width * f, height: tam.height * 0.32 * f)
                // Las de afuera se apagan, como en el agua.
                let fuerza: Double = 0.10 + Double(i) * 0.06
                ctx.stroke(Path(ellipseIn: r), with: .color(color.opacity(fuerza)), lineWidth: 1.5)
            }
        }
        .accessibilityHidden(true)
    }
}

/// Resplandor redondo detrás de la gota.
private struct LuzDeAgua: View {
    let intensidad: Double
    var body: some View {
        GeometryReader { g in
            RadialGradient(colors: [Self.agua.opacity(intensidad), Self.agua.opacity(intensidad * 0.35), Self.agua.opacity(0)],
                           center: .center, startRadius: 0, endRadius: min(g.size.width, g.size.height) / 2)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
    private static let agua = Color(claro: 0x9FE6F5, oscuro: 0x6FC4DB)
}

// MARK: - Bienvenida

/// Cómo está la gota en un instante de la animación.
private struct PoseGota {
    var altura: CGFloat = -460      // 0 = tocando el agua
    var giro: Double = -300
    var escala: CGFloat = 0.72
    var aplaste: CGFloat = 1        // alto de la gota; el ancho compensa
    var destello: CGFloat = -1      // brillo que cruza las facetas, de -1 a 1
    var luz: Double = 0.18          // resplandor del agua
    var ondas: Double = 0           // segundos desde que tocó el agua

    static let quieta = PoseGota(altura: 0, giro: 0, escala: 1, aplaste: 1, destello: 1, luz: 0.42)
}

/// Bienvenida: la gota cae girando en 3D, rebota en el agua, suelta ondas y la luz cruza sus facetas.
/// Dura 1.6 s. Con Reducir movimiento la gota ya está en su lugar y todo aparece con un fundido.
struct IntroView: View {
    let nombre: String
    let alTerminar: () -> Void
    @Environment(\.accessibilityReduceMotion) private var sinMovimiento
    @State private var cae = false
    @State private var texto = false

    var body: some View {
        ZStack {
            FondoCristal(semilla: 7, columnas: 5, filas: 9, brillo: 0.6).ignoresSafeArea()
            VStack(spacing: 10) {
                escena.frame(width: 300, height: 290)
                saludo
            }
            .padding(.horizontal, 24)
        }
        .statusBarHidden(true)
        .task { await animar() }
    }

    @ViewBuilder private var escena: some View {
        if sinMovimiento {
            EscenaGota(pose: PoseGota.quieta, quieta: true).opacity(texto ? 1 : 0)
        } else {
            gotaAnimada
        }
    }

    private var saludo: some View {
        VStack(spacing: 4) {
            Text("Hola, \(nombre)").font(.system(.title, design: .rounded).weight(.bold))
                .fixedSize(horizontal: false, vertical: true)
            Text("CrystalClear CRM").font(.subheadline.weight(.medium)).opacity(0.92)
        }
        .multilineTextAlignment(.center)
        .foregroundStyle(.white)
        .opacity(texto ? 1 : 0)
        .offset(y: texto || sinMovimiento ? 0 : 14)
    }

    // Toca el agua a los 0.44 s; todas las pistas cuentan desde el mismo inicio.
    private var gotaAnimada: some View {
        KeyframeAnimator(initialValue: PoseGota(), trigger: cae) { pose in
            EscenaGota(pose: pose, quieta: false)
        } keyframes: { _ in
            KeyframeTrack(\PoseGota.altura) {
                LinearKeyframe(0, duration: 0.44, timingCurve: .easeIn)
                LinearKeyframe(-58, duration: 0.19, timingCurve: .easeOut)
                LinearKeyframe(0, duration: 0.19, timingCurve: .easeIn)
                LinearKeyframe(-12, duration: 0.10, timingCurve: .easeOut)
                LinearKeyframe(0, duration: 0.10, timingCurve: .easeIn)
            }
            KeyframeTrack(\PoseGota.giro) {
                LinearKeyframe(-32, duration: 0.44)
                LinearKeyframe(0, duration: 0.52, timingCurve: .easeOut)
            }
            KeyframeTrack(\PoseGota.escala) {
                LinearKeyframe(1, duration: 0.44, timingCurve: .easeIn)
            }
            KeyframeTrack(\PoseGota.aplaste) {
                LinearKeyframe(1.06, duration: 0.42, timingCurve: .easeIn)
                LinearKeyframe(0.82, duration: 0.07, timingCurve: .easeOut)
                LinearKeyframe(1.05, duration: 0.13, timingCurve: .easeOut)
                LinearKeyframe(1, duration: 0.18)
                LinearKeyframe(0.93, duration: 0.06, timingCurve: .easeOut)
                LinearKeyframe(1, duration: 0.16, timingCurve: .easeOut)
            }
            KeyframeTrack(\PoseGota.destello) {
                LinearKeyframe(-1, duration: 0.86)
                LinearKeyframe(1, duration: 0.55, timingCurve: .easeInOut)
            }
            KeyframeTrack(\PoseGota.luz) {
                LinearKeyframe(0.18, duration: 0.42)
                LinearKeyframe(0.70, duration: 0.08, timingCurve: .easeOut)
                LinearKeyframe(0.42, duration: 0.60, timingCurve: .easeOut)
            }
            KeyframeTrack(\PoseGota.ondas) {
                LinearKeyframe(0, duration: 0.44)
                LinearKeyframe(1.3, duration: 1.3)
            }
        }
    }

    @MainActor private func animar() async {
        if sinMovimiento {
            withAnimation(.easeInOut(duration: 0.4)) { texto = true }
            try? await Task.sleep(for: .milliseconds(1300))
        } else {
            try? await Task.sleep(for: .milliseconds(40))   // que se dibuje la pose inicial
            cae = true
            try? await Task.sleep(for: .milliseconds(680))
            withAnimation(.easeOut(duration: 0.4)) { texto = true }
            try? await Task.sleep(for: .milliseconds(880))
        }
        if !Task.isCancelled { alTerminar() }
    }
}

/// La gota, su sombra y las ondas en una pose. `quieta` dibuja las ondas ya formadas.
private struct EscenaGota: View {
    let pose: PoseGota
    let quieta: Bool

    private let agua: CGFloat = 92      // qué tan abajo del centro está el agua
    private let lado: CGFloat = 270     // la imagen trae aire: la gota ocupa del 22 % al 79 % del alto

    var body: some View {
        ZStack {
            LuzDeAgua(intensidad: pose.luz).frame(width: 340, height: 340).offset(y: 10)
            if quieta {
                Ondas(color: .white).frame(width: 300, height: 180).offset(y: agua - 22)
            } else {
                ForEach(0..<3, id: \.self) { i in onda(i) }
            }
            sombra
            gota
        }
        .accessibilityHidden(true)
    }

    /// Cada onda sale un poco después de la anterior, corre rápido y se apaga.
    private func onda(_ i: Int) -> some View {
        let avance: Double = min(1, max(0, (pose.ondas - Double(i) * 0.18) / 0.9))
        let abierta: Double = 1 - (1 - avance) * (1 - avance)
        let visible: Double = avance > 0 ? 0.8 * (1 - avance) : 0
        return Ellipse().stroke(Color.white.opacity(visible), lineWidth: 2)
            .frame(width: 50 + 280 * abierta, height: 10 + 58 * abierta)
            .offset(y: agua)
    }

    /// Se junta y oscurece cuando la gota se acerca al agua.
    private var sombra: some View {
        let lejos: CGFloat = min(1, abs(pose.altura) / 460)
        let cerca: Double = Double(1 - lejos)
        return Ellipse()
            .fill(RadialGradient(colors: [Color.black.opacity(0.42 * cerca), Color.black.opacity(0)], center: .center, startRadius: 0, endRadius: 62))
            .frame(width: 124 + 90 * lejos, height: 24)
            .offset(y: agua)
    }

    private var gota: some View {
        let ancho: CGFloat = 1 + (1 - pose.aplaste) * 0.7
        let pie = UnitPoint(x: 0.5, y: 0.79)
        return Image("Gota").resizable().scaledToFit()
            .overlay {
                Color.clear.overlay { brillo }.mask { Image("Gota").resizable().scaledToFit() }
            }
            .frame(width: lado, height: lado)
            .rotation3DEffect(.degrees(pose.giro), axis: (x: 0, y: 1, z: 0), perspective: 0.6)
            .scaleEffect(x: ancho * pose.escala, y: pose.aplaste * pose.escala, anchor: pie)
            .offset(y: agua - lado * 0.29 + pose.altura)
    }

    /// Franja de luz inclinada que cruza la gota; en reposo queda fuera de ella.
    private var brillo: some View {
        LinearGradient(colors: [Color.white.opacity(0), Color.white.opacity(0.85), Color.white.opacity(0)],
                       startPoint: .leading, endPoint: .trailing)
            .frame(width: 46, height: lado * 1.3)
            .rotationEffect(.degrees(22))
            .offset(x: pose.destello * lado * 0.5)
    }
}
