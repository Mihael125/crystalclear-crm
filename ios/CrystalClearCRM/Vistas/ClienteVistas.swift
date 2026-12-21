import SwiftUI
import PhotosUI

// MARK: - Ficha del cliente (resumen) y ficha completa

struct ClienteView: View {
    @EnvironmentObject var repo: Repositorio
    let clienteId: String
    var completa = false
    @State private var registrando = false
    @State private var editando = false
    @State private var instalando = false
    @State private var fotosElegidas: [PhotosPickerItem] = []
    @State private var fotos: [URL] = []
    @State private var viendo: FotoAbierta?
    @Environment(\.openURL) private var abrir

    var body: some View {
        if let c = repo.cliente(clienteId) {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 14) {
                        Avatar(nombre: c.nombre, tamano: 72)
                        VStack(alignment: .leading, spacing: 6) {
                            Text(c.nombre).font(.title2.bold())
                            HStack { EtiquetaEstado(estado: c.estado); if !c.ciudad.isEmpty { Label(c.ciudad, systemImage: "mappin").font(.footnote).foregroundStyle(Color.textoSecundario) } }
                        }
                    }
                    if !completa {
                        HStack(spacing: 10) {
                            NavigationLink { ClienteView(clienteId: clienteId, completa: true) } label: {
                                Accion(texto: "Ficha completa", icono: "person.text.rectangle.fill", principal: true)
                            }
                            Button { abrirWhatsApp(c) } label: { Accion(texto: "WhatsApp", icono: "message.fill", principal: false) }
                                .disabled(diezDigitos(c.telefono) == nil).opacity(diezDigitos(c.telefono) == nil ? 0.45 : 1)
                            Button { abrirMapa(c) } label: { Accion(texto: "Mapa", icono: "map.fill", principal: false) }
                                .disabled(c.direccion.isEmpty && c.ciudad.isEmpty).opacity(c.direccion.isEmpty && c.ciudad.isEmpty ? 0.45 : 1)
                        }
                        .buttonStyle(.plain)
                        if c.estado == .VENDIDO {
                            Button { instalando = true } label: { Label("Marcar como instalado", systemImage: "wrench.and.screwdriver.fill") }
                                .buttonStyle(BotonPrincipal(color: Color(claro: 0x166534, oscuro: 0x1F7A45)))
                        }
                        Tarjeta {
                            VStack(spacing: 0) {
                                filaTelefono("Teléfono", c.telefono, "phone")
                                Divider()
                                FilaDato(etiqueta: "Origen", valor: c.origen, icono: "arrow.triangle.branch")
                                Divider()
                                FilaDato(etiqueta: "Sistema de interés", valor: c.sistemaInteres, icono: "drop")
                                Divider()
                                FilaDato(etiqueta: "Asignado a", valor: c.asignadoA, icono: "person")
                                Divider()
                                FilaDato(etiqueta: "Próxima llamada", valor: c.proximaLlamada.map(Fechas.diaYHora) ?? "", icono: "calendar", colorValor: .marcaTexto)
                            }
                            .padding(.horizontal, 14)
                        }
                        NavigationLink { ClienteView(clienteId: clienteId, completa: true) } label: {
                            Tarjeta {
                                HStack(spacing: 12) {
                                    MosaicoIcono(icono: "camera.fill")
                                    VStack(alignment: .leading) {
                                        Text("Fotos del proyecto").fontWeight(.semibold).foregroundStyle(.primary)
                                        Text(fotos.isEmpty ? "Sin fotos todavía · agregar" : "\(fotos.count) fotos").font(.footnote).foregroundStyle(Color.textoSecundario)
                                    }
                                    Spacer(); Image(systemName: "chevron.right").foregroundStyle(Color.textoSecundario)
                                }
                                .padding(12)
                            }
                        }
                        .buttonStyle(.plain)
                    } else {
                        Seccion(titulo: "Contacto", icono: "person.crop.circle") {
                            filaTelefono("Teléfono", c.telefono, "phone"); Divider()
                            filaTelefono("Otro teléfono", c.otroTelefono, "phone.badge.plus"); Divider()
                            FilaDato(etiqueta: "Correo", valor: c.correo, icono: "envelope"); Divider()
                            FilaDato(etiqueta: "Dirección", valor: c.direccion, icono: "house"); Divider()
                            FilaDato(etiqueta: "Ciudad", valor: c.ciudad, icono: "building.2")
                        }
                        Seccion(titulo: "Venta", icono: "dollarsign.circle") {
                            FilaDato(etiqueta: "Origen", valor: c.origen, icono: "arrow.triangle.branch"); Divider()
                            FilaDato(etiqueta: "Referido por", valor: c.referidoPor, icono: "person.2"); Divider()
                            FilaDato(etiqueta: "Sistema de interés", valor: c.sistemaInteres, icono: "drop"); Divider()
                            FilaDato(etiqueta: "Cotización", valor: c.cotizacion, icono: "doc.text"); Divider()
                            FilaDato(etiqueta: "Asignado a", valor: c.asignadoA, icono: "person"); Divider()
                            FilaDato(etiqueta: "Próxima llamada", valor: c.proximaLlamada.map(Fechas.diaYHora) ?? "", icono: "calendar", colorValor: .marcaTexto)
                        }
                        Seccion(titulo: "Instalación", icono: "wrench.and.screwdriver") {
                            FilaDato(etiqueta: "Sistema instalado", valor: c.sistemaInstalado, icono: "checkmark.seal"); Divider()
                            FilaDato(etiqueta: "Fecha de instalación", valor: c.fechaInstalacion.map(Fechas.diaCorto) ?? "", icono: "calendar")
                        }
                        TituloSeccion(texto: "Fotos del proyecto terminado", icono: "camera")
                        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
                            ForEach(fotos, id: \.self) { url in
                                Button { viendo = FotoAbierta(url: url) } label: {
                                    Color.neutroFondo.aspectRatio(1, contentMode: .fit)
                                        .overlay { if let img = UIImage(contentsOfFile: url.path) { Image(uiImage: img).resizable().scaledToFill() } }
                                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                }
                                .buttonStyle(.plain).accessibilityLabel("Ver foto")
                            }
                            PhotosPicker(selection: $fotosElegidas, maxSelectionCount: 10, matching: .images) {
                                VStack(spacing: 6) { Image(systemName: "camera.fill").font(.title3); Text("Agregar").font(.caption.weight(.semibold)) }
                                    .foregroundStyle(Color.marcaTexto)
                                    .frame(maxWidth: .infinity, maxHeight: .infinity).aspectRatio(1, contentMode: .fit)
                                    .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(style: StrokeStyle(lineWidth: 2, dash: [6])).foregroundStyle(Color.textoSecundario.opacity(0.5)))
                            }
                        }
                        Seccion(titulo: "Notas", icono: "note.text") {
                            Text(c.notas.isEmpty ? "Sin notas" : c.notas).font(.subheadline).padding(.vertical, 12)
                        }
                    }
                    TituloSeccion(texto: "Historial", icono: "clock.arrow.circlepath")
                    let llamadas = repo.llamadasDe(clienteId)
                    if llamadas.isEmpty { Text("Todavía no hay llamadas.").foregroundStyle(Color.textoSecundario) }
                    ForEach(llamadas) { l in
                        HStack(alignment: .top, spacing: 10) {
                            Image(systemName: l.resultado.icono).foregroundStyle(Color.marcaTexto).frame(width: 22)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(([l.resultado.etiqueta, Fechas.diaCorto(l.fecha)] + (l.hechaPor.isEmpty ? [] : [l.hechaPor])).joined(separator: " · ")).font(.subheadline.weight(.semibold))
                                if !l.nota.isEmpty { Text(l.nota).font(.footnote).foregroundStyle(Color.textoSecundario) }
                            }
                        }
                    }
                }
                .padding(16).padding(.bottom, completa ? 16 : 90)
            }
            .background(Color.fondoApp.ignoresSafeArea())
            .navigationTitle(completa ? "Ficha completa" : "Cliente")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .primaryAction) { Button("Editar") { editando = true } } }
            .sheet(isPresented: $editando) { NavigationStack { EditarClienteView(cliente: c) } }
            .sheet(isPresented: $instalando) { NavigationStack { InstaladoView(cliente: c) }.presentationDetents([.medium, .large]) }
            .sheet(item: $viendo) { f in FotoView(url: f.url) { fotos = Fotos.deProyecto(clienteId) } }
            .safeAreaInset(edge: .bottom) {
                if !completa {
                    Button { registrando = true } label: { Label("Registrar llamada", systemImage: "checklist") }
                        .buttonStyle(BotonPrincipal()).padding(16).background(.bar)
                }
            }
            .sheet(isPresented: $registrando) { NavigationStack { RegistrarView(clienteId: clienteId) } }
            .onAppear { fotos = Fotos.deProyecto(clienteId) }
            .onChange(of: fotosElegidas) { _, items in
                guard !items.isEmpty else { return }
                fotosElegidas = []
                Task {
                    let base = Int(Date().timeIntervalSince1970)
                    for (i, item) in items.enumerated() {
                        if let datos = try? await item.loadTransferable(type: Data.self) {
                            _ = Fotos.guardar(datos, carpeta: "fotos/\(clienteId)", nombre: "\(base)-\(String(format: "%02d", i))")
                        }
                    }
                    fotos = Fotos.deProyecto(clienteId)
                }
            }
        } else {
            EstadoVacio(icono: "person.crop.circle.badge.questionmark", texto: "Este cliente ya no existe.")
        }
    }

    private func diezDigitos(_ t: String) -> String? {
        let d = String(t.filter(\.isNumber).suffix(10))
        return d.count == 10 ? d : nil
    }
    /// En el iPhone, tocar el número lo marca.
    @ViewBuilder private func filaTelefono(_ etiqueta: String, _ numero: String, _ icono: String) -> some View {
        if let d = diezDigitos(numero), let url = URL(string: "tel:+1\(d)") {
            Button { abrir(url) } label: { FilaDato(etiqueta: etiqueta, valor: numero, icono: icono, colorValor: .marcaTexto).contentShape(Rectangle()) }
                .buttonStyle(.plain).accessibilityHint("Llama a este número")
        } else { FilaDato(etiqueta: etiqueta, valor: numero, icono: icono) }
    }
    private func abrirWhatsApp(_ c: Cliente) {
        if let d = diezDigitos(c.telefono), let url = URL(string: "https://wa.me/1\(d)") { abrir(url) }
    }
    private func abrirMapa(_ c: Cliente) {
        let q = [c.direccion, c.ciudad].filter { !$0.isEmpty }.joined(separator: ", ")
        if let url = URL(string: "https://maps.apple.com/?q=\(q.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "")") { abrir(url) }
    }
}

