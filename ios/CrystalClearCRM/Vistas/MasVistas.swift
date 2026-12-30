import SwiftUI
import UniformTypeIdentifiers
import PhotosUI

// MARK: - Más

struct MasView: View {
    @EnvironmentObject var repo: Repositorio
    let alCerrarSesion: () -> Void
    @State private var agregandoMiembro = false
    @State private var compraRapida = false
    @State private var versionFoto = 0
    @State private var quitando: Miembro?

    private var equipo: [Miembro] {
        repo.miembros.sorted { ($0.activo ? 0 : 1, $0.nombre) < ($1.activo ? 0 : 1, $1.nombre) }
    }

    var body: some View {
        List {
            Group {
                perfil
                organizar
                seccionEquipo
                Section {
                    Button(role: .destructive, action: alCerrarSesion) {
                        Label("Cerrar sesión", systemImage: "rectangle.portrait.and.arrow.right").frame(minHeight: 32)
                    }
                }
            }
            .listRowBackground(Color.superficie)
        }
        .formaTranquila()
        .navigationTitle("Más")
        .confirmationDialog("¿Quitarle el acceso a \(quitando?.nombre ?? "")?", isPresented: Binding(get: { quitando != nil }, set: { if !$0 { quitando = nil } }), titleVisibility: .visible, presenting: quitando) { m in
            Button("Quitar acceso", role: .destructive) { var x = m; x.activo = false; repo.guardar(x) }
        } message: { _ in Text("Deja de ver los clientes y las compras. Lo que ya registró se queda.") }
        .sheet(isPresented: $agregandoMiembro) { NavigationStack { NuevoMiembroView() } }
        .sheet(isPresented: $compraRapida) { NavigationStack { CompraRapidaView() } }
    }

    private var perfil: some View {
        let yo = repo.usuarioActual
        return Section {
            NavigationLink { PerfilView(alGuardar: { versionFoto += 1 }) } label: {
                HStack(spacing: 16) {
                    Avatar(nombre: yo.nombre, tamano: 72, foto: Fotos.perfil(yo.id)).id(versionFoto)
                    VStack(alignment: .leading, spacing: 5) {
                        Text(yo.nombre).font(.titulo).fixedSize(horizontal: false, vertical: true)
                        Etiqueta(texto: yo.rol == .DUENO ? "Dueño · administrador" : "Equipo",
                                 fondo: yo.rol == .DUENO ? .marcaSuave : .neutroFondo,
                                 color: yo.rol == .DUENO ? .marcaSuaveTexto : .neutroTexto, punto: true)
                        Text("Ver mi perfil").font(.footnote).foregroundStyle(Color.textoSecundario)
                    }
                }
                .padding(.vertical, 8)
            }
        }
    }

    private var organizar: some View {
        let proveedores = repo.proveedores.count == 1 ? "1 proveedor" : "\(repo.proveedores.count) proveedores"
        let sistemas = repo.sistemas.count == 1 ? "1 sistema" : "\(repo.sistemas.count) sistemas"
        return Section {
            NavigationLink { ProveedoresView() } label: {
                Opcion(icono: "storefront.fill", titulo: "Proveedores", detalle: proveedores + (repo.esDueno ? " · agregar o editar" : ""))
            }
            NavigationLink { SistemasView() } label: {
                Opcion(icono: "shippingbox.fill", titulo: "Catálogo de sistemas", detalle: sistemas + " · nombres y códigos")
            }
            NavigationLink { ArmarPedidoView() } label: {
                Opcion(icono: "square.grid.2x2.fill", titulo: "Armar pedido", detalle: "Escoge piezas viendo la foto")
            }
            NavigationLink { FiltrosView() } label: {
                Opcion(icono: "arrow.triangle.2.circlepath", titulo: "Cambio de filtros", detalle: repo.conFiltros().count == 1 ? "1 cliente con recordatorio" : "\(repo.conFiltros().count) clientes con recordatorio")
            }
            Button { compraRapida = true } label: {
                Opcion(icono: "cart.badge.plus", titulo: "Compra rápida", detalle: "Dicta lo que hay que comprar y se acomoda solo")
            }
            .buttonStyle(.plain)
        } header: { EncabezadoForma("Organizar") }
    }

