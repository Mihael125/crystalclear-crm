import SwiftUI
import PhotosUI

// MARK: - Piezas de estas pantallas

extension Color {
    /// Verde firme para botones con texto blanco (vendido, recibido, instalado).
    static let verdeFirme = Color(claro: 0x166534, oscuro: 0x1F7A45)
    /// Gris firme para lo neutral ya elegido.
    static let grisFirme = Color(claro: 0x334155, oscuro: 0x475569)
}

extension View {
    /// Formularios y listas nativas sobre el fondo de la app.
    func formaTranquila() -> some View {
        scrollContentBackground(.hidden).background(Color.fondoApp.ignoresSafeArea())
    }
}

/// Título de sección de formulario: legible y sin mayúsculas forzadas.
struct EncabezadoForma: View {
    let texto: String
    init(_ texto: String) { self.texto = texto }
    var body: some View {
        Text(texto).font(.subheadline.weight(.semibold)).foregroundStyle(Color.textoSecundario).textCase(nil)
    }
}

/// Botón chico en cápsula, de 44 puntos de alto. Es solo el dibujo; va dentro de un Button.
struct CapsulaAccion: View {
    let texto: String
    let icono: String
    var fondo: Color = .marcaSuave
    var color: Color = .marcaSuaveTexto
    var body: some View {
        HStack(spacing: 6) {
            Image(systemName: icono).font(.footnote.weight(.bold))
            Text(texto).font(.subheadline.weight(.semibold))
        }
        .foregroundStyle(color)
        .padding(.horizontal, 14)
        .frame(minHeight: 44)
        .background(fondo, in: Capsule())
        .contentShape(Capsule())
    }
}

private func diezDigitos(_ t: String) -> String? {
    let d = String(t.filter(\.isNumber).suffix(10))
    return d.count == 10 ? d : nil
}

/// Color con significado de cada resultado: azul avanza, verde vendido, ámbar perdido, gris sin respuesta.
private struct TonoResultado {
    let fondo: Color
    let texto: Color
    let firme: Color

    init(_ r: ResultadoLlamada) {
        switch r {
        case .VENDIDO:
            fondo = .bienFondo; texto = .bienTexto; firme = .verdeFirme
        case .NO_LE_INTERESA:
            fondo = .alertaFondo; texto = .alertaTexto; firme = .alertaBoton
        case .NO_CONTESTO, .BUZON:
            fondo = .neutroFondo; texto = .neutroTexto; firme = .grisFirme
        case .CONTESTO, .LO_VA_A_CONSULTAR, .COTIZADO:
            fondo = .marcaSuave; texto = .marcaSuaveTexto; firme = .marca
        }
    }
}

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

    var body: some View {
        if let c = repo.cliente(clienteId) {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    CabeceraCliente(cliente: c)
                    if completa {
                        DatosCompletos(cliente: c, fotos: fotos, elegidas: $fotosElegidas,
                                       alVer: { viendo = FotoAbierta(url: $0) }, alEditar: { editando = true })
                    } else {
                        ResumenCliente(cliente: c, cuantasFotos: fotos.count) { instalando = true }
                    }
                    HistorialCliente(llamadas: repo.llamadasDe(clienteId))
                }
                .padding(16).padding(.bottom, 16)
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
                        .buttonStyle(BotonPrincipal()).padding(.horizontal, 16).padding(.vertical, 12).background(.bar)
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
}

// MARK: Cabecera de cristal

private struct CabeceraCliente: View {
    let cliente: Cliente
    @Environment(\.colorScheme) private var esquema
    /// Velo azul hondo debajo del texto: deja el blanco en 4.5:1 o más hasta en la faceta con más brillo.
    private let velo = 0.35

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 0) {
                avatar
                datos
            }
            .background { FondoCristal(semilla: 11, columnas: 6, filas: 4, brillo: 1) }
            EtapasVenta(estado: cliente.estado)
                .padding(16)
                .frame(maxWidth: .infinity)
                .background(Color.superficie)
        }
        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
        .background {
            RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.superficie)
                .shadow(color: Color.sombra.opacity(0.14), radius: 14, y: 6)
        }
        .overlay {
            if esquema == .dark { RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Color.borde, lineWidth: 1) }
        }
    }

    private var avatar: some View {
        HStack {
            Avatar(nombre: cliente.nombre, tamano: 76)
                .overlay(Circle().stroke(Color.white, lineWidth: 3))
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 18).padding(.top, 20).padding(.bottom, 14)
        .background(LinearGradient(colors: [Color.cristalHondo.opacity(0), Color.cristalHondo.opacity(velo)],
                                   startPoint: .top, endPoint: .bottom))
    }

    private var datos: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(cliente.nombre).font(.titulo).foregroundStyle(.white)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 12) { EtiquetaEstado(estado: cliente.estado); ciudad }
                VStack(alignment: .leading, spacing: 8) { EtiquetaEstado(estado: cliente.estado); ciudad }
            }
        }
        .padding(.horizontal, 18).padding(.bottom, 18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.cristalHondo.opacity(velo))
    }

    @ViewBuilder private var ciudad: some View {
        if !cliente.ciudad.isEmpty {
            Label(cliente.ciudad, systemImage: "mappin.and.ellipse").font(.subheadline.weight(.medium)).foregroundStyle(.white)
        }
    }
}

