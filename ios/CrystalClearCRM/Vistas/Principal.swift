import SwiftUI

/// Las 5 pestañas de abajo: Hoy, Clientes, Compras, Lista y Más.
struct PrincipalView: View {
    let alCerrarSesion: () -> Void
    @EnvironmentObject var nav: Navegacion
    @State private var pestana: Int
    @State private var clienteDesdeAviso: String?

    init(alCerrarSesion: @escaping () -> Void, pestanaInicial: Int = 0) {
        self.alCerrarSesion = alCerrarSesion
        _pestana = State(initialValue: pestanaInicial)
    }

    var body: some View {
        TabView(selection: $pestana) {
            NavigationStack { HoyView(alVerLista: { pestana = 3 }) }
                .tabItem { Label("Hoy", systemImage: "clock") }.tag(0)
            NavigationStack { ClientesView() }
                .tabItem { Label("Clientes", systemImage: "person.2") }.tag(1)
            NavigationStack { ComprasView() }
                .tabItem { Label("Compras", systemImage: "shippingbox") }.tag(2)
            NavigationStack { ListaView() }
                .tabItem { Label("Lista", systemImage: "checklist") }.tag(3)
            NavigationStack { MasView(alCerrarSesion: alCerrarSesion) }
                .tabItem { Label("Más", systemImage: "ellipsis") }.tag(4)
        }
        .onChange(of: nav.abrirCliente, initial: true) { _, id in
            if let id { clienteDesdeAviso = id; nav.abrirCliente = nil }
        }
        .sheet(item: Binding(get: { clienteDesdeAviso.map { IdTexto(id: $0) } }, set: { clienteDesdeAviso = $0?.id })) { x in
            NavigationStack {
                ClienteView(clienteId: x.id)
                    .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { clienteDesdeAviso = nil } } }
            }
        }
    }
}

struct IdTexto: Identifiable { let id: String }

// MARK: - Hoy

/// Lo que muestra Hoy en un momento dado, ya filtrado.
private struct AgendaHoy {
    let ahora: Date
    let atrasadas: [Cliente]
    let deHoy: [Cliente]
    let sinAgendar: [Cliente]
    let porInstalar: [Cliente]
    let proximas: [Cliente]
    let porVencer: Int
    let filtros: Int

    /// Lo que más importa ahora: la llamada que ya toca, si no la más atrasada, si no la siguiente de hoy.
    var foco: Cliente? {
        if let c = deHoy.first, let hora = c.proximaLlamada, hora.timeIntervalSince(ahora) <= 30 * 60 { return c }
        return atrasadas.first ?? deHoy.first
    }
}

struct HoyView: View {
    @EnvironmentObject var repo: Repositorio
    let alVerLista: () -> Void
    @State private var registrando: String?
    @State private var agregando = false
    @State private var instalando: Cliente?
    @AppStorage("soloMias") private var soloMias = false
    @Environment(\.scenePhase) private var escena   // al volver a la app se recalcula qué es "hoy"