    private var seccionEquipo: some View {
        let yoId = repo.usuarioActual.id
        return Section {
            ForEach(equipo) { m in
                FilaMiembro(miembro: m, soyYo: m.id == yoId, puedeCambiar: repo.esDueno && m.id != yoId,
                            alQuitar: { quitando = m },
                            alDarAcceso: { var x = m; x.activo = true; repo.guardar(x) })
            }
            if repo.esDueno {
                Button { agregandoMiembro = true } label: {
                    Label("Agregar miembro del equipo", systemImage: "person.badge.plus").fontWeight(.semibold)
                        .foregroundStyle(Color.marcaTexto).frame(minHeight: 32)
                }
            }
        } header: { EncabezadoForma("Equipo") }
    }
}

private struct FilaMiembro: View {
    let miembro: Miembro
    let soyYo: Bool
    let puedeCambiar: Bool
    let alQuitar: () -> Void
    let alDarAcceso: () -> Void

    var body: some View {
        let dueno = miembro.rol == .DUENO && miembro.activo
        HStack(alignment: .top, spacing: 12) {
            Avatar(nombre: miembro.nombre, tamano: 44, foto: soyYo ? Fotos.perfil(miembro.id) : nil)
                .opacity(miembro.activo ? 1 : 0.5)
            VStack(alignment: .leading, spacing: 3) {
                Text(miembro.nombre).font(.subtitulo)
                Text(miembro.correo).font(.footnote).foregroundStyle(Color.textoSecundario)
                    .lineLimit(2).truncationMode(.middle)
                Etiqueta(texto: !miembro.activo ? "Sin acceso" : miembro.rol == .DUENO ? "Dueño" : "Equipo",
                         fondo: dueno ? .marcaSuave : .neutroFondo,
                         color: dueno ? .marcaSuaveTexto : .neutroTexto, punto: true)
                    .padding(.top, 3)
            }
            Spacer(minLength: 0)
            if puedeCambiar { menu }
        }
        .padding(.vertical, 6)
    }

    private var menu: some View {
        Menu {
            if miembro.activo {
                Button("Quitar acceso", systemImage: "person.fill.xmark", role: .destructive, action: alQuitar)
            } else {
                Button("Dar acceso otra vez", systemImage: "person.fill.checkmark", action: alDarAcceso)
            }
        } label: {
            Image(systemName: "ellipsis").font(.body.weight(.semibold)).foregroundStyle(Color.marcaTexto)
                .frame(width: 44, height: 44).contentShape(Rectangle())
        }
        .accessibilityLabel("Opciones de \(miembro.nombre)")
    }
}

private struct Opcion: View {
    let icono: String; let titulo: String; let detalle: String
    var body: some View {
        HStack(spacing: 14) {
            MosaicoIcono(icono: icono, tamano: 42)
            VStack(alignment: .leading, spacing: 2) {
                Text(titulo).font(.subtitulo).foregroundStyle(Color.primary)
                Text(detalle).font(.footnote).foregroundStyle(Color.textoSecundario)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(.vertical, 4)
        .contentShape(Rectangle())
    }
}

struct NuevoMiembroView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State private var nombre = ""
    @State private var correo = ""
    @State private var dueno = false
    @State private var guardado = false
    var body: some View {
        Form {
            Section {
                CampoTexto("Nombre", $nombre)
                FilaForma("Correo de Google") {
                    TextField("nombre@gmail.com", text: $correo).keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never).autocorrectionDisabled()
                        .accessibilityLabel("Correo de Google")
                }
                Toggle("También es administrador (Dueño)", isOn: $dueno)
            } footer: { Text("Con ese correo de Google la persona ya puede entrar a la app.").foregroundStyle(Color.textoSecundario) }
            .listRowBackground(Color.superficie)
        }
        .formaTranquila()
        .navigationTitle("Nuevo miembro").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Agregar", action: agregar).disabled(!Miembro.correoValido(correo.trimmingCharacters(in: .whitespaces).lowercased()))
            }
        }
        .sensoryFeedback(.success, trigger: guardado)
    }

    private func agregar() {
        let c = correo.trimmingCharacters(in: .whitespaces).lowercased()
        repo.guardar(Miembro(id: c, nombre: nombre.isEmpty ? String(c.split(separator: "@").first ?? "") : nombre, correo: c, rol: dueno ? .DUENO : .EQUIPO))
        guardado = true
        cerrar()
    }
}

// MARK: - Mi perfil

