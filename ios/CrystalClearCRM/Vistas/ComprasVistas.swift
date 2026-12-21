import SwiftUI

// MARK: - Compras

struct ComprasView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var filtro: EstadoCompra?
    @State private var compraRapida = false
    @State private var editando: Compra?

    var body: some View {
        let lista = repo.compras
            .filter { $0.estado != .RECIBIDA && (filtro == nil || $0.estado == filtro) }
            .sorted { ($0.estado.orden, $0.fechaLimite) < ($1.estado.orden, $1.fechaLimite) }
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                FilaFluida {
                    Chip(texto: "Todas", seleccionado: filtro == nil) { filtro = nil }
                    ForEach([EstadoCompra.POR_APROBAR, .APROBADA, .COMPRADA]) { e in
                        Chip(texto: "\(e.etiqueta) · \(repo.compras.filter { $0.estado == e }.count)", seleccionado: filtro == e) { filtro = filtro == e ? nil : e }
                    }
                }
                if lista.isEmpty { EstadoVacio(icono: "shippingbox", texto: "No hay compras aquí.") }
                ForEach(lista) { k in
                    TarjetaCompra(compra: k)
                        .contentShape(Rectangle())
                        .onTapGesture { editando = k }
                        .accessibilityAddTraits(.isButton)
                }
            }
            .padding(16).padding(.bottom, 80)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Compras")
        .overlay(alignment: .bottomTrailing) { BotonAgregar(icono: "cart.badge.plus", etiqueta: "Compra rápida") { compraRapida = true } }
        .sheet(isPresented: $compraRapida) { NavigationStack { CompraRapidaView() } }
        .sheet(item: $editando) { k in NavigationStack { EditarCompraView(compra: k) } }
    }
}

// MARK: - Editar o agregar una compra

struct EditarCompraView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State var compra: Compra
    var nueva = false
    @State private var confirmar = false
    var body: some View {
        // El equipo puede cambiar lo que está por aprobar; lo aprobado, solo el Dueño.
        let puede = nueva || repo.esDueno || compra.estado == .POR_APROBAR
        Form {
            Section {
                Picker("Sistema", selection: $compra.sistemaId) {
                    if compra.sistemaId.isEmpty { Text("Elegir…").tag("") }
                    ForEach(repo.sistemas.filter { $0.activo || $0.id == compra.sistemaId }.sorted { $0.nombre < $1.nombre }) { Text($0.nombre).tag($0.id) }
                }
                .pickerStyle(.navigationLink)
                Stepper("Cantidad: \(compra.cantidad)", value: $compra.cantidad, in: 1...999)
                Picker("Para", selection: $compra.clienteId) {
                    Text("Inventario").tag(String?.none)
                    ForEach(repo.clientes.sorted { $0.nombre < $1.nombre }) { Text($0.nombre).tag(String?.some($0.id)) }
                }
                .pickerStyle(.navigationLink)
                DatePicker("Comprar antes del", selection: $compra.fechaLimite, displayedComponents: .date)
            }
            .disabled(!puede)
            if compra.estado == .COMPRADA && repo.esDueno {
                Section { Button("Todavía no lo compro, regresarlo a la lista") { repo.regresarALista(compra.id); cerrar() } }
            }
            if !nueva && puede { Section { Button("Eliminar compra", role: .destructive) { confirmar = true } } }
            if !puede { Section { Text("Ya está aprobada. Solo el Dueño puede cambiarla.").foregroundStyle(Color.textoSecundario) } }
        }
        .navigationTitle(nueva ? "Agregar compra" : "Compra").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Guardar") { if nueva { repo.agregarCompras([compra]) } else { repo.guardar(compra) }; cerrar() }
                    .disabled(!puede || compra.sistemaId.isEmpty)
            }
        }
        .confirmationDialog("¿Eliminar esta compra?", isPresented: $confirmar, titleVisibility: .visible) {
            Button("Eliminar", role: .destructive) { repo.eliminarCompra(compra.id); cerrar() }
        }
    }
}

