import SwiftUI
import WebKit

/// La tienda dentro de la app: llena el carrito y ahí mismo la persona revisa y paga. La app nunca toca pagar.
@MainActor final class TiendaWeb: NSObject, ObservableObject, WKNavigationDelegate, WKUIDelegate {
    enum Estado: Equatable { case cargando, enviando, toca, agregando, agregada, rechazada, verificar, bloqueada, fuera, tarda, listo }

    let web = WKWebView()
    let tienda: Tienda
    let lineas: [LineaLista]
    @Published private(set) var indice = 0
    @Published private(set) var estado = Estado.cargando
    @Published private(set) var agregadas: Set<String> = []
    /// Códigos que SupplyHouse no reconoció.
    @Published private(set) var malos: [String] = []

    private let ayudante = Bundle.main.url(forResource: "tienda", withExtension: "js").flatMap { try? String(contentsOf: $0, encoding: .utf8) } ?? ""
    private let lista: String
    private let paginaDePrueba: String?
    private var desde = Date()
    private var vigilante: Task<Void, Never>?

    init(tienda: Tienda, grupo: GrupoProveedor, paginaDePrueba: String? = nil) {
        self.tienda = tienda
        lineas = tienda.reconocidas(grupo)
        lista = Tienda.listaSupplyHouse(grupo)
        self.paginaDePrueba = paginaDePrueba
        super.init()
        web.navigationDelegate = self; web.uiDelegate = self
        web.allowsBackForwardNavigationGestures = true
        abrirPaso()
        vigilante = Task { [weak self] in
            while !Task.isCancelled { try? await Task.sleep(for: .milliseconds(500)); await self?.mirar() }
        }
    }
    func cerrar() { vigilante?.cancel(); web.stopLoading() }

    var linea: LineaLista? { tienda == .HOMEDEPOT && lineas.indices.contains(indice) ? lineas[indice] : nil }
    /// Lo que no quedó en el carrito.
    var pendientes: [LineaLista] {
        tienda == .HOMEDEPOT ? lineas.filter { !agregadas.contains($0.id) }
            : lineas.filter { malos.contains($0.sistema.codigo.trimmingCharacters(in: .whitespaces)) }
    }
    var enCarrito: [LineaLista] { let no = Set(pendientes.map(\.id)); return lineas.filter { !no.contains($0.id) } }

    /// La próxima que falte; al terminar abre el carrito.
    func siguiente() {
        repeat { indice += 1 } while indice < lineas.count && agregadas.contains(lineas[indice].id)
        abrirPaso()
    }
    func volver(a l: LineaLista) { if let i = lineas.firstIndex(where: { $0.id == l.id }) { indice = i; abrirPaso() } }
    func abrirPaso() {
        desde = Date(); estado = .cargando
        var url = tienda == .SUPPLYHOUSE ? Tienda.paginaSupplyHouse : Tienda.carritoHomeDepot
        if let l = linea { url = l.sistema.enlace } else if tienda == .HOMEDEPOT { estado = .listo }
        guard let u = URL(string: url) else { return }
        if let p = paginaDePrueba { web.loadHTMLString(p, baseURL: u) } else { web.load(URLRequest(url: u)) }
    }

    private func mirar() async {
        guard estado != .listo, estado != .agregada else { return }
        let paso = indice
        let llamada: String
        if let l = linea, let n = Tienda.numeroHomeDepot(l.sistema.enlace) { llamada = "cc.homedepot('\(n)', \(l.cantidad))" }
        else if let d = try? JSONEncoder().encode(lista), let t = String(data: d, encoding: .utf8) { llamada = "cc.supplyhouse(\(t))" }
        else { return }
        let r = try? await web.evaluateJavaScript(ayudante + "\n;" + llamada)
        guard paso == indice, estado != .listo else { return }
        guard let texto = r as? String, let d = (try? JSONSerialization.jsonObject(with: Data(texto.utf8))) as? [String: Any], let e = d["estado"] as? String else {
            if Date().timeIntervalSince(desde) > 25 { estado = .tarda }
            return
        }
        for m in d["malos"] as? [String] ?? [] where !malos.contains(m) { malos.append(m) }
        switch e {
        case "cargando": estado = Date().timeIntervalSince(desde) > 20 ? .tarda : .cargando
        case "enviando": estado = .enviando
        case "sinrespuesta": estado = .tarda
        case "toca": if estado != .rechazada { estado = .toca }
        case "agregando": estado = .agregando
        case "rechazada": estado = .rechazada
        case "verificar": estado = .verificar; desde = Date()
        case "bloqueada": estado = .bloqueada
        case "otra": estado = Date().timeIntervalSince(desde) > 6 ? .fuera : .cargando
        case "listo": estado = .listo
        case "agregada":
            estado = .agregada
            if let l = linea { agregadas.insert(l.id) }
            try? await Task.sleep(for: .milliseconds(1300))
            if paso == indice { siguiente() }
        default: break
        }
    }

    // Lo que la tienda abre en otra ventana se queda aquí mismo.
    func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration, for accion: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if accion.targetFrame == nil { webView.load(accion.request) }
        return nil
    }
}

private struct PaginaWeb: UIViewRepresentable {
    let web: WKWebView
    func makeUIView(context: Context) -> WKWebView { web }
    func updateUIView(_ v: WKWebView, context: Context) {}
}