struct PerfilView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    let alGuardar: () -> Void
    @State private var nombre = ""
    @State private var telefono = ""
    @State private var foto: PhotosPickerItem?
    @State private var version = 0
    @State private var guardado = false

    var body: some View {
        let yo = repo.usuarioActual
        Form {
            Section { retrato(yo) }
                .listRowBackground(Color.clear)
            Section {
                CampoTexto("Nombre", $nombre)
                CampoTexto("Teléfono", $telefono).keyboardType(.phonePad)
                fijo("Correo", yo.correo)
                fijo("Empresa", "CrystalClear Water Technology")
            }
            .listRowBackground(Color.superficie)
        }
        .formaTranquila()
        .sensoryFeedback(.success, trigger: guardado)
        .navigationTitle("Mi perfil").navigationBarTitleDisplayMode(.inline)
        .onAppear { nombre = yo.nombre; telefono = yo.telefono }
        .onChange(of: foto) { _, item in
            guard let item else { return }
            Task {
                if let datos = try? await item.loadTransferable(type: Data.self) {
                    _ = Fotos.guardar(datos, carpeta: "perfil", nombre: yo.id)
                    version += 1
                }
            }
        }
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("Guardar") {
                    var m = yo
                    m.nombre = nombre.trimmingCharacters(in: .whitespaces).isEmpty ? yo.nombre : nombre.trimmingCharacters(in: .whitespaces)
                    m.telefono = telefono.trimmingCharacters(in: .whitespaces)
                    repo.guardar(m)
                    guardado = true
                    alGuardar()
                    cerrar()
                }
            }
        }
    }

    private func retrato(_ yo: Miembro) -> some View {
        VStack(spacing: 12) {
            Avatar(nombre: nombre.isEmpty ? yo.nombre : nombre, tamano: 116, foto: Fotos.perfil(yo.id)).id(version)
            Text(yo.rol == .DUENO ? "Dueño · administrador" : "Equipo").font(.subheadline).foregroundStyle(Color.textoSecundario)
            PhotosPicker(selection: $foto, matching: .images) {
                CapsulaAccion(texto: Fotos.perfil(yo.id) == nil ? "Agregar foto" : "Cambiar foto", icono: "camera.fill")
            }
            .buttonStyle(AlTocar())
        }
        .frame(maxWidth: .infinity)
    }

    private func fijo(_ etiqueta: String, _ valor: String) -> some View {
        FilaForma(etiqueta) {
            Text(valor).fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Proveedores

struct ProveedoresView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var editando: Proveedor?
    var body: some View {
        List {
            ForEach(repo.proveedores) { p in
                Button { if repo.esDueno { editando = p } } label: {
                    FilaProveedor(proveedor: p, cuantos: repo.sistemas.filter { $0.proveedorId == p.id }.count)
                }
                .buttonStyle(.plain)
            }
            .listRowBackground(Color.superficie)
            if repo.esDueno {
                Section {
                    ForEach(Tienda.allCases.filter { t in !repo.proveedores.contains { $0.tienda == t.rawValue } }) { t in
                        Button { repo.guardar(Proveedor(id: UUID().uuidString, nombre: t.nombre, tienda: t.rawValue)) } label: {
                            Label("Agregar \(t.nombre) con carrito", systemImage: "cart.badge.plus").fontWeight(.semibold).foregroundStyle(Color.marcaTexto)
                        }
                    }
                }
                .listRowBackground(Color.superficie)
            }
        }
        .formaTranquila()
        .overlay { if repo.proveedores.isEmpty && !repo.esDueno { EstadoVacio(icono: "storefront", texto: "Todavía no hay proveedores.") } }
        .navigationTitle("Proveedores")
        .toolbar {
            if repo.esDueno {
                Button { editando = Proveedor(id: UUID().uuidString, nombre: "") } label: { Image(systemName: "plus") }.accessibilityLabel("Agregar proveedor")
            }
        }
        .sheet(item: $editando) { p in NavigationStack { EditarProveedorView(proveedor: p) } }
    }
}

private struct FilaProveedor: View {
    let proveedor: Proveedor
    let cuantos: Int

    private var contacto: String { [proveedor.contacto, proveedor.telefono].filter { !$0.isEmpty }.joined(separator: " · ") }

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            MosaicoIcono(icono: "storefront.fill", fondo: .aguaFondo, color: .aguaTexto)
            VStack(alignment: .leading, spacing: 3) {
                Text(proveedor.nombre).font(.subtitulo).foregroundStyle(Color.primary)
                Text(cuantos == 1 ? "1 sistema" : "\(cuantos) sistemas").font(.footnote).foregroundStyle(Color.textoSecundario)
                if !contacto.isEmpty { Text(contacto).font(.footnote).foregroundStyle(Color.textoSecundario) }
                if !proveedor.notas.isEmpty { Text(proveedor.notas).font(.footnote).foregroundStyle(Color.textoSecundario).lineLimit(3) }
            }
            Spacer(minLength: 0)
        }
        .padding(.vertical, 6)
        .contentShape(Rectangle())
    }
}