extension EstadoCompra {
    var orden: Int { EstadoCompra.allCases.firstIndex(of: self) ?? 0 }
    var icono: String {
        switch self {
        case .POR_APROBAR: "hourglass"
        case .APROBADA: "checkmark.circle.fill"
        case .COMPRADA: "truck.box.fill"
        case .RECIBIDA: "shippingbox.fill"
        case .INCOMPLETA: "exclamationmark.triangle.fill"
        }
    }
}

private struct TarjetaCompra: View {
    @EnvironmentObject var repo: Repositorio
    let compra: Compra
    var body: some View {
        let s = repo.sistema(compra.sistemaId)
        let para = compra.clienteId.flatMap { repo.cliente($0)?.nombre } ?? "Inventario"
        let porAprobar = compra.estado == .POR_APROBAR
        let fondo: Color = porAprobar ? .alertaFondo : compra.estado == .COMPRADA ? .bienFondo : .marcaSuave
        let color: Color = porAprobar ? .alertaTexto : compra.estado == .COMPRADA ? .bienTexto : .marcaSuaveTexto
        Tarjeta(borde: porAprobar ? .alertaBorde : .borde) {
            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .top, spacing: 12) {
                    MosaicoIcono(icono: compra.estado.icono, fondo: fondo, color: color)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("\(compra.cantidad) × \(s?.nombre ?? "?")").fontWeight(.semibold)
                        Label("Para \(para)", systemImage: "person").font(.footnote).foregroundStyle(Color.textoSecundario)
                        Label("\(s.flatMap { repo.proveedor($0.proveedorId)?.nombre } ?? "") · vence \(Fechas.diaCorto(compra.fechaLimite))", systemImage: "calendar")
                            .font(.footnote).foregroundStyle(Color.textoSecundario)
                        if porAprobar { Text("Agregada por \(compra.agregadaPor)").font(.footnote).foregroundStyle(Color.textoSecundario) }
                    }
                    Spacer()
                    Etiqueta(texto: compra.estado.etiqueta, fondo: fondo, color: color, punto: true)
                }
                if porAprobar && repo.esDueno {
                    HStack { Spacer(); Button { repo.aprobarCompra(compra.id) } label: { Label("Aprobar", systemImage: "checkmark") }.buttonStyle(.borderedProminent).tint(.marca) }
                }
            }
            .padding(12)
        }
    }
}

// MARK: - Lista de compra exacta