// MARK: Resumen

private struct ResumenCliente: View {
    let cliente: Cliente
    let cuantasFotos: Int
    let alInstalar: () -> Void

    private var datos: [DatoFicha] {
        [DatoFicha("Teléfono", cliente.telefono, "phone", telefono: true),
         DatoFicha("Sistema de interés", cliente.sistemaInteres, "drop"),
         DatoFicha("Origen", cliente.origen, "arrow.triangle.branch"),
         DatoFicha("Asignado a", cliente.asignadoA, "person")]
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ProximaLlamadaFicha(cliente: cliente)
            AccionesCliente(cliente: cliente)
            if cliente.enSeguimiento {
                FilaFluida(espacio: 10) { PrepararLlamada(cliente: cliente); EscribirMensaje(cliente: cliente) }
            }
            if cliente.llevaFiltros { TarjetaFiltros(cliente: cliente) }
            if cliente.estado == .VENDIDO {
                Button(action: alInstalar) { Label("Marcar como instalado", systemImage: "wrench.and.screwdriver.fill") }
                    .buttonStyle(BotonPrincipal(color: .verdeFirme))
            }
            Tarjeta {
                VStack(alignment: .leading, spacing: 0) {
                    ListaDatos(datos: datos)
                    if datos.contains(where: { !$0.valor.isEmpty }) { Divider().padding(.leading, 34) }
                    NavigationLink { ClienteView(clienteId: cliente.id, completa: true) } label: { verCompleta }
                        .buttonStyle(AlTocar())
                }
                .padding(.horizontal, 16).padding(.vertical, 4)
            }
            NavigationLink { ClienteView(clienteId: cliente.id, completa: true) } label: { tarjetaFotos }
                .buttonStyle(AlTocar())
        }
    }

    private var verCompleta: some View {
        HStack(spacing: 12) {
            Image(systemName: "person.text.rectangle").frame(width: 22)
            Text("Ficha completa").fontWeight(.semibold)
            Spacer(minLength: 8)
            Image(systemName: "chevron.right").font(.footnote.weight(.semibold))
        }
        .font(.subheadline)
        .foregroundStyle(Color.marcaTexto)
        .frame(minHeight: 50)
        .contentShape(Rectangle())
    }

    private var tarjetaFotos: some View {
        Tarjeta {
            HStack(spacing: 14) {
                MosaicoIcono(icono: "camera.fill", tamano: 46)
                VStack(alignment: .leading, spacing: 3) {
                    Text("Fotos del proyecto").font(.subtitulo).foregroundStyle(Color.primary)
                    Text(cuantasFotos == 0 ? "Sin fotos todavía · agregar" : cuantasFotos == 1 ? "1 foto" : "\(cuantasFotos) fotos")
                        .font(.footnote).foregroundStyle(Color.textoSecundario)
                }
                Spacer(minLength: 8)
                Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(Color.textoSecundario)
            }
            .padding(14)
        }
    }
}

/// Selector compartido: "Avisar cambio de filtros" y cada cuánto.
struct AjusteFiltros: View {
    @Binding var meses: Int
    var body: some View {
        Toggle("Avisarme del cambio de filtros", isOn: Binding(get: { meses > 0 }, set: { meses = $0 ? 6 : 0 }))
        if meses > 0 {
            Picker("Cada cuánto", selection: $meses) {
                ForEach(Array(Set(Filtros.opcionesMeses + [meses])).sorted(), id: \.self) { m in Text(Filtros.cada(m)).tag(m) }
            }
        }
    }
}

/// Lo que sigue con este cliente, en grande. En ámbar si ya se pasó.
private struct ProximaLlamadaFicha: View {
    let cliente: Cliente

    private var diasTarde: Int {
        guard let p = cliente.proximaLlamada, cliente.estado != .PERDIDO, cliente.estado != .INSTALADO else { return 0 }
        return max(0, Fechas.dias(desde: p, hasta: Date()))
    }

    var body: some View {
        if let p = cliente.proximaLlamada {
            let tarde = diasTarde > 0
            fila(icono: tarde ? "clock.badge.exclamationmark.fill" : "calendar",
                 titulo: "Próxima llamada", grande: Fechas.diaYHora(p),
                 detalle: tarde ? (diasTarde == 1 ? "Atrasada desde ayer" : "Atrasada hace \(diasTarde) días") : nil,
                 fondo: tarde ? .alertaFondo : .marcaSuave, color: tarde ? .alertaTexto : .marcaSuaveTexto)
        } else if cliente.enSeguimiento {
            fila(icono: "calendar.badge.exclamationmark", titulo: "Próxima llamada", grande: "Sin agendar",
                 detalle: "Registra una llamada para agendar la siguiente.", fondo: .neutroFondo, color: .neutroTexto)
        }
    }