    var body: some View {
        let _ = escena
        // Cada minuto se pone al día: "En 12 min", lo que ya pasó de hora y el cambio de día.
        TimelineView(.everyMinute) { reloj in
            contenido(agenda(max(reloj.date, Date())))
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationBarHidden(true)
        .navigationDestination(for: String.self) { ClienteView(clienteId: $0) }
        .safeAreaInset(edge: .bottom) {
            // Fijo abajo y no flotando: así nunca tapa los botones de registrar llamada.
            Button { agregando = true } label: { Label("Cliente nuevo", systemImage: "person.crop.circle.badge.plus") }
                .buttonStyle(BotonPrincipal())
                .padding(.horizontal, 16).padding(.vertical, 8)
                .background(.bar)
        }
        .sheet(item: Binding(get: { registrando.map { IdTexto(id: $0) } }, set: { registrando = $0?.id })) { x in
            NavigationStack { RegistrarView(clienteId: x.id) }
        }
        .sheet(isPresented: $agregando) { NavigationStack { AgregarRapidoView() } }
        .sheet(item: $instalando) { c in NavigationStack { InstaladoView(cliente: c) }.presentationDetents([.medium, .large]) }
    }

    private var hayEquipo: Bool { repo.miembros.filter(\.activo).count > 1 }

    @MainActor private func agenda(_ ahora: Date) -> AgendaHoy {
        let yo: String = repo.usuarioActual.nombre
        let todos: Bool = !hayEquipo || !soloMias
        let mios: (Cliente) -> Bool = { todos || $0.asignadoA == yo || $0.asignadoA.isEmpty }
        return AgendaHoy(ahora: ahora,
                         atrasadas: repo.atrasadas(ahora).filter(mios),
                         deHoy: repo.llamadasDeHoy(ahora).filter(mios),
                         sinAgendar: repo.sinAgendar().filter(mios),
                         porInstalar: repo.porInstalar().filter(mios),
                         proximas: repo.proximas(ahora).filter(mios),
                         porVencer: repo.comprasPorVencer().count,
                         filtros: repo.conFiltros().filter { mios($0) && $0.tocanFiltros(ahora) }.count)
    }

    private func contenido(_ a: AgendaHoy) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Encabezado(nombre: repo.usuarioActual.nombre, agenda: a)
                if hayEquipo {
                    Picker("Ver", selection: $soloMias) { Text("Todo el equipo").tag(false); Text("Solo las mías").tag(true) }
                        .pickerStyle(.segmented)
                }
                Contadores(hoy: a.deHoy.count, atrasadas: a.atrasadas.count, porVencer: a.porVencer)
                seccionAtrasadas(a)
                seccionDeHoy(a)
                seccionesTranquilas(a)
            }
            .padding(16)
            .padding(.bottom, 8)
        }
    }

    // Lo urgente: tarjetas grandes.

    @ViewBuilder private func seccionAtrasadas(_ a: AgendaHoy) -> some View {
        if !a.atrasadas.isEmpty {
            VStack(alignment: .leading, spacing: 10) {
                TituloSeccion(texto: "Atrasadas", icono: "exclamationmark.circle.fill", color: .alertaTexto, cuenta: a.atrasadas.count)
                ForEach(a.atrasadas) { c in
                    TarjetaLlamada(cliente: c, detalle: TextoLlamada.atraso(c, a.ahora), hora: nil, atrasada: true) { registrando = c.id }
                }
            }
        }
    }

    @ViewBuilder private func seccionDeHoy(_ a: AgendaHoy) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            TituloSeccion(texto: "Llamadas de hoy", icono: "phone.fill", cuenta: a.deHoy.isEmpty ? nil : a.deHoy.count)
            if a.deHoy.isEmpty {
                if repo.clientes.isEmpty {
                    EstadoVacio(icono: "person.crop.circle.badge.plus", texto: "Toca Cliente nuevo: puedes escribirlo, dictarlo o leerlo de una captura.", titulo: "Agrega tu primer cliente")
                } else {
                    EstadoVacio(icono: "sun.max.fill", texto: "No hay llamadas para hoy.")
                }
            } else {
                VStack(spacing: 0) {
                    ForEach(a.deHoy) { c in
                        FilaDeHoy(cliente: c, ahora: a.ahora, primera: c.id == a.deHoy.first?.id, ultima: c.id == a.deHoy.last?.id) { registrando = c.id }
                    }
                }
            }
        }
    }

    // Lo demás: listas compactas que no compiten con las llamadas.

    @ViewBuilder private func seccionesTranquilas(_ a: AgendaHoy) -> some View {
        if a.porVencer > 0 { AvisoCompras(cuantas: a.porVencer, accion: alVerLista) }
        if !a.sinAgendar.isEmpty {
            GrupoClientes(titulo: "Sin llamada agendada", icono: "calendar.badge.exclamationmark", clientes: a.sinAgendar) { registrando = $0.id }
        }
        if !a.porInstalar.isEmpty {
            GrupoClientes(titulo: "Vendidos por instalar", icono: "wrench.and.screwdriver.fill", clientes: a.porInstalar,
                          iconoAccion: "wrench.and.screwdriver.fill", accion: "Marcar instalado") { instalando = $0 }
        }
        if a.filtros > 0 {
            NavigationLink { FiltrosView() } label: { AvisoFiltros(cuantos: a.filtros) }.buttonStyle(AlTocar())
        }
        if !a.proximas.isEmpty {
            GrupoClientes(titulo: "Próximos 7 días", icono: "calendar", clientes: a.proximas, conFecha: true) { registrando = $0.id }
        }
    }
}

