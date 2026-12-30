import SwiftUI

// MARK: - Piezas de compras

/// "ya venció", "hoy", "mañana", "en 5 días".
private func cuantoFalta(_ dias: Int) -> String {
    dias < 0 ? "ya venció" : dias == 0 ? "hoy" : dias == 1 ? "mañana" : "en \(dias) días"
}

/// La cantidad, grande y en el color de las compras.
private struct Cantidad: View {
    let numero: Int
    var body: some View {
        Text("\(numero)×")
            .font(.titulo).monospacedDigit()
            .lineLimit(1).minimumScaleFactor(0.6)
            .foregroundStyle(Color.aguaTexto)
            .padding(.horizontal, 6)
            .frame(minWidth: 54, minHeight: 54)
            .background(Color.aguaFondo, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .accessibilityLabel(numero == 1 ? "1 unidad" : "\(numero) unidades")
    }
}

/// Fecha límite: gris si hay tiempo, ámbar si faltan 3 días o menos.
private struct FechaLimite: View {
    let fecha: Date
    /// Lo ya comprado no corre prisa.
    var puedeUrgir = true
    var body: some View {
        let dias = Fechas.dias(desde: Date(), hasta: fecha)
        let urgente = puedeUrgir && dias <= 3
        Etiqueta(texto: "Vence \(Fechas.diaCorto(fecha))" + (urgente ? " · \(cuantoFalta(dias))" : ""),
                 fondo: urgente ? .alertaFondo : .neutroFondo, color: urgente ? .alertaTexto : .neutroTexto,
                 icono: urgente ? "clock.fill" : "calendar")
    }
}

// MARK: - Compras

struct ComprasView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var filtro: EstadoCompra?
    @State private var compraRapida = false
    @State private var editando: Compra?
    @State private var aprobadas = 0

    private var lista: [Compra] {
        repo.compras
            .filter { $0.estado != .RECIBIDA && (filtro == nil || $0.estado == filtro) }
            .sorted { $0.fechaLimite < $1.fechaLimite }
    }

    var body: some View {
        let visibles: [Compra] = lista
        let estados: [EstadoCompra] = EstadoCompra.allCases.filter { e in visibles.contains { $0.estado == e } }
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                filtros
                if visibles.isEmpty { EstadoVacio(icono: "shippingbox", texto: "No hay compras aquí.") }
                ForEach(estados) { e in
                    TituloSeccion(texto: e.titulo, icono: e.icono)
                    ForEach(visibles.filter { $0.estado == e }) { k in
                        TarjetaCompra(compra: k, alAbrir: { editando = k }, alAprobar: { aprobar(k) })
                    }
                }
            }
            .padding(16).padding(.bottom, 96)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Compras")
        .overlay(alignment: .bottomTrailing) { BotonAgregar(icono: "cart.badge.plus", etiqueta: "Compra rápida") { compraRapida = true } }
        .sheet(isPresented: $compraRapida) { NavigationStack { CompraRapidaView() } }
        .sheet(item: $editando) { k in NavigationStack { EditarCompraView(compra: k) } }
        .sensoryFeedback(.success, trigger: aprobadas)
    }

    private var filtros: some View {
        FilaFluida {
            Chip(texto: "Todas", seleccionado: filtro == nil) { filtro = nil }
            ForEach([EstadoCompra.POR_APROBAR, .APROBADA, .COMPRADA]) { e in
                Chip(texto: "\(e.etiqueta) · \(cuantas(e))", seleccionado: filtro == e) { filtro = filtro == e ? nil : e }
            }
        }
    }

    private func cuantas(_ e: EstadoCompra) -> Int { repo.compras.filter { $0.estado == e }.count }
    private func aprobar(_ k: Compra) {
        withAnimation { repo.aprobarCompra(k.id) }
        aprobadas += 1
    }
}

// MARK: - Editar o agregar una compra