private struct EditarProveedorView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State var proveedor: Proveedor
    @State private var guardado = false
    var body: some View {
        Form {
            Group {
                Section {
                    CampoTexto("Nombre", $proveedor.nombre)
                    CampoTexto("Persona de contacto", $proveedor.contacto)
                    CampoTexto("Teléfono", $proveedor.telefono).keyboardType(.phonePad)
                    CampoTexto("Correo", $proveedor.correo).keyboardType(.emailAddress).textInputAutocapitalization(.never)
                    FilaForma("Días de entrega") {
                        TextField("Agregar", value: $proveedor.diasEntrega, format: .number).keyboardType(.numberPad)
                            .accessibilityLabel("Días de entrega")
                    }
                } header: { EncabezadoForma("Datos") }
                Section {
                    Picker("Carrito en línea", selection: $proveedor.tienda) {
                        Text("No, le escribo yo").tag("")
                        ForEach(Tienda.allCases) { t in Text(t.nombre).tag(t.rawValue) }
                    }
                }
                Section {
                    TextField("Notas", text: $proveedor.notas, axis: .vertical).lineLimit(2...6)
                } header: { EncabezadoForma("Notas") }
            }
            .listRowBackground(Color.superficie)
        }
        .formaTranquila()
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle(proveedor.nombre.isEmpty ? "Nuevo proveedor" : "Editar proveedor").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Guardar") { repo.guardar(proveedor); guardado = true; cerrar() }.disabled(proveedor.nombre.isEmpty)
            }
        }
        .sensoryFeedback(.success, trigger: guardado)
    }
}

// MARK: - Catálogo de sistemas

struct SistemasView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var abriendo = false
    @State private var cargadas: Int?
    @State private var editando: Sistema?

    private func suyos(_ p: Proveedor) -> [Sistema] {
        repo.sistemas.filter { $0.proveedorId == p.id }
            .sorted { (CATEGORIAS.firstIndex(of: $0.categoria) ?? 99, $0.nombre) < (CATEGORIAS.firstIndex(of: $1.categoria) ?? 99, $1.nombre) }
    }

    var body: some View {
        List {
            Section {
                Label("Sacado de tus facturas. El costo es lo que pagas por unidad, ya con descuento o por caja.", systemImage: "info.circle.fill")
                    .font(.footnote).foregroundStyle(Color.marcaSuaveTexto)
            }
            .listRowBackground(Color.marcaSuave)
            if repo.esDueno {
                Section {
                    ForEach(repo.catalogosPorCargar) { c in
                        Button { cargadas = repo.cargar(c) } label: { Label("Cargar las \(c.cuantas) piezas de \(c.tienda)", systemImage: "square.and.arrow.down").fontWeight(.semibold) }
                    }
                    Button { abriendo = true } label: { Label("Cargar catálogo desde un archivo", systemImage: "doc.badge.plus").fontWeight(.semibold) }
                }
                .foregroundStyle(Color.marcaTexto).listRowBackground(Color.superficie)
            }
            ForEach(repo.proveedores) { p in
                let lista: [Sistema] = suyos(p)
                if !lista.isEmpty {
                    Section {
                        ForEach(lista) { s in
                            Button { if repo.esDueno { editando = s } } label: { FilaSistema(sistema: s) }
                                .buttonStyle(.plain)
                        }
                    } header: { EncabezadoForma(p.nombre) }
                    .listRowBackground(Color.superficie)
                }
            }
        }
        .formaTranquila()
        .navigationTitle("Catálogo de sistemas")
        .fileImporter(isPresented: $abriendo, allowedContentTypes: [.json]) { r in
            guard case .success(let u) = r else { return }
            let permiso = u.startAccessingSecurityScopedResource()
            defer { if permiso { u.stopAccessingSecurityScopedResource() } }
            if let d = try? Data(contentsOf: u) { cargadas = repo.importar(d) }
        }
        .alert("Catálogo cargado", isPresented: Binding(get: { cargadas != nil }, set: { if !$0 { cargadas = nil } })) { Button("Listo") {} } message: { Text("\(cargadas ?? 0) productos con foto y precio.") }
        .toolbar {
            if repo.esDueno, let primero = repo.proveedores.first {
                Button { editando = Sistema(id: UUID().uuidString, nombre: "", proveedorId: primero.id) } label: { Image(systemName: "plus") }
                    .accessibilityLabel("Agregar sistema")
            }
        }
        .sheet(item: $editando) { s in NavigationStack { EditarSistemaView(sistema: s) } }
    }
}