/// Textos cortos de fecha para las filas. Los espacios fijos evitan que "10:00 a. m." se parta.
private enum TextoLlamada {
    static func fijo(_ t: String) -> String { t.replacingOccurrences(of: " ", with: "\u{00A0}") }

    static func hora(_ d: Date) -> String { fijo(Fechas.hora(d)) }

    /// "Hoy, 6:00 p. m.", "Mañana, 10:00 a. m." o "Mié 23 dic, 10:00 a. m."
    static func cuando(_ d: Date) -> String {
        let cal = Fechas.calendario
        if cal.isDateInToday(d) || cal.isDateInTomorrow(d) { return fijo(Fechas.diaYHora(d)) }
        let semana = ["Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb"]
        let i: Int = cal.component(.weekday, from: d) - 1
        return fijo("\(semana[i]) \(Fechas.diaCorto(d)), \(Fechas.hora(d))")
    }

    static func haceCuanto(_ d: Date, _ ahora: Date) -> String {
        let dias = Fechas.dias(desde: d, hasta: ahora)
        return dias == 1 ? "Ayer" : "Hace \(dias) días"
    }

    static func atraso(_ c: Cliente, _ ahora: Date) -> String {
        var partes: [String] = []
        if let d = c.proximaLlamada { partes.append(haceCuanto(d, ahora)) }
        let lugar = ciudad(c)
        if !lugar.isEmpty { partes.append(lugar) }
        return partes.joined(separator: " · ")
    }

    /// Solo la ciudad: "Tomball, TX 77375" → "Tomball".
    static func ciudad(_ c: Cliente) -> String {
        guard let primera = c.ciudad.split(separator: ",").first else { return "" }
        return String(primera).trimmingCharacters(in: .whitespaces)
    }
}

struct BotonAgregar: View {
    var icono = "person.crop.circle.badge.plus"
    var etiqueta = "Agregar cliente rápido"
    let accion: () -> Void
    var body: some View {
        Button(action: accion) {
            Image(systemName: icono).font(.system(size: 24, weight: .semibold)).foregroundStyle(.white)
                .frame(width: 60, height: 60)
                .background {
                    RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.marca)
                        .shadow(color: Color.sombra.opacity(0.30), radius: 10, y: 5)
                }
        }
        .buttonStyle(AlTocar())
        .accessibilityLabel(etiqueta)
        .padding(20)
    }
}

// MARK: Encabezado de Hoy

private struct Encabezado: View {
    let nombre: String
    let agenda: AgendaHoy

    private var saludo: String {
        switch Fechas.calendario.component(.hour, from: agenda.ahora) {
        case 5..<12: return "Buenos días"
        case 12..<19: return "Buenas tardes"
        default: return "Buenas noches"
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            VStack(alignment: .leading, spacing: 3) {
                Text(Fechas.diaLargo(agenda.ahora)).font(.subheadline.weight(.medium)).opacity(0.92)
                Text("\(saludo),\n\(nombre)").font(.titulo)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.trailing, 78)   // lugar para la gota
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)
            LoQueSigue(agenda: agenda)
        }
        .foregroundStyle(.white)
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(alignment: .topTrailing) { gota }
        .background { FondoCristal(semilla: 23, columnas: 6, filas: 4, brillo: 1) }
        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
        .background {
            RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.cristalMedio)
                .shadow(color: Color.sombra.opacity(0.22), radius: 14, y: 7)
        }
    }

    /// La imagen trae mucho aire alrededor: la gota ocupa cerca de un tercio del ancho.
    private var gota: some View {
        Image("Gota").resizable().scaledToFit()
            .frame(width: 156, height: 156)
            .background {
                RadialGradient(colors: [Color.white.opacity(0.34), Color.white.opacity(0)], center: .center, startRadius: 4, endRadius: 62)
            }
            .offset(x: 34, y: -20)
            .accessibilityHidden(true)
    }
}