struct EditarCompraView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State var compra: Compra
    var nueva = false
    @State private var confirmar = false
    @State private var guardado = false

    // El equipo puede cambiar lo que está por aprobar; lo aprobado, solo el Dueño.
    private var puede: Bool { nueva || repo.esDueno || compra.estado == .POR_APROBAR }
    private var opciones: [Sistema] {
        repo.sistemas.filter { $0.activo || $0.id == compra.sistemaId }.sorted { $0.nombre < $1.nombre }
    }

    var body: some View {
        Form {
            Group {
                if !puede {
                    Section { Label("Ya está aprobada. Solo el Dueño puede cambiarla.", systemImage: "lock.fill").foregroundStyle(Color.textoSecundario) }
                }
                que.disabled(!puede)
                cuando.disabled(!puede)
                if compra.estado == .COMPRADA && repo.esDueno {
                    Section { Button("Todavía no lo compro, regresarlo a la lista") { repo.regresarALista(compra.id); cerrar() } }
                }
                if !nueva && puede { Section { Button("Eliminar compra", role: .destructive) { confirmar = true } } }
            }
            .listRowBackground(Color.superficie)
        }
        .formaTranquila()
        .navigationTitle(nueva ? "Agregar compra" : "Compra").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Guardar", action: guardar).disabled(!puede || compra.sistemaId.isEmpty)
            }
        }
        .sensoryFeedback(.success, trigger: guardado)
        .confirmationDialog("¿Eliminar esta compra?", isPresented: $confirmar, titleVisibility: .visible) {
            Button("Eliminar", role: .destructive) { repo.eliminarCompra(compra.id); cerrar() }
        }
    }

    private func guardar() {
        if nueva { repo.agregarCompras([compra]) } else { repo.guardar(compra) }
        guardado = true
        cerrar()
    }

    private var que: some View {
        Section {
            Picker("Sistema", selection: $compra.sistemaId) {
                if compra.sistemaId.isEmpty { Text("Elegir…").tag("") }
                ForEach(opciones) { s in Text(s.nombre).tag(s.id) }
            }
            .pickerStyle(.navigationLink)
            Stepper(value: $compra.cantidad, in: 1...999) {
                HStack(spacing: 10) {
                    Text("Cantidad")
                    Text("\(compra.cantidad)").font(.titulo).monospacedDigit().foregroundStyle(Color.aguaTexto)
                }
            }
        } header: { EncabezadoForma("Qué se compra") }
    }

    private var cuando: some View {
        Section {
            Picker("Para", selection: $compra.clienteId) {
                Text("Inventario").tag(String?.none)
                if let id = compra.clienteId, repo.cliente(id) == nil { Text("Cliente eliminado").tag(String?.some(id)) }
                ForEach(repo.clientes.sorted { $0.nombre < $1.nombre }) { c in Text(c.nombre).tag(String?.some(c.id)) }
            }
            .pickerStyle(.navigationLink)
            DatePicker("Comprar antes del", selection: $compra.fechaLimite, displayedComponents: .date)
        } header: { EncabezadoForma("Para quién y cuándo") }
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
    /// Título del grupo en la pantalla de Compras.
    var titulo: String {
        switch self {
        case .POR_APROBAR: "Por aprobar"
        case .APROBADA: "Aprobadas"
        case .COMPRADA: "En camino"
        case .RECIBIDA: "Recibidas"
        case .INCOMPLETA: "Incompletas"
        }
    }
}

private struct TarjetaCompra: View {
    @EnvironmentObject var repo: Repositorio
    let compra: Compra
    let alAbrir: () -> Void
    let alAprobar: () -> Void

    private var sistema: Sistema? { repo.sistema(compra.sistemaId) }
    private var para: String {
        guard let id = compra.clienteId, let c = repo.cliente(id) else { return "Inventario" }
        return c.nombre
    }
    private var proveedor: String {
        guard let s = sistema else { return "" }
        return repo.proveedor(s.proveedorId)?.nombre ?? ""
    }

