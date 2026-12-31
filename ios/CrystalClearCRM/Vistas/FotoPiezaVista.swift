import SwiftUI
import PhotosUI
import FirebaseCore

/// Habla con Firebase: primero el pase corto de App Check, luego la pregunta a Gemini.
@MainActor
enum IA {
    private static var pase: (token: String, vence: Date)?

    static func reconocer(_ permiso: PermisoIA?, jpg: Data, catalogo: [Sistema]) async throws -> PiezaVista {
        let piezas = catalogo.filter(\.activo)
        return try Reconocedor.leer(await preguntar(permiso, Reconocedor.pregunta(foto: jpg.base64EncodedString(), piezas: piezas), Reconocedor.paraFoto), piezas: piezas)
    }

    /// Manda la pregunta a Gemini y devuelve lo que contestó, tal cual.
    static func preguntar(_ permiso: PermisoIA?, _ cuerpo: Data, _ modelos: [String] = Reconocedor.paraTexto) async throws -> Data {
        guard let permiso else { throw ProblemaIA(mensaje: "Falta autorizar la app.", autorizar: true) }
        guard let op = FirebaseApp.app()?.options, let proyecto = op.projectID else { throw ProblemaIA(mensaje: "Firebase no está listo.") }
        let token = try await pedirPase(permiso.clave, proyecto, op)
        var ultimo = ProblemaIA(mensaje: "La IA no contestó."), probados: Set<String> = []
        for m in [permiso.modelo] + modelos where !m.isEmpty && probados.insert(m).inserted {
            let codigo: Int, datos: Data
            do { (codigo, datos) = try await enviar("https://firebasevertexai.googleapis.com/v1beta/projects/\(proyecto)/models/\(m):generateContent", Reconocedor.para(m, cuerpo), token, op) }
            catch let e as URLError where e.code == .timedOut {
                ultimo = ProblemaIA(mensaje: "La IA de Google está tardando mucho. No es tu internet: espera un minuto e intenta otra vez.", detalle: "\(m) no contestó en \(Int(Reconocedor.espera)) segundos")
                continue
            }
            if codigo == 200 { return datos }
            ultimo = Reconocedor.problema(codigo, datos, m)
            if ![400, 404, 429, 500, 503, 504].contains(codigo) { break }
        }
        throw ultimo
    }

    private static func pedirPase(_ clave: String, _ proyecto: String, _ op: FirebaseOptions) async throws -> String {
        if let p = pase, p.vence > Date() { return p.token }
        let cuerpo = (try? JSONSerialization.data(withJSONObject: ["debugToken": clave])) ?? Data()
        let (codigo, datos) = try await enviar("https://firebaseappcheck.googleapis.com/v1/projects/\(proyecto)/apps/\(op.googleAppID):exchangeDebugToken", cuerpo, nil, op)
        guard codigo == 200, let r = (try? JSONSerialization.jsonObject(with: datos)) as? [String: Any], let t = r["token"] as? String else {
            if (400...404).contains(codigo) { throw ProblemaIA(mensaje: "Falta autorizar la app en Firebase.", detalle: Reconocedor.detalle(codigo, datos), autorizar: true) }
            throw Reconocedor.problema(codigo, datos)
        }
        let segundos = Double((r["ttl"] as? String ?? "600s").dropLast()) ?? 600
        pase = (t, Date().addingTimeInterval(max(0, segundos - 60)))
        return t
    }

    private static func enviar(_ url: String, _ cuerpo: Data, _ pase: String?, _ op: FirebaseOptions) async throws -> (Int, Data) {
        guard let u = URL(string: url) else { throw ProblemaIA(mensaje: "Firebase no está listo.") }
        var q = URLRequest(url: u, timeoutInterval: Reconocedor.espera)
        q.httpMethod = "POST"; q.httpBody = cuerpo
        q.setValue("application/json", forHTTPHeaderField: "Content-Type")
        q.setValue(op.apiKey, forHTTPHeaderField: "x-goog-api-key")
        q.setValue(Bundle.main.bundleIdentifier, forHTTPHeaderField: "X-Ios-Bundle-Identifier")
        if let pase { q.setValue(pase, forHTTPHeaderField: "X-Firebase-AppCheck") }
        do {
            let (datos, r) = try await URLSession.shared.data(for: q)
            return ((r as? HTTPURLResponse)?.statusCode ?? 0, datos)
        } catch {
            if (error as? URLError)?.code == .cancelled { throw CancellationError() }
            if let e = error as? URLError, e.code == .timedOut { throw e }
            throw ProblemaIA(mensaje: "No hay conexión. Revisa el internet e intenta otra vez.", detalle: error.localizedDescription)
        }
    }
}

