import SwiftUI

/// Las 5 pestañas de abajo: Hoy, Clientes, Compras, Lista y Más.
struct PrincipalView: View {
    let alCerrarSesion: () -> Void
    @EnvironmentObject var nav: Navegacion
    @State private var pestana = 0
    @State private var clienteDesdeAviso: String?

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
        .onReceive(nav.$abrirCliente) { id in if let id { clienteDesdeAviso = id; nav.abrirCliente = nil } }
        .sheet(item: Binding(get: { clienteDesdeAviso.map { IdTexto(id: $0) } }, set: { clienteDesdeAviso = $0?.id })) { x in
            NavigationStack { ClienteView(clienteId: x.id) }
        }
    }
}

struct IdTexto: Identifiable { let id: String }

// MARK: - Hoy

struct HoyView: View {
    @EnvironmentObject var repo: Repositorio
    let alVerLista: () -> Void
    @State private var registrando: String?
    @State private var agregando = false

    var body: some View {
        let ahora = Date()
        let atrasadas = repo.atrasadas(ahora)
        let deHoy = repo.llamadasDeHoy(ahora)
        let porVencer = repo.comprasPorVencer().count
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Encabezado(nombre: repo.usuarioActual.nombre)
                HStack(spacing: 10) {
                    Resumen(numero: deHoy.count, texto: "llamadas hoy", icono: "phone.fill", fondo: .marcaSuave, color: .marcaSuaveTexto)
                    Resumen(numero: atrasadas.count, texto: "atrasadas", icono: "clock.badge.exclamationmark.fill",
                            fondo: atrasadas.isEmpty ? .neutroFondo : .alertaFondo, color: atrasadas.isEmpty ? .neutroTexto : .alertaTexto)
                    Resumen(numero: porVencer, texto: "compras por vencer", icono: "shippingbox.fill", fondo: .aguaFondo, color: .aguaTexto)
                }
                if !atrasadas.isEmpty {
                    TituloSeccion(texto: "Atrasadas", icono: "exclamationmark.circle.fill", color: .alertaTexto)
                    ForEach(atrasadas) { c in
                        let dias = Fechas.dias(desde: c.proximaLlamada!, hasta: ahora)
                        TarjetaLlamada(cliente: c, detalle: "\(dias == 1 ? "Ayer" : "Hace \(dias) días") · \(c.ciudad.split(separator: ",").first.map(String.init) ?? "")",
                                       hora: nil, atrasada: true) { registrando = c.id }
                    }
                }
                TituloSeccion(texto: "Llamadas de hoy", icono: "phone.fill")
                if deHoy.isEmpty { EstadoVacio(icono: "sun.max.fill", texto: "No hay llamadas para hoy.") }
                ForEach(deHoy) { c in
                    TarjetaLlamada(cliente: c, detalle: nil, hora: Fechas.hora(c.proximaLlamada!), atrasada: false) { registrando = c.id }
                }
                if porVencer > 0 {
                    Button(action: alVerLista) {
                        Tarjeta(fondo: .marcaSuave, borde: .marcaSuave) {
                            HStack {
                                Image(systemName: "cart.fill")
                                VStack(alignment: .leading) {
                                    Text("\(porVencer) compras vencen esta semana").fontWeight(.semibold)
                                    Text("Ver la lista de compra").font(.footnote)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                            }
                            .foregroundStyle(Color.marcaSuaveTexto).padding(14)
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(16).padding(.bottom, 80)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationBarHidden(true)
        .navigationDestination(for: String.self) { ClienteView(clienteId: $0) }
        .overlay(alignment: .bottomTrailing) { BotonAgregar { agregando = true } }
        .sheet(item: Binding(get: { registrando.map { IdTexto(id: $0) } }, set: { registrando = $0?.id })) { x in
            NavigationStack { RegistrarView(clienteId: x.id) }
        }
        .sheet(isPresented: $agregando) { NavigationStack { AgregarRapidoView() } }
    }
}

struct BotonAgregar: View {
    var icono = "person.crop.circle.badge.plus"
    var etiqueta = "Agregar cliente rápido"
    let accion: () -> Void
    var body: some View {
        Button(action: accion) {
            Image(systemName: icono).font(.title2.weight(.semibold)).foregroundStyle(.white)
                .frame(width: 60, height: 60).background(Color.marca, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                .shadow(color: .marca.opacity(0.3), radius: 8, y: 4)
        }
        .accessibilityLabel(etiqueta)
        .padding(20)
    }
}

private struct Encabezado: View {
    let nombre: String
    var body: some View {
        ZStack(alignment: .leading) {
            LinearGradient(colors: [Color(claro: 0x0B5FA5, oscuro: 0x123A63), Color(claro: 0x2A8FD0, oscuro: 0x0B2540)],
                           startPoint: .topLeading, endPoint: .bottomTrailing)
            Circle().stroke(.white.opacity(0.12), lineWidth: 1.5).frame(width: 220).offset(x: 230, y: -10)
            Circle().stroke(.white.opacity(0.10), lineWidth: 1.5).frame(width: 150).offset(x: 265, y: -10)
            HStack(spacing: 14) {
                Image("GotaFondoBlanco").resizable().scaledToFit().padding(6).frame(width: 52, height: 60)
                    .background(.white, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                VStack(alignment: .leading, spacing: 2) {
                    Text("Hola, \(nombre)").font(.title2.bold())
                    Text(Fechas.diaLargo(Date())).font(.subheadline).opacity(0.85)
                }
                .foregroundStyle(.white)
            }
            .padding(18)
        }
        .frame(height: 110)
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}

private struct Resumen: View {
    let numero: Int; let texto: String; let icono: String; let fondo: Color; let color: Color
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Image(systemName: icono).font(.subheadline)
            Text("\(numero)").font(.title2.bold())
            Text(texto).font(.caption).lineLimit(2)
        }
        .foregroundStyle(color)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(fondo, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

struct TarjetaLlamada: View {
    let cliente: Cliente
    let detalle: String?
    let hora: String?
    let atrasada: Bool
    let alRegistrar: () -> Void
    var body: some View {
        NavigationLink(value: cliente.id) {
            Tarjeta(borde: atrasada ? .alertaBorde : .borde) {
                HStack(spacing: 12) {
                    Avatar(nombre: cliente.nombre, tamano: 42)
                    VStack(alignment: .leading, spacing: 4) {
                        Text(cliente.nombre).font(.body.weight(.semibold)).foregroundStyle(.primary)
                        if let hora { Label(hora, systemImage: "clock").font(.footnote).foregroundStyle(Color.textoSecundario) }
                        if let detalle { Label(detalle, systemImage: "clock.arrow.circlepath").font(.footnote).foregroundStyle(Color.alertaTexto) }
                        if !atrasada { EtiquetaEstado(estado: cliente.estado) }
                    }
                    Spacer()
                    Button(action: alRegistrar) {
                        Image(systemName: "checklist").font(.headline).foregroundStyle(.white)
                            .frame(width: 48, height: 48).background(atrasada ? Color.alertaBoton : Color.marca, in: Circle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Registrar llamada de \(cliente.nombre)")
                }
                .padding(12)
            }
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Clientes

struct ClientesView: View {
    @EnvironmentObject var repo: Repositorio
    @State private var busqueda = ""
    @State private var filtro: EstadoCliente?
    @State private var agregando = false

    var body: some View {
        let digitos = busqueda.filter(\.isNumber)
        let lista = repo.clientes
            .filter { filtro == nil || $0.estado == filtro }
            .filter { busqueda.isEmpty || $0.nombre.localizedCaseInsensitiveContains(busqueda) || (!digitos.isEmpty && $0.telefono.filter(\.isNumber).contains(digitos)) }
            .sorted { $0.nombre < $1.nombre }
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        Chip(texto: "Todos", seleccionado: filtro == nil) { filtro = nil }
                        ForEach(EstadoCliente.allCases) { e in Chip(texto: e.etiqueta, seleccionado: filtro == e) { filtro = filtro == e ? nil : e } }
                    }
                }
                if lista.isEmpty { EstadoVacio(icono: "person.crop.circle.badge.questionmark", texto: "No hay clientes que coincidan.") }
                ForEach(lista) { c in
                    NavigationLink(value: c.id) {
                        Tarjeta {
                            HStack(spacing: 12) {
                                Avatar(nombre: c.nombre)
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(c.nombre).font(.body.weight(.semibold)).foregroundStyle(.primary)
                                    if !c.ciudad.isEmpty { Label(c.ciudad, systemImage: "mappin").font(.footnote).foregroundStyle(Color.textoSecundario) }
                                    if let p = c.proximaLlamada { Label(Fechas.diaYHora(p), systemImage: "calendar").font(.footnote).foregroundStyle(Color.textoSecundario) }
                                }
                                Spacer()
                                EtiquetaEstado(estado: c.estado)
                            }
                            .padding(12)
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(16).padding(.bottom, 80)
        }
        .background(Color.fondoApp.ignoresSafeArea())
        .navigationTitle("Clientes")
        .searchable(text: $busqueda, prompt: "Buscar por nombre o teléfono")
        .navigationDestination(for: String.self) { ClienteView(clienteId: $0) }
        .overlay(alignment: .bottomTrailing) { BotonAgregar { agregando = true } }
        .sheet(isPresented: $agregando) { NavigationStack { AgregarRapidoView() } }
    }
}