    private func fila(icono: String, titulo: String, grande: String, detalle: String?, fondo: Color, color: Color) -> some View {
        HStack(alignment: .top, spacing: 14) {
            Image(systemName: icono).font(.title2.weight(.semibold)).frame(width: 34).padding(.top, 2)
            VStack(alignment: .leading, spacing: 3) {
                Text(titulo).font(.footnote.weight(.semibold))
                Text(grande).font(.titulo).fixedSize(horizontal: false, vertical: true)
                if let detalle { Text(detalle).font(.footnote).fixedSize(horizontal: false, vertical: true) }
            }
            Spacer(minLength: 0)
        }
        .foregroundStyle(color)
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(fondo, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

private struct AccionesCliente: View {
    let cliente: Cliente
    @Environment(\.openURL) private var abrir

    var body: some View {
        let sinTelefono = diezDigitos(cliente.telefono) == nil
        let sinLugar = cliente.direccion.isEmpty && cliente.ciudad.isEmpty
        HStack(spacing: 10) {
            boton("Llamar", "phone.fill", apagado: sinTelefono) { llamar() }
            boton("WhatsApp", "message.fill", apagado: sinTelefono) { abrirWhatsApp() }
            boton("Mapa", "map.fill", apagado: sinLugar) { abrirMapa() }
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private func boton(_ texto: String, _ icono: String, apagado: Bool, accion: @escaping () -> Void) -> some View {
        Button(action: accion) {
            VStack(spacing: 7) {
                Image(systemName: icono).font(.title3)
                Text(texto).font(.footnote.weight(.semibold)).lineLimit(1).minimumScaleFactor(0.7)
            }
            .foregroundStyle(Color.marcaTexto)
            .padding(.horizontal, 6).padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 68, maxHeight: .infinity)
            .background(Color.superficie, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(Color.borde, lineWidth: 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(AlTocar())
        .disabled(apagado)
        .opacity(apagado ? 0.45 : 1)
    }

    private func llamar() {
        if let d = diezDigitos(cliente.telefono), let url = URL(string: "tel:+1\(d)") { abrir(url) }
    }
    private func abrirWhatsApp() {
        if let d = diezDigitos(cliente.telefono), let url = URL(string: "https://wa.me/1\(d)") { abrir(url) }
    }
    private func abrirMapa() {
        let q = [cliente.direccion, cliente.ciudad].filter { !$0.isEmpty }.joined(separator: ", ")
        if let url = URL(string: "https://maps.apple.com/?q=\(q.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "")") { abrir(url) }
    }
}

// MARK: Datos

private struct DatoFicha: Identifiable {
    let etiqueta: String
    let valor: String
    let icono: String
    let telefono: Bool
    var id: String { etiqueta }
    init(_ etiqueta: String, _ valor: String, _ icono: String, telefono: Bool = false) {
        self.etiqueta = etiqueta; self.valor = valor; self.icono = icono; self.telefono = telefono
    }
}

/// Solo muestra lo que tiene algo escrito.
private struct ListaDatos: View {
    let datos: [DatoFicha]
    var body: some View {
        let llenos = datos.filter { !$0.valor.isEmpty }
        VStack(alignment: .leading, spacing: 0) {
            ForEach(llenos) { d in
                if d.id != llenos.first?.id { Divider().padding(.leading, 34) }
                FilaFicha(dato: d)
            }
        }
    }
}

/// Nombre del dato arriba y el valor abajo, con todo el ancho para nombres largos.
private struct FilaFicha: View {
    let dato: DatoFicha
    @Environment(\.openURL) private var abrir

    var body: some View {
        // En el iPhone, tocar el número lo marca.
        if dato.telefono, let d = diezDigitos(dato.valor), let url = URL(string: "tel:+1\(d)") {
            Button { abrir(url) } label: { contenido(color: .marcaTexto) }
                .buttonStyle(.plain).accessibilityHint("Llama a este número")
        } else {
            contenido(color: .primary).accessibilityElement(children: .combine)
        }
    }

    private func contenido(color: Color) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            Image(systemName: dato.icono).font(.subheadline).foregroundStyle(Color.textoSecundario).frame(width: 22)
            VStack(alignment: .leading, spacing: 2) {
                Text(dato.etiqueta).font(.caption).foregroundStyle(Color.textoSecundario)
                Text(dato.valor).font(.body.weight(.medium)).foregroundStyle(color)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(.vertical, 10)
        .contentShape(Rectangle())
    }
}

struct Seccion<C: View>: View {
    let titulo: String; let icono: String
    @ViewBuilder var contenido: C
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            TituloSeccion(texto: titulo, icono: icono)
            Tarjeta { VStack(alignment: .leading, spacing: 0) { contenido }.padding(.horizontal, 16).padding(.vertical, 4) }
        }
    }
}

// MARK: Ficha completa

private struct DatosCompletos: View {
    let cliente: Cliente
    let fotos: [URL]
    @Binding var elegidas: [PhotosPickerItem]
    let alVer: (URL) -> Void
    let alEditar: () -> Void

    private var contacto: [DatoFicha] {
        [DatoFicha("Teléfono", cliente.telefono, "phone", telefono: true),
         DatoFicha("Otro teléfono", cliente.otroTelefono, "phone.badge.plus", telefono: true),
         DatoFicha("Correo", cliente.correo, "envelope"),
         DatoFicha("Dirección", cliente.direccion, "house"),
         DatoFicha("Ciudad", cliente.ciudad, "building.2")]
    }
    private var venta: [DatoFicha] {
        [DatoFicha("Próxima llamada", cliente.proximaLlamada.map(Fechas.diaYHora) ?? "", "calendar"),
         DatoFicha("Sistema de interés", cliente.sistemaInteres, "drop"),
         DatoFicha("Cotización", cliente.cotizacion, "doc.text"),
         DatoFicha("Origen", cliente.origen, "arrow.triangle.branch"),
         DatoFicha("Referido por", cliente.referidoPor, "person.2"),
         DatoFicha("Asignado a", cliente.asignadoA, "person")]
    }
    private var instalacion: [DatoFicha] {
        [DatoFicha("Sistema instalado", cliente.sistemaInstalado, "checkmark.seal"),
         DatoFicha("Fecha de instalación", cliente.fechaInstalacion.map(Fechas.diaCorto) ?? "", "calendar")]
    }
    /// Los datos vacíos que sí se pueden llenar ahora desde Editar.
    private var faltan: [String] {
        var campos: [DatoFicha] = contacto + venta
        if cliente.estado == .PERDIDO || cliente.estado == .INSTALADO || cliente.estado == .VENDIDO { campos.removeAll { $0.etiqueta == "Próxima llamada" } }
        if cliente.estado == .INSTALADO { campos += instalacion }
        var nombres: [String] = campos.filter { $0.valor.isEmpty }.map(\.etiqueta)
        if cliente.notas.isEmpty { nombres.append("Notas") }
        return nombres
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            seccion("Contacto", "person.crop.circle", contacto)
            seccion("Venta", "dollarsign.circle", venta)
            seccion("Instalación", "wrench.and.screwdriver", instalacion)
            if !cliente.notas.isEmpty {
                Seccion(titulo: "Notas", icono: "note.text") {
                    Text(cliente.notas).font(.body).fixedSize(horizontal: false, vertical: true).padding(.vertical, 12)
                }
            }
            if !faltan.isEmpty { SinLlenar(nombres: faltan, alEditar: alEditar) }
            GaleriaProyecto(fotos: fotos, elegidas: $elegidas, alVer: alVer)
        }
    }

    @ViewBuilder private func seccion(_ titulo: String, _ icono: String, _ datos: [DatoFicha]) -> some View {
        if datos.contains(where: { !$0.valor.isEmpty }) {
            Seccion(titulo: titulo, icono: icono) { ListaDatos(datos: datos) }
        }
    }
}

/// Los campos vacíos, juntos y en voz baja. Tocar abre Editar.
private struct SinLlenar: View {
    let nombres: [String]
    let alEditar: () -> Void
    var body: some View {
        Button(action: alEditar) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("Sin llenar").font(.footnote.weight(.semibold))
                    Text(nombres.joined(separator: " · ")).font(.footnote).multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .foregroundStyle(Color.textoSecundario)
                Spacer(minLength: 8)
                Text("Completar").font(.footnote.weight(.semibold)).foregroundStyle(Color.marcaTexto)
            }
            .padding(.horizontal, 16).padding(.vertical, 12)
            .contentShape(Rectangle())
        }
        .buttonStyle(AlTocar())
        .accessibilityHint("Abre Editar cliente")
    }
}

// MARK: Fotos del proyecto

/// Como un portafolio: la primera foto en grande y las demás en cuadrícula.
private struct GaleriaProyecto: View {
    let fotos: [URL]
    @Binding var elegidas: [PhotosPickerItem]
    let alVer: (URL) -> Void
    private let columnas: [GridItem] = Array(repeating: GridItem(.flexible(), spacing: 8), count: 3)

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            TituloSeccion(texto: "Fotos del proyecto terminado", icono: "camera")
            if let primera = fotos.first {
                foto(primera, proporcion: 1.45, esquina: 20, lado: 1100)
                LazyVGrid(columns: columnas, spacing: 8) {
                    ForEach(Array(fotos.dropFirst()), id: \.self) { url in foto(url, proporcion: 1, esquina: 14, lado: 380) }
                    PhotosPicker(selection: $elegidas, maxSelectionCount: 10, matching: .images) { agregarChico }
                }
            } else {
                PhotosPicker(selection: $elegidas, maxSelectionCount: 10, matching: .images) { agregarGrande }
                    .buttonStyle(AlTocar())
            }
        }
    }