private struct Accion: View {
    let texto: String; let icono: String; let principal: Bool
    var body: some View {
        VStack(spacing: 6) { Image(systemName: icono).font(.title3); Text(texto).font(.caption.weight(.semibold)).lineLimit(1) }
            .frame(maxWidth: .infinity, minHeight: 70)
            .foregroundStyle(principal ? .white : Color.marcaSuaveTexto)
            .background(principal ? Color.marca : Color.marcaSuave, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

struct Seccion<C: View>: View {
    let titulo: String; let icono: String
    @ViewBuilder var contenido: C
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            TituloSeccion(texto: titulo, icono: icono)
            Tarjeta { VStack(alignment: .leading, spacing: 0) { contenido }.padding(.horizontal, 14) }
        }
    }
}

// MARK: - Registrar llamada (con la próxima llamada sugerida)

struct RegistrarView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    let clienteId: String
    @State private var ahora = Date()
    @State private var resultado: ResultadoLlamada?
    @State private var conQuien: ConQuienConsulta = .PAREJA
    @State private var manual: Date?
    @State private var nota = ""
    @State private var comprando = false
    @State private var abrirCompra = false

    var body: some View {
        let sugerencia = resultado.flatMap { Seguimiento.sugerir($0, ahora: ahora, conQuien: conQuien) }
        let proxima = manual ?? sugerencia?.fecha
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                if let c = repo.cliente(clienteId) {
                    HStack(spacing: 12) {
                        Avatar(nombre: c.nombre)
                        VStack(alignment: .leading) { Text(c.nombre).fontWeight(.semibold); Text(c.telefono).font(.footnote).foregroundStyle(Color.textoSecundario) }
                    }
                }
                Text("¿CÓMO TE FUE?").font(.footnote.weight(.semibold)).foregroundStyle(Color.textoSecundario)
                FilaFluida {
                    ForEach(ResultadoLlamada.allCases) { r in
                        Chip(texto: r.etiqueta, icono: r.icono, seleccionado: resultado == r) { withAnimation { resultado = r; manual = nil } }
                    }
                }
                if resultado == .LO_VA_A_CONSULTAR {
                    Text("¿CON QUIÉN LO VA A CONSULTAR?").font(.footnote.weight(.semibold)).foregroundStyle(Color.textoSecundario)
                    FilaFluida {
                        ForEach(ConQuienConsulta.allCases) { q in Chip(texto: q.etiqueta, icono: q.icono, seleccionado: conQuien == q) { conQuien = q } }
                    }
                    .transition(.opacity.combined(with: .move(edge: .top)))
                }
                if resultado != nil {
                    if let proxima {
                        VStack(alignment: .leading, spacing: 10) {
                            Label(manual == nil ? "Próxima llamada sugerida" : "Próxima llamada", systemImage: "bell.fill")
                                .font(.footnote.weight(.semibold)).foregroundStyle(Color.marcaTexto)
                            Text(Fechas.diaYHora(proxima)).font(.title2.bold())
                            if manual == nil, let sugerencia {
                                Text(sugerencia.motivo + " Te aviso 15 minutos antes. Si no la registras, al día siguiente pasa a Atrasadas.")
                                    .font(.footnote).foregroundStyle(Color.textoSecundario)
                            }
                            HStack {
                                Button("Mañana") { manual = Seguimiento.a(Seguimiento.sumarDiasHabiles(ahora, 1), hora: 10) }
                                Button("En 1 semana") { manual = Seguimiento.a(Fechas.calendario.date(byAdding: .day, value: 7, to: ahora)!, hora: 10) }
                                DatePicker("", selection: Binding(get: { proxima }, set: { manual = $0 }), in: Date()...).labelsHidden()
                            }
                            .buttonStyle(.bordered)
                        }
                        .padding(16)
                        .background(Color.marcaSuave, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color.marca, lineWidth: 2))
                    } else {
                        Tarjeta(fondo: resultado == .VENDIDO ? .bienFondo : .alertaFondo, borde: .clear) {
                            Label(resultado == .VENDIDO ? "¡Felicidades! Al guardar puedes agregar de una vez el sistema a Compras." : "Sin próxima llamada. El cliente pasa a Perdido y deja de salir en Hoy.",
                                  systemImage: resultado == .VENDIDO ? "checkmark.seal.fill" : "nosign")
                                .font(.subheadline).foregroundStyle(resultado == .VENDIDO ? Color.bienTexto : Color.alertaTexto).padding(14)
                        }
                    }
                }
                VStack(alignment: .leading, spacing: 8) {
                    Text("NOTA (OPCIONAL)").font(.footnote.weight(.semibold)).foregroundStyle(Color.textoSecundario)
                    TextField("Escribe o dicta lo que hablaron", text: $nota, axis: .vertical)
                        .lineLimit(3...6).padding(12)
                        .background(Color.superficie, in: RoundedRectangle(cornerRadius: 12)).overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.borde))
                    BotonDictar { nota = unirDictado(nota, $0) }
                }
            }
            .padding(16)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle("Registrar llamada").navigationBarTitleDisplayMode(.inline)
        .alert("¡Vendido!", isPresented: $comprando) {
            Button("Agregar compra") { abrirCompra = true }
            Button("Después", role: .cancel) { cerrar() }
        } message: { Text("¿Agregas ahora lo que hay que comprar para este cliente?") }
        .sheet(isPresented: $abrirCompra, onDismiss: { cerrar() }) {
            NavigationStack { EditarCompraView(compra: Compra(id: UUID().uuidString, sistemaId: "", cantidad: 1, clienteId: clienteId,
                fechaLimite: Fechas.calendario.date(byAdding: .day, value: 7, to: Fechas.inicioDelDia(Date()))!, estado: .POR_APROBAR), nueva: true) }
        }
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
        .safeAreaInset(edge: .bottom) {
            Button {
                guard let r = resultado else { return }
                repo.registrarLlamada(clienteId, r, proxima: proxima, nota: nota)
                if r == .VENDIDO { comprando = true } else { cerrar() }
            } label: { Label("Guardar", systemImage: "checkmark") }
            .buttonStyle(BotonPrincipal(color: resultado == nil ? .gray : .marca))
            .disabled(resultado == nil)
            .padding(16).background(.bar)
        }
    }
}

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