    var body: some View {
        Tarjeta {
            VStack(alignment: .leading, spacing: 0) {
                Button(action: alAbrir) { datos }
                    .buttonStyle(AlTocar())
                if compra.estado == .POR_APROBAR { porAprobar }
            }
        }
    }

    private var datos: some View {
        HStack(alignment: .top, spacing: 14) {
            Cantidad(numero: compra.cantidad)
            VStack(alignment: .leading, spacing: 4) {
                Text(sistema?.nombre ?? "?").font(.subtitulo).foregroundStyle(Color.primary)
                    .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                Text("Para \(para)").font(.subheadline).foregroundStyle(Color.textoSecundario)
                    .multilineTextAlignment(.leading)
                if !proveedor.isEmpty {
                    Text(proveedor).font(.footnote).foregroundStyle(Color.textoSecundario).multilineTextAlignment(.leading)
                }
                FechaLimite(fecha: compra.fechaLimite, puedeUrgir: compra.estado == .POR_APROBAR || compra.estado == .APROBADA)
                    .padding(.top, 4)
            }
            Spacer(minLength: 0)
        }
        .padding(14)
        .contentShape(Rectangle())
    }

    private var porAprobar: some View {
        VStack(spacing: 0) {
            Divider()
            HStack(spacing: 12) {
                Text("Agregada por \(compra.agregadaPor)").font(.footnote).foregroundStyle(Color.textoSecundario)
                Spacer(minLength: 0)
                if repo.esDueno {
                    Button(action: alAprobar) {
                        CapsulaAccion(texto: "Aprobar", icono: "checkmark", fondo: .marca, color: .white)
                    }
                    .buttonStyle(AlTocar())
                    .layoutPriority(1)
                }
            }
            .padding(.horizontal, 14).padding(.vertical, 10)
        }
    }
}

// MARK: - Lista de compra exacta

struct ListaView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var armando = false
    @Environment(\.accessibilityReduceMotion) private var sinMovimiento
    @State private var copiado = false
    /// Líneas recién marcadas: se ven tachadas un momento antes de pasar a En camino.
    @State private var marcadas: Set<String> = []
    @State private var toques = 0

    private var suave: Animation? { sinMovimiento ? nil : .spring(response: 0.35, dampingFraction: 0.7) }

    var body: some View {
        let grupos: [GrupoProveedor] = repo.listaDeCompra()
        let enCamino: [Compra] = repo.compras.filter { $0.estado == .COMPRADA }
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Lo aprobado, agrupado por proveedor").font(.subheadline).foregroundStyle(Color.textoSecundario)
                Button { armando = true } label: { CapsulaAccion(texto: "Armar pedido con fotos", icono: "square.grid.2x2.fill") }.buttonStyle(AlTocar())
                if grupos.isEmpty { EstadoVacio(icono: "checklist", texto: "No hay nada aprobado por comprar.") }
                if grupos.count > 1 { TotalGeneral(grupos: grupos) }
                ForEach(grupos) { g in
                    HojaPedido(grupo: g, marcadas: marcadas,
                               alCopiar: { UIPasteboard.general.string = g.comoTexto(); copiado = true },
                               alMarcar: { marcar($0) })
                }
                if !enCamino.isEmpty {
                    TituloSeccion(texto: "En camino", icono: "truck.box.fill")
                    ForEach(enCamino) { k in TarjetaEnCamino(compra: k) { recibir(k) } }
                }
            }
            .padding(16).padding(.bottom, 16)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .sheet(isPresented: $armando) {
            NavigationStack { ArmarPedidoView().toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { armando = false } } } }
        }
        .navigationTitle("Lista de compra")
        .sensoryFeedback(.success, trigger: toques)
        .alert("Lista copiada", isPresented: $copiado) { Button("OK", role: .cancel) {} } message: { Text("Pégala en un mensaje o correo para el proveedor.") }
    }

    /// Primero se ve la palomita y el tachado; medio segundo después se guarda y la línea pasa a En camino.
    private func marcar(_ l: LineaLista) {
        guard !marcadas.contains(l.id) else { return }
        let linea = l.id
        let ids: [String] = l.compras.map(\.id)
        toques += 1
        withAnimation(suave) { _ = marcadas.insert(linea) }
        Task { @MainActor in
            try? await Task.sleep(for: .milliseconds(500))
            withAnimation(suave) {
                repo.marcarComprado(ids)
                _ = marcadas.remove(linea)
            }
        }
    }

    private func recibir(_ k: Compra) {
        toques += 1
        withAnimation(suave) { repo.marcarRecibido(k.id) }
    }
}