    private func foto(_ url: URL, proporcion: CGFloat, esquina: CGFloat, lado: CGFloat) -> some View {
        Button { alVer(url) } label: {
            Miniatura(url: url, lado: lado)
                .aspectRatio(proporcion, contentMode: .fit)
                .clipShape(RoundedRectangle(cornerRadius: esquina, style: .continuous))
                .contentShape(Rectangle())
        }
        .buttonStyle(AlTocar())
        .accessibilityLabel("Ver foto")
    }

    private var agregarChico: some View {
        Color.marcaSuave
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                VStack(spacing: 6) {
                    Image(systemName: "camera.fill").font(.title3)
                    Text("Agregar").font(.caption.weight(.semibold)).lineLimit(1).minimumScaleFactor(0.6)
                }
                .foregroundStyle(Color.marcaSuaveTexto).padding(6)
            }
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
    }

    private var agregarGrande: some View {
        VStack(spacing: 10) {
            Image(systemName: "camera.fill").font(.title)
            Text("Agregar").font(.subtitulo)
            Text("Aquí queda el portafolio de esta instalación.").font(.footnote).foregroundStyle(Color.textoSecundario)
                .multilineTextAlignment(.center)
        }
        .foregroundStyle(Color.marcaTexto)
        .padding(24)
        .frame(maxWidth: .infinity)
        .background(Color.superficie, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .strokeBorder(Color.textoSecundario.opacity(0.45), style: StrokeStyle(lineWidth: 1.5, dash: [6, 5]))
        }
        .contentShape(Rectangle())
    }
}