/// Una foto de la pieza real → las del catálogo que se le parecen → al pedido. La persona escoge; la app no decide sola.
struct FotoPiezaView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    /// Solo para la muestra y las pruebas: la foto con la que abre y lo que contestaría la IA.
    var fotoInicial: UIImage?
    var respuestaDePrueba: Data?
    @State private var foto: UIImage?
    @State private var intento = 0
    @State private var elegida: PhotosPickerItem?
    @State private var enCamara = false
    @State private var vista: PiezaVista?
    @State private var problema: ProblemaIA?
    @State private var viendo: Sistema?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if let foto {
                        Image(uiImage: foto).resizable().scaledToFit().frame(maxWidth: .infinity, maxHeight: 220)
                            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous)).accessibilityLabel("Tu foto")
                    } else {
                        Text("Tómale una foto y la busco en tu catálogo").font(.titulo)
                        Text("Ponla sobre algo liso y con buena luz. Si tiene la medida escrita, o la bolsa con la etiqueta, que salga en la foto. La foto se manda a Google para reconocerla: que no salgan personas ni papeles.")
                            .font(.subheadline).foregroundStyle(Color.textoSecundario)
                    }
                    botones
                    resultado
                }
                .frame(maxWidth: .infinity, alignment: .leading).padding(16)
            }
            .background(Color.fondoApp.ignoresSafeArea())
            .navigationTitle("Foto de la pieza").navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
            .safeAreaInset(edge: .bottom) {
                if repo.piezasPedidas > 0 {
                    Button { cerrar() } label: {
                        Label(repo.piezasPedidas == 1 ? "Seguir con el pedido (1 pieza)" : "Seguir con el pedido (\(repo.piezasPedidas) piezas)", systemImage: "checkmark")
                    }
                    .buttonStyle(BotonPrincipal()).padding(16).background(.bar)
                }
            }
        }
        .sheet(item: $viendo) { s in FichaPieza(sistema: s) }
        .fullScreenCover(isPresented: $enCamara) { Camara { usar($0) }.ignoresSafeArea() }
        .onChange(of: elegida) { _, e in
            guard let e else { return }
            Task {
                if let d = try? await e.loadTransferable(type: Data.self), let i = UIImage(data: d) { usar(i) }
                else { problema = ProblemaIA(mensaje: "No pude abrir esa foto. Prueba con otra.") }
                elegida = nil
            }
        }
        .onAppear { if foto == nil, let f = fotoInicial { usar(f) } }
        .task(id: intento) { await buscar() }
    }

    private var botones: some View {
        HStack(spacing: 10) {
            if UIImagePickerController.isSourceTypeAvailable(.camera) {
                if foto == nil { Button { enCamara = true } label: { Label("Tomar foto", systemImage: "camera") }.buttonStyle(BotonPrincipal()) }
                else { Button { enCamara = true } label: { CapsulaAccion(texto: "Otra foto", icono: "camera") }.buttonStyle(AlTocar()) }
            }
            PhotosPicker(selection: $elegida, matching: .images) { CapsulaAccion(texto: "Galería", icono: "photo.on.rectangle") }.buttonStyle(AlTocar())
        }
    }

    @ViewBuilder private var resultado: some View {
        if let p = problema {
            Label(p.mensaje, systemImage: "exclamationmark.triangle.fill").font(.subheadline.weight(.semibold)).foregroundStyle(Color.alertaTexto)
            if p.autorizar { AutorizarIA() }
            if foto != nil { Button { intento += 1 } label: { CapsulaAccion(texto: "Intentar otra vez", icono: "arrow.clockwise") }.buttonStyle(AlTocar()) }
            if !p.detalle.isEmpty { Text("Detalle: \(p.detalle)").font(.caption).foregroundStyle(Color.textoSecundario).textSelection(.enabled) }
        } else if let v = vista {
            VStack(alignment: .leading, spacing: 4) {
                Text(!v.esPieza ? "No veo una pieza en la foto" : v.descripcion.isEmpty ? "Pieza encontrada" : v.descripcion).font(.titulo)
                Text(v.explicacion).font(.subheadline).foregroundStyle(Color.textoSecundario)
            }
            ForEach(v.piezas) { s in
                TarjetaPieza(sistema: s, cantidad: repo.pedido[s.id] ?? 0, alVer: { viendo = s }) { repo.pedir(s.id, $0) }
            }
            if v.esPieza, !v.busqueda.isEmpty {
                if !v.piezas.isEmpty { Text("¿No es ninguna? Búscala en la tienda").font(.subtitulo).padding(.top, 4) }
                HStack(spacing: 10) {
                    tienda("Home Depot", "https://www.homedepot.com/s/", v.busqueda)
                    tienda("Amazon", "https://www.amazon.com/s?k=", v.busqueda)
                }
            }
        } else if foto != nil {
            HStack(spacing: 12) { ProgressView(); Text("Buscándola en tu catálogo…") }
        }
    }

    @ViewBuilder private func tienda(_ nombre: String, _ base: String, _ texto: String) -> some View {
        if let t = texto.addingPercentEncoding(withAllowedCharacters: .alphanumerics), let u = URL(string: base + t) {
            Link(destination: u) { CapsulaAccion(texto: nombre, icono: "arrow.up.right.square") }.buttonStyle(AlTocar())
        }
    }

    private func usar(_ i: UIImage) { foto = i; vista = nil; problema = nil; intento += 1 }

    private func buscar() async {
        guard let foto else { return }
        vista = nil; problema = nil
        do {
            if let r = respuestaDePrueba { vista = try Reconocedor.leer(r, piezas: repo.sistemas.filter(\.activo)); return }
            guard let jpg = Self.reducir(foto) else { throw ProblemaIA(mensaje: "No pude abrir esa foto. Prueba con otra.") }
            vista = try await IA.reconocer(await repo.permisoIA(), jpg: jpg, catalogo: repo.sistemas)
        } catch is CancellationError {
        } catch let p as ProblemaIA { problema = p }
        catch { problema = ProblemaIA(mensaje: "La IA no pudo contestar. Intenta otra vez.", detalle: error.localizedDescription) }
    }

    /// Derecha y de 1600 px como mucho: basta para leer una medida y gasta pocos datos.
    private static func reducir(_ i: UIImage) -> Data? {
        let escala = min(1, 1600 / max(i.size.width, i.size.height, 1))
        let tam = CGSize(width: i.size.width * escala, height: i.size.height * escala)
        let formato = UIGraphicsImageRendererFormat(); formato.scale = 1
        return UIGraphicsImageRenderer(size: tam, format: formato).image { _ in i.draw(in: CGRect(origin: .zero, size: tam)) }.jpegData(compressionQuality: 0.85)
    }
}