/// Total de todos los proveedores juntos.
private struct TotalGeneral: View {
    let grupos: [GrupoProveedor]
    var body: some View {
        let total: Double = grupos.reduce(0) { $0 + $1.total }
        if total > 0 {
            VStack(alignment: .leading, spacing: 2) {
                Text(Fechas.dinero(total)).font(.numero).monospacedDigit().contentTransition(.numericText())
                Text("Total estimado con \(grupos.count) proveedores").font(.subheadline).foregroundStyle(Color.textoSecundario)
            }
            .accessibilityElement(children: .combine)
        }
    }
}

/// Una hoja de pedido por proveedor: productos, casillas y total al pie.
private struct HojaPedido: View {
    let grupo: GrupoProveedor
    let marcadas: Set<String>
    let alCopiar: () -> Void
    let alMarcar: (LineaLista) -> Void

    var body: some View {
        Tarjeta {
            VStack(alignment: .leading, spacing: 0) {
                encabezado
                ForEach(grupo.lineas) { l in
                    Divider().padding(.horizontal, 14)
                    LineaPedido(linea: l, marcada: marcadas.contains(l.id)) { alMarcar(l) }
                }
                if let tienda = Tienda(rawValue: grupo.proveedor.tienda) { BotonCarrito(grupo: grupo, tienda: tienda) }
                if grupo.total > 0 { pie }
            }
        }
    }