/// Una sola cosa: a quién llamar ahora, o que ya no queda nada pendiente.
private struct LoQueSigue: View {
    let agenda: AgendaHoy
    @Environment(\.openURL) private var abrir

    var body: some View {
        Group {
            if let c = agenda.foco { llamada(c) } else { alDia }
        }
        .padding(.vertical, 14).padding(.horizontal, 16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.black.opacity(0.26), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    private func llamada(_ c: Cliente) -> some View {
        let atrasada: Bool = agenda.atrasadas.contains { $0.id == c.id }
        return HStack(spacing: 12) {
            NavigationLink(value: c.id) {
                VStack(alignment: .leading, spacing: 3) {
                    Label(titulo(c, atrasada), systemImage: atrasada ? "exclamationmark.circle.fill" : "clock.fill")
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(atrasada ? Self.ambar : Color.white)
                    Text(c.nombre).font(.system(.title3, design: .rounded).weight(.bold))
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(detalle(c, atrasada)).font(.footnote).opacity(0.92)
                        .multilineTextAlignment(.leading)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(AlTocar())
            if let url = telefono(c) {
                Button { abrir(url) } label: {
                    Image(systemName: "phone.fill").font(.system(size: 20, weight: .semibold))
                        .foregroundStyle(Self.azulFijo)
                        .frame(width: 52, height: 52)
                        .background(Color.white, in: Circle())
                }
                .buttonStyle(AlTocar())
                .accessibilityLabel("Llamar a \(c.nombre)")
            }
        }
    }

    private var alDia: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "checkmark.circle.fill").font(.title2).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 3) {
                Text("No quedan llamadas pendientes").font(.subtitulo)
                    .fixedSize(horizontal: false, vertical: true)
                if let t = despues {
                    Text(t).font(.footnote).opacity(0.92).fixedSize(horizontal: false, vertical: true)
                }
            }
        }
        .accessibilityElement(children: .combine)
    }

    private static let ambar = Color(claro: 0xFFD79A, oscuro: 0xFFD79A)
    private static let azulFijo = Color(claro: 0x083B70, oscuro: 0x083B70)

    private var despues: String? {
        if let c = agenda.proximas.first, let d = c.proximaLlamada { return "Después sigue \(c.nombre): \(TextoLlamada.cuando(d))" }
        let n = agenda.sinAgendar.count
        if n > 0 { return n == 1 ? "1 cliente no tiene llamada agendada" : "\(n) clientes no tienen llamada agendada" }
        return nil
    }

    private func titulo(_ c: Cliente, _ atrasada: Bool) -> String {
        if atrasada { return "Empieza por esta" }
        guard let d = c.proximaLlamada else { return "Tu próxima llamada" }
        return d.timeIntervalSince(agenda.ahora) <= 30 * 60 ? "Te toca llamar" : "Tu próxima llamada"
    }

    private func detalle(_ c: Cliente, _ atrasada: Bool) -> String {
        guard let d = c.proximaLlamada else { return "" }
        if atrasada { return "Atrasada · \(TextoLlamada.haceCuanto(d, agenda.ahora))" }
        let minutos: Int = Int((d.timeIntervalSince(agenda.ahora) / 60).rounded(.up))
        let hora: String = TextoLlamada.hora(d)
        if minutos < 0 { return "Ya pasó la hora: \(hora)" }
        if minutos == 0 { return "Ahora · \(hora)" }
        return minutos <= 30 ? "En \(minutos) min · \(hora)" : "Hoy, \(hora)"
    }