/// Carga la foto reducida, para que la ficha no se trabe con muchas fotos.
private struct Miniatura: View {
    let url: URL
    let lado: CGFloat
    @State private var imagen: UIImage?

    var body: some View {
        Rectangle().fill(Color.neutroFondo)
            .overlay {
                if let imagen { Image(uiImage: imagen).resizable().scaledToFill() }
            }
            .clipped()
            .task(id: url) { await cargar() }
    }

    private func cargar() async {
        guard let original = UIImage(contentsOfFile: url.path) else { return }
        let menor = max(1, min(original.size.width, original.size.height))
        let escala = min(1, lado / menor)
        let tam = CGSize(width: original.size.width * escala, height: original.size.height * escala)
        let chica: UIImage? = await original.byPreparingThumbnail(ofSize: tam)
        imagen = chica ?? original
    }
}

// MARK: Historial

private struct HistorialCliente: View {
    let llamadas: [Llamada]
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TituloSeccion(texto: "Historial", icono: "clock.arrow.circlepath")
            if llamadas.isEmpty {
                Text("Todavía no hay llamadas.").font(.subheadline).foregroundStyle(Color.textoSecundario)
            }
            VStack(alignment: .leading, spacing: 0) {
                ForEach(llamadas) { l in PasoHistorial(llamada: l, ultimo: l.id == llamadas.last?.id) }
            }
        }
    }
}

private struct PasoHistorial: View {
    let llamada: Llamada
    let ultimo: Bool

    private var cuando: String {
        let fecha = "\(Fechas.diaCorto(llamada.fecha)), \(Fechas.hora(llamada.fecha))"
        return llamada.hechaPor.isEmpty ? fecha : "\(fecha) · \(llamada.hechaPor)"
    }

    var body: some View {
        let tono = TonoResultado(llamada.resultado)
        HStack(alignment: .top, spacing: 14) {
            Image(systemName: llamada.resultado.icono)
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(tono.texto)
                .frame(width: 38, height: 38)
                .background(tono.fondo, in: Circle())
            VStack(alignment: .leading, spacing: 3) {
                Text(llamada.resultado.etiqueta).font(.subtitulo)
                Text(cuando).font(.footnote).foregroundStyle(Color.textoSecundario)
                if !llamada.nota.isEmpty {
                    Text(llamada.nota).font(.subheadline)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.horizontal, 12).padding(.vertical, 9)
                        .background(Color.superficie, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(Color.borde, lineWidth: 1))
                        .padding(.top, 5)
                }
            }
            Spacer(minLength: 0)
        }
        .padding(.bottom, ultimo ? 0 : 22)
        .background(alignment: .topLeading) {
            if !ultimo {
                Rectangle().fill(Color.textoSecundario.opacity(0.25)).frame(width: 2)
                    .padding(.top, 42).padding(.bottom, 4).padding(.leading, 18)
            }
        }
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Registrar llamada (con la próxima llamada sugerida)

struct RegistrarView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @Environment(\.accessibilityReduceMotion) private var sinMovimiento
    let clienteId: String
    @State private var ahora = Date()
    @State private var resultado: ResultadoLlamada?
    @State private var conQuien: ConQuienConsulta = .PAREJA
    @State private var manual: Date?
    @State private var nota = ""
    @State private var comprando = false
    @State private var dictando = false
    @State private var abrirCompra = false
    @State private var guardada = false

    private var sugerencia: SugerenciaLlamada? {
        guard let r = resultado else { return nil }
        return Seguimiento.sugerir(r, ahora: ahora, conQuien: conQuien)
    }
    private var proxima: Date? { manual ?? sugerencia?.fecha }
    private var entrada: AnyTransition { sinMovimiento ? .opacity : .opacity.combined(with: .move(edge: .top)) }
    private var suave: Animation? { sinMovimiento ? nil : .spring(response: 0.38, dampingFraction: 0.86) }

