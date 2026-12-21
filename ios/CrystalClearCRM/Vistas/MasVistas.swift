import SwiftUI
import PhotosUI

// MARK: - Más

struct MasView: View {
    @EnvironmentObject var repo: Repositorio
    let alCerrarSesion: () -> Void
    @State private var agregandoMiembro = false
    @State private var compraRapida = false
    @State private var versionFoto = 0
    @State private var quitando: Miembro?

    var body: some View {
        let yo = repo.usuarioActual
        List {
            Section {
                NavigationLink { PerfilView(alGuardar: { versionFoto += 1 }) } label: {
                    HStack(spacing: 14) {
                        Avatar(nombre: yo.nombre, tamano: 60, foto: Fotos.perfil(yo.id)).id(versionFoto)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(yo.nombre).font(.title3.bold())
                            Etiqueta(texto: yo.rol == .DUENO ? "Dueño · administrador" : "Equipo",
                                     fondo: yo.rol == .DUENO ? .marcaSuave : .neutroFondo,
                                     color: yo.rol == .DUENO ? .marcaSuaveTexto : .neutroTexto, punto: true)
                        }
                    }
                    .padding(.vertical, 6)
                }
            }
            Section("Organizar") {
                NavigationLink { ProveedoresView() } label: {
                    Opcion(icono: "storefront.fill", titulo: "Proveedores", detalle: (repo.proveedores.count == 1 ? "1 proveedor" : "\(repo.proveedores.count) proveedores") + (repo.esDueno ? " · agregar o editar" : ""))
                }
                NavigationLink { SistemasView() } label: {
                    Opcion(icono: "shippingbox.fill", titulo: "Catálogo de sistemas", detalle: "\(repo.sistemas.count) sistemas · nombres y códigos")
                }
                Button { compraRapida = true } label: {
                    Opcion(icono: "cart.badge.plus", titulo: "Compra rápida", detalle: "Dicta lo que hay que comprar y se acomoda solo")
                }
                .buttonStyle(.plain)
            }
            Section("Equipo") {
                ForEach(repo.miembros.sorted { ($0.activo ? 0 : 1, $0.nombre) < ($1.activo ? 0 : 1, $1.nombre) }) { m in
                    HStack(spacing: 12) {
                        Avatar(nombre: m.nombre, tamano: 40, foto: m.id == yo.id ? Fotos.perfil(m.id) : nil)
                        VStack(alignment: .leading) { Text(m.nombre); Text(m.correo).font(.caption).foregroundStyle(Color.textoSecundario) }
                        Spacer()
                        Etiqueta(texto: !m.activo ? "Sin acceso" : m.rol == .DUENO ? "Dueño" : "Equipo", fondo: m.rol == .DUENO ? .marcaSuave : .neutroFondo,
                                 color: m.rol == .DUENO ? .marcaSuaveTexto : .neutroTexto, punto: true)
                        if repo.esDueno && m.id != yo.id {
                            Menu {
                                if m.activo { Button("Quitar acceso", systemImage: "person.fill.xmark", role: .destructive) { quitando = m } }
                                else { Button("Dar acceso otra vez", systemImage: "person.fill.checkmark") { var x = m; x.activo = true; repo.guardar(x) } }
                            } label: { Image(systemName: "ellipsis").frame(width: 36, height: 36) }
                            .accessibilityLabel("Opciones de \(m.nombre)")
                        }
                    }
                }
                if repo.esDueno {
                    Button { agregandoMiembro = true } label: { Label("Agregar miembro del equipo", systemImage: "person.badge.plus") }
                }
            }
            Section {
                Button(role: .destructive, action: alCerrarSesion) { Label("Cerrar sesión", systemImage: "rectangle.portrait.and.arrow.right") }
            }
        }
        .navigationTitle("Más")
        .confirmationDialog("¿Quitarle el acceso a \(quitando?.nombre ?? "")?", isPresented: Binding(get: { quitando != nil }, set: { if !$0 { quitando = nil } }), titleVisibility: .visible, presenting: quitando) { m in
            Button("Quitar acceso", role: .destructive) { var x = m; x.activo = false; repo.guardar(x) }
        } message: { _ in Text("Deja de ver los clientes y las compras. Lo que ya registró se queda.") }
        .sheet(isPresented: $agregandoMiembro) { NavigationStack { NuevoMiembroView() } }
        .sheet(isPresented: $compraRapida) { NavigationStack { CompraRapidaView() } }
    }
}

private struct Opcion: View {
    let icono: String; let titulo: String; let detalle: String
    var body: some View {
        HStack(spacing: 12) {
            MosaicoIcono(icono: icono, tamano: 38)
            VStack(alignment: .leading, spacing: 2) {
                Text(titulo).foregroundStyle(.primary)
                Text(detalle).font(.caption).foregroundStyle(Color.textoSecundario)
            }
        }
    }
}

