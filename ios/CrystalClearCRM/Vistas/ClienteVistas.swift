import SwiftUI
import PhotosUI

// MARK: - Ficha del cliente (resumen) y ficha completa

struct ClienteView: View {
    @EnvironmentObject var repo: Repositorio
    let clienteId: String
    var completa = false
    @State private var registrando = false
    @State private var fotoElegida: PhotosPickerItem?
    @State private var fotos: [URL] = []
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
                            Button { abrirMapa(c) } label: { Accion(texto: "Mapa", icono: "map.fill", principal: false) }
                        }
                        .buttonStyle(.plain)
                        Tarjeta {
                            VStack(spacing: 0) {
                                FilaDato(etiqueta: "Teléfono", valor: c.telefono, icono: "phone")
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
                            FilaDato(etiqueta: "Teléfono", valor: c.telefono, icono: "phone"); Divider()
                            FilaDato(etiqueta: "Otro teléfono", valor: c.otroTelefono, icono: "phone.badge.plus"); Divider()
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
                                if let img = UIImage(contentsOfFile: url.path) {
                                    Image(uiImage: img).resizable().scaledToFill()
                                        .frame(minWidth: 0, maxWidth: .infinity).aspectRatio(1, contentMode: .fit)
                                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                }
                            }
                            PhotosPicker(selection: $fotoElegida, matching: .images) {
                                VStack(spacing: 6) { Image(systemName: "camera.fill").font(.title3); Text("Agregar foto").font(.caption.weight(.semibold)) }
                                    .foregroundStyle(Color.marcaTexto)
                                    .frame(maxWidth: .infinity).aspectRatio(1, contentMode: .fit)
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
                                Text("\(l.resultado.etiqueta) · \(Fechas.diaCorto(l.fecha))").font(.subheadline.weight(.semibold))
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
            .safeAreaInset(edge: .bottom) {
                if !completa {
                    Button { registrando = true } label: { Label("Registrar llamada", systemImage: "checklist") }
                        .buttonStyle(BotonPrincipal()).padding(16).background(.bar)
                }
            }
            .sheet(isPresented: $registrando) { NavigationStack { RegistrarView(clienteId: clienteId) } }
            .onAppear { fotos = Fotos.deProyecto(clienteId) }
            .onChange(of: fotoElegida) { _, item in
                guard let item else { return }
                Task {
                    if let datos = try? await item.loadTransferable(type: Data.self) {
                        let nombre = "\(Int(Date().timeIntervalSince1970))"
                        _ = Fotos.guardar(datos, carpeta: "fotos/\(clienteId)", nombre: nombre)
                        fotos = Fotos.deProyecto(clienteId)
                    }
                    fotoElegida = nil
                }
            }
        } else {
            EstadoVacio(icono: "person.crop.circle.badge.questionmark", texto: "Este cliente ya no existe.")
        }
    }

    private func abrirWhatsApp(_ c: Cliente) {
        let numero = "1" + String(c.telefono.filter(\.isNumber).suffix(10))
        if let url = URL(string: "https://wa.me/\(numero)") { abrir(url) }
    }
    private func abrirMapa(_ c: Cliente) {
        let q = [c.direccion, c.ciudad].filter { !$0.isEmpty }.joined(separator: ", ")
        if let url = URL(string: "http://maps.apple.com/?q=\(q.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "")") { abrir(url) }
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
                            Label(resultado == .VENDIDO ? "Sin próxima llamada. Recuerda agregar el sistema en Compras." : "Sin próxima llamada. El cliente pasa a Perdido y deja de salir en Hoy.",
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
        .navigationTitle("Registrar llamada").navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
        .safeAreaInset(edge: .bottom) {
            Button {
                guard let r = resultado, let c = repo.cliente(clienteId) else { return }
                repo.registrarLlamada(clienteId, r, proxima: proxima, nota: nota)
                if let proxima { Avisos.programarLlamada(clienteId: clienteId, nombre: c.nombre, llamada: proxima) }
                cerrar()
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
    @State private var texto = ""
    @State private var borrador: Cliente?

    var body: some View {
        Group {
            if borrador == nil {
                VStack(alignment: .leading, spacing: 12) {
                    Text("Escribe o dicta todo lo que sepas").font(.title2.bold())
                    Text("Como te salga, en el orden que sea. La app lo acomoda en la ficha.").foregroundStyle(Color.textoSecundario)
                    TextField("Ej.: Roberto Salinas 832 555 0187, vive en Cypress, lo refirió Ana…", text: $texto, axis: .vertical)
                        .lineLimit(6...12).padding(14)
                        .background(Color.superficie, in: RoundedRectangle(cornerRadius: 16)).overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.borde))
                    BotonDictar { texto = unirDictado(texto, $0) }
                    Spacer()
                    Button { borrador = Organizador.cliente(texto) } label: { Label("Organizar", systemImage: "sparkles") }
                        .buttonStyle(BotonPrincipal()).disabled(texto.trimmingCharacters(in: .whitespaces).isEmpty)
                }
                .padding(16)
            } else {
                Form {
                    Section("Revisa y guarda") {
                        TextField("Nombre", text: campo(\.nombre))
                        TextField("Teléfono", text: campo(\.telefono)).keyboardType(.phonePad)
                        TextField("Correo", text: campo(\.correo)).keyboardType(.emailAddress).textInputAutocapitalization(.never)
                        TextField("Dirección", text: campo(\.direccion))
                        TextField("Ciudad", text: campo(\.ciudad))
                        TextField("Origen", text: campo(\.origen))
                        TextField("Referido por", text: campo(\.referidoPor))
                        TextField("Sistema de interés", text: campo(\.sistemaInteres))
                    }
                    Section("Notas") { TextField("Notas", text: campo(\.notas), axis: .vertical).lineLimit(3...8) }
                }
                .safeAreaInset(edge: .bottom) {
                    HStack {
                        Button("Volver") { borrador = nil }.buttonStyle(.bordered).controlSize(.large)
                        Button { if let b = borrador { repo.agregarCliente(b); cerrar() } } label: { Text("Guardar cliente") }
                            .buttonStyle(BotonPrincipal()).disabled(borrador?.nombre.isEmpty ?? true)
                    }
                    .padding(16).background(.bar)
                }
            }
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Agregar cliente rápido").navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
    }

    private func campo(_ k: WritableKeyPath<Cliente, String>) -> Binding<String> {
        Binding(get: { borrador?[keyPath: k] ?? "" }, set: { borrador?[keyPath: k] = $0 })
    }
}
