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
                .tint(.marca)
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

    var body: some View {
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