    private func telefono(_ c: Cliente) -> URL? {
        let digitos: String = c.telefono.filter(\.isNumber)
        return digitos.count >= 10 ? URL(string: "tel:\(digitos)") : nil
    }
}

// MARK: Contadores

/// Los tres números del día en una sola tarjeta. Solo toma color el que pide atención.
private struct Contadores: View {
    let hoy: Int
    let atrasadas: Int
    let porVencer: Int
    @Environment(\.dynamicTypeSize) private var letra

    var body: some View {
        Tarjeta {
            if letra.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 12) { numeros }.padding(16)
            } else {
                HStack(alignment: .top, spacing: 12) { numeros }.padding(.vertical, 14).padding(.horizontal, 16)
            }
        }
    }

    @ViewBuilder private var numeros: some View {
        Resumen(numero: hoy, texto: hoy == 1 ? "llamada hoy" : "llamadas hoy", color: .marcaTexto)
        Resumen(numero: atrasadas, texto: atrasadas == 1 ? "atrasada" : "atrasadas", color: .alertaTexto)
        Resumen(numero: porVencer, texto: porVencer == 1 ? "compra por vencer" : "compras por vencer", color: .aguaTexto)
    }
}

private struct Resumen: View {
    let numero: Int
    let texto: String
    let color: Color
    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text("\(numero)").font(.numero).monospacedDigit()
                .foregroundStyle(numero == 0 ? Color.textoSecundario : color)
            Text(texto).font(.caption).foregroundStyle(Color.textoSecundario)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

// MARK: Llamadas

/// Botón redondo para registrar: siempre a un toque. `suave` es la versión de las listas tranquilas.
private struct BotonRegistrar: View {
    let icono: String
    let etiqueta: String
    var fondo: Color = .marca
    var suave = false
    let accion: () -> Void
    var body: some View {
        Button(action: accion) {
            Image(systemName: icono)
                .font(.system(size: suave ? 16 : 19, weight: .semibold))
                .foregroundStyle(suave ? Color.marcaSuaveTexto : Color.white)
                .frame(width: suave ? 44 : 50, height: suave ? 44 : 50)
                .background(suave ? Color.marcaSuave : fondo, in: Circle())
                .contentShape(Rectangle())
        }
        .buttonStyle(AlTocar())
        .accessibilityLabel(etiqueta)
    }
}

struct TarjetaLlamada: View {
    let cliente: Cliente
    let detalle: String?
    let hora: String?
    let atrasada: Bool
    var icono = "checklist"
    var accion = "Registrar llamada"
    var conAvatar = true
    var avisar = false      // pinta el detalle como alerta aunque la llamada sea de hoy
    let alRegistrar: () -> Void

    var body: some View {
        Tarjeta(borde: atrasada ? .alertaBorde : .borde) {
            HStack(spacing: 12) {
                NavigationLink(value: cliente.id) { datos }.buttonStyle(AlTocar())
                BotonRegistrar(icono: icono, etiqueta: "\(accion): \(cliente.nombre)",
                               fondo: atrasada ? .alertaBoton : .marca, accion: alRegistrar)
            }
            .padding(14)
        }
    }

