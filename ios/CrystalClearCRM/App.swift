import SwiftUI
import FirebaseCore
import FirebaseAuth
import GoogleSignIn
import UserNotifications

final class Delegado: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ app: UIApplication, didFinishLaunchingWithOptions opciones: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        if FirebaseApp.app() == nil { FirebaseApp.configure() }
        UNUserNotificationCenter.current().delegate = self
        return true
    }
    // Mostrar el aviso aunque la app esté abierta.
    func userNotificationCenter(_ c: UNUserNotificationCenter, willPresent n: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .sound]
    }
    func userNotificationCenter(_ c: UNUserNotificationCenter, didReceive r: UNNotificationResponse) async {
        if let id = r.notification.request.content.userInfo["clienteId"] as? String {
            await MainActor.run { Navegacion.compartida.abrirCliente = id }
        }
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
    init() { if FirebaseApp.app() == nil { FirebaseApp.configure() } }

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
    @State private var fase: Fase = Auth.auth().currentUser != nil ? .cargando : .login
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

    private var contenido: some View {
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
                IntroView(nombre: repo.usuarioActual.nombre) { withAnimation { fase = .app } }
            case .app:
                PrincipalView {
                    repo.desconectar()
                    LoginGoogle.salir()
                    fase = .login
                }
            }
        }
        .task { if fase == .cargando { await conectar() } }
        // Al volver a la app, los avisos se ponen al día.
        .onChange(of: escena) { _, nueva in if nueva == .active { repo.sincronizarAvisos() } }
        .alert("No se guardó el cambio", isPresented: Binding(get: { repo.problema != nil }, set: { if !$0 { repo.problema = nil } })) {
            Button("Entendido", role: .cancel) {}
        } message: { Text(repo.problema ?? "") }
    }

    private func conectar() async {
        switch await repo.conectar() {
        case .dentro:
            error = nil
            Avisos.pedirPermiso()
            fase = .intro
        case .sinAcceso(let correo):
            LoginGoogle.salir()
            error = "El correo \(correo) no está en el equipo. Pídele al Dueño que te agregue en Más → Equipo."
            fase = .login
        case .error(let m):
            error = m
            fase = .login
        }
    }
}

#if DEBUG
/// Abre una pantalla con datos inventados: "-demo hoy", "-demo cliente"…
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
                case "clientes": PrincipalView(alCerrarSesion: {}, pestanaInicial: 1)
                case "compras": PrincipalView(alCerrarSesion: {}, pestanaInicial: 2)
                case "lista": PrincipalView(alCerrarSesion: {}, pestanaInicial: 3)
                case "mas": PrincipalView(alCerrarSesion: {}, pestanaInicial: 4)
                default: PrincipalView(alCerrarSesion: {})
                }
            } else { Color.fondoApp }
        }
        .onAppear { repo.cargarDemo(); listo = true }
    }
}
#endif