    private var encabezado: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(grupo.proveedor.nombre).font(.titulo).fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                Text(grupo.lineas.count == 1 ? "1 producto" : "\(grupo.lineas.count) productos")
                    .font(.footnote).foregroundStyle(Color.textoSecundario)
            }
            Spacer(minLength: 0)
            Button(action: alCopiar) { CapsulaAccion(texto: "Copiar", icono: "doc.on.doc") }
                .buttonStyle(AlTocar())
                .layoutPriority(1)
        }
        .padding(14)
    }

    private var pie: some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Total estimado").font(.subtitulo)
                Text("Sin impuestos ni envío" + (grupo.sinCosto > 0 ? " · \(grupo.sinCosto) sin costo en el catálogo" : ""))
                    .font(.caption).foregroundStyle(Color.textoSecundario)
            }
            Spacer(minLength: 0)
            Text(Fechas.dinero(grupo.total)).font(.titulo).monospacedDigit()
                .lineLimit(1).minimumScaleFactor(0.6)
                .contentTransition(.numericText())
                .layoutPriority(1)
        }
        .padding(14)
        .frame(maxWidth: .infinity)
        .background(Color.neutroFondo.opacity(0.6))
        .clipShape(UnevenRoundedRectangle(bottomLeadingRadius: 20, bottomTrailingRadius: 20, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

/// Deja el carrito listo en la tienda. No marca nada como comprado: eso se hace después de pagar.
private struct BotonCarrito: View {
    let grupo: GrupoProveedor
    let tienda: Tienda
    @Environment(\.openURL) private var abrir
    @State private var copiado = false

    var body: some View {
        let listas = tienda.reconocidas(grupo).count
        let faltan = tienda.faltantes(grupo)
        VStack(alignment: .leading, spacing: 8) {
            Button { ir() } label: {
                Label(tienda == .AMAZON ? "Llenar carrito en Amazon" : "Copiar y abrir SupplyHouse", systemImage: "cart.fill")
            }
            .buttonStyle(BotonPrincipal()).disabled(listas == 0)
            if !faltan.isEmpty {
                Text("No irá al carrito: \(faltan.map(\.sistema.nombre).joined(separator: ", ")). Agrégale \(tienda == .AMAZON ? "el enlace" : "el código") en Más → Catálogo.")
                    .font(.footnote).foregroundStyle(Color.alertaTexto).fixedSize(horizontal: false, vertical: true)
            }
            Text("Revisas y pagas en la tienda. Después marca aquí lo que compraste.").font(.footnote).foregroundStyle(Color.textoSecundario)
        }
        .padding(14)
        .alert("Lista copiada", isPresented: $copiado) {
            Button("Abrir SupplyHouse") { if let u = URL(string: Tienda.paginaSupplyHouse) { abrir(u) } }
            Button("Cancelar", role: .cancel) {}
        } message: { Text("En la página, pégala en el cuadro Paste Your List y toca Add to Cart.") }
    }

    private func ir() {
        if tienda == .AMAZON { if let u = Tienda.carritoAmazon(grupo) { abrir(u) } }
        else { UIPasteboard.general.string = Tienda.listaSupplyHouse(grupo); copiado = true }
    }
}

private struct LineaPedido: View {
    let linea: LineaLista
    let marcada: Bool
    let alMarcar: () -> Void

    private var para: String {
        let nombres: [String] = linea.clientes.map(\.nombre) + (linea.paraInventario ? ["inventario"] : [])
        return "Para " + nombres.joined(separator: ", ")
    }
    private var referencia: String {
        let precio = linea.sistema.precio.map { Fechas.dinero($0 * Double(linea.cantidad)) } ?? ""
        return [linea.sistema.codigo, precio].filter { !$0.isEmpty }.joined(separator: " · ")
    }

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            VStack(spacing: 6) {
                Cantidad(numero: linea.cantidad)
                FotoPieza(sistema: linea.sistema, lado: 54)
            }
            VStack(alignment: .leading, spacing: 4) {
                Text(linea.sistema.nombre).font(.subtitulo).strikethrough(marcada)
                    .fixedSize(horizontal: false, vertical: true)
                Text(para).font(.subheadline).foregroundStyle(Color.textoSecundario)
                if !referencia.isEmpty { Text(referencia).font(.footnote).monospacedDigit().foregroundStyle(Color.textoSecundario) }
                FechaLimite(fecha: linea.fechaLimite).padding(.top, 4)
                if linea.sistema.enlace.hasPrefix("https://"), let u = URL(string: linea.sistema.enlace) {
                    Link(destination: u) { Label("Ver en la tienda", systemImage: "arrow.up.right.square").font(.footnote.weight(.semibold)).frame(minHeight: 32) }
                }
            }
            .opacity(marcada ? 0.5 : 1)
            Spacer(minLength: 0)
            Casilla(marcada: marcada, accion: alMarcar)
        }
        .padding(14)
    }
}

private struct Casilla: View {
    let marcada: Bool
    let accion: () -> Void
    var body: some View {
        Button(action: accion) {
            ZStack {
                Circle().strokeBorder(Color.marcaTexto, lineWidth: 2).opacity(marcada ? 0 : 1)
                Circle().fill(Color.verdeFirme).scaleEffect(marcada ? 1 : 0.3).opacity(marcada ? 1 : 0)
                Image(systemName: "checkmark").font(.system(size: 16, weight: .bold)).foregroundStyle(.white)
                    .scaleEffect(marcada ? 1 : 0.3).opacity(marcada ? 1 : 0)
            }
            .frame(width: 34, height: 34)
            .frame(width: 50, height: 54)
            .contentShape(Rectangle())
        }
        .buttonStyle(AlTocar())
        .disabled(marcada)
        .accessibilityLabel("Marcar como comprado")
    }
}