/// Se hace una sola vez, y lo hace el Dueño: registrar en Firebase la clave que usa todo el equipo.
struct AutorizarIA: View {
    @EnvironmentObject var repo: Repositorio
    @State private var clave: String?
    @State private var fallo = false
    @State private var copiada = false
    var body: some View {
        if !repo.esDueno {
            Text("Pídele al Dueño que entre aquí y autorice la app. Se hace una sola vez y sirve para todos.").font(.subheadline)
        } else {
            Tarjeta {
                VStack(alignment: .leading, spacing: 10) {
                    Text("Autorizar la app (una sola vez)").font(.subtitulo)
                    Text("1. Copia esta clave.\n2. En la computadora entra a console.firebase.google.com → Seguridad → App Check → Apps.\n3. En la app de iOS toca ⋮ → Administrar tokens de depuración → Agregar, y pega la clave.\n4. Haz lo mismo con la app de Android, con la misma clave.")
                        .font(.subheadline)
                    if let clave {
                        Text(clave).font(.footnote.monospaced()).textSelection(.enabled)
                        Button { UIPasteboard.general.string = clave; copiada = true } label: { CapsulaAccion(texto: copiada ? "Copiada" : "Copiar clave", icono: copiada ? "checkmark" : "doc.on.doc") }.buttonStyle(AlTocar())
                    } else { Text(fallo ? "No pude crear la clave. Revisa el internet y vuelve a entrar." : "Creando la clave…").font(.subheadline) }
                    Text("Es como una contraseña: no la compartas fuera de Firebase.").font(.caption).foregroundStyle(Color.textoSecundario)
                }
                .padding(16).frame(maxWidth: .infinity, alignment: .leading)
            }
            .task { clave = await repo.crearPermisoIA()?.clave; fallo = clave == nil }
        }
    }
}

private struct Camara: UIViewControllerRepresentable {
    @Environment(\.dismiss) private var cerrar
    let alTomar: (UIImage) -> Void
    func makeUIViewController(context: Context) -> UIImagePickerController {
        let c = UIImagePickerController(); c.sourceType = .camera; c.delegate = context.coordinator
        return c
    }
    func updateUIViewController(_ c: UIImagePickerController, context: Context) {}
    func makeCoordinator() -> Coordinador { Coordinador(self) }
    final class Coordinador: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let vista: Camara
        init(_ v: Camara) { vista = v }
        func imagePickerController(_ p: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            if let i = info[.originalImage] as? UIImage { vista.alTomar(i) }
            vista.cerrar()
        }
        func imagePickerControllerDidCancel(_ p: UIImagePickerController) { vista.cerrar() }
    }
}

#if DEBUG
/// Muestra con un codo del catálogo, sin internet.
struct FotoPiezaPruebaView: View {
    @EnvironmentObject var repo: Repositorio
    var body: some View {
        ZStack {
            Color.fondoApp.onAppear { if repo.sistema("hd_305103988") == nil { _ = repo.cargar(.homedepot) } }
            if let s = repo.sistema("hd_305103988") { FotoPiezaView(fotoInicial: FotoPieza.imagen(s), respuestaDePrueba: respuesta) }
        }
    }
    private var respuesta: Data {
        let n = repo.sistemas.filter(\.activo).enumerated().filter { ["hd_305103988", "hd_301541103"].contains($0.element.id) }.map { $0.offset + 1 }
        let texto = "{\"es_pieza\":true,\"descripcion\":\"Codo negro de 90° para tubo PEX\",\"medida\":\"\",\"busqueda\":\"PEX-B poly alloy 90 elbow\",\"numeros\":\(n)}"
        return (try? JSONSerialization.data(withJSONObject: ["candidates": [["content": ["parts": [["text": texto]]]]]])) ?? Data()
    }
}
#endif