private struct FilaSistema: View {
    let sistema: Sistema

    private var detalle: String {
        [sistema.codigo.isEmpty ? "Sin código" : sistema.codigo, sistema.categoria].filter { !$0.isEmpty }.joined(separator: " · ")
    }

    var body: some View {
        HStack(alignment: sistema.foto.isEmpty ? .firstTextBaseline : .center, spacing: 12) {
            FotoPieza(sistema: sistema, lado: 60)
            VStack(alignment: .leading, spacing: 3) {
                Text(sistema.nombre).font(.body.weight(.semibold)).foregroundStyle(Color.primary)
                    .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                Text(detalle).font(.footnote).foregroundStyle(Color.textoSecundario)
            }
            Spacer(minLength: 0)
            if !sistema.costo.isEmpty {
                Text(sistema.costo).font(.subtitulo).monospacedDigit().foregroundStyle(Color.primary).layoutPriority(1)
            }
        }
        .padding(.vertical, 4)
        .contentShape(Rectangle())
    }
}

private struct EditarSistemaView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State var sistema: Sistema
    @State private var guardado = false
    @State private var buscando = false
    @State private var aviso: String?

    private var esAmazon: Bool { repo.proveedor(sistema.proveedorId)?.tienda == Tienda.AMAZON.rawValue }

    /// El enlace corto de "Compartir" se cambia por el del producto; si no se puede, se avisa una vez y se guarda igual.
    private func guardar() {
        guard esAmazon, !sistema.enlace.isEmpty, aviso == nil else { repo.guardar(sistema); guardado = true; cerrar(); return }
        buscando = true
        Task {
            sistema.enlace = await Tienda.resolver(sistema.enlace)
            buscando = false
            if Tienda.asin(sistema) == nil {
                aviso = "No encontré el código del producto en ese enlace, así que no irá al carrito. Prueba con el enlace de la página del producto, o toca Guardar otra vez para dejarlo así."
            } else { repo.guardar(sistema); guardado = true; cerrar() }
        }
    }

    var body: some View {
        Form {
            Group {
                Section {
                    FilaForma("Nombre") {
                        TextField("Agregar", text: $sistema.nombre, axis: .vertical).accessibilityLabel("Nombre")
                    }
                    FilaForma("Código del proveedor") {
                        TextField("Agregar", text: $sistema.codigo).textInputAutocapitalization(.characters)
                            .accessibilityLabel("Código del proveedor")
                    }
                    if esAmazon || !sistema.enlace.isEmpty {
                        FilaForma("Enlace del producto") {
                            TextField("Pega el enlace de Amazon", text: $sistema.enlace).keyboardType(.URL)
                                .textInputAutocapitalization(.never).autocorrectionDisabled().accessibilityLabel("Enlace del producto")
                        }
                        if let aviso { Label(aviso, systemImage: "exclamationmark.triangle.fill").font(.footnote).foregroundStyle(Color.alertaTexto) }
                    }
                    CampoTexto("Modelo", $sistema.modelo)
                    FilaForma("Para qué sirve") {
                        TextField("Agregar", text: $sistema.descripcion, axis: .vertical).accessibilityLabel("Para qué sirve")
                    }
                    FilaForma("Piezas por caja") {
                        TextField("Agregar", value: Binding(get: { sistema.caja > 0 ? sistema.caja : nil }, set: { sistema.caja = max(0, $0 ?? 0) }), format: .number)
                            .keyboardType(.numberPad).accessibilityLabel("Piezas por caja")
                    }
                    CampoTexto("Costo", $sistema.costo).keyboardType(.decimalPad)
                } header: { EncabezadoForma("Producto") }
                Section {
                    Picker("Categoría", selection: $sistema.categoria) { ForEach(CATEGORIAS, id: \.self) { c in Text(c).tag(c) } }
                    Picker("Proveedor", selection: $sistema.proveedorId) { ForEach(repo.proveedores) { p in Text(p.nombre).tag(p.id) } }
                } header: { EncabezadoForma("Dónde va") }
            }
            .listRowBackground(Color.superficie)
        }
        .formaTranquila()
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle(sistema.nombre.isEmpty ? "Nuevo sistema" : "Editar sistema").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button(buscando ? "Buscando…" : "Guardar", action: guardar).disabled(sistema.nombre.isEmpty || buscando)
            }
        }
        .sensoryFeedback(.success, trigger: guardado)
    }
}
