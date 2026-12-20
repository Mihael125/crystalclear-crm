import SwiftUI

struct LoginView: View {
    let cargando: Bool
    let error: String?
    let alEntrar: () -> Void
    @Environment(\.colorScheme) private var esquema

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                ZStack {
                    Ondas().frame(width: 340, height: 220)
                    Image(esquema == .dark ? "LogoOscuro" : "LogoClaro")
                        .resizable().scaledToFit().frame(width: 240)
                        .accessibilityLabel("CrystalClear Water Technology")
                }
                .padding(.top, 40)
                Text("Clientes y compras del equipo")
                    .font(.headline).foregroundStyle(Color.textoSecundario)
                Button(action: alEntrar) {
                    HStack(spacing: 10) {
                        if cargando { ProgressView().tint(.white) } else { Image(systemName: "person.crop.circle.fill") }
                        Text(cargando ? "Entrando…" : "Entrar con Google")
                    }
                }
                .buttonStyle(BotonPrincipal())
                .disabled(cargando)
                .padding(.top, 28)
                Text("Solo para el equipo de CrystalClear. Si tu correo no está registrado, pídele acceso al Dueño.")
                    .font(.footnote).foregroundStyle(Color.textoSecundario).multilineTextAlignment(.center)
                if let error {
                    Tarjeta(fondo: .alertaFondo, borde: .alertaBorde) {
                        Label(error, systemImage: "exclamationmark.triangle.fill")
                            .font(.subheadline).foregroundStyle(Color.alertaTexto).padding(14)
                    }
                    .padding(.top, 12)
                }
            }
            .padding(24)
        }
        .background(Color.fondoApp.ignoresSafeArea())
    }
}

/// Ondas de agua suaves detrás del logo.
struct Ondas: View {
    var body: some View {
        Canvas { ctx, tam in
            for i in 0..<4 {
                let f = 1 - CGFloat(i) * 0.2
                let r = CGRect(x: tam.width * (1 - f) / 2, y: tam.height * 0.62 - tam.height * 0.16 * f,
                               width: tam.width * f, height: tam.height * 0.32 * f)
                ctx.stroke(Path(ellipseIn: r), with: .color(.marca.opacity(0.22 - Double(i) * 0.04)), lineWidth: 2)
            }
        }
        .accessibilityHidden(true)
    }
}

/// Bienvenida: la gota entra girando en 3D, cae, rebota sobre su sombra y suelta ondas.
struct IntroView: View {
    let nombre: String
    let alTerminar: () -> Void
    @State private var giro: Double = -110
    @State private var caida: CGFloat = -180
    @State private var escala: CGFloat = 0.55
    @State private var ondas = false
    @State private var texto = false

    var body: some View {
        ZStack {
            Color.fondoApp.ignoresSafeArea()
            VStack(spacing: 6) {
                ZStack {
                    ForEach(0..<3) { i in
                        Ellipse().stroke(Color.marca.opacity(ondas ? 0 : 0.45), lineWidth: 2.5)
                            .frame(width: ondas ? 300 : 70, height: ondas ? 60 : 14)
                            .offset(y: 70)
                            .animation(.easeOut(duration: 1.1).delay(Double(i) * 0.22), value: ondas)
                    }
                    Ellipse().fill(RadialGradient(colors: [.black.opacity(0.28 * Double(1 + caida / 180)), .clear], center: .center, startRadius: 0, endRadius: 60))
                        .frame(width: 120 * escala * (1 + caida / 360), height: 22).offset(y: 72)
                    Image("Gota").resizable().scaledToFit().frame(width: 200, height: 200)
                        .rotation3DEffect(.degrees(giro), axis: (x: 0, y: 1, z: 0), perspective: 0.6)
                        .scaleEffect(escala)
                        .offset(y: caida)
                }
                .frame(height: 260)
                Text("Hola, \(nombre)").font(.title2.bold()).opacity(texto ? 1 : 0).offset(y: texto ? 0 : 16)
                Text("CrystalClear CRM").font(.subheadline).foregroundStyle(Color.textoSecundario).opacity(texto ? 1 : 0)
            }
        }
        .task {
            withAnimation(.spring(response: 0.9, dampingFraction: 0.55)) { giro = 0 }
            withAnimation(.spring(response: 0.8, dampingFraction: 0.5)) { escala = 1 }
            withAnimation(.spring(response: 0.55, dampingFraction: 0.42)) { caida = 0 }
            try? await Task.sleep(for: .milliseconds(550))
            ondas = true
            withAnimation(.easeOut(duration: 0.4)) { texto = true }
            try? await Task.sleep(for: .milliseconds(1200))
            alTerminar()
        }
    }
}