    private var datos: some View {
        HStack(spacing: 12) {
            if conAvatar { Avatar(nombre: cliente.nombre, tamano: 46).accessibilityHidden(true) }
            VStack(alignment: .leading, spacing: 5) {
                Text(cliente.nombre).font(.subtitulo).foregroundStyle(Color.primary)
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
                if let hora { Label(hora, systemImage: "clock").font(.footnote).foregroundStyle(Color.textoSecundario) }
                if let detalle {
                    Text(detalle).font(.footnote.weight(.medium)).multilineTextAlignment(.leading)
                        .foregroundStyle(atrasada || avisar ? Color.alertaTexto : Color.textoSecundario)
                }
                if !atrasada { EtiquetaEstado(estado: cliente.estado) }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .contentShape(Rectangle())
    }
}

/// Una llamada de hoy sobre la línea del tiempo: la hora a la izquierda, el punto y su tarjeta.
private struct FilaDeHoy: View {
    let cliente: Cliente
    let ahora: Date
    let primera: Bool
    let ultima: Bool
    let alRegistrar: () -> Void
    @Environment(\.dynamicTypeSize) private var letra
    @ScaledMetric(relativeTo: .headline) private var anchoHora: CGFloat = 50

    private var pasada: Bool { (cliente.proximaLlamada ?? ahora) < ahora }

    private var detalle: String? {
        var partes: [String] = []
        if pasada { partes.append("Ya pasó la hora") }
        let lugar = TextoLlamada.ciudad(cliente)
        if !lugar.isEmpty { partes.append(lugar) }
        return partes.isEmpty ? nil : partes.joined(separator: " · ")
    }

    var body: some View {
        if letra.isAccessibilitySize {
            tarjeta(hora: cliente.proximaLlamada.map(TextoLlamada.hora)).padding(.bottom, ultima ? 0 : 12)
        } else {
            HStack(alignment: .top, spacing: 8) {
                horaALado
                riel
                tarjeta(hora: nil).padding(.bottom, ultima ? 0 : 12)
            }
            .fixedSize(horizontal: false, vertical: true)
        }
    }

    private func tarjeta(hora: String?) -> some View {
        TarjetaLlamada(cliente: cliente, detalle: detalle, hora: hora, atrasada: false, conAvatar: false, avisar: pasada, alRegistrar: alRegistrar)
    }

    private var horaALado: some View {
        // "6:00 p. m." → "6:00" grande y "p. m." debajo.
        let partes: [Substring] = Fechas.hora(cliente.proximaLlamada ?? ahora).split(separator: " ", maxSplits: 1)
        let numeros: String = partes.first.map(String.init) ?? ""
        let sufijo: String = partes.count > 1 ? String(partes[1]) : ""
        return VStack(alignment: .trailing, spacing: 0) {
            Text(numeros).font(.subtitulo).monospacedDigit()
                .foregroundStyle(pasada ? Color.alertaTexto : Color.primary)
            Text(sufijo).font(.caption).foregroundStyle(Color.textoSecundario)
        }
        .lineLimit(1).minimumScaleFactor(0.8)
        .frame(width: anchoHora, alignment: .trailing)
        .padding(.top, 14)
        .accessibilityElement(children: .combine)
    }

    private var riel: some View {
        ZStack(alignment: .top) {
            Rectangle().fill(Color.marcaTexto.opacity(0.25))
                .frame(width: 2)
                .frame(maxHeight: ultima ? 24 : .infinity)
                .padding(.top, primera ? 24 : 0)
                .opacity(primera && ultima ? 0 : 1)
            Circle().fill(pasada ? Color.alertaTexto : Color.marcaTexto)
                .frame(width: 12, height: 12)
                .overlay { Circle().stroke(Color.fondoApp, lineWidth: 3) }
                .padding(.top, 18)
        }
        .frame(width: 12)
        .accessibilityHidden(true)
    }
}

// MARK: Listas tranquilas de Hoy

/// Clientes en una sola tarjeta con renglones compactos.
private struct GrupoClientes: View {
    let titulo: String
    let icono: String
    let clientes: [Cliente]
    var conFecha = false
    var iconoAccion = "checklist"
    var accion = "Registrar llamada"
    let alTocar: (Cliente) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            TituloSeccion(texto: titulo, icono: icono, color: .textoSecundario, cuenta: clientes.count)
            Tarjeta {
                VStack(spacing: 0) {
                    ForEach(clientes) { c in
                        fila(c)
                        if c.id != clientes.last?.id { Divider().padding(.leading, 62) }
                    }
                }
                .padding(.vertical, 4)
            }
        }
    }