/// Campo con su nombre siempre visible, aunque ya esté lleno.
struct CampoTexto: View {
    let etiqueta: String
    @Binding var texto: String
    init(_ etiqueta: String, _ texto: Binding<String>) { self.etiqueta = etiqueta; _texto = texto }
    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(etiqueta).foregroundStyle(Color.textoSecundario).frame(width: 104, alignment: .leading)
            TextField("—", text: $texto).accessibilityLabel(etiqueta)
        }
    }
}

// MARK: - Editar cliente

struct EditarClienteView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State var cliente: Cliente
    @State private var confirmar = false

    var body: some View {
        let nombres = Array(Set(repo.miembros.filter(\.activo).map(\.nombre) + [cliente.asignadoA])).filter { !$0.isEmpty }.sorted()
        Form {
            Section("Contacto") {
                CampoTexto("Nombre", $cliente.nombre)
                CampoTexto("Teléfono", $cliente.telefono).keyboardType(.phonePad)
                CampoTexto("Otro teléfono", $cliente.otroTelefono).keyboardType(.phonePad)
                CampoTexto("Correo", $cliente.correo).keyboardType(.emailAddress).textInputAutocapitalization(.never)
                CampoTexto("Dirección", $cliente.direccion)
                CampoTexto("Ciudad", $cliente.ciudad)
            }
            Section("Venta") {
                Picker("Estado", selection: $cliente.estado) { ForEach(EstadoCliente.allCases) { Text($0.etiqueta).tag($0) } }
                Picker("Asignado a", selection: $cliente.asignadoA) {
                    Text("Nadie").tag("")
                    ForEach(nombres, id: \.self) { Text($0).tag($0) }
                }
                CampoTexto("Sistema", $cliente.sistemaInteres)
                CampoTexto("Cotización", $cliente.cotizacion)
                CampoTexto("Origen", $cliente.origen)
                CampoTexto("Referido por", $cliente.referidoPor)
            }
            if cliente.estado != .PERDIDO && cliente.estado != .INSTALADO {
                Section("Próxima llamada") {
                    Toggle("Agendada", isOn: Binding(get: { cliente.proximaLlamada != nil }, set: {
                        cliente.proximaLlamada = $0 ? Seguimiento.a(Seguimiento.sumarDiasHabiles(Date(), 1), hora: 10) : nil
                    }))
                    if let p = cliente.proximaLlamada {
                        DatePicker("Cuándo", selection: Binding(get: { p }, set: { cliente.proximaLlamada = $0 }))
                    }
                }
            }
            if cliente.estado == .INSTALADO {
                Section("Instalación") {
                    CampoTexto("Instalado", $cliente.sistemaInstalado)
                    DatePicker("Fecha", selection: Binding(get: { cliente.fechaInstalacion ?? Date() }, set: { cliente.fechaInstalacion = $0 }), displayedComponents: .date)
                }
            }
            Section("Notas") { TextField("Notas", text: $cliente.notas, axis: .vertical).lineLimit(3...10) }
            if repo.esDueno {
                Section { Button("Eliminar cliente", role: .destructive) { confirmar = true } }
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle("Editar cliente").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Guardar") {
                    if cliente.estado == .PERDIDO || cliente.estado == .INSTALADO { cliente.proximaLlamada = nil }
                    if cliente.estado == .INSTALADO && cliente.fechaInstalacion == nil { cliente.fechaInstalacion = Date() }
                    repo.guardar(cliente); cerrar()
                }
                .disabled(cliente.nombre.trimmingCharacters(in: .whitespaces).isEmpty)
            }
        }
        .confirmationDialog("¿Eliminar a \(cliente.nombre)?", isPresented: $confirmar, titleVisibility: .visible) {
            Button("Eliminar para todo el equipo", role: .destructive) { repo.eliminarCliente(cliente.id); cerrar() }
        } message: { Text("Se borra su ficha y su historial de llamadas. No se puede deshacer. Si solo dejó de interesarle, mejor ponlo en Perdido.") }
    }
}