private struct TarjetaEnCamino: View {
    @EnvironmentObject var repo: Repositorio
    let compra: Compra
    let alRecibir: () -> Void

    private var sistema: Sistema? { repo.sistema(compra.sistemaId) }
    private var detalle: String {
        let prov = sistema.flatMap { repo.proveedor($0.proveedorId)?.nombre } ?? ""
        let cuando = compra.compradaEn.map { "comprado el \(Fechas.diaCorto($0))" } ?? ""
        return [prov, cuando].filter { !$0.isEmpty }.joined(separator: " · ")
    }

    var body: some View {
        Tarjeta {
            HStack(alignment: .top, spacing: 14) {
                Cantidad(numero: compra.cantidad)
                VStack(alignment: .leading, spacing: 4) {
                    Text(sistema?.nombre ?? "?").font(.subtitulo).fixedSize(horizontal: false, vertical: true)
                    if !detalle.isEmpty { Text(detalle).font(.footnote).foregroundStyle(Color.textoSecundario) }
                    Button(action: alRecibir) {
                        CapsulaAccion(texto: "Recibido", icono: "checkmark", fondo: .bienFondo, color: .bienTexto)
                    }
                    .buttonStyle(AlTocar())
                    .padding(.top, 6)
                }
                Spacer(minLength: 0)
            }
            .padding(14)
        }
    }
}

// MARK: - Compra rápida

struct CompraRapidaView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State private var texto = ""
    @State private var lineas: [Organizador.LineaBorrador] = []
    @State private var revisando = false
    @State private var dictando = false
    @State private var guardado = false

    private var vacio: Bool { texto.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    private var incompleta: Bool { lineas.isEmpty || lineas.contains { $0.sistema == nil } }

    var body: some View {
        Group {
            if revisando { revision } else { escribir }
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Compra rápida").navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
        .sensoryFeedback(.success, trigger: guardado)
    }

    private var escribir: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("¿Qué hay que comprar?").font(.titulo)
                Text("Escríbelo o díctalo todo junto. Ej.: \"3 ósmosis sin tanque para María, 6 filtros para inventario, para el viernes\".")
                    .font(.subheadline).foregroundStyle(Color.textoSecundario)
                    .fixedSize(horizontal: false, vertical: true)
                TextField("Lo que hay que pedir…", text: $texto, axis: .vertical)
                    .lineLimit(5...10).padding(16)
                    .background(Color.superficie, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Color.borde, lineWidth: 1))
                BotonDictar(escuchando: $dictando) { texto = unirDictado(texto, $0) }
            }
            .padding(16)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom) {
            Button {
                lineas = Organizador.compras(texto, catalogo: repo.sistemas, clientes: repo.clientes)
                revisando = true
            } label: { Label("Organizar", systemImage: "sparkles") }
            .buttonStyle(BotonPrincipal()).disabled(vacio || dictando)
            .padding(.horizontal, 16).padding(.vertical, 12).background(.bar)
        }
    }

    private var revision: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Revisa y guarda").font(.titulo)
                Text(repo.esDueno ? "Al guardar quedan aprobadas y pasan a la Lista de compra." : "Al guardar quedan por aprobar hasta que el Dueño las revise.")
                    .font(.subheadline).foregroundStyle(Color.textoSecundario)
                    .fixedSize(horizontal: false, vertical: true)
                if lineas.isEmpty { EstadoVacio(icono: "text.magnifyingglass", texto: "No encontré nada que comprar en el texto. Regresa y escríbelo de otra forma.") }
                ForEach($lineas) { $l in LineaEditable(linea: $l) { lineas.removeAll { $0.id == l.id } } }
            }
            .padding(16)
        }
        .safeAreaInset(edge: .bottom) {
            HStack(spacing: 10) {
                Button { revisando = false } label: { CapsulaAccion(texto: "Volver", icono: "chevron.left") }
                    .buttonStyle(AlTocar())
                Button(lineas.count == 1 ? "Guardar compra" : "Guardar \(lineas.count) compras", action: guardar)
                    .buttonStyle(BotonPrincipal())
                    .disabled(incompleta)
            }
            .padding(.horizontal, 16).padding(.vertical, 12).background(.bar)
        }
    }

    private func guardar() {
        guard !guardado else { return }
        let compras = lineas.compactMap { l -> Compra? in
            guard let s = l.sistema else { return nil }
            return Compra(id: UUID().uuidString, sistemaId: s.id, cantidad: l.cantidad, clienteId: l.cliente?.id,
                          fechaLimite: l.fechaLimite, estado: .POR_APROBAR)
        }
        repo.agregarCompras(compras)
        guardado = true
        cerrar()
    }
}