struct NuevoMiembroView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State private var nombre = ""
    @State private var correo = ""
    @State private var dueno = false
    var body: some View {
        Form {
            Section(footer: Text("Con ese correo de Google la persona ya puede entrar a la app.")) {
                TextField("Nombre", text: $nombre)
                TextField("Correo de Google", text: $correo).keyboardType(.emailAddress).textInputAutocapitalization(.never).autocorrectionDisabled()
                Toggle("También es administrador (Dueño)", isOn: $dueno)
            }
        }
        .navigationTitle("Nuevo miembro").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Agregar") {
                    let c = correo.trimmingCharacters(in: .whitespaces).lowercased()
                    repo.guardar(Miembro(id: c, nombre: nombre.isEmpty ? String(c.split(separator: "@").first ?? "") : nombre, correo: c, rol: dueno ? .DUENO : .EQUIPO))
                    cerrar()
                }
                .disabled(!correo.contains("@") || !correo.contains("."))
            }
        }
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

    var body: some View {
        let yo = repo.usuarioActual
        Form {
            Section {
                VStack(spacing: 10) {
                    Avatar(nombre: nombre.isEmpty ? yo.nombre : nombre, tamano: 110, foto: Fotos.perfil(yo.id)).id(version)
                    PhotosPicker(selection: $foto, matching: .images) {
                        Label(Fotos.perfil(yo.id) == nil ? "Agregar foto" : "Cambiar foto", systemImage: "camera.fill")
                    }
                    Text(yo.rol == .DUENO ? "Dueño · administrador" : "Equipo").font(.footnote).foregroundStyle(Color.textoSecundario)
                }
                .frame(maxWidth: .infinity)
            }
            Section {
                TextField("Nombre", text: $nombre)
                TextField("Teléfono", text: $telefono).keyboardType(.phonePad)
                LabeledContent("Correo", value: yo.correo)
                LabeledContent("Empresa", value: "CrystalClear Water Technology")
            }
        }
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
                    alGuardar()
                    cerrar()
                }
            }
        }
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
                    HStack(spacing: 12) {
                        MosaicoIcono(icono: "storefront.fill", fondo: .aguaFondo, color: .aguaTexto)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(p.nombre).fontWeight(.semibold).foregroundStyle(.primary)
                            Text([p.contacto, p.telefono, "\(repo.sistemas.filter { $0.proveedorId == p.id }.count) sistemas"].filter { !$0.isEmpty }.joined(separator: " · "))
                                .font(.caption).foregroundStyle(Color.textoSecundario)
                            if !p.notas.isEmpty { Text(p.notas).font(.caption2).foregroundStyle(Color.textoSecundario).lineLimit(3) }
                        }
                    }
                }
            }
        }
        .navigationTitle("Proveedores")
        .toolbar {
            if repo.esDueno {
                Button { editando = Proveedor(id: UUID().uuidString, nombre: "") } label: { Image(systemName: "plus") }.accessibilityLabel("Agregar proveedor")
            }
        }
        .sheet(item: $editando) { p in NavigationStack { EditarProveedorView(proveedor: p) } }
    }
}

private struct EditarProveedorView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State var proveedor: Proveedor
    var body: some View {
        Form {
            TextField("Nombre", text: $proveedor.nombre)
            TextField("Persona de contacto", text: $proveedor.contacto)
            TextField("Teléfono", text: $proveedor.telefono).keyboardType(.phonePad)
            TextField("Correo", text: $proveedor.correo).keyboardType(.emailAddress).textInputAutocapitalization(.never)
            TextField("Días de entrega", value: $proveedor.diasEntrega, format: .number).keyboardType(.numberPad)
            TextField("Notas", text: $proveedor.notas, axis: .vertical).lineLimit(2...6)
        }
        .navigationTitle(proveedor.nombre.isEmpty ? "Nuevo proveedor" : "Editar proveedor").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) { Button("Guardar") { repo.guardar(proveedor); cerrar() }.disabled(proveedor.nombre.isEmpty) }
        }
    }
}

// MARK: - Catálogo de sistemas

struct SistemasView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var editando: Sistema?
    var body: some View {
        List {
            Section {
                Label("Sacado de las facturas de Waterworld y Safeway. El costo es lo que pagas por unidad, ya con descuento.", systemImage: "info.circle.fill")
                    .font(.footnote).foregroundStyle(Color.marcaSuaveTexto)
            }
            ForEach(repo.proveedores) { p in
                let suyos = repo.sistemas.filter { $0.proveedorId == p.id }
                    .sorted { (CATEGORIAS.firstIndex(of: $0.categoria) ?? 99, $0.nombre) < (CATEGORIAS.firstIndex(of: $1.categoria) ?? 99, $1.nombre) }
                if !suyos.isEmpty {
                    Section(p.nombre) {
                        ForEach(suyos) { s in
                            Button { if repo.esDueno { editando = s } } label: {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(s.nombre).fontWeight(.semibold).foregroundStyle(.primary)
                                    Text([s.codigo.isEmpty ? "Sin código" : s.codigo, s.costo, s.categoria].filter { !$0.isEmpty }.joined(separator: " · "))
                                        .font(.caption).foregroundStyle(Color.textoSecundario)
                                }
                            }
                        }
                    }
                }
            }
        }
        .navigationTitle("Catálogo de sistemas")
        .toolbar {
            if repo.esDueno, let primero = repo.proveedores.first {
                Button { editando = Sistema(id: UUID().uuidString, nombre: "", proveedorId: primero.id) } label: { Image(systemName: "plus") }
                    .accessibilityLabel("Agregar sistema")
            }
        }
        .sheet(item: $editando) { s in NavigationStack { EditarSistemaView(sistema: s) } }
    }
}

private struct EditarSistemaView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State var sistema: Sistema
    var body: some View {
        Form {
            TextField("Nombre", text: $sistema.nombre, axis: .vertical)
            TextField("Código del proveedor", text: $sistema.codigo).textInputAutocapitalization(.characters)
            TextField("Modelo", text: $sistema.modelo)
            TextField("Costo", text: $sistema.costo).keyboardType(.decimalPad)
            Picker("Categoría", selection: $sistema.categoria) { ForEach(CATEGORIAS, id: \.self) { Text($0).tag($0) } }
            Picker("Proveedor", selection: $sistema.proveedorId) { ForEach(repo.proveedores) { Text($0.nombre).tag($0.id) } }
        }
        .navigationTitle(sistema.nombre.isEmpty ? "Nuevo sistema" : "Editar sistema").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) { Button("Guardar") { repo.guardar(sistema); cerrar() }.disabled(sistema.nombre.isEmpty) }
        }
    }
}