// MARK: - Marcar instalado

struct InstaladoView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    let cliente: Cliente
    @State private var sistema = ""
    @State private var fecha = Date()
    var body: some View {
        Form {
            Section(cliente.nombre) {
                CampoTexto("Sistema", $sistema)
                DatePicker("Fecha", selection: $fecha, displayedComponents: .date)
            }
        }
        .navigationTitle("Instalado").navigationBarTitleDisplayMode(.inline)
        .onAppear {
            guard sistema.isEmpty else { return }
            let comprados = repo.compras.filter { $0.clienteId == cliente.id }.compactMap { repo.sistema($0.sistemaId) }
                .filter { $0.categoria == "Sistemas" }.map(\.nombre)
            sistema = comprados.isEmpty ? cliente.sistemaInteres : comprados.joined(separator: " + ")
        }
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) { Button("Guardar") { repo.marcarInstalado(cliente.id, sistema: sistema, fecha: fecha); cerrar() } }
        }
    }
}

// MARK: - Foto en grande

struct FotoAbierta: Identifiable { let url: URL; var id: String { url.path } }

struct FotoView: View {
    @Environment(\.dismiss) private var cerrar
    let url: URL
    let alBorrar: () -> Void
    @State private var confirmar = false
    var body: some View {
        NavigationStack {
            ZStack {
                Color.black.ignoresSafeArea()
                if let img = UIImage(contentsOfFile: url.path) { Image(uiImage: img).resizable().scaledToFit() }
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } }
                ToolbarItem(placement: .primaryAction) { ShareLink(item: url) }
                ToolbarItem(placement: .destructiveAction) { Button(role: .destructive) { confirmar = true } label: { Image(systemName: "trash") }.accessibilityLabel("Borrar foto") }
            }
            .confirmationDialog("¿Borrar esta foto?", isPresented: $confirmar, titleVisibility: .visible) {
                Button("Borrar", role: .destructive) { try? FileManager.default.removeItem(at: url); alBorrar(); cerrar() }
            }
        }
    }
}