private struct LineaEditable: View {
    @EnvironmentObject var repo: Repositorio
    @Binding var linea: Organizador.LineaBorrador
    let alQuitar: () -> Void

    private var clienteId: Binding<String?> {
        Binding(get: { linea.cliente?.id }, set: { id in linea.cliente = id.flatMap { repo.cliente($0) } })
    }

    var body: some View {
        Tarjeta(borde: linea.sistema == nil ? .alertaBorde : .borde) {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top, spacing: 8) {
                    Text("“\(linea.textoOriginal)”").font(.footnote).foregroundStyle(Color.textoSecundario)
                        .fixedSize(horizontal: false, vertical: true).padding(.top, 12)
                    Spacer(minLength: 0)
                    Button(role: .destructive, action: alQuitar) {
                        Image(systemName: "trash").frame(width: 44, height: 44).contentShape(Rectangle())
                    }
                    .accessibilityLabel("Quitar esta línea")
                }
                producto
                Stepper(value: $linea.cantidad, in: 1...999) {
                    HStack(spacing: 10) {
                        Text("Cantidad").font(.subheadline)
                        Text("\(linea.cantidad)").font(.titulo).monospacedDigit().foregroundStyle(Color.aguaTexto)
                    }
                }
                Divider()
                Picker("Para", selection: clienteId) {
                    Text("Para inventario").tag(String?.none)
                    ForEach(repo.clientes.sorted { $0.nombre < $1.nombre }) { c in Text("Para \(c.nombre)").tag(String?.some(c.id)) }
                }
                .frame(minHeight: 44)
                DatePicker("Comprar antes del", selection: $linea.fechaLimite, displayedComponents: .date).font(.subheadline)
            }
            .padding(.horizontal, 14).padding(.top, 4).padding(.bottom, 14)
        }
    }

    @ViewBuilder private var producto: some View {
        if let s = linea.sistema {
            VStack(alignment: .leading, spacing: 3) {
                Text(s.nombre).font(.subtitulo).fixedSize(horizontal: false, vertical: true)
                Text([s.codigo, repo.proveedor(s.proveedorId)?.nombre ?? "", s.costo].filter { !$0.isEmpty }.joined(separator: " · "))
                    .font(.footnote).foregroundStyle(Color.textoSecundario)
                Button("Cambiar sistema") { linea.sistema = nil }
                    .font(.footnote.weight(.semibold)).frame(minHeight: 44)
            }
        } else {
            VStack(alignment: .leading, spacing: 6) {
                Text("¿Cuál sistema?").font(.subtitulo)
                Label("No lo encontré en el catálogo: elige cuál es", systemImage: "exclamationmark.triangle.fill")
                    .font(.footnote.weight(.semibold)).foregroundStyle(Color.alertaTexto)
                    .fixedSize(horizontal: false, vertical: true)
                Picker("Sistema", selection: $linea.sistema) {
                    Text("Elegir…").tag(Sistema?.none)
                    ForEach(repo.sistemas.filter(\.activo)) { s in Text(s.nombre).tag(Sistema?.some(s)) }
                }
                .frame(minHeight: 44)
            }
        }
    }
}
