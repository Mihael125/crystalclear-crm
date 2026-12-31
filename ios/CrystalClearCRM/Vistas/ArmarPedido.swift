import SwiftUI
import UniformTypeIdentifiers

// MARK: - Foto de una pieza del catálogo

struct FotoPieza: View {
    let sistema: Sistema
    var lado: CGFloat = 84
    private static let guardadas = NSCache<NSString, UIImage>()

    static func imagen(_ s: Sistema) -> UIImage? {
        guard !s.foto.isEmpty else { return nil }
        let clave = "\(s.id)-\(s.foto.count)-\(s.foto.suffix(24))" as NSString
        if let ya = guardadas.object(forKey: clave) { return ya }
        guard let d = Data(base64Encoded: s.foto), let i = UIImage(data: d) else { return nil }
        guardadas.setObject(i, forKey: clave)
        return i
    }
    var body: some View {
        if let i = Self.imagen(sistema) {
            Image(uiImage: i).resizable().scaledToFit().padding(3)
                .frame(width: lado, height: lado)
                .background(Color.white, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(Color.primary.opacity(0.1)))
                .accessibilityHidden(true)
        }
    }
}

// MARK: - Armar pedido: el catálogo con fotos y cantidades

struct ArmarPedidoView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State private var busqueda = ""
    @State private var proveedor: String?
    @State private var viendo: Sistema?
    @State private var hechos = 0
    @State private var agregadas: Int?
    @State private var conFoto = false

    private var visibles: [Sistema] {
        let palabras = Organizador.normalizar(busqueda).split(separator: " ").map(String.init)
        return repo.sistemas.filter { s in
            guard s.activo, proveedor == nil || s.proveedorId == proveedor else { return false }
            let todo = Organizador.normalizar([s.nombre, s.modelo, s.codigo, s.descripcion, s.categoria].joined(separator: " "))
            return palabras.allSatisfy { todo.contains($0) }
        }
        .sorted { ($0.foto.isEmpty ? 1 : 0, $0.nombre) < ($1.foto.isEmpty ? 1 : 0, $1.nombre) }
    }

    var body: some View {
        let lista = visibles
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                if repo.sistemas.contains(where: { $0.activo }) {
                    Button { conFoto = true } label: { CapsulaAccion(texto: "Buscar con una foto de la pieza", icono: "camera") }.buttonStyle(AlTocar())
                }
                ForEach(repo.catalogosPorCargar) { cargar($0) }
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        Chip(texto: "Todos", seleccionado: proveedor == nil) { proveedor = nil }
                        ForEach(repo.proveedores.filter { p in repo.sistemas.contains { $0.proveedorId == p.id && $0.activo } }) { p in
                            Chip(texto: p.nombre, seleccionado: proveedor == p.id) { proveedor = proveedor == p.id ? nil : p.id }
                        }
                    }
                }
                if lista.isEmpty { EstadoVacio(icono: "magnifyingglass", texto: "Ninguna pieza coincide.") }
                ForEach(lista) { s in
                    TarjetaPieza(sistema: s, cantidad: repo.pedido[s.id] ?? 0, alVer: { viendo = s }) { repo.pedir(s.id, $0) }
                }
            }
            .padding(16)
        }
        .searchable(text: $busqueda, placement: .navigationBarDrawer(displayMode: .always), prompt: "Codo, 3/4, rosca, código…")
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Armar pedido").navigationBarTitleDisplayMode(.inline)
        .safeAreaInset(edge: .bottom) { if repo.piezasPedidas > 0 { barra } }
        .sheet(item: $viendo) { s in FichaPieza(sistema: s) }
        .fullScreenCover(isPresented: $conFoto) { FotoPiezaView() }
        .sensoryFeedback(.success, trigger: hechos)
        .alert("Agregado a la lista", isPresented: Binding(get: { agregadas != nil }, set: { if !$0 { agregadas = nil } })) {
            Button("Listo") { cerrar() }
        } message: {
            Text(repo.esDueno ? "Está en la pestaña Lista. Ahí tocas el botón de la tienda para llenar el carrito." : "Queda por aprobar. Cuando el Dueño lo apruebe, sale en la Lista.")
        }
    }

    private func cargar(_ c: CatalogoIncluido) -> some View {
        Tarjeta {
            VStack(alignment: .leading, spacing: 10) {
                Text("Tus piezas de \(c.tienda)").font(.subtitulo)
                Text("Las \(c.cuantas) de tus compras, con foto, código y precio.").font(.subheadline).foregroundStyle(Color.textoSecundario)
                Button { if repo.cargar(c) != nil { hechos += 1 } } label: { Label("Cargar las \(c.cuantas) piezas", systemImage: "square.and.arrow.down") }
                    .buttonStyle(BotonPrincipal())
            }
            .padding(14).frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var barra: some View {
        VStack(spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                Text(Fechas.dinero(repo.totalPedido)).font(.titulo).monospacedDigit().contentTransition(.numericText())
                Text(repo.piezasPedidas == 1 ? "1 pieza" : "\(repo.piezasPedidas) piezas").font(.subheadline).foregroundStyle(Color.textoSecundario)
                Spacer(minLength: 0)
                Button("Vaciar") { repo.pedido = [:] }.font(.subheadline.weight(.semibold))
            }
            Button {
                agregadas = repo.pasarPedidoALista(); hechos += 1
            } label: { Label("Agregar a la lista", systemImage: "checklist") }
                .buttonStyle(BotonPrincipal())
        }
        .padding(16).background(.bar)
    }
}