    var body: some View {
        ScrollViewReader { lector in
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    if let c = repo.cliente(clienteId) { quien(c) }
                    VStack(alignment: .leading, spacing: 12) {
                        Text("¿Cómo te fue?").font(.titulo).accessibilityAddTraits(.isHeader)
                        RejillaResultados(elegido: resultado) { r in withAnimation(suave) { resultado = r; manual = nil } }
                    }
                    seguimiento.id("seguimiento")
                    NotaLlamada(nota: $nota, dictando: $dictando)
                }
                .padding(16)
            }
            .scrollDismissesKeyboard(.interactively)
            .onChange(of: resultado) { _, _ in
                // Cuando la sugerencia ya está dibujada, se asoma completa.
                DispatchQueue.main.async { withAnimation(suave) { lector.scrollTo("seguimiento") } }
            }
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Registrar llamada").navigationBarTitleDisplayMode(.inline)
        .alert("¡Vendido!", isPresented: $comprando) {
            Button("Agregar compra") { abrirCompra = true }
            Button("Después", role: .cancel) { cerrar() }
        } message: { Text("¿Agregas ahora lo que hay que comprar para este cliente?") }
        .sheet(isPresented: $abrirCompra, onDismiss: { cerrar() }) {
            NavigationStack { EditarCompraView(compra: compraInicial, nueva: true) }
        }
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } } }
        .safeAreaInset(edge: .bottom) {
            Button(action: guardar) { Label("Guardar", systemImage: "checkmark") }
                .buttonStyle(BotonPrincipal())
                .disabled(resultado == nil || dictando || guardada)
                .padding(.horizontal, 16).padding(.vertical, 12).background(.bar)
        }
        .sensoryFeedback(.success, trigger: guardada)
    }

    private var compraInicial: Compra {
        Compra(id: UUID().uuidString, sistemaId: "", cantidad: 1, clienteId: clienteId,
               fechaLimite: Fechas.calendario.date(byAdding: .day, value: 7, to: Fechas.inicioDelDia(Date()))!, estado: .POR_APROBAR)
    }

    private func guardar() {
        guard let r = resultado, !guardada else { return }
        repo.registrarLlamada(clienteId, r, proxima: proxima, nota: nota)
        guardada = true
        if r == .VENDIDO { comprando = true } else { cerrar() }
    }

    private func quien(_ c: Cliente) -> some View {
        HStack(spacing: 12) {
            Avatar(nombre: c.nombre, tamano: 48)
            VStack(alignment: .leading, spacing: 2) {
                Text(c.nombre).font(.subtitulo)
                Text(c.telefono).font(.subheadline).foregroundStyle(Color.textoSecundario)
            }
        }
    }

    /// Lo que aparece al elegir el resultado: con quién lo consulta y cuándo toca llamar.
    private var seguimiento: some View {
        VStack(alignment: .leading, spacing: 16) {
            if resultado == .LO_VA_A_CONSULTAR {
                VStack(alignment: .leading, spacing: 10) {
                    Text("¿Con quién lo va a consultar?").font(.subtitulo)
                    FilaFluida {
                        ForEach(ConQuienConsulta.allCases) { q in
                            Chip(texto: q.etiqueta, icono: q.icono, seleccionado: conQuien == q) { conQuien = q }
                        }
                    }
                }
                .transition(entrada)
            }
            if let r = resultado {
                if let p = proxima {
                    TarjetaProxima(proxima: p, motivo: sugerencia?.motivo, ahora: ahora, manual: $manual)
                        .transition(entrada)
                } else {
                    CierreLlamada(vendido: r == .VENDIDO).transition(entrada)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// Los resultados en botones grandes, dos por fila, para elegir con el pulgar.
private struct RejillaResultados: View {
    let elegido: ResultadoLlamada?
    let alElegir: (ResultadoLlamada) -> Void
    @Environment(\.dynamicTypeSize) private var letra

    private var filas: [[ResultadoLlamada]] {
        let todos = ResultadoLlamada.allCases
        let porFila = letra.isAccessibilitySize ? 1 : 2
        return stride(from: 0, to: todos.count, by: porFila).map { i in
            Array(todos[i..<min(i + porFila, todos.count)])
        }
    }

    var body: some View {
        VStack(spacing: 10) {
            ForEach(filas, id: \.self) { fila in
                HStack(spacing: 10) {
                    ForEach(fila) { r in
                        BotonResultado(resultado: r, elegido: elegido == r) { alElegir(r) }
                    }
                }
                .fixedSize(horizontal: false, vertical: true)
            }
        }
    }
}

private struct BotonResultado: View {
    let resultado: ResultadoLlamada
    let elegido: Bool
    let accion: () -> Void

    var body: some View {
        let tono = TonoResultado(resultado)
        Button(action: accion) {
            HStack(spacing: 10) {
                Image(systemName: elegido ? "checkmark" : resultado.icono)
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(elegido ? Color.white : tono.texto)
                    .frame(width: 36, height: 36)
                    .background(elegido ? Color.white.opacity(0.18) : tono.fondo, in: Circle())
                Text(resultado.etiqueta).font(.system(.callout, design: .rounded).weight(.semibold))
                    .foregroundStyle(elegido ? Color.white : Color.primary)
                    .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 12).padding(.vertical, 10)
            .frame(maxWidth: .infinity, minHeight: 64, maxHeight: .infinity)
            .background(elegido ? tono.firme : Color.superficie, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(elegido ? tono.firme : Color.borde, lineWidth: 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(AlTocar())
        .accessibilityLabel(resultado.etiqueta)
        .accessibilityAddTraits(elegido ? .isSelected : [])
    }
}

private struct TarjetaProxima: View {
    let proxima: Date
    let motivo: String?
    let ahora: Date
    @Binding var manual: Date?

    var body: some View {
        let manana = Seguimiento.a(Seguimiento.sumarDiasHabiles(ahora, 1), hora: 10)
        let semana = Seguimiento.a(Fechas.calendario.date(byAdding: .day, value: 7, to: ahora)!, hora: 10)
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 6) {
                Label(manual == nil ? "Próxima llamada sugerida" : "Próxima llamada", systemImage: "bell.fill")
                    .font(.footnote.weight(.semibold)).foregroundStyle(Color.marcaSuaveTexto)
                Text(Fechas.diaYHora(proxima)).font(.titulo).foregroundStyle(Color.primary)
                    .fixedSize(horizontal: false, vertical: true)
                if manual == nil, let motivo {
                    Text(motivo + " Te aviso 15 minutos antes. Si no la registras, al día siguiente pasa a Atrasadas.")
                        .font(.footnote).foregroundStyle(Color.textoSecundario)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            FilaFluida {
                Chip(texto: "Mañana", seleccionado: manual == manana) { manual = manana }
                Chip(texto: "En 1 semana", seleccionado: manual == semana) { manual = semana }
            }
            DatePicker("Otra fecha", selection: Binding(get: { proxima }, set: { manual = $0 }), in: Date()...)
                .labelsHidden()
                .frame(minHeight: 44)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.marcaSuave, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

/// Cuando ya no toca otra llamada: vendido o perdido.
private struct CierreLlamada: View {
    let vendido: Bool
    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            Image(systemName: vendido ? "checkmark.seal.fill" : "nosign").font(.title3.weight(.semibold))
            Text(vendido ? "¡Felicidades! Al guardar puedes agregar de una vez el sistema a Compras." : "Sin próxima llamada. El cliente pasa a Perdido y deja de salir en Hoy.")
                .font(.subheadline.weight(.medium)).fixedSize(horizontal: false, vertical: true)
        }
        .foregroundStyle(vendido ? Color.bienTexto : Color.alertaTexto)
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(vendido ? Color.bienFondo : Color.alertaFondo, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

private struct NotaLlamada: View {
    @Binding var nota: String
    @Binding var dictando: Bool
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Nota (opcional)").font(.subtitulo)
            TextField("Escribe o dicta lo que hablaron", text: $nota, axis: .vertical)
                .lineLimit(3...6).padding(14)
                .background(Color.superficie, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(Color.borde, lineWidth: 1))
            BotonDictar(escuchando: $dictando) { nota = unirDictado(nota, $0) }
        }
    }
}

// MARK: - Campos de formulario

/// Nombre del campo a la izquierda y lo editable a la derecha; con letra muy grande, uno sobre otro.
struct FilaForma<C: View>: View {
    let etiqueta: String
    @ViewBuilder var contenido: C
    @ScaledMetric(relativeTo: .body) private var ancho: CGFloat = 106
    @Environment(\.dynamicTypeSize) private var letra

    init(_ etiqueta: String, @ViewBuilder contenido: () -> C) {
        self.etiqueta = etiqueta
        self.contenido = contenido()
    }

    var body: some View {
        if letra.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 4) { nombre; contenido }
        } else {
            HStack(alignment: .firstTextBaseline, spacing: 10) {
                nombre.frame(width: ancho, alignment: .leading)
                contenido
            }
        }
    }

    private var nombre: some View { Text(etiqueta).foregroundStyle(Color.textoSecundario) }
}

/// Campo con su nombre siempre visible, aunque ya esté lleno.
struct CampoTexto: View {
    let etiqueta: String
    @Binding var texto: String
    init(_ etiqueta: String, _ texto: Binding<String>) { self.etiqueta = etiqueta; _texto = texto }
    var body: some View {
        FilaForma(etiqueta) { TextField("Agregar", text: $texto).accessibilityLabel(etiqueta) }
    }
}

// MARK: - Editar cliente

struct EditarClienteView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    @State var cliente: Cliente
    @State private var confirmar = false
    @State private var guardado = false

    private var nombres: [String] {
        let activos: [String] = repo.miembros.filter(\.activo).map(\.nombre)
        return Array(Set(activos + [cliente.asignadoA])).filter { !$0.isEmpty }.sorted()
    }

    var body: some View {
        Form {
            Group {
                contacto
                venta
                if cliente.estado != .PERDIDO && cliente.estado != .INSTALADO { proxima }
                if cliente.estado == .INSTALADO { instalacion }
                Section { TextField("Notas", text: $cliente.notas, axis: .vertical).lineLimit(3...10) } header: { EncabezadoForma("Notas") }
                if repo.esDueno {
                    Section { Button("Eliminar cliente", role: .destructive) { confirmar = true } }
                }
            }
            .listRowBackground(Color.superficie)
        }
        .formaTranquila()
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle("Editar cliente").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Guardar", action: guardar)
                    .disabled(cliente.nombre.trimmingCharacters(in: .whitespaces).isEmpty)
            }
        }
        .sensoryFeedback(.success, trigger: guardado)
        .confirmationDialog("¿Eliminar a \(cliente.nombre)?", isPresented: $confirmar, titleVisibility: .visible) {
            Button("Eliminar para todo el equipo", role: .destructive) { repo.eliminarCliente(cliente.id); cerrar() }
        } message: { Text("Se borra su ficha y su historial de llamadas. No se puede deshacer. Si solo dejó de interesarle, mejor ponlo en Perdido.") }
    }

    private func guardar() {
        if cliente.estado == .PERDIDO || cliente.estado == .INSTALADO { cliente.proximaLlamada = nil }
        if cliente.estado == .INSTALADO && cliente.fechaInstalacion == nil { cliente.fechaInstalacion = Date() }
        repo.guardar(cliente)
        guardado = true
        cerrar()
    }

    private var contacto: some View {
        Section {
            CampoTexto("Nombre", $cliente.nombre)
            CampoTexto("Teléfono", $cliente.telefono).keyboardType(.phonePad)
            CampoTexto("Otro teléfono", $cliente.otroTelefono).keyboardType(.phonePad)
            CampoTexto("Correo", $cliente.correo).keyboardType(.emailAddress).textInputAutocapitalization(.never)
            CampoTexto("Dirección", $cliente.direccion)
            CampoTexto("Ciudad", $cliente.ciudad)
        } header: { EncabezadoForma("Contacto") }
    }

    private var venta: some View {
        Section {
            Picker(selection: $cliente.estado) {
                ForEach(EstadoCliente.allCases) { e in Text(e.etiqueta).tag(e) }
            } label: { Text("Estado").foregroundStyle(Color.textoSecundario) }
            Picker(selection: $cliente.asignadoA) {
                Text("Nadie").tag("")
                ForEach(nombres, id: \.self) { n in Text(n).tag(n) }
            } label: { Text("Asignado a").foregroundStyle(Color.textoSecundario) }
            CampoTexto("Sistema", $cliente.sistemaInteres)
            CampoTexto("Cotización", $cliente.cotizacion)
            CampoTexto("Origen", $cliente.origen)
            CampoTexto("Referido por", $cliente.referidoPor)
        } header: { EncabezadoForma("Venta") }
    }

    private var proxima: some View {
        Section {
            Toggle("Agendada", isOn: Binding(get: { cliente.proximaLlamada != nil }, set: {
                cliente.proximaLlamada = $0 ? Seguimiento.a(Seguimiento.sumarDiasHabiles(Date(), 1), hora: 10) : nil
            }))
            if let p = cliente.proximaLlamada {
                DatePicker("Cuándo", selection: Binding(get: { p }, set: { cliente.proximaLlamada = $0 }))
            }
        } header: { EncabezadoForma("Próxima llamada") }
    }

    private var instalacion: some View {
        Section {
            CampoTexto("Instalado", $cliente.sistemaInstalado)
            DatePicker("Fecha", selection: Binding(get: { cliente.fechaInstalacion ?? Date() }, set: { cliente.fechaInstalacion = $0 }), displayedComponents: .date)
            AjusteFiltros(meses: $cliente.filtrosCadaMeses)
            if cliente.filtrosCadaMeses > 0 {
                DatePicker("Último cambio", selection: Binding(get: { cliente.ultimoCambioFiltros ?? cliente.fechaInstalacion ?? Date() }, set: { cliente.ultimoCambioFiltros = $0 }),
                           in: ...Date(), displayedComponents: .date)
            }
        } header: { EncabezadoForma("Instalación") }
    }
}

// MARK: - Marcar instalado

struct InstaladoView: View {
    @EnvironmentObject var repo: Repositorio
    @Environment(\.dismiss) private var cerrar
    let cliente: Cliente
    @State private var sistema = ""
    @State private var fecha = Date()
    @State private var filtros = 0
    @State private var guardado = false
    var body: some View {
        Form {
            Section {
                CampoTexto("Sistema", $sistema)
                DatePicker("Fecha", selection: $fecha, displayedComponents: .date)
                AjusteFiltros(meses: $filtros)
            } header: { EncabezadoForma(cliente.nombre) }
            .listRowBackground(Color.superficie)
        }
        .formaTranquila()
        .navigationTitle("Instalado").navigationBarTitleDisplayMode(.inline)
        .onAppear {
            guard sistema.isEmpty else { return }
            filtros = cliente.filtrosCadaMeses
            let comprados = repo.compras.filter { $0.clienteId == cliente.id }.compactMap { repo.sistema($0.sistemaId) }
                .filter { $0.categoria == "Sistemas" }.map(\.nombre)
            sistema = comprados.isEmpty ? cliente.sistemaInteres : comprados.joined(separator: " + ")
        }
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Guardar") { repo.marcarInstalado(cliente.id, sistema: sistema, fecha: fecha, filtrosCadaMeses: filtros); guardado = true; cerrar() }
            }
        }
        .sensoryFeedback(.success, trigger: guardado)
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
            .navigationBarTitleDisplayMode(.inline)
            .toolbarBackground(Color.black, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbarColorScheme(.dark, for: .navigationBar)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() }.tint(.white) }
                ToolbarItem(placement: .primaryAction) { ShareLink(item: url).tint(.white) }
                ToolbarItem(placement: .destructiveAction) { Button(role: .destructive) { confirmar = true } label: { Image(systemName: "trash") }.accessibilityLabel("Borrar foto") }
            }
            .confirmationDialog("¿Borrar esta foto?", isPresented: $confirmar, titleVisibility: .visible) {
                Button("Borrar", role: .destructive) { try? FileManager.default.removeItem(at: url); alBorrar(); cerrar() }
            }
        }
    }
}