struct ListaView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var copiado = false

    private func cuanto(_ d: Int) -> String { d < 0 ? "ya venció" : d == 0 ? "hoy" : d == 1 ? "mañana" : "en \(d) días" }

    var body: some View {
        let grupos = repo.listaDeCompra()
        let enCamino = repo.compras.filter { $0.estado == .COMPRADA }
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Lo aprobado, agrupado por proveedor").foregroundStyle(Color.textoSecundario)
                if grupos.isEmpty { EstadoVacio(icono: "checklist", texto: "No hay nada aprobado por comprar.") }
                ForEach(grupos) { g in
                    Tarjeta {
                        VStack(spacing: 0) {
                            HStack {
                                Label(g.proveedor.nombre, systemImage: "storefront.fill").font(.headline)
                                Spacer()
                                Button { UIPasteboard.general.string = g.comoTexto(); copiado = true } label: { Label("Copiar", systemImage: "doc.on.doc") }
                                    .buttonStyle(.bordered)
                            }
                            .foregroundStyle(Color.marcaSuaveTexto)
                            .padding(12).background(Color.marcaSuave)
                            ForEach(g.lineas) { l in
                                Divider()
                                HStack(spacing: 12) {
                                    Text("\(l.cantidad)×").font(.headline).foregroundStyle(Color.marcaSuaveTexto)
                                        .frame(width: 44, height: 44).background(Color.marcaSuave, in: RoundedRectangle(cornerRadius: 12))
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(l.sistema.nombre).fontWeight(.semibold)
                                        Text("Para " + (l.clientes.map(\.nombre) + (l.paraInventario ? ["inventario"] : [])).joined(separator: ", "))
                                            .font(.footnote).foregroundStyle(Color.textoSecundario)
                                        let urgente = l.esUrgente()
                                        Etiqueta(texto: "Vence \(Fechas.diaCorto(l.fechaLimite))" + (urgente ? " · \(cuanto(l.diasRestantes()))" : ""),
                                                 fondo: urgente ? .alertaFondo : .neutroFondo, color: urgente ? .alertaTexto : .neutroTexto,
                                                 icono: urgente ? "clock.fill" : "calendar")
                                    }
                                    Spacer()
                                    Button { repo.marcarComprado(l.compras.map(\.id)) } label: {
                                        Image(systemName: "checkmark").font(.headline).foregroundStyle(Color.marcaTexto)
                                            .frame(width: 48, height: 48).overlay(Circle().stroke(Color.marca, lineWidth: 2))
                                    }
                                    .accessibilityLabel("Marcar como comprado")
                                }
                                .padding(12)
                            }
                            if g.total > 0 {
                                Divider()
                                HStack(alignment: .firstTextBaseline) {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("Total estimado")
                                        Text("Sin impuestos ni envío" + (g.sinCosto > 0 ? " · \(g.sinCosto) sin costo en el catálogo" : "")).font(.caption).foregroundStyle(Color.textoSecundario)
                                    }
                                    Spacer()
                                    Text(Fechas.dinero(g.total)).font(.headline)
                                }
                                .padding(12)
                            }
                        }
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                }
                if !enCamino.isEmpty {
                    TituloSeccion(texto: "En camino", icono: "truck.box.fill")
                    ForEach(enCamino) { k in
                        let s = repo.sistema(k.sistemaId)
                        Tarjeta {
                            HStack {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("\(k.cantidad) × \(s?.nombre ?? "?")").fontWeight(.semibold)
                                    Text("\(s.flatMap { repo.proveedor($0.proveedorId)?.nombre } ?? "") · comprado el \(k.compradaEn.map(Fechas.diaCorto) ?? "")")
                                        .font(.footnote).foregroundStyle(Color.textoSecundario)
                                }
                                Spacer()
                                Button("Recibido") { repo.marcarRecibido(k.id) }.buttonStyle(.bordered).tint(.bienTexto)
                            }
                            .padding(12)
                        }
                    }
                }
            }
            .padding(16)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Lista de compra")
        .alert("Lista copiada", isPresented: $copiado) { Button("OK", role: .cancel) {} } message: { Text("Pégala en un mensaje o correo para el proveedor.") }
    }
}

// MARK: - Compra rápida