struct TarjetaPieza: View {
    let sistema: Sistema
    let cantidad: Int
    let alVer: () -> Void
    let alCambiar: (Int) -> Void

    var body: some View {
        Tarjeta {
            VStack(alignment: .leading, spacing: 12) {
                Button(action: alVer) {
                    HStack(alignment: .top, spacing: 12) {
                        FotoPieza(sistema: sistema, lado: 96)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(sistema.nombre).font(.body.weight(.semibold)).foregroundStyle(Color.primary)
                            Text([sistema.codigo, sistema.costo].filter { !$0.isEmpty }.joined(separator: " · ")).font(.footnote).foregroundStyle(Color.textoSecundario)
                            if !sistema.descripcion.isEmpty {
                                Text(sistema.descripcion).font(.footnote).foregroundStyle(Color.textoSecundario).lineLimit(3)
                            }
                        }
                        .multilineTextAlignment(.leading)
                        Spacer(minLength: 0)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(AlTocar())
                HStack(spacing: 6) {
                    boton("minus", "Quitar una de \(sistema.nombre)") { alCambiar(cantidad - 1) }.disabled(cantidad == 0).opacity(cantidad == 0 ? 0.4 : 1)
                    TextField("0", value: Binding(get: { cantidad }, set: alCambiar), format: .number.grouping(.never))
                        .keyboardType(.numberPad).multilineTextAlignment(.center).font(.subtitulo).monospacedDigit().frame(width: 62, height: 44)
                        .accessibilityLabel("Cantidad de \(sistema.nombre)")
                    boton("plus", "Agregar una de \(sistema.nombre)") { alCambiar(cantidad + 1) }
                    Spacer(minLength: 0)
                    let paso = sistema.caja > 1 ? sistema.caja : 10
                    Button { alCambiar(cantidad + paso) } label: { CapsulaAccion(texto: sistema.caja > 1 ? "Caja de \(paso)" : "\(paso) más", icono: "plus") }
                        .buttonStyle(AlTocar())
                }
            }
            .padding(14)
        }
    }
    private func boton(_ icono: String, _ etiqueta: String, _ accion: @escaping () -> Void) -> some View {
        Button(action: accion) {
            Image(systemName: icono).font(.body.weight(.bold)).foregroundStyle(Color.marcaSuaveTexto)
                .frame(width: 44, height: 44).background(Color.marcaSuave, in: Circle())
        }
        .buttonStyle(AlTocar()).accessibilityLabel(etiqueta)
    }
}

/// La pieza en grande: para saber qué es.
struct FichaPieza: View {
    @Environment(\.dismiss) private var cerrar
    let sistema: Sistema
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    if let i = FotoPieza.imagen(sistema) {
                        Image(uiImage: i).resizable().scaledToFit().frame(maxWidth: .infinity, maxHeight: 320).padding(10)
                            .background(Color.white, in: RoundedRectangle(cornerRadius: 20, style: .continuous)).accessibilityLabel("Foto de \(sistema.nombre)")
                    }
                    Text(sistema.nombre).font(.titulo)
                    if !sistema.descripcion.isEmpty { Text(sistema.descripcion) }
                    if !sistema.costo.isEmpty { Text(sistema.costo + " c/u" + (sistema.caja > 1 ? ", comprando la caja de \(sistema.caja)" : "")).font(.subtitulo) }
                    Text([sistema.codigo, sistema.modelo].filter { !$0.isEmpty }.joined(separator: " · ")).font(.footnote).foregroundStyle(Color.textoSecundario)
                    if let u = URL(string: sistema.enlace), sistema.enlace.hasPrefix("https://") { Link("Ver en la tienda", destination: u).font(.body.weight(.semibold)) }
                }
                .frame(maxWidth: .infinity, alignment: .leading).padding(16)
            }
            .background(Color.fondoApp.ignoresSafeArea())
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Cerrar") { cerrar() } } }
        }
        .presentationDetents([.large])
    }
}
