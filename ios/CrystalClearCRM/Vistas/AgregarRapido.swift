import SwiftUI
import PhotosUI

// MARK: - Agregar cliente rápido

struct AgregarRapidoView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State private var texto: String
    @State private var borrador: Cliente?
    @State private var agendar = true
    @State private var fecha = Date()

    init(textoInicial: String = "") { _texto = State(initialValue: textoInicial) }

    var body: some View {
        Group {
            if borrador == nil {
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Escribe o dicta todo lo que sepas").font(.title2.bold())
                        Text("Como te salga, en el orden que sea. La app lo acomoda en la ficha.").foregroundStyle(Color.textoSecundario)
                        TextField("Ej.: Roberto Salinas 832 555 0187, vive en Cypress, lo refirió Ana, llamarle el martes a las 3…", text: $texto, axis: .vertical)
                            .lineLimit(6...12).padding(14)
                            .background(Color.superficie, in: RoundedRectangle(cornerRadius: 16)).overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.borde))
                        BotonDictar { texto = unirDictado(texto, $0) }
                    }
                    .padding(16)
                }
                .scrollDismissesKeyboard(.interactively)
                .safeAreaInset(edge: .bottom) {
                    Button(action: organizar) { Label("Organizar", systemImage: "sparkles") }
                        .buttonStyle(BotonPrincipal(color: vacio ? .gray : .marca)).disabled(vacio).padding(16).background(.bar)
                }
            } else {
                Form {
                    if let b = borrador, let otro = repo.duplicado(de: b) {
                        Section {
                            Label("Ese teléfono ya es de \(otro.nombre) (\(otro.estado.etiqueta)). Revisa antes de guardarlo dos veces.", systemImage: "exclamationmark.triangle.fill")
                                .font(.subheadline).foregroundStyle(Color.alertaTexto)
                        }
                        .listRowBackground(Color.alertaFondo)
                    }
                    Section("Revisa y guarda") {
                        CampoTexto("Nombre", campo(\.nombre))
                        CampoTexto("Teléfono", campo(\.telefono)).keyboardType(.phonePad)
                        CampoTexto("Correo", campo(\.correo)).keyboardType(.emailAddress).textInputAutocapitalization(.never)
                        CampoTexto("Dirección", campo(\.direccion))
                        CampoTexto("Ciudad", campo(\.ciudad))
                        CampoTexto("Origen", campo(\.origen))
                        CampoTexto("Referido por", campo(\.referidoPor))
                        CampoTexto("Sistema", campo(\.sistemaInteres))
                    }
                    Section("Primera llamada") {
                        Toggle("Agendar y avisarme", isOn: $agendar)
                        if agendar { DatePicker("Cuándo", selection: $fecha) }
                    }
                    Section("Notas") { TextField("Notas", text: campo(\.notas), axis: .vertical).lineLimit(3...8) }
                }
                .scrollDismissesKeyboard(.interactively)
                .safeAreaInset(edge: .bottom) {
                    HStack {
                        Button("Volver") { borrador = nil }.buttonStyle(.bordered).controlSize(.large)
                        Button {
                            guard var b = borrador else { return }
                            b.proximaLlamada = agendar ? fecha : nil
                            repo.agregarCliente(b); cerrar()
                        } label: { Text("Guardar cliente") }
                        .buttonStyle(BotonPrincipal(color: sinNombre ? .gray : .marca)).disabled(sinNombre)
                    }
                    .padding(16).background(.bar)
                }
            }
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Agregar cliente rápido").navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
    }

    private var vacio: Bool { texto.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    private var sinNombre: Bool { borrador?.nombre.trimmingCharacters(in: .whitespaces).isEmpty ?? true }

    private func organizar() {
        borrador = Organizador.cliente(texto)
        agendar = true
        fecha = Organizador.fechaLlamada(texto) ?? Seguimiento.a(Seguimiento.sumarDiasHabiles(Date(), 1), hora: 10)
    }
    private func campo(_ k: WritableKeyPath<Cliente, String>) -> Binding<String> {
        Binding(get: { borrador?[keyPath: k] ?? "" }, set: { borrador?[keyPath: k] = $0 })
    }
}