@MainActor struct TiendaView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @Environment(\.openURL) private var abrir
    @StateObject private var t: TiendaWeb
    @State private var preguntar = false
    private let paraMarcar: [String: [String]]

    init(tienda: Tienda, grupo: GrupoProveedor, paginaDePrueba: String? = nil) {
        _t = StateObject(wrappedValue: TiendaWeb(tienda: tienda, grupo: grupo, paginaDePrueba: paginaDePrueba))
        paraMarcar = Dictionary(grupo.lineas.map { ($0.id, $0.compras.map(\.id)) }, uniquingKeysWith: { a, _ in a })
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) { PaginaWeb(web: t.web); Divider(); panel }
                .navigationTitle(t.tienda.nombre).navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } }
                    ToolbarItem(placement: .primaryAction) {
                        Button { if let u = t.web.url { abrir(u) } } label: { Label("Abrir en Safari", systemImage: "safari") }
                    }
                }
        }
        .sensoryFeedback(.success, trigger: t.agregadas.count)
        .onDisappear { t.cerrar() }
        .confirmationDialog("¿Ya pagaste en \(t.tienda.nombre)?", isPresented: $preguntar, titleVisibility: .visible) {
            Button("Sí, marcar \(t.enCarrito.count == 1 ? "1 producto" : "\(t.enCarrito.count) productos") como comprado") {
                repo.marcarComprado(t.enCarrito.flatMap { paraMarcar[$0.id] ?? [] }); cerrar()
            }
            Button("Todavía no", role: .cancel) {}
        }
    }

    private var panel: some View {
        VStack(alignment: .leading, spacing: 10) {
            if let l = t.linea {
                HStack(spacing: 12) {
                    FotoPieza(sistema: l.sistema, lado: 52)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("\(t.indice + 1) de \(t.lineas.count) · Cantidad \(l.cantidad)").font(.footnote.weight(.semibold)).monospacedDigit().foregroundStyle(Color.textoSecundario)
                        Text(l.sistema.nombre).font(.subtitulo).lineLimit(2)
                    }
                    Spacer(minLength: 0)
                }
            }
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                if [.cargando, .enviando, .agregando].contains(t.estado) { ProgressView().controlSize(.small) }
                Text(mensaje).font(.subheadline.weight(t.estado == .toca ? .bold : .regular)).fixedSize(horizontal: false, vertical: true)
            }
            .accessibilityElement(children: .combine)
            botones
        }
        .padding(16).frame(maxWidth: .infinity, alignment: .leading).background(.bar)
        .animation(.easeOut(duration: 0.2), value: t.estado)
    }

    private var mensaje: String {
        let faltan = t.pendientes.map(\.sistema.nombre).joined(separator: ", ")
        switch t.estado {
        case .cargando: return t.linea == nil ? "Abriendo \(t.tienda.nombre)…" : "Abriendo la pieza…"
        case .enviando: return "Pasando tu lista al carrito…"
        case .toca: return "La cantidad ya está puesta. Toca el botón “Add to Cart” de la página."
        case .agregando: return "Agregando…"
        case .agregada: return "Agregada."
        case .rechazada: return t.tienda == .HOMEDEPOT ? "Home Depot no la aceptó. Toca otra vez “Add to Cart” o sáltala." : "SupplyHouse no reconoció estos códigos: \(t.malos.joined(separator: ", ")). Corrígelos en Más → Catálogo."
        case .verificar: return "\(t.tienda.nombre) quiere comprobar que eres una persona. Haz lo que pide la página y yo sigo solo."
        case .bloqueada: return "\(t.tienda.nombre) no dejó abrir la página. Espera unos minutos o ábrela en Safari."
        case .fuera: return "Estás en otra página de la tienda. Si estabas entrando a tu cuenta, termina y vuelve a la pieza."
        case .tarda: return t.linea == nil ? "La página no contestó. Mira si te pide algo o intenta otra vez." : "No encontré el botón de agregar. Agrégala tú en la página o sáltala."
        case .listo: return t.lineas.isEmpty || t.enCarrito.isEmpty ? "No se agregó nada al carrito." : faltan.isEmpty ? "Carrito listo. Revísalo y paga aquí mismo." : "Carrito listo. No se agregó: \(faltan)."
        }
    }

    @ViewBuilder private var botones: some View {
        if t.estado == .listo {
            if !t.enCarrito.isEmpty { Button { preguntar = true } label: { Label("Ya pagué", systemImage: "checkmark") }.buttonStyle(BotonPrincipal()) }
            if t.tienda == .HOMEDEPOT, let l = t.pendientes.first { Button("Intentar con lo que faltó") { t.volver(a: l) }.font(.body.weight(.semibold)).frame(minHeight: 44) }
        } else if t.linea != nil {
            HStack(spacing: 20) {
                if [.fuera, .bloqueada, .tarda].contains(t.estado) { Button("Volver a la pieza") { t.abrirPaso() } }
                Button("Saltar esta") { t.siguiente() }
            }
            .font(.body.weight(.semibold)).frame(minHeight: 44)
        } else if [.bloqueada, .tarda, .rechazada].contains(t.estado) {
            Button("Intentar otra vez") { t.abrirPaso() }.font(.body.weight(.semibold)).frame(minHeight: 44)
        }
    }
}

#if DEBUG
/// Una página que imita a Home Depot, para probar sin internet.
let tiendaDePrueba = """
<meta name=viewport content="width=device-width"><body style="font:17px sans-serif"><a href="/cart">Cart <span></span></a><h2>Pieza de prueba</h2><p>\(String(repeating: "Texto de la página. ", count: 100))</p>
<div><div><input type="text" value="1"></div><button id=b style="padding:14px 40px" onclick="setTimeout(()=>{d.hidden=false;d.textContent='Added to Cart'},300)">Add to Cart</button></div><div role=dialog id=d hidden></div>
"""
#endif