    private func fila(_ c: Cliente) -> some View {
        HStack(spacing: 10) {
            NavigationLink(value: c.id) {
                HStack(spacing: 12) {
                    Avatar(nombre: c.nombre, tamano: 36).accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(c.nombre).font(.subheadline.weight(.semibold)).foregroundStyle(Color.primary)
                        Text(debajo(c)).font(.footnote).foregroundStyle(Color.textoSecundario)
                    }
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .frame(minHeight: 44)
                .contentShape(Rectangle())
            }
            .buttonStyle(AlTocar())
            BotonRegistrar(icono: iconoAccion, etiqueta: "\(accion): \(c.nombre)", suave: true) { alTocar(c) }
        }
        .padding(.horizontal, 14).padding(.vertical, 8)
    }

    private func debajo(_ c: Cliente) -> String {
        var partes: [String] = []
        if conFecha, let d = c.proximaLlamada { partes.append(TextoLlamada.cuando(d)) }
        partes.append(c.estado.etiqueta)
        let lugar = TextoLlamada.ciudad(c)
        if !conFecha, !lugar.isEmpty { partes.append(lugar) }
        return partes.joined(separator: " · ")
    }
}

private struct AvisoCompras: View {
    let cuantas: Int
    let accion: () -> Void
    var body: some View {
        Button(action: accion) {
            HStack(spacing: 12) {
                Image(systemName: "cart.fill").font(.body.weight(.semibold))
                VStack(alignment: .leading, spacing: 2) {
                    Text(cuantas == 1 ? "1 compra vence esta semana" : "\(cuantas) compras vencen esta semana").font(.subheadline.weight(.semibold))
                    Text("Ver la lista de compra").font(.footnote)
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 8)
                Image(systemName: "chevron.right").font(.footnote.weight(.bold))
            }
            .foregroundStyle(Color.aguaTexto)
            .padding(16)
            .background(Color.aguaFondo, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        }
        .buttonStyle(AlTocar())
    }
}

// MARK: - Clientes

struct ClientesView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var busqueda = ""
    @State private var filtro: EstadoCliente?
    @State private var soloFiltros = false
    @State private var agregando = false

    var body: some View {
        let lista = encontrados()
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                filtros
                if lista.isEmpty {
                    vacio
                } else {
                    Text(lista.count == 1 ? "1 cliente" : "\(lista.count) clientes")
                        .font(.footnote).foregroundStyle(Color.textoSecundario)
                    LazyVStack(spacing: 10) {
                        ForEach(lista) { c in
                            NavigationLink(value: c.id) { FilaCliente(cliente: c) }.buttonStyle(AlTocar())
                        }
                    }
                }
            }
            .padding(16)
            .padding(.bottom, 92)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Clientes")
        .searchable(text: $busqueda, prompt: "Nombre, teléfono, ciudad o notas")
        .navigationDestination(for: String.self) { ClienteView(clienteId: $0) }
        .overlay(alignment: .bottomTrailing) { BotonAgregar { agregando = true } }
        .sheet(isPresented: $agregando) { NavigationStack { AgregarRapidoView() } }
    }

