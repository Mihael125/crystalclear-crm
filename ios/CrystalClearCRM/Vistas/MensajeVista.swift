import SwiftUI

/// Con las notas del cliente escribe tres mensajes para escoger. La app no manda nada: abre el mensaje escrito y la persona lo envía.
struct EscribirMensaje: View {
    let cliente: Cliente
    @State private var abierta = false
    var body: some View {
        Button { abierta = true } label: { CapsulaAccion(texto: "Escribir mensaje", icono: "square.and.pencil") }
            .buttonStyle(AlTocar())
            .sheet(isPresented: $abierta) { MensajeView(cliente: cliente) }
    }
}

struct MensajeView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @Environment(\.openURL) private var abrir
    let cliente: Cliente
    /// Solo para la muestra y las pruebas.
    var respuestaDePrueba: Data?
    @State private var motivo: MotivoMensaje = .seguimiento
    @State private var enIngles = false
    @State private var ocupado = false
    @State private var mensajes: [String] = []
    @State private var problema: ProblemaIA?
    @State private var verNotas = false
    @State private var copiado: String?

    private var notas: String { PitchIA.notas(cliente, llamadas: repo.llamadasDe(cliente.id), equipo: repo.miembros) }

    var body: some View {
        let notas = notas
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    FilaFluida(espacio: 8) {
                        ForEach(MotivoMensaje.allCases) { m in Chip(texto: m.rawValue, seleccionado: motivo == m) { motivo = m } }
                    }
                    HStack(spacing: 8) {
                        Chip(texto: "Español", seleccionado: !enIngles) { enIngles = false }
                        Chip(texto: "Inglés", seleccionado: enIngles) { enIngles = true }
                    }
                    if notas.isEmpty { Text("Este cliente todavía no tiene notas, así que el mensaje va a salir general.").font(.subheadline).foregroundStyle(Color.textoSecundario) }
                    Button { Task { await escribir(notas) } } label: {
                        Label(ocupado ? "Escribiendo…" : mensajes.isEmpty ? "Escribir con IA" : "Escribir otros", systemImage: "sparkles")
                    }
                    .buttonStyle(BotonPrincipal()).disabled(ocupado)
                    if let f = problema {
                        Label(f.mensaje, systemImage: "exclamationmark.triangle.fill").font(.subheadline.weight(.semibold)).foregroundStyle(Color.alertaTexto)
                        if f.autorizar { AutorizarIA() }
                        if !f.detalle.isEmpty { Text("Detalle: \(f.detalle)").font(.caption).foregroundStyle(Color.textoSecundario).textSelection(.enabled) }
                    }
                    ForEach(mensajes, id: \.self) { tarjeta($0) }
                    if !mensajes.isEmpty { Text("Se abre escrito y tú lo envías. Ahí mismo lo puedes cambiar.").font(.caption).foregroundStyle(Color.textoSecundario) }
                    if !notas.isEmpty {
                        Button(verNotas ? "Ocultar lo que se manda a la IA" : "Ver lo que se manda a la IA") { verNotas.toggle() }.font(.subheadline.weight(.semibold))
                        if verNotas { Text(notas).font(.footnote).foregroundStyle(Color.textoSecundario) }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading).padding(16)
            }
            .background(Color.fondoApp.ignoresSafeArea())
            .navigationTitle("Escribir mensaje").navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
        }
    }

    private var numero: String? {
        let d = String(cliente.telefono.filter(\.isNumber).suffix(10))
        return d.count == 10 ? d : nil
    }

    private func tarjeta(_ t: String) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(t).textSelection(.enabled)
            FilaFluida(espacio: 8) {
                if let numero {
                    Button { enviar("sms:+1\(numero)&body=", t) } label: { CapsulaAccion(texto: "Texto", icono: "message") }.buttonStyle(AlTocar())
                    Button { enviar("https://wa.me/1\(numero)?text=", t) } label: { CapsulaAccion(texto: "WhatsApp", icono: "bubble.left.and.bubble.right") }.buttonStyle(AlTocar())
                }
                Button { UIPasteboard.general.string = t; copiado = t } label: { CapsulaAccion(texto: copiado == t ? "Copiado" : "Copiar", icono: copiado == t ? "checkmark" : "doc.on.doc") }.buttonStyle(AlTocar())
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading).padding(16)
        .background(Color.superficie, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private func enviar(_ base: String, _ texto: String) {
        if let t = texto.addingPercentEncoding(withAllowedCharacters: .alphanumerics), let u = URL(string: base + t) { abrir(u) }
    }

    /// Se pide solo al tocar el botón: el nivel gratis tiene un tope de preguntas al día.
    private func escribir(_ notas: String) async {
        ocupado = true; problema = nil; mensajes = []; copiado = nil
        defer { ocupado = false }
        do {
            let datos: Data
            if let r = respuestaDePrueba { datos = r }
            else { datos = try await IA.preguntar(await repo.permisoIA(), MensajeIA.pregunta(notas, motivo, enIngles: enIngles)) }
            mensajes = try MensajeIA.leer(datos, nombre: cliente.nombre)
        } catch is CancellationError {
        } catch let p as ProblemaIA { problema = p }
        catch { problema = ProblemaIA(mensaje: "La IA no pudo contestar. Intenta otra vez.", detalle: error.localizedDescription) }
    }
}

#if DEBUG
extension MensajeView {
    static var respuestaDemo: Data {
        let r = ["mensajes": ["Hola, {nombre}, le escribo de CrystalClear. ¿Pudo platicar con su esposa sobre el sistema? Si les parece bien, vemos el día de la instalación.",
                              "Buenas tardes, {nombre}. Soy de CrystalClear. Me quedé pensando en lo que me dijo de consultarlo en casa. ¿Les quedó alguna duda que les pueda resolver?",
                              "Hola, {nombre}, de CrystalClear. ¿Ya lo platicaron en casa?"]]
        let texto = String(decoding: (try? JSONSerialization.data(withJSONObject: r)) ?? Data(), as: UTF8.self)
        return (try? JSONSerialization.data(withJSONObject: ["candidates": [["content": ["parts": [["text": texto]]]]]])) ?? Data()
    }
}
#endif
