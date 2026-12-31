import SwiftUI

/// Con las notas del cliente arma cómo abrir la llamada, qué contestar y con qué cerrar.
struct PrepararLlamada: View {
    let cliente: Cliente
    @State private var abierta = false
    var body: some View {
        Button { abierta = true } label: { CapsulaAccion(texto: "Preparar llamada", icono: "sparkles") }
            .buttonStyle(AlTocar())
            .sheet(isPresented: $abierta) { PitchView(cliente: cliente) }
    }
}

struct PitchView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    let cliente: Cliente
    /// Solo para la muestra y las pruebas.
    var respuestaDePrueba: Data?
    @State private var enIngles = false
    @State private var intento = 0
    @State private var pitch: Pitch?
    @State private var problema: ProblemaIA?
    @State private var verNotas = false
    @State private var copiado = false

    private var notas: String { PitchIA.notas(cliente, llamadas: repo.llamadasDe(cliente.id), equipo: repo.miembros) }
    private struct Pedido: Equatable { let notas: String, enIngles: Bool, intento: Int }

    var body: some View {
        let notas = notas
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if notas.isEmpty {
                        Text("Este cliente todavía no tiene notas. Escribe qué le interesó y qué lo frenó, en su ficha o al registrar la llamada, y con eso te armo el pitch.")
                    } else {
                        HStack(spacing: 8) {
                            Chip(texto: "Español", seleccionado: !enIngles) { enIngles = false }
                            Chip(texto: "Inglés", seleccionado: enIngles) { enIngles = true }
                        }
                        resultado
                        Button(verNotas ? "Ocultar lo que se manda" : "Ver lo que se manda a Google") { verNotas.toggle() }.font(.subheadline.weight(.semibold))
                        if verNotas { Text(notas).font(.footnote).foregroundStyle(Color.textoSecundario) }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading).padding(16)
            }
            .background(Color.fondoApp.ignoresSafeArea())
            .navigationTitle("Preparar llamada").navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
        }
        .task(id: Pedido(notas: notas, enIngles: enIngles, intento: intento)) { await armar(notas) }
    }

    @ViewBuilder private var resultado: some View {
        if let f = problema {
            Label(f.mensaje, systemImage: "exclamationmark.triangle.fill").font(.subheadline.weight(.semibold)).foregroundStyle(Color.alertaTexto)
            if f.autorizar { AutorizarIA() }
            Button { intento += 1 } label: { CapsulaAccion(texto: "Intentar otra vez", icono: "arrow.clockwise") }.buttonStyle(AlTocar())
            if !f.detalle.isEmpty { Text("Detalle: \(f.detalle)").font(.caption).foregroundStyle(Color.textoSecundario).textSelection(.enabled) }
        } else if let p = pitch {
            if !p.situacion.isEmpty { Text(p.situacion).font(.subheadline).foregroundStyle(Color.textoSecundario) }
            parte("Abre así", p.entrada, fuerte: true)
            ForEach(Array(p.objeciones.enumerated()), id: \.offset) { _, o in parte("Si te dice: “\(o.dice)”", o.respondes) }
            if !p.cierre.isEmpty { parte("Cierra con", p.cierre, fuerte: true) }
            HStack(spacing: 10) {
                Button { intento += 1 } label: { CapsulaAccion(texto: "Otra versión", icono: "arrow.clockwise") }.buttonStyle(AlTocar())
                Button { UIPasteboard.general.string = p.texto; copiado = true } label: { CapsulaAccion(texto: copiado ? "Copiado" : "Copiar", icono: copiado ? "checkmark" : "doc.on.doc") }.buttonStyle(AlTocar())
            }
            Text("Lo escribió una IA con tus notas. Dale una leída antes de llamar.").font(.caption).foregroundStyle(Color.textoSecundario)
        } else {
            HStack(spacing: 12) { ProgressView(); Text("Leyendo tus notas…") }
        }
    }

    private func parte(_ titulo: String, _ texto: String, fuerte: Bool = false) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(titulo).font(.footnote.weight(.semibold)).foregroundStyle(fuerte ? Color.marcaSuaveTexto : Color.textoSecundario)
            Text(texto).foregroundStyle(fuerte ? Color.marcaSuaveTexto : Color.primary).textSelection(.enabled)
        }
        .frame(maxWidth: .infinity, alignment: .leading).padding(16)
        .background(fuerte ? Color.marcaSuave : Color.superficie, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private func armar(_ notas: String) async {
        pitch = nil; problema = nil; copiado = false
        guard !notas.isEmpty else { return }
        do {
            let datos: Data
            if let r = respuestaDePrueba { datos = r }
            else { datos = try await IA.preguntar(await repo.permisoIA(), PitchIA.pregunta(notas, enIngles: enIngles)) }
            pitch = try PitchIA.leer(datos, nombre: cliente.nombre)
        } catch is CancellationError {
        } catch let p as ProblemaIA { problema = p }
        catch { problema = ProblemaIA(mensaje: "La IA no pudo contestar. Intenta otra vez.", detalle: error.localizedDescription) }
    }
}

#if DEBUG
extension PitchView {
    static var respuestaDemo: Data {
        let objecion = ["dice": "Todavía no lo hemos hablado.", "respondes": "Lo entiendo, es una decisión de los dos. ¿Está ella con usted ahora? La pongo al tanto en dos minutos y resuelvo sus dudas de una vez."]
        let r: [String: Any] = [
            "situacion": "Le gustó el precio y quedó en consultarlo con su esposa.",
            "entrada": "Hola, {nombre}, le llamo de CrystalClear. La última vez me dijo que el precio le había gustado y que lo iba a ver con su esposa. ¿Pudieron platicarlo?",
            "objeciones": [objecion], "cierre": "¿Qué les queda mejor para la instalación, entre semana o el sábado?",
        ]
        let texto = String(decoding: (try? JSONSerialization.data(withJSONObject: r)) ?? Data(), as: UTF8.self)
        return (try? JSONSerialization.data(withJSONObject: ["candidates": [["content": ["parts": [["text": texto]]]]]])) ?? Data()
    }
}
#endif
