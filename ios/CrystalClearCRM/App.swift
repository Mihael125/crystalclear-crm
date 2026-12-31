import SwiftUI
import FirebaseCore
import FirebaseAuth
import GoogleSignIn
import UserNotifications

final class Delegado: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ app: UIApplication, didFinishLaunchingWithOptions opciones: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        Self.prepararFirebase()
        UNUserNotificationCenter.current().delegate = self
        return true
    }
    /// Sin GoogleService-Info.plist, Firebase cierra la app al abrirla; mejor que se vea el mensaje en la entrada.
    nonisolated static func prepararFirebase() {
        guard FirebaseApp.app() == nil, Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil else { return }
        FirebaseApp.configure()
    }
    // Mostrar el aviso aunque la app esté abierta.
    // Con respuesta directa y no "async": la forma async contesta fuera del hilo principal, y eso puede cerrar la app al tocar un aviso.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .sound])
    }
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        if let id = response.notification.request.content.userInfo["clienteId"] as? String {
            Task { @MainActor in Navegacion.compartida.abrirCliente = id }
        }
        completionHandler()
    }
}

/// Para abrir la ficha de un cliente al tocar un aviso.
@MainActor
final class Navegacion: ObservableObject {
    static let compartida = Navegacion()
    @Published var abrirCliente: String?
}

@main
struct CrystalClearApp: App {
    @UIApplicationDelegateAdaptor(Delegado.self) private var delegado
    @StateObject private var repo = Repositorio()
    @StateObject private var nav = Navegacion.compartida

    // Firebase tiene que estar listo antes de crear el Repositorio.
    init() { Delegado.prepararFirebase() }

    var body: some Scene {
        WindowGroup {
            RaizView()
                .environmentObject(repo)
                .environmentObject(nav)
                .tint(.marcaTexto)
                .onOpenURL { GIDSignIn.sharedInstance.handle($0) }
        }
    }
}

/// Inicio de sesión → animación → app.
struct RaizView: View {
    @EnvironmentObject var repo: Repositorio
    enum Fase { case cargando, login, intro, app }
    @State private var fase: Fase = FirebaseApp.app() != nil && Auth.auth().currentUser != nil ? .cargando : .login
    @State private var cargando = false
    @State private var error: String?
    @Environment(\.scenePhase) private var escena

    var body: some View {
        #if DEBUG
        if let i = CommandLine.arguments.firstIndex(of: "-demo"), i + 1 < CommandLine.arguments.count {
            DemoView(pantalla: CommandLine.arguments[i + 1])
        } else { contenido }
        #else
        contenido
        #endif
    }

    @MainActor private var contenido: some View {
        Group {
            switch fase {
            case .cargando, .login:
                LoginView(cargando: cargando || fase == .cargando, error: error) {
                    Task {
                        cargando = true
                        if let problema = await LoginGoogle.entrar() { error = problema } else { await conectar() }
                        cargando = false
                    }
                }
            case .intro:
                IntroView(nombre: repo.usuarioActual.nombre) {
                    // Si se cerró la sesión durante la animación, no se entra.
                    if fase == .intro && repo.sesionId != nil { withAnimation { fase = .app } }
                }
            case .app:
                PrincipalView { cerrarSesion() }
            }
        }
        .task { if fase == .cargando { await conectar() } }
        // Al volver a la app, los avisos se ponen al día.
        .onChange(of: escena) { _, nueva in if nueva == .active { repo.alVolver() } }
        // El Dueño quitó el acceso con la app abierta.
        .onChange(of: repo.accesoPerdido) { _, correo in
            guard let correo else { return }
            cerrarSesion()
            error = "Tu correo \(correo) ya no tiene acceso. Pídele al Dueño que te lo dé otra vez en Más → Equipo."
        }
        .alert("No se guardó el cambio", isPresented: Binding(get: { repo.problema != nil }, set: { if !$0 { repo.problema = nil } })) {
            Button("Entendido", role: .cancel) {}
        } message: { Text(repo.problema ?? "") }
    }

    @MainActor private func cerrarSesion() {
        repo.desconectar()
        LoginGoogle.salir()
        Navegacion.compartida.abrirCliente = nil
        error = nil
        fase = .login
    }

