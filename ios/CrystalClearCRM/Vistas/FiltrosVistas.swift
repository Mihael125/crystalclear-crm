import SwiftUI

// MARK: - Cambio de filtros: su propia pantalla, aparte de las llamadas de venta

struct FiltrosView: View {
    @EnvironmentObject var repo: Repositorio

    var body: some View {
        let todos = repo.conFiltros()
        let tocan = todos.filter { $0.tocanFiltros() }
        let despues = todos.filter { !$0.tocanFiltros() }
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if todos.isEmpty {
                    EstadoVacio(icono: "arrow.triangle.2.circlepath", texto: "Al marcar un cliente como instalado, activa Avisarme del cambio de filtros. También puedes activarlo en Editar.", titulo: "Nadie tiene recordatorio")
                } else {
                    TituloSeccion(texto: "Ya toca o toca esta semana", icono: "exclamationmark.circle.fill", color: .aguaTexto, cuenta: tocan.count)
                    if tocan.isEmpty { EstadoVacio(icono: "checkmark.circle.fill", texto: "Todos están al día.") }
                    ForEach(tocan) { c in TarjetaFiltros(cliente: c, conNombre: true) }
                    if !despues.isEmpty {
                        TituloSeccion(texto: "Más adelante", icono: "calendar", cuenta: despues.count)
                        ForEach(despues) { c in TarjetaFiltros(cliente: c, conNombre: true) }
                    }
                }
            }
            .padding(16)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Cambio de filtros").navigationBarTitleDisplayMode(.inline)
    }
}

/// Cuándo le toca, escribirle por WhatsApp y marcar que ya se cambiaron.
struct TarjetaFiltros: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.openURL) private var abrir
    let cliente: Cliente
    var conNombre = false
    @State private var confirmar = false
    @State private var hechos = 0

    private var cuando: String {
        guard let p = cliente.proximoCambioFiltros else { return "Falta la fecha del último cambio" }
        let d = Fechas.dias(desde: Date(), hasta: p)
        let dia = Fechas.diaCorto(p)
        if d < 0 { return d == -1 ? "Le tocaba ayer, \(dia)" : "Le tocaba el \(dia), hace \(-d) días" }
        return d == 0 ? "Le toca hoy" : d == 1 ? "Le toca mañana, \(dia)" : "Le toca el \(dia), en \(d) días"
    }

    var body: some View {
        let toca = cliente.tocanFiltros()
        Tarjeta {
            VStack(alignment: .leading, spacing: 12) {
                if conNombre {
                    NavigationLink { ClienteView(clienteId: cliente.id) } label: { datos(toca) }.buttonStyle(AlTocar())
                } else { datos(toca) }
                HStack(spacing: 10) {
                    Button(action: escribir) { CapsulaAccion(texto: "Escribirle", icono: "message.fill") }
                        .buttonStyle(AlTocar()).disabled(numero == nil).opacity(numero == nil ? 0.45 : 1)
                    Button { confirmar = true } label: { CapsulaAccion(texto: "Ya se cambiaron", icono: "checkmark") }.buttonStyle(AlTocar())
                }
            }
            .padding(14).frame(maxWidth: .infinity, alignment: .leading)
        }
        .sensoryFeedback(.success, trigger: hechos)
        .confirmationDialog("¿Ya se cambiaron los filtros de \(cliente.nombre)?", isPresented: $confirmar, titleVisibility: .visible) {
            Button("Sí, hoy") { repo.filtrosCambiados(cliente.id); hechos += 1 }
        } message: { Text("El siguiente aviso se cuenta desde hoy. Si fue otro día, cámbialo en Editar.") }
    }

    private func datos(_ toca: Bool) -> some View {
        HStack(alignment: .top, spacing: 12) {
            MosaicoIcono(icono: "arrow.triangle.2.circlepath", fondo: toca ? .aguaFondo : .neutroFondo, color: toca ? .aguaTexto : .neutroTexto)
            VStack(alignment: .leading, spacing: 3) {
                Text(conNombre ? cliente.nombre : "Cambio de filtros").font(.subtitulo).foregroundStyle(Color.primary)
                Text(cuando).font(.subheadline.weight(toca ? .semibold : .regular)).foregroundStyle(toca ? Color.aguaTexto : Color.textoSecundario)
                Text(detalle).font(.footnote).foregroundStyle(Color.textoSecundario)
            }
            .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
            if conNombre { Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(Color.textoSecundario) }
        }
        .contentShape(Rectangle())
    }

    private var detalle: String {
        [Filtros.cada(cliente.filtrosCadaMeses), conNombre ? cliente.sistemaInstalado : ""].filter { !$0.isEmpty }.joined(separator: " · ")
    }
    private var numero: String? {
        let d = String(cliente.telefono.filter(\.isNumber).suffix(10))
        return d.count == 10 ? d : nil
    }
    /// Abre WhatsApp con el mensaje escrito; la persona lo revisa y lo envía.
    private func escribir() {
        guard let numero else { return }
        var u = URLComponents(string: "https://wa.me/1\(numero)")
        u?.queryItems = [URLQueryItem(name: "text", value: Filtros.mensaje(cliente, yo: repo.usuarioActual.nombre))]
        if let url = u?.url { abrir(url) }
    }
}

struct AvisoFiltros: View {
    let cuantos: Int
    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "arrow.triangle.2.circlepath").font(.body.weight(.semibold))
            VStack(alignment: .leading, spacing: 2) {
                Text(cuantos == 1 ? "A 1 cliente le toca cambio de filtros" : "A \(cuantos) clientes les toca cambio de filtros").font(.subheadline.weight(.semibold))
                Text("Ver cambio de filtros").font(.footnote)
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 8)
            Image(systemName: "chevron.right").font(.footnote.weight(.bold))
        }
        .foregroundStyle(Color.aguaTexto).padding(16)
        .background(Color.aguaFondo, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}
