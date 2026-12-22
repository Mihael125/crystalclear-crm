import SwiftUI
import PhotosUI

// MARK: - Agregar cliente rápido: escrito, dictado o desde una captura de pantalla

struct AgregarRapidoView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State private var texto: String
    @State private var borrador: Cliente?
    @State private var agendar = true
    @State private var fecha = Date()
    @State private var elegida: PhotosPickerItem?
    @State private var leyendo = false
    @State private var aviso: String?
    @State private var miniatura: UIImage?
    @State private var lineas: [LineaCaptura] = []
    @State private var guardado = false
    @State private var dictando = false
    @State private var confirmarVolver = false
    private let capturaInicial: URL?

    init(textoInicial: String = "", capturaInicial: URL? = nil) {
        _texto = State(initialValue: textoInicial)
        self.capturaInicial = capturaInicial
    }

    var body: some View {
        Group {
            if borrador == nil { entrada } else { revision }
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle(borrador == nil ? "Cliente nuevo" : "Revisa y guarda").navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
        .sensoryFeedback(.success, trigger: guardado)
        .onChange(of: elegida) { _, item in
            guard let item else { return }
            elegida = nil
            leyendo = true
            aviso = nil
            Task {
                let datos = try? await item.loadTransferable(type: Data.self)
                await leer(datos)
            }
        }
        .task { if let capturaInicial, borrador == nil { await leer(try? Data(contentsOf: capturaInicial)) } }
    }

    // MARK: Paso 1

    private var entrada: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                PhotosPicker(selection: $elegida, matching: .images) { botonCaptura }
                    .buttonStyle(AlTocar()).disabled(leyendo || dictando)
                if let aviso {
                    Label(aviso, systemImage: "exclamationmark.triangle.fill").font(.subheadline).foregroundStyle(Color.alertaTexto)
                }
                VStack(alignment: .leading, spacing: 4) {
                    Text("O escribe o dicta lo que sepas").font(.subtitulo)
                    Text("En el orden que sea. La app lo acomoda en la ficha.").font(.subheadline).foregroundStyle(Color.textoSecundario)
                }
                .padding(.top, 4)
                TextField("Ej.: Roberto Salinas 832 555 0187, vive en Cypress, lo refirió Ana, llamarle el martes a las 3…", text: $texto, axis: .vertical)
                    .lineLimit(5...12).padding(14)
                    .background(Color.superficie, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(Color.borde))
                BotonDictar(escuchando: $dictando) { texto = unirDictado(texto, $0) }.disabled(leyendo)
            }
            .padding(16)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom) {
            Button { organizar(nil) } label: { Label("Organizar", systemImage: "sparkles") }
                .buttonStyle(BotonPrincipal()).disabled(vacio || leyendo || dictando).padding(16).background(.bar)
        }
    }

    private var botonCaptura: some View {
        HStack(spacing: 14) {
            ZStack {
                if leyendo { ProgressView().tint(.white) } else { Image(systemName: "text.viewfinder").font(.title2.weight(.semibold)) }
            }
            .frame(width: 48, height: 48)
            VStack(alignment: .leading, spacing: 3) {
                Text(leyendo ? "Leyendo la captura…" : "Leer una captura de pantalla").font(.subtitulo)
                Text("Saca nombre, teléfono y correo").font(.subheadline)
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
        }
        .foregroundStyle(.white)
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.marca, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .contentShape(Rectangle())
    }

    // MARK: Paso 2

    private var revision: some View {
        Form {
            if let b = borrador, let otro = repo.duplicado(de: b) {
                Section {
                    Label("Ese teléfono ya es de \(otro.nombre) (\(otro.estado.etiqueta)). Revisa antes de guardarlo dos veces.", systemImage: "exclamationmark.triangle.fill")
                        .font(.subheadline).foregroundStyle(Color.alertaTexto)
                }
                .listRowBackground(Color.alertaFondo)
            }
            if !lineas.isEmpty { resumenCaptura }
            Section {
                CampoTexto("Nombre", campo(\.nombre))
                CampoTexto("Teléfono", campo(\.telefono)).keyboardType(.phonePad)
                if !(borrador?.otroTelefono.isEmpty ?? true) { CampoTexto("Otro teléfono", campo(\.otroTelefono)).keyboardType(.phonePad) }
                // Completo y en varias líneas si hace falta: hay que poder compararlo letra por letra.
                FilaForma("Correo") {
                    TextField("Agregar", text: Binding(get: { borrador?.correo ?? "" }, set: { borrador?.correo = $0.filter { !$0.isWhitespace } }), axis: .vertical)
                        .keyboardType(.emailAddress).textInputAutocapitalization(.never).autocorrectionDisabled().accessibilityLabel("Correo")
                }
                CampoTexto("Dirección", campo(\.direccion))
                CampoTexto("Ciudad", campo(\.ciudad))
                CampoTexto("Origen", campo(\.origen))
                CampoTexto("Referido por", campo(\.referidoPor))
                CampoTexto("Sistema", campo(\.sistemaInteres))
            } header: { EncabezadoForma("Datos") }
            Section {
                Toggle("Agendar y avisarme", isOn: $agendar)
                if agendar { DatePicker("Cuándo", selection: $fecha) }
            } header: { EncabezadoForma("Primera llamada") }
            Section { TextField("Notas", text: campo(\.notas), axis: .vertical).lineLimit(3...8) } header: { EncabezadoForma("Notas") }
            if !lineas.isEmpty { textoLeido }
        }
        .scrollContentBackground(.hidden)
        .confirmationDialog("¿Volver a empezar?", isPresented: $confirmarVolver, titleVisibility: .visible) {
            Button("Descartar lo leído", role: .destructive) { volver() }
        } message: { Text("Se pierden los datos que saqué de la captura y tus correcciones.") }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom) {
            HStack {
                Button { if lineas.isEmpty { volver() } else { confirmarVolver = true } } label: { CapsulaAccion(texto: "Volver", icono: "chevron.left") }.buttonStyle(AlTocar())
                Button {
                    guard !guardado, var b = borrador else { return }
                    b.proximaLlamada = agendar ? fecha : nil
                    repo.agregarCliente(b)
                    guardado = true
                    cerrar()
                } label: { Text("Guardar cliente") }
                .buttonStyle(BotonPrincipal()).disabled(sinNombre)
            }
            .padding(16).background(.bar)
        }
    }

    private var resumenCaptura: some View {
        Section {
            HStack(spacing: 12) {
                if let miniatura {
                    Image(uiImage: miniatura).resizable().scaledToFill().frame(width: 52, height: 72)
                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(Color.borde, lineWidth: 1)).accessibilityHidden(true)
                }
                VStack(alignment: .leading, spacing: 4) {
                    Text(faltan.isEmpty ? "Encontré nombre, teléfono y correo" : "No encontré \(faltan)").font(.subheadline.weight(.semibold))
                    Text((borrador?.otroTelefono.isEmpty ?? true) ? "Compáralo con la captura: a veces confunde una letra o un número." : "Hay más de un teléfono. Revisa que el principal sea el correcto.").font(.footnote).foregroundStyle(Color.textoSecundario)
                }
            }
        }
    }

    /// Cada renglón leído se puede mandar al campo que le toca.
    private var textoLeido: some View {
        Section {
            DisclosureGroup("Todo lo que leí") {
                ForEach(lineas) { l in
                    Menu {
                        Button("Es el nombre") { poner(l.texto, \.nombre) }
                        Button("Es el teléfono") { poner(l.texto, \.telefono) }
                        Button("Es el correo") { poner(l.texto.replacingOccurrences(of: " ", with: "").lowercased(), \.correo) }
                        Button("Es la dirección") { poner(l.texto, \.direccion) }
                        Button("Es la ciudad") { poner(l.texto, \.ciudad) }
                        Button("Agregar a las notas") { agregarNota(l.texto) }
                    } label: {
                        HStack {
                            Text(l.texto).font(.subheadline).foregroundStyle(Color.primary).multilineTextAlignment(.leading)
                            Spacer(minLength: 8)
                            Image(systemName: "arrow.up.right").font(.footnote).foregroundStyle(Color.marcaTexto)
                        }
                        .frame(minHeight: 32)
                    }
                }
                Button("Agregar todo a las notas") { agregarNota(lineas.map(\.texto).joined(separator: "\n")) }
            }
        } footer: {
            Text("Toca un renglón para mandarlo al campo que le toca. La captura se lee en tu teléfono: no se sube ni se guarda.")
        }
    }

    // MARK: Lógica

    private var vacio: Bool { texto.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    private var sinNombre: Bool { borrador?.nombre.trimmingCharacters(in: .whitespaces).isEmpty ?? true }
    private var faltan: String {
        guard let b = borrador else { return "" }
        let f = [(b.nombre, "el nombre"), (b.telefono, "el teléfono"), (b.correo, "el correo")].filter { $0.0.isEmpty }.map(\.1)
        return f.count < 2 ? f.joined() : f.dropLast().joined(separator: ", ") + " ni " + f[f.count - 1]
    }

    private func volver() { borrador = nil; lineas = []; miniatura = nil }

    private func leer(_ datos: Data?) async {
        leyendo = true
        defer { leyendo = false }
        guard let datos, let leidas = try? await Captura.leer(datos) else {
            aviso = "No pude abrir esa imagen. Prueba con otra."
            return
        }
        guard !leidas.isEmpty else {
            aviso = "No encontré texto en esa imagen. Prueba con una captura más clara."
            return
        }
        miniatura = await UIImage(data: datos)?.byPreparingThumbnail(ofSize: CGSize(width: 300, height: 300 * 1.4))
        lineas = leidas
        organizar(Captura.cliente(leidas, equipo: repo.miembros))
    }

    private func organizar(_ leido: Cliente?) {
        aviso = nil
        let escrito = Organizador.cliente(texto)
        borrador = leido.map { Captura.juntar(escrito, $0) } ?? escrito
        agendar = true
        fecha = Organizador.fechaLlamada(texto) ?? Seguimiento.a(Seguimiento.sumarDiasHabiles(Date(), 1), hora: 10)
    }
    private func poner(_ t: String, _ k: WritableKeyPath<Cliente, String>) { borrador?[keyPath: k] = t }
    private func agregarNota(_ t: String) {
        guard let actual = borrador?.notas else { return }
        borrador?.notas = actual.isEmpty ? t : actual + "\n" + t
    }
    private func campo(_ k: WritableKeyPath<Cliente, String>) -> Binding<String> {
        Binding(get: { borrador?[keyPath: k] ?? "" }, set: { borrador?[keyPath: k] = $0 })
    }
}