struct CompraRapidaView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State private var texto = ""
    @State private var lineas: [Organizador.LineaBorrador] = []
    @State private var revisando = false

    var body: some View {
        Group {
            if !revisando {
                ScrollView { VStack(alignment: .leading, spacing: 12) {
                    Text("¿Qué hay que comprar?").font(.title2.bold())
                    Text("Escríbelo o díctalo todo junto. Ej.: \"3 ósmosis sin tanque para María, 6 filtros para inventario, para el viernes\".")
                        .foregroundStyle(Color.textoSecundario)
                    TextField("Lo que hay que pedir…", text: $texto, axis: .vertical)
                        .lineLimit(5...10).padding(14)
                        .background(Color.superficie, in: RoundedRectangle(cornerRadius: 16)).overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.borde))
                    BotonDictar { texto = unirDictado(texto, $0) }
                    Button {
                        lineas = Organizador.compras(texto, catalogo: repo.sistemas, clientes: repo.clientes)
                        revisando = true
                    } label: { Label("Organizar", systemImage: "sparkles") }
                    .buttonStyle(BotonPrincipal()).disabled(texto.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding(16) }
                .scrollDismissesKeyboard(.interactively)
            } else {
                ScrollView {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Revisa y guarda").font(.title2.bold())
                        Text(repo.esDueno ? "Al guardar quedan aprobadas y pasan a la Lista de compra." : "Al guardar quedan por aprobar hasta que el Dueño las revise.")
                            .foregroundStyle(Color.textoSecundario)
                        if lineas.isEmpty { Text("No encontré nada que comprar en el texto. Regresa y escríbelo de otra forma.") }
                        ForEach($lineas) { $l in LineaEditable(linea: $l) { lineas.removeAll { $0.id == l.id } } }
                    }
                    .padding(16)
                }
                .safeAreaInset(edge: .bottom) {
                    HStack {
                        Button("Volver") { revisando = false }.buttonStyle(.bordered).controlSize(.large)
                        Button(lineas.count == 1 ? "Guardar compra" : "Guardar \(lineas.count) compras") {
                            let compras = lineas.compactMap { l -> Compra? in
                                guard let s = l.sistema else { return nil }
                                return Compra(id: UUID().uuidString, sistemaId: s.id, cantidad: l.cantidad, clienteId: l.cliente?.id,
                                              fechaLimite: l.fechaLimite, estado: .POR_APROBAR)
                            }
                            repo.agregarCompras(compras)
                            cerrar()
                        }
                        .buttonStyle(BotonPrincipal())
                        .disabled(lineas.isEmpty || lineas.contains { $0.sistema == nil })
                    }
                    .padding(16).background(.bar)
                }
            }
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Compra rápida").navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
    }
}

private struct LineaEditable: View {
    @EnvironmentObject var repo: Repositorio
    @Binding var linea: Organizador.LineaBorrador
    let alQuitar: () -> Void
    var body: some View {
        Tarjeta(borde: linea.sistema == nil ? .alertaBorde : .borde) {
            VStack(alignment: .leading, spacing: 8) {
                Text("“\(linea.textoOriginal)”").font(.footnote).foregroundStyle(Color.textoSecundario)
                HStack {
                    Stepper(value: $linea.cantidad, in: 1...999) { Text("\(linea.cantidad)").font(.title3.bold()) }.fixedSize()
                    Text(linea.sistema?.nombre ?? "¿Cuál sistema?").fontWeight(.semibold)
                    Spacer()
                    Button(role: .destructive, action: alQuitar) { Image(systemName: "trash") }.accessibilityLabel("Quitar esta línea")
                }
                if let s = linea.sistema {
                    Text([s.codigo, repo.proveedor(s.proveedorId)?.nombre ?? "", s.costo].filter { !$0.isEmpty }.joined(separator: " · "))
                        .font(.footnote).foregroundStyle(Color.textoSecundario)
                    Button("Cambiar sistema") { linea.sistema = nil }.font(.footnote)
                } else {
                    Etiqueta(texto: "No lo encontré en el catálogo: elige cuál es", fondo: .alertaFondo, color: .alertaTexto, icono: "exclamationmark.triangle.fill")
                    Picker("Sistema", selection: $linea.sistema) {
                        Text("Elegir…").tag(Sistema?.none)
                        ForEach(repo.sistemas.filter(\.activo)) { s in Text(s.nombre).tag(Sistema?.some(s)) }
                    }
                }
                Picker("Para", selection: Binding(get: { linea.cliente?.id }, set: { linea.cliente = $0.flatMap(repo.cliente) })) {
                    Text("Para inventario").tag(String?.none)
                    ForEach(repo.clientes.sorted { $0.nombre < $1.nombre }) { Text("Para \($0.nombre)").tag(String?.some($0.id)) }
                }
                DatePicker("Comprar antes del", selection: $linea.fechaLimite, displayedComponents: .date).font(.footnote)
            }
            .padding(12)
        }
    }
}