    @MainActor private func conectar() async {
        switch await repo.conectar() {
        case .dentro:
            error = nil
            Avisos.pedirPermiso { [repo] in repo.sincronizarAvisos() }
            fase = .intro
        case .sinAcceso(let correo):
            // También quita los avisos que quedaron de cuando sí tenía acceso.
            cerrarSesion()
            error = "El correo \(correo) no está en el equipo. Pídele al Dueño que te agregue en Más → Equipo."
        case .error(let m):
            error = m
            fase = .login
        }
    }
}

#if DEBUG
/// Abre una pantalla con datos inventados: "-demo hoy", "-demo cliente"…
private struct TiendaPruebaView: View {
    let tienda: Tienda
    @EnvironmentObject var repo: Repositorio
    var body: some View {
        ZStack {
        Color.fondoApp.onAppear { if repo.sistema("hd_301541234") == nil { _ = repo.cargar(.homedepot); _ = repo.cargar(.supplyhouse); repo.pedir("sh_UC594LF", 2); repo.pedir("hd_301541234", 10); repo.pedir("hd_100344359", 2); repo.pasarPedidoALista() } }
        if let g = repo.listaDeCompra().first(where: { $0.proveedor.tienda == tienda.rawValue }) { TiendaView(tienda: tienda, grupo: g, paginaDePrueba: tienda == .HOMEDEPOT ? tiendaDePrueba : nil) }
        }
    }
}
struct DemoView: View {
    let pantalla: String
    @EnvironmentObject var repo: Repositorio
    @State private var listo = false
    var body: some View {
        Group {
            if listo {
                switch pantalla {
                case "cliente": NavigationStack { ClienteView(clienteId: "1") }
                case "completa": NavigationStack { ClienteView(clienteId: "1", completa: true) }
                case "editar": NavigationStack { EditarClienteView(cliente: repo.cliente("1")!) }
                case "registrar": NavigationStack { RegistrarView(clienteId: "1") }
                case "rapido": NavigationStack { AgregarRapidoView(textoInicial: "Roberto Salinas 832 555 0187, vive en 12345 Oak Hill Dr Tomball TX 77375, quiere ósmosis") }
                case "captura": NavigationStack { AgregarRapidoView(capturaInicial: CommandLine.arguments.last.map { URL(fileURLWithPath: $0) }) }
                case "filtros": NavigationStack { FiltrosView() }
                case "pedido": NavigationStack { ArmarPedidoView() }.onAppear { if CommandLine.arguments.last != "vacio" { _ = repo.cargar(.supplyhouse); _ = repo.cargar(.homedepot); repo.pedir("sh_UC594LF", 60); repo.pedir("sh_970-112", 40) } }
                case "tienda": NavigationStack { ListaView() }.onAppear { _ = repo.cargar(.supplyhouse); _ = repo.cargar(.homedepot); repo.compras.removeAll { !["k5", "k6", "k7"].contains($0.id) }; repo.pedir("sh_PXLE075", 25); repo.pedir("hd_301541234", 10); repo.pedir("hd_100344359", 2); repo.pasarPedidoALista() }
                case "mensaje": MensajeView(cliente: repo.cliente("1")!, respuestaDePrueba: MensajeView.respuestaDemo)
                case "pitch": PitchView(cliente: repo.cliente("1")!, respuestaDePrueba: PitchView.respuestaDemo)
                case "foto": FotoPiezaPruebaView()
                case "tiendahd": TiendaPruebaView(tienda: .HOMEDEPOT)
                case "tiendash": TiendaPruebaView(tienda: .SUPPLYHOUSE)
                case "intro": IntroView(nombre: "Mihael") {}
                case "clientes": PrincipalView(alCerrarSesion: {}, pestanaInicial: 1)
                case "compras": PrincipalView(alCerrarSesion: {}, pestanaInicial: 2)
                case "lista": PrincipalView(alCerrarSesion: {}, pestanaInicial: 3)
                case "mas": PrincipalView(alCerrarSesion: {}, pestanaInicial: 4)
                default: PrincipalView(alCerrarSesion: {})
                }
            } else { Color.fondoApp }
        }
        .onAppear { repo.cargarDemo(vacio: pantalla == "vacio"); listo = true }
    }
}
#endif