    private var filtros: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                Chip(texto: "Todos", seleccionado: filtro == nil && !soloFiltros) { filtro = nil; soloFiltros = false }
                Chip(texto: "Con filtros · \(repo.clientes.filter(\.llevaFiltros).count)", seleccionado: soloFiltros) { soloFiltros.toggle(); filtro = nil }
                ForEach(EstadoCliente.allCases) { e in
                    Chip(texto: "\(e.etiqueta) · \(cuantos(e))", seleccionado: filtro == e) { filtro = filtro == e ? nil : e; soloFiltros = false }
                }
            }
            .padding(.horizontal, 16)
        }
        .padding(.horizontal, -16)   // los filtros corren de orilla a orilla
    }

    @ViewBuilder private var vacio: some View {
        if repo.clientes.isEmpty {
            EstadoVacio(icono: "person.crop.circle.badge.plus", texto: "Agrega el primero con el botón azul.", titulo: "Todavía no hay clientes")
        } else {
            EstadoVacio(icono: "person.crop.circle.badge.questionmark", texto: "No hay clientes que coincidan.")
        }
    }

    @MainActor private func cuantos(_ e: EstadoCliente) -> Int { repo.clientes.filter { $0.estado == e }.count }

    @MainActor private func encontrados() -> [Cliente] {
        let digitos: String = busqueda.filter(\.isNumber)
        let sinBusqueda: Bool = busqueda.trimmingCharacters(in: .whitespaces).isEmpty
        let palabras: [String] = Organizador.palabras(busqueda)
        let lista: [Cliente] = repo.clientes.filter { c in
            if let filtro, c.estado != filtro { return false }
            if soloFiltros && !c.llevaFiltros { return false }
            if sinBusqueda { return true }
            if digitos.count >= 3, (c.telefono + " " + c.otroTelefono).filter(\.isNumber).contains(digitos) { return true }
            // Cada palabra debe aparecer en algún dato, sin importar acentos.
            let datos: [String] = [c.nombre, c.ciudad, c.direccion, c.correo, c.sistemaInteres, c.referidoPor, c.notas]
            let todo: String = Organizador.normalizar(datos.joined(separator: " "))
            return palabras.allSatisfy { todo.contains($0) }
        }
        return lista.sorted { $0.nombre.localizedCompare($1.nombre) == .orderedAscending }
    }
}

/// Nombre y estado arriba; ciudad y próxima llamada abajo.
private struct FilaCliente: View {
    let cliente: Cliente
    @Environment(\.dynamicTypeSize) private var letra

    private var atrasada: Bool {
        guard let d = cliente.proximaLlamada, cliente.estado != .PERDIDO, cliente.estado != .INSTALADO else { return false }
        return d < Fechas.inicioDelDia(Date())
    }

    private var llamada: String? {
        guard let d = cliente.proximaLlamada else { return cliente.enSeguimiento ? "Sin agendar" : nil }
        if atrasada { return TextoLlamada.fijo("Atrasada, \(Fechas.diaCorto(d))") }
        return TextoLlamada.cuando(d)
    }

    var body: some View {
        Tarjeta {
            HStack(spacing: 12) {
                Avatar(nombre: cliente.nombre).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 5) {
                    if letra.isAccessibilitySize {
                        nombre
                        EtiquetaEstado(estado: cliente.estado)
                    } else {
                        HStack(alignment: .firstTextBaseline, spacing: 8) {
                            nombre.frame(maxWidth: .infinity, alignment: .leading)
                            EtiquetaEstado(estado: cliente.estado).fixedSize()
                        }
                    }
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: 12) { lugarYLlamada }
                        VStack(alignment: .leading, spacing: 3) { lugarYLlamada }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(14)
        }
        .contentShape(Rectangle())
    }

    private var nombre: some View {
        Text(cliente.nombre).font(.subtitulo).foregroundStyle(Color.primary)
            .multilineTextAlignment(.leading)
            .fixedSize(horizontal: false, vertical: true)
    }

    @ViewBuilder private var lugarYLlamada: some View {
        let lugar = TextoLlamada.ciudad(cliente)
        if !lugar.isEmpty { dato(lugar, "mappin", Color.textoSecundario) }
        if let llamada { dato(llamada, atrasada ? "exclamationmark.circle.fill" : "calendar", atrasada ? Color.alertaTexto : Color.textoSecundario) }
    }

    private func dato(_ texto: String, _ icono: String, _ color: Color) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 4) {
            Image(systemName: icono).font(.caption2.weight(.semibold)).accessibilityHidden(true)
            Text(texto).font(.footnote).multilineTextAlignment(.leading)
        }
        .foregroundStyle(color)
    }
}
